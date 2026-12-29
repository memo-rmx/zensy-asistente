package dev.urquizo.bolivialab;

import android.app.ActionBar;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.hardware.biometrics.BiometricPrompt;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyInfo;
import android.security.keystore.KeyProperties;
import android.system.Os;
import android.system.StructStat;
import android.util.Base64;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;

/**
 * Sovereign Android 16 Shell for Samsung Galaxy Z Fold 7 (`dev.urquizo.bolivialab`).
 * Remediates `Claude P1-1, P2-8..P2-12` & `Codex P1-01, P2`:
 * - Biometric user presence (`setUserAuthenticationRequired(true)`, `AUTH_BIOMETRIC_STRONG`,
 *   `setInvalidatedByBiometricEnrollment(true)`) + native `BiometricPrompt.CryptoObject` displaying
 *   the parsed `titularDestino + codEIF + importe` before signing!
 * - Strict 14-field canonical Dynamic Linking JSON schema validation (blocks arbitrary signing).
 * - Offline bundled assets served with strict `Content-Security-Policy` (`frame-src 'none';
 *   child-src 'none'; frame-ancestors 'none'`) eliminating subframes completely.
 * - Pull-based `consumePendingShareJson()` + `onPageStarted` state reset so cold-start shares never
 *   drop or leak across navigations.
 */
public final class ZFold7MainActivity extends Activity {

  private static final String CLOUD_HOST = "zensy-bolivia-sandbox-694286479053.us-central1.run.app";
  private static final String OFFLINE_HTTPS_HOST = "local.bolivialab.internal";
  private static final String CLOUD_ENTRY_URL = "https://" + CLOUD_HOST + "/";
  private static final String OFFLINE_ENTRY_URL = "https://" + OFFLINE_HTTPS_HOST + "/index.html";
  private static final String PAY_KEYSTORE_ALIAS = "sovereign_zfold7_pay_biometric_p256_v1";
  private static final String READ_ONLY_KEYSTORE_ALIAS = "sovereign_zfold7_readqr_ro_p256_v1";
  private static final java.util.regex.Pattern READ_ONLY_SIGN_ALLOWLIST =
      java.util.regex.Pattern.compile(
          "^(?:ENROLL\\|[A-Za-z0-9_.\\-]{3,64}\\|[A-Za-z0-9_\\-]{4,64}\\|[0-9]{10}"
              + "|[A-Za-z0-9_.\\-]{3,64}\\|[0-9]{10}\\|[a-f0-9]{64}\\|[A-Za-z0-9_\\-]{8,64})$");
  private static final String OFFLINE_CSP =
      "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
          + "font-src 'self' data:; img-src 'self' data:; connect-src 'self'; "
          + "frame-src 'none'; child-src 'none'; object-src 'none'; "
          + "frame-ancestors 'none'; base-uri 'self'";

  private static final Set<String> REQUIRED_CANONICAL_KEYS =
      Collections.unmodifiableSet(
          new HashSet<>(
              Arrays.asList(
                  "ciDestinatario",
                  "codEIF",
                  "codMoneda",
                  "cuentaDestino",
                  "deviceKeyId",
                  "expiresAtMs",
                  "idQR",
                  "importeMinor",
                  "orderRef",
                  "payerAccountId",
                  "qrRawSha256",
                  "serverNonce",
                  "titularDestino",
                  "v")));

  private WebView webView;
  private volatile boolean pageReady = false;
  private final AtomicReference<String> pendingShareJson = new AtomicReference<>(null);
  private final java.util.concurrent.ExecutorService shareExecutor =
      java.util.concurrent.Executors.newSingleThreadExecutor();

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    ActionBar ab = getActionBar();
    if (ab != null) {
      ab.hide();
    }

    webView = new WebView(this);
    configureHardenedWebView(webView);
    setContentView(webView);

