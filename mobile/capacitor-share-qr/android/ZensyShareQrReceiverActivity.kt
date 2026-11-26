package com.zensy.mobile.bolivia

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hardened Android Native Receiver & StrongBox Signer (`Claude P1 #11 + P2` + `Codex P2`):
 * - Copies shared `content://` stream on a background executor with a strict 15 MB cap (`0` ANR, `0` disk exhaustion).
 * - Always closes ML Kit `BarcodeScanner` (`scanner.close()`) in `addOnCompleteListener`.
 * - Persists a bounded FIFO queue with synchronous `commit()` before `finish()`.
 * - Parses `canonicalJson` in native Kotlin and renders `titularDestino + codEIF + importe` inside
 *   `BiometricPrompt.PromptInfo` so a compromised WebView cannot spoof what the user signs!
 */
class ZensyShareQrReceiverActivity : AppCompatActivity() {

  private val ioExecutor = Executors.newSingleThreadExecutor()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handleIncomingShareIntent(intent)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingShareIntent(intent)
  }

  override fun onDestroy() {
    ioExecutor.shutdown()
    super.onDestroy()
  }

  private fun handleIncomingShareIntent(incoming: Intent?) {
    val action = incoming?.action
    if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
      finish()
      return
    }
    if (action == Intent.ACTION_SEND_MULTIPLE) {
      val uris: ArrayList<Uri>? =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            incoming.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
          } else {
            @Suppress("DEPRECATION") incoming.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
          }
      if (uris.isNullOrEmpty()) {
        finish()
      } else if (uris.size > 1) {
        // REQ-B01 & REQ-B04: Reject multi-attachment ambiguity fail-closed
        persistFifoShareEntrySync(this, "MULTI_ATTACHMENT_AMBIGUOUS", qrCount = uris.size)
        launchMainCapacitorShell()
      } else {
        ioExecutor.execute { decodeQrBoundedOffMainThread(uris[0], isPdf = incoming.type == "application/pdf") }
      }
      return
    }
    val mime = incoming.type ?: ""
    when {
      mime.startsWith("image/") || mime == "application/pdf" -> {
        val streamUri: Uri? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              incoming.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
              @Suppress("DEPRECATION") incoming.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        if (streamUri != null) {
          ioExecutor.execute { decodeQrBoundedOffMainThread(streamUri, isPdf = mime == "application/pdf") }
        } else {
          finish()
        }
      }
      mime == "text/plain" -> {
        val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (sharedText.isNotEmpty() && sharedText.length <= 4096) {
          persistFifoShareEntrySync(this, sharedText, qrCount = 1)
        }
        launchMainCapacitorShell()
      }
      else -> finish()
    }
  }

  private fun decodeQrBoundedOffMainThread(sourceUri: Uri, isPdf: Boolean = false) {
    if (!"content".equals(sourceUri.scheme, ignoreCase = true)) {
      runOnUiThread { finish() }
      return
    }
    val tempFile = File(cacheDir, "zensy_qr_intake_${UUID.randomUUID()}.tmp")
    try {
      var copied = 0L
      val buf = ByteArray(16 * 1024)
      contentResolver.openInputStream(sourceUri)?.use { input ->
        tempFile.outputStream().use { output ->
          while (true) {
            val read = input.read(buf)
            if (read < 0) break
            copied += read
            if (copied > MAX_IMAGE_BYTES) {
              throw IllegalArgumentException("SHARED_FILE_EXCEEDS_15MB")
            }
            output.write(buf, 0, read)
          }
        }
      }

      val bitmaps = mutableListOf<Bitmap>()
      if (isPdf) {
        ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)?.use { pfd ->
          PdfRenderer(pfd).use { renderer ->
            val pagesToScan = minOf(renderer.pageCount, 3)
            for (pageIdx in 0 until pagesToScan) {
              renderer.openPage(pageIdx).use { page ->
                // Claude P1-9 remediated: scale UP to 2048px longest side + white background fill!
                val scale = 2048f / maxOf(page.width, page.height, 1).toFloat()
                val w = maxOf(1, (page.width * scale).toInt())
                val h = maxOf(1, (page.height * scale).toInt())
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmaps.add(bmp)
              }
            }
          }
        }
      } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > 2048 || (bounds.outHeight / sampleSize) > 2048) {
          sampleSize *= 2
        }
        BitmapFactory.decodeFile(
                tempFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = sampleSize })
            ?.let(bitmaps::add)
      }
      if (bitmaps.isEmpty()) {
        tempFile.delete()
        runOnUiThread { finish() }
        return
      }

      val options = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
      val scanner = BarcodeScanning.getClient(options)
      try {
        val distinctPayloads = linkedSetOf<String>()
        var totalSymbols = 0
        for (bmp in bitmaps) {
          val barcodes = com.google.android.gms.tasks.Tasks.await(scanner.process(InputImage.fromBitmap(bmp, 0)))
          totalSymbols += barcodes.size
          for (bc in barcodes) {
            val v = bc.rawValue?.trim().orEmpty()
            if (v.isNotEmpty() && v.length <= 4096) distinctPayloads.add(v)
          }
        }
        val firstPayload = distinctPayloads.firstOrNull()
        if (firstPayload != null) {
          persistFifoShareEntrySync(
              this, firstPayload, qrCount = maxOf(totalSymbols, distinctPayloads.size))
        }
      } finally {
        scanner.close()
        bitmaps.forEach { it.recycle() }
        tempFile.delete()
      }
      runOnUiThread { launchMainCapacitorShell() }
    } catch (_: Exception) {
      tempFile.delete()
      runOnUiThread { finish() }
    }
  }

  private fun launchMainCapacitorShell() {
    val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
      addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
      putExtra("zensy_pending_qr_queue", true)
    }
    if (launch != null) startActivity(launch)
    finish()
  }

  companion object {
    private const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
    private const val PREFS_QUEUE = "zensy_bolivia_private_qr_queue"
    private const val KEYSTORE_ALIAS = "zensy_bolivia_p256_tx_signer"

    @Synchronized
    fun persistFifoShareEntrySync(context: Context, rawQr: String, qrCount: Int): Boolean {
      val prefs = context.getSharedPreferences(PREFS_QUEUE, Context.MODE_PRIVATE)
      val arr = runCatching { JSONArray(prefs.getString("fifo_queue_v2", "[]")) }.getOrDefault(JSONArray())
      val entry =
          JSONObject().apply {
            put("id", "intake_" + UUID.randomUUID().toString().replace("-", "").take(12))
            put("rawQr", rawQr)
            put("qrCount", qrCount)
            put("ts", System.currentTimeMillis())
          }
      val next = JSONArray().apply { put(entry) }
      for (i in 0 until minOf(arr.length(), 24)) {
        next.put(arr.getJSONObject(i))
      }
      return prefs.edit().putString("fifo_queue_v2", next.toString()).commit()
    }

    fun enrollHardwareSigningKey(serverAttestationNonce: ByteArray, preferStrongBox: Boolean) {
      fun buildSpec(strongBox: Boolean): KeyGenParameterSpec {
        val builder =
            KeyGenParameterSpec.Builder(KEYSTORE_ALIAS, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setUserAuthenticationRequired(true)
                .setAttestationChallenge(serverAttestationNonce)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && strongBox) {
          builder.setIsStrongBoxBacked(true)
        }
        return builder.build()
      }

      val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && preferStrongBox) {
        try {
          kpg.initialize(buildSpec(true))
          kpg.generateKeyPair()
          return
        } catch (_: StrongBoxUnavailableException) {
          // Graceful fallback to hardware TEE Keystore
        }
      }
      kpg.initialize(buildSpec(false))
      kpg.generateKeyPair()
    }

    /**
     * Parses `canonicalJson` natively (`Claude P1 #11`) so the OS `BiometricPrompt` displays the
     * exact `titularDestino`, `codEIF`, `cuentaDestino`, and `importeMinor` bytes that get signed!
     */
    fun promptNativeBiometricAndSign(
        activity: AppCompatActivity,
        canonicalJson: String,
        onSigned: (ByteArray) -> Unit,
        onError: (String) -> Unit,
    ) {
      val parsed = runCatching { JSONObject(canonicalJson) }.getOrElse {
        onError("INVALID_CANONICAL_JSON")
        return
      }
      val titular = parsed.optString("titularDestino", "")
      val ci = parsed.optString("ciDestinatario", "")
      val eif = parsed.optString("codEIF", "")
      val cuenta = parsed.optString("cuentaDestino", "")
      val minor = parsed.optLong("importeMinor", -1L)
      val moneda = parsed.optString("codMoneda", "BOB")
      if (titular.isBlank() || ci.isBlank() || minor <= 0L) {
        onError("MISSING_MANDATORY_FIELDS")
        return
      }
      val formattedAmount = "$moneda ${minor / 100}.${"%02d".format(minor % 100)}"

      val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
      val entry = (ks.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.PrivateKeyEntry) ?: run {
        onError("KEY_NOT_ENROLLED")
        return
      }
      val signature = Signature.getInstance("SHA256withECDSA").apply { initSign(entry.privateKey) }
      val payloadBytes = canonicalJson.toByteArray(StandardCharsets.UTF_8)

      val promptInfo =
          BiometricPrompt.PromptInfo.Builder()
              .setTitle("Autorizar Pago QR Zensy")
              .setSubtitle("$formattedAmount → $titular")
              .setDescription("CI/NIT: $ci · Banco: $eif · Cuenta: $cuenta")
              .setNegativeButtonText("Cancelar")
              .setConfirmationRequired(true)
              .build()

      val bp =
          BiometricPrompt(
              activity,
              ContextCompat.getMainExecutor(activity),
              object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                  val unlockedSig = result.cryptoObject?.signature ?: return onError("NO_CRYPTO_OBJ")
                  unlockedSig.update(payloadBytes)
                  onSigned(unlockedSig.sign())
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                  onError("BIOMETRIC_ERR:$errorCode")
                }
              })
      bp.authenticate(promptInfo, BiometricPrompt.CryptoObject(signature))
    }
  }
}
