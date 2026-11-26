package com.zensy.mobile.bolivia

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
    if (incoming?.action != Intent.ACTION_SEND) {
      finish()
      return
    }
    val mime = incoming.type ?: ""
    when {
      mime.startsWith("image/") -> {
        val streamUri: Uri? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              incoming.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
              @Suppress("DEPRECATION") incoming.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        if (streamUri != null) {
          ioExecutor.execute { decodeQrBoundedOffMainThread(streamUri) }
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

  private fun decodeQrBoundedOffMainThread(sourceUri: Uri) {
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
              throw IllegalArgumentException("SHARED_IMAGE_EXCEEDS_15MB")
            }
            output.write(buf, 0, read)
          }
        }
      }

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
      var sampleSize = 1
      while ((bounds.outWidth / sampleSize) > 1280 || (bounds.outHeight / sampleSize) > 1280) {
        sampleSize *= 2
      }
      val bitmap =
          BitmapFactory.decodeFile(
              tempFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = sampleSize })
      if (bitmap == null) {
        tempFile.delete()
        runOnUiThread { finish() }
        return
      }

      val options = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
      val scanner = BarcodeScanning.getClient(options)
      scanner
          .process(InputImage.fromBitmap(bitmap, 0))
          .addOnSuccessListener { barcodes ->
            val totalSymbols = barcodes.size
            val firstPayload = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf(String::isNotEmpty) }
            if (firstPayload != null && firstPayload.length <= 4096) {
              persistFifoShareEntrySync(this, firstPayload, qrCount = totalSymbols)
            }
          }
          .addOnCompleteListener {
            scanner.close()
            bitmap.recycle()
            tempFile.delete()
            runOnUiThread { launchMainCapacitorShell() }
          }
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
      val eif = parsed.optString("codEIF", "")
      val cuenta = parsed.optString("cuentaDestino", "")
      val minor = parsed.optLong("importeMinor", -1L)
      val moneda = parsed.optString("codMoneda", "BOB")
      if (titular.isBlank() || minor <= 0L) {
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
              .setDescription("Banco: $eif · Cuenta: $cuenta")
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