    captureIncomingShareIntent(getIntent());
    webView.loadUrl(CLOUD_ENTRY_URL);
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    captureIncomingShareIntent(intent);
    notifyPendingShareReady();
  }

  @Override
  protected void onDestroy() {
    shareExecutor.shutdownNow();
    super.onDestroy();
  }

  @Override
  public void onBackPressed() {
    if (webView != null && webView.canGoBack()) {
      webView.goBack();
      return;
    }
    super.onBackPressed();
  }

  private void configureHardenedWebView(final WebView wv) {
    WebSettings s = wv.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    s.setMediaPlaybackRequiresUserGesture(true);
    s.setSupportZoom(true);

    CookieManager cm = CookieManager.getInstance();
    cm.setAcceptCookie(true);
    cm.setAcceptThirdPartyCookies(wv, false);

    wv.addJavascriptInterface(new ZFold7StrongBoxBridge(), "ZensyNativeBridge");

    wv.setWebViewClient(
        new WebViewClient() {
          @Override
          public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            // Codex P1-1: never allow subframe navigations inside the privileged WebView!
            if (!request.isForMainFrame()) {
              return true;
            }
            Uri u = request.getUrl();
            if (u == null || !"https".equalsIgnoreCase(u.getScheme())) {
              return true;
            }
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(java.util.Locale.US);
            if (CLOUD_HOST.equals(host) || OFFLINE_HTTPS_HOST.equals(host)) {
              return false;
            }
            // Codex P1-3: open external HTTPS IdP/OIDC flows safely in system browser
            try {
              Intent ext = new Intent(Intent.ACTION_VIEW, u);
              ext.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
              startActivity(ext);
            } catch (Exception ignored) {
            }
            return true;
          }

          @Override
          public WebResourceResponse shouldInterceptRequest(
              WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            if (u != null
                && "https".equalsIgnoreCase(u.getScheme())
                && OFFLINE_HTTPS_HOST.equalsIgnoreCase(u.getHost())) {
              return serveBundledOfflineAsset(u.getPath());
            }
            // Codex P1-1: block all foreign subframe loads so no untrusted iframe can ever run JS
            if (!request.isForMainFrame()
                && (u == null
                    || (!CLOUD_HOST.equalsIgnoreCase(u.getHost())
                        && !OFFLINE_HTTPS_HOST.equalsIgnoreCase(u.getHost())))) {
              return new WebResourceResponse(
                  "text/plain",
                  "utf-8",
                  403,
                  "Forbidden",
                  java.util.Collections.emptyMap(),
                  new java.io.ByteArrayInputStream(new byte[0]));
            }
            return super.shouldInterceptRequest(view, request);
          }

          @Override
          public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            pageReady = false;
          }

          @Override
          public void onPageFinished(WebView view, String url) {
            pageReady = true;
            notifyPendingShareReady();
          }

          @Override
          public void onReceivedError(
              WebView view, WebResourceRequest request, WebResourceError error) {
            if (request != null
                && request.isForMainFrame()
                && request.getUrl() != null
                && CLOUD_HOST.equalsIgnoreCase(request.getUrl().getHost())) {
              view.loadUrl(OFFLINE_ENTRY_URL);
            }
          }
        });
  }

  private WebResourceResponse serveBundledOfflineAsset(String rawPath) {
    String rel =
        (rawPath == null || rawPath.isEmpty() || "/".equals(rawPath))
            ? "index.html"
            : rawPath.replaceFirst("^/+", "");
    if (rel.contains("..") || rel.contains("\\") || rel.indexOf('\0') >= 0) {
      return new WebResourceResponse(
          "text/plain", "UTF-8", 403, "Forbidden", Collections.emptyMap(), null);
    }
    if (!rel.contains(".")) {
      rel = "index.html";
    }
    String assetPath = "public/" + rel;
    try {
      InputStream in = getAssets().open(assetPath);
      String mime = guessMime(rel);
      Map<String, String> headers = new HashMap<>();
      headers.put("X-Content-Type-Options", "nosniff");
      headers.put("Content-Security-Policy", OFFLINE_CSP);
      return new WebResourceResponse(mime, "UTF-8", 200, "OK", headers, in);
    } catch (Exception e) {
      return new WebResourceResponse(
          "text/plain", "UTF-8", 404, "Not Found", Collections.emptyMap(), null);
    }
  }

  private static String guessMime(String rel) {
    if (rel.endsWith(".html")) return "text/html";
    if (rel.endsWith(".js")) return "application/javascript";
    if (rel.endsWith(".css")) return "text/css";
    if (rel.endsWith(".svg")) return "image/svg+xml";
    if (rel.endsWith(".json")) return "application/json";
    if (rel.endsWith(".otf")) return "font/otf";
    if (rel.endsWith(".ttf")) return "font/ttf";
    if (rel.endsWith(".woff2")) return "font/woff2";
    return "application/octet-stream";
  }

  private static final long MAX_SHARED_STREAM_BYTES = 8L * 1024L * 1024L;
  private static final long MAX_SHARED_IMAGE_PIXELS = 24_000_000L;
  private static final int MAX_SHARED_DIM_PX = 960;
  private static final int MAX_SHARED_PDF_PAGES = 3;

  private void captureIncomingShareIntent(Intent intent) {
    if (intent == null || intent.getAction() == null) return;
    try {
      String action = intent.getAction();
      Uri singleFromMultiple = null;
      if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
        ArrayList<Uri> list = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri.class);
        if (list != null && list.size() > 1) {
          pendingShareJson.set(
              "{\"abstained\":true,\"reason\":\"REQ-B04: múltiples imágenes compartidas; envía solo 1 QR a la vez.\"}");
          return;
        }
        if (list != null && list.size() == 1) {
          singleFromMultiple = list.get(0);
        }
      }
      if (!Intent.ACTION_SEND.equals(action) && !Intent.ACTION_SEND_MULTIPLE.equals(action)) {
        return;
      }

      String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
      if (sharedText != null && !sharedText.trim().isEmpty()) {
        String clean = sharedText.trim();
        if (clean.length() <= 4096) {
          pendingShareJson.set(
              "{\"rawPayload\":\""
                  + escapeJson(clean)
                  + "\",\"sourceHint\":\"Android Share Texto\"}");
        }
        return;
      }

      final Uri streamUri =
          singleFromMultiple != null
              ? singleFromMultiple
              : intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
      final String mimeHint = intent.getType();
      final boolean hasReadGrant =
          (intent.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0;
      if (streamUri != null) {
        // Codex P1-2: execute ContentResolver + PdfRenderer ingestion off the UI main thread!
        shareExecutor.execute(
            () -> {
              ingestSharedContentStream(streamUri, mimeHint, hasReadGrant);
              runOnUiThread(this::notifyPendingShareReady);
            });
      }
    } catch (Exception ignored) {
      // Safe catch against malformed parcelable extras (Claude P2-10)
    }
  }

  private void ingestSharedContentStream(
      Uri streamUri, String intentMimeHint, boolean hasReadGrant) {
    if (!"content".equalsIgnoreCase(streamUri.getScheme())) {
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"REQ-B01: solo se aceptan contenidos compartidos seguros (content://).\"}");
      return;
    }
    String auth = streamUri.getAuthority();
    String pkg = getPackageName();
    if (auth == null
        || auth.trim().isEmpty()
        || (pkg != null && auth.toLowerCase(java.util.Locale.US).contains(pkg.toLowerCase(java.util.Locale.US)))) {
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"REQ-B01: origen interno bloqueado por seguridad.\"}");
      return;
    }
    // Codex P2-1: verify explicit read URI grant before opening external provider descriptor
    int granted =
        checkUriPermission(
            streamUri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION);
    if (!hasReadGrant && granted != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"REQ-B01: el archivo compartido no incluye permiso temporal de lectura.\"}");
      return;
    }
    try (ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(streamUri, "r")) {
      if (pfd == null) {
        pendingShareJson.set(
            "{\"abstained\":true,\"reason\":\"No se pudo abrir el archivo compartido; usa 'Subir Imagen QR (<200ms)'.\"}");
        return;
      }
      StructStat st = Os.fstat(pfd.getFileDescriptor());
      // Kernel-level anti-Confused-Deputy guard (Claude P2-12): never read files owned by our own UID!
      if (st != null && st.st_uid == Process.myUid()) {
        pendingShareJson.set(
            "{\"abstained\":true,\"reason\":\"REQ-B01: archivo del propio sandbox rechazado por seguridad.\"}");
        return;
      }
      if (st != null && st.st_size > MAX_SHARED_STREAM_BYTES) {
        pendingShareJson.set(
            "{\"abstained\":true,\"reason\":\"Archivo compartido excede 8 MB; comparte la captura directa del QR.\"}");
        return;
      }

      String resolvedMime = getContentResolver().getType(streamUri);
      String mime =
          (resolvedMime != null && !resolvedMime.trim().isEmpty())
              ? resolvedMime.trim().toLowerCase(java.util.Locale.US)
              : (intentMimeHint == null ? "" : intentMimeHint.trim().toLowerCase(java.util.Locale.US));

      if ("application/pdf".equals(mime)) {
        ingestSharedPdf(pfd);
        return;
      }
      if ("image/png".equals(mime)
          || "image/jpeg".equals(mime)
          || "image/jpg".equals(mime)
          || "image/webp".equals(mime)
          || mime.startsWith("image/")) {
        ingestSharedImage(pfd);
        return;
      }
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"Formato no soportado ("
              + escapeJson(mime.isEmpty() ? "desconocido" : mime)
              + "); comparte una imagen PNG/JPG/WEBP o PDF de hasta 3 páginas.\"}");
    } catch (Exception e) {
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"No se pudo leer el archivo compartido; usa 'Subir Imagen QR (<200ms)'.\"}");
    }
  }

  private void ingestSharedImage(ParcelFileDescriptor pfd) throws Exception {
    byte[] raw = readBoundedBytes(pfd, (int) MAX_SHARED_STREAM_BYTES);
    if (raw == null || raw.length == 0) {
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"Imagen vacía o mayor a 8 MB rechazada por seguridad.\"}");
      return;
    }
    BitmapFactory.Options bounds = new BitmapFactory.Options();
    bounds.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(raw, 0, raw.length, bounds);
    if (bounds.outWidth <= 0
        || bounds.outHeight <= 0
        || (long) bounds.outWidth * (long) bounds.outHeight > MAX_SHARED_IMAGE_PIXELS) {
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"Imagen QR excede el límite seguro de 24 MP o está dañada.\"}");
      return;
    }

    int sample = 1;
    int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
    while (maxSide / (sample * 2) >= MAX_SHARED_DIM_PX) {
      sample *= 2;
    }
    BitmapFactory.Options decOpts = new BitmapFactory.Options();
    decOpts.inSampleSize = sample;
    decOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
    Bitmap decoded = BitmapFactory.decodeByteArray(raw, 0, raw.length, decOpts);
    if (decoded == null) {
      pendingShareJson.set(
          "{\"abstained\":true,\"reason\":\"No se pudo decodificar la imagen compartida.\"}");
      return;
    }
    try {
      String dataUrl = flattenBitmapToSafeJpegDataUrl(decoded);
      pendingShareJson.set(
          "{\"sharedImageDataUrl\":\""
              + escapeJson(dataUrl)
              + "\",\"sourceHint\":\"WhatsApp / Android Share Imagen\"}");
    } finally {
      decoded.recycle();
    }
  }

  private void ingestSharedPdf(ParcelFileDescriptor pfd) throws Exception {
    try (PdfRenderer renderer = new PdfRenderer(pfd)) {
      int pageCount = renderer.getPageCount();
      if (pageCount <= 0 || pageCount > MAX_SHARED_PDF_PAGES) {
        pendingShareJson.set(
            "{\"abstained\":true,\"reason\":\"REQ-B01: PDF con "
                + pageCount
                + " páginas (máximo 3 páginas para extracción segura de QR).\"}");
        return;
      }
      StringBuilder arr = new StringBuilder("[");
      for (int i = 0; i < pageCount; i++) {
        try (PdfRenderer.Page page = renderer.openPage(i)) {
          int pw = Math.max(1, page.getWidth());
          int ph = Math.max(1, page.getHeight());
          float scale = Math.min(2.0f, (float) MAX_SHARED_DIM_PX / (float) Math.max(pw, ph));
          int bw = Math.max(1, Math.round(pw * scale));
          int bh = Math.max(1, Math.round(ph * scale));
          Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
          try {
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(Color.WHITE);
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            String dataUrl = encodeBitmapJpegDataUrl(bmp);
            if (i > 0) arr.append(',');
            arr.append('"').append(escapeJson(dataUrl)).append('"');
          } finally {
            bmp.recycle();
          }
        }
      }
      arr.append(']');
      pendingShareJson.set(
          "{\"sharedPdfPageDataUrls\":"
              + arr
              + ",\"sourceHint\":\"WhatsApp / Android Share PDF\"}");
    }
  }

  private static byte[] readBoundedBytes(ParcelFileDescriptor pfd, int maxBytes) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[16 * 1024];
    int total = 0;
    try (FileInputStream fis = new FileInputStream(pfd.getFileDescriptor())) {
      int n;
      while ((n = fis.read(buf)) >= 0) {
        total += n;
        if (total > maxBytes) {
          return null;
        }
        out.write(buf, 0, n);
      }
    }
    return out.toByteArray();
  }

  private static String flattenBitmapToSafeJpegDataUrl(Bitmap src) {
    int w = src.getWidth();
    int h = src.getHeight();
    float scale = Math.min(1.0f, (float) MAX_SHARED_DIM_PX / (float) Math.max(1, Math.max(w, h)));
    int tw = Math.max(1, Math.round(w * scale));
    int th = Math.max(1, Math.round(h * scale));
    Bitmap flat = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
    try {
      Canvas canvas = new Canvas(flat);
      canvas.drawColor(Color.WHITE);
      if (tw != w || th != h) {
        Bitmap scaled = Bitmap.createScaledBitmap(src, tw, th, true);
        try {
          canvas.drawBitmap(scaled, 0f, 0f, null);
        } finally {
          if (scaled != src) scaled.recycle();
        }
      } else {
        canvas.drawBitmap(src, 0f, 0f, null);
      }
      return encodeBitmapJpegDataUrl(flat);
    } finally {
      flat.recycle();
    }
  }

  private static String encodeBitmapJpegDataUrl(Bitmap bmp) {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos);
    return "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
  }

  private void notifyPendingShareReady() {
    if (!pageReady || pendingShareJson.get() == null || webView == null) return;
    runOnUiThread(
        () -> {
          String payload = pendingShareJson.get();
          if (payload == null) return;
          if (payload.length() > 4096) {
            String pullJs =
                "(function(){ if (typeof window.__ZENSY_PULL_NATIVE_SHARE__ === 'function') { "
                    + "window.__ZENSY_PULL_NATIVE_SHARE__(); return 'PULLED'; } return 'WAITING'; })();";
            webView.evaluateJavascript(pullJs, null);
            return;
          }
          String js =
              "(function(){ if (typeof window.__ZENSY_RECEIVE_NATIVE_SHARE__ === 'function') { "
                  + "window.__ZENSY_RECEIVE_NATIVE_SHARE__("
                  + quoteJsString(payload)
                  + "); return 'DELIVERED'; } return 'WAITING'; })();";
          webView.evaluateJavascript(
              js,
              result -> {
                if (result != null && result.contains("DELIVERED")) {
                  pendingShareJson.compareAndSet(payload, null);
                }
              });
        });
  }

  private boolean isCallerTrustedMainFrame() {
    final AtomicBoolean trusted = new AtomicBoolean(false);
    final CountDownLatch latch = new CountDownLatch(1);
    runOnUiThread(
        () -> {
          try {
            String currentUrl = webView != null ? webView.getUrl() : null;
            if (pageReady && currentUrl != null) {
              Uri u = Uri.parse(currentUrl);
              String h = u.getHost() == null ? "" : u.getHost().toLowerCase();
              trusted.set(
                  "https".equalsIgnoreCase(u.getScheme())
                      && (CLOUD_HOST.equals(h) || OFFLINE_HTTPS_HOST.equals(h)));
            }
          } finally {
            latch.countDown();
          }
        });
    try {
      latch.await(1500, TimeUnit.MILLISECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    }
    return trusted.get();
  }

  private static String escapeJson(String s) {
    StringBuilder out = new StringBuilder(s.length() + 16);
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\\') out.append("\\\\");
      else if (c == '"') out.append("\\\"");
      else if (c == '\n') out.append("\\n");
      else if (c == '\r') out.append("\\r");
      else if (c == '\t') out.append("\\t");
      else if (c >= 0x20) out.append(c);
    }
    return out.toString();
  }

  private static String quoteJsString(String s) {
    return "\"" + escapeJson(s) + "\"";
  }

  public final class ZFold7StrongBoxBridge {

    @JavascriptInterface
    public String consumePendingShareJson() {
      if (!isCallerTrustedMainFrame()) return "";
      String val = pendingShareJson.getAndSet(null);
      return val == null ? "" : val;
    }

    @JavascriptInterface
    public String getOrCreateStrongBoxKeyJson() {
      if (!isCallerTrustedMainFrame()) {
        return "{}";
      }
      try {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(PAY_KEYSTORE_ALIAS)) {
          boolean hasStrongBox =
              getPackageManager().hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE);
          try {
            generateBiometricPayKey(hasStrongBox);
          } catch (Exception fallbackEx) {
            generateBiometricPayKey(false);
          }
        }
        PrivateKey priv = (PrivateKey) ks.getKey(PAY_KEYSTORE_ALIAS, null);
        KeyFactory kf = KeyFactory.getInstance(priv.getAlgorithm(), "AndroidKeyStore");
        KeyInfo keyInfo = kf.getKeySpec(priv, KeyInfo.class);
        String levelPrefix =
            keyInfo.getSecurityLevel() == KeyProperties.SECURITY_LEVEL_STRONGBOX
                ? "zfold7_strongbox_"
                : "zfold7_tee_";

        byte[] spki = ks.getCertificate(PAY_KEYSTORE_ALIAS).getPublicKey().getEncoded();
        String spkiB64 = Base64.encodeToString(spki, Base64.NO_WRAP);
        byte[] kidHash = MessageDigest.getInstance("SHA-256").digest(spki);
        String kidHex =
            String.format("%02x%02x%02x%02x", kidHash[0], kidHash[1], kidHash[2], kidHash[3]);
        return "{\"keyId\":\""
            + levelPrefix
            + kidHex
            + "\",\"publicKeySpkiBase64\":\""
            + spkiB64
            + "\"}";
      } catch (Exception e) {
        return "{}";
      }
    }

    @JavascriptInterface
    public String signCanonicalDerBase64(String canonicalJson) {
      if (!isCallerTrustedMainFrame() || canonicalJson == null || canonicalJson.length() > 4096) {
        return "";
      }
      try {
        // Claude P1-1 & Codex P1-01: Strictly validate 14-field canonical Dynamic Linking JSON!
        JSONObject obj = new JSONObject(canonicalJson);
        Set<String> keys = new HashSet<>();
        Iterator<String> it = obj.keys();
        while (it.hasNext()) {
          keys.add(it.next());
        }
        if (!REQUIRED_CANONICAL_KEYS.equals(keys) || obj.optInt("v", -1) != 1) {
          return "";
        }
        final String titular = obj.getString("titularDestino");
        final String codEif = obj.getString("codEIF");
        final String doc = obj.getString("ciDestinatario");
        final long minor = obj.getLong("importeMinor");
        final String cur = obj.getString("codMoneda");
        if (minor <= 0L || titular.isEmpty() || codEif.isEmpty()) {
          return "";
        }
        final String formattedAmt =
            String.format(java.util.Locale.US, "%s %d.%02d", cur, minor / 100L, minor % 100L);

        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        PrivateKey priv = (PrivateKey) ks.getKey(PAY_KEYSTORE_ALIAS, null);
        if (priv == null) return "";

        final Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(priv);

        final AtomicReference<String> signedOut = new AtomicReference<>("");
        final CountDownLatch bioLatch = new CountDownLatch(1);

        runOnUiThread(
            () -> {
              try {
                BiometricPrompt prompt =
                    new BiometricPrompt.Builder(ZFold7MainActivity.this)
                        .setTitle("Autorizar Pago Verificado")
                        .setSubtitle(titular + " · " + formattedAmt)
                        .setDescription("Entidad: " + codEif + " · CI/NIT: " + doc)
                        .setNegativeButton(
                            "Cancelar",
                            getMainExecutor(),
                            (dialog, which) -> bioLatch.countDown())
                        .build();
                prompt.authenticate(
                    new BiometricPrompt.CryptoObject(sig),
                    new CancellationSignal(),
                    getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                      @Override
                      public void onAuthenticationSucceeded(
                          BiometricPrompt.AuthenticationResult result) {
                        try {
                          Signature authedSig = result.getCryptoObject().getSignature();
                          authedSig.update(canonicalJson.getBytes(StandardCharsets.UTF_8));
                          signedOut.set(Base64.encodeToString(authedSig.sign(), Base64.NO_WRAP));
                        } catch (Exception ignored) {
                        } finally {
                          bioLatch.countDown();
                        }
                      }

                      @Override
                      public void onAuthenticationError(int errorCode, CharSequence errString) {
                        bioLatch.countDown();
                      }
                    });
              } catch (Exception e) {
                bioLatch.countDown();
              }
            });

        bioLatch.await(90, TimeUnit.SECONDS);
        return signedOut.get();
      } catch (Exception e) {
        return "";
      }
    }

    @JavascriptInterface
    public String getOrCreateReadOnlyStrongBoxKeyJson() {
      if (!isCallerTrustedMainFrame()) {
        return "{}";
      }
      try {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(READ_ONLY_KEYSTORE_ALIAS)) {
          boolean hasStrongBox =
              getPackageManager().hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE);
          try {
            generateReadOnlyKey(hasStrongBox);
          } catch (Exception fallbackEx) {
            generateReadOnlyKey(false);
          }
        }
        PrivateKey priv = (PrivateKey) ks.getKey(READ_ONLY_KEYSTORE_ALIAS, null);
        KeyFactory kf = KeyFactory.getInstance(priv.getAlgorithm(), "AndroidKeyStore");
        KeyInfo keyInfo = kf.getKeySpec(priv, KeyInfo.class);
        boolean isStrongBox = keyInfo.getSecurityLevel() == KeyProperties.SECURITY_LEVEL_STRONGBOX;
        String levelPrefix = isStrongBox ? "zfold7_ro_strongbox_" : "zfold7_ro_tee_";

        byte[] spki = ks.getCertificate(READ_ONLY_KEYSTORE_ALIAS).getPublicKey().getEncoded();
        String spkiB64 = Base64.encodeToString(spki, Base64.NO_WRAP);
        byte[] kidHash = MessageDigest.getInstance("SHA-256").digest(spki);
        String kidHex =
            String.format("%02x%02x%02x%02x", kidHash[0], kidHash[1], kidHash[2], kidHash[3]);
        return "{\"keyId\":\""
            + levelPrefix
            + kidHex
            + "\",\"publicKeySpkiBase64\":\""
            + spkiB64
            + "\",\"hardwareBacked\":"
            + isStrongBox
            + "}";
      } catch (Exception e) {
        return "{}";
      }
    }

    @JavascriptInterface
    public String signReadOnlyMicroProxyDerBase64(String pipePayload) {
      if (!isCallerTrustedMainFrame()
          || pipePayload == null
          || pipePayload.length() > 256
          || !READ_ONLY_SIGN_ALLOWLIST.matcher(pipePayload).matches()) {
        return "";
      }
      try {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        PrivateKey priv = (PrivateKey) ks.getKey(READ_ONLY_KEYSTORE_ALIAS, null);
        if (priv == null) return "";
        Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(priv);
        sig.update(pipePayload.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(sig.sign(), Base64.NO_WRAP);
      } catch (Exception e) {
        return "";
      }
    }

    private void generateReadOnlyKey(boolean useStrongBox) throws Exception {
      KeyPairGenerator kpg =
          KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore");
      KeyGenParameterSpec.Builder b =
          new KeyGenParameterSpec.Builder(READ_ONLY_KEYSTORE_ALIAS, KeyProperties.PURPOSE_SIGN)
              .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
              .setDigests(KeyProperties.DIGEST_SHA256)
              .setIsStrongBoxBacked(useStrongBox);
      kpg.initialize(b.build());
      kpg.generateKeyPair();
    }

    private void generateBiometricPayKey(boolean useStrongBox) throws Exception {
      KeyPairGenerator kpg =
          KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore");
      KeyGenParameterSpec.Builder b =
          new KeyGenParameterSpec.Builder(PAY_KEYSTORE_ALIAS, KeyProperties.PURPOSE_SIGN)
              .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
              .setDigests(KeyProperties.DIGEST_SHA256)
              .setUserAuthenticationRequired(true)
              .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
              .setInvalidatedByBiometricEnrollment(true)
              .setIsStrongBoxBacked(useStrongBox);
      kpg.initialize(b.build());
      kpg.generateKeyPair();
    }
  }
}
