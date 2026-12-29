package com.zensy.bolivia.service

import com.zensy.bolivia.ports.UserId
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.math.BigInteger
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

class CorpAuthException(
    val httpStatus: Int,
    val errorCode: String,
    val detailEs: String,
) : RuntimeException(detailEs)

data class VerifiedCorpGoogleIdentity(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String?,
    val authTimeEpochSec: Long = 0L,
)

@Serializable
data class CorpFirebasePublicConfigDto(
    val apiKey: String,
    val authDomain: String,
    val projectId: String,
    val appId: String,
)

@Serializable
data class CorpSsoStatusRespDto(
    val required: Boolean,
    val authenticated: Boolean,
    val allowedDomain: String,
    val email: String? = null,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val firebaseConfig: CorpFirebasePublicConfigDto? = null,
)

@Serializable
data class CorpSsoSessionReqDto(
    val idToken: String = "",
)

@Serializable
private data class CorpSessionCookiePayload(
    val sub: String,
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
    val iat: Long,
    val exp: Long,
    val jti: String,
)

data class VerifiedCorpCookieSession(
    val sub: String,
    val email: String,
    val displayName: String,
    val photoUrl: String?,
    val jti: String,
    val expEpochSec: Long,
    val sandboxUserId: UserId,
)

/**
 * Cryptographic RS256 verifier for Firebase Auth Google ID Tokens (`boc-presidencia-2611`),
 * enforcing corporate Google Workspace membership (`@9corps.com`) against Google's official JWK
 * set.
 */
class FirebaseGoogleCorpVerifier(
    val firebaseProjectId: String,
    val allowedDomain: String = "9corps.com",
    private val clock: () -> Instant = { Instant.now() },
    private val jwksUrl: String = GOOGLE_SECURETOKEN_JWKS_URL,
    private val publicKeysOverride: Map<String, PublicKey>? = null,
) {
  companion object {
    const val GOOGLE_SECURETOKEN_JWKS_URL =
        "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"
    private const val MAX_JWKS_BYTES = 64 * 1024
    private const val DEFAULT_JWKS_TTL_MS = 3_600_000L
    private val MAX_AGE_REGEX = Regex("""max-age=(\d+)""", RegexOption.IGNORE_CASE)

    private fun readBoundedUtf8(stream: InputStream, maxBytes: Int): String? {
      stream.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4_096)
        var total = 0
        while (true) {
          val n = input.read(buf)
          if (n < 0) break
          total += n
          if (total > maxBytes) return null
          out.write(buf, 0, n)
        }
        return out.toString(StandardCharsets.UTF_8)
      }
    }
  }

  private val json = Json { ignoreUnknownKeys = true }
  private val cachedKeysRef = AtomicReference<Map<String, PublicKey>>(emptyMap())
  private val keysExpireEpochMs = AtomicLong(0L)
  private val httpClient: HttpClient by lazy {
    HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(4))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()
  }

  fun verify(rawToken: String?): VerifiedCorpGoogleIdentity {
    val trimmed = rawToken?.removePrefix("Bearer ")?.removePrefix("bearer ")?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      throw CorpAuthException(
          401,
          "CORP_SSO_TOKEN_MISSING",
          "Inicia sesión con tu cuenta corporativa de Google @$allowedDomain para continuar.",
      )
    }
    val parts = trimmed.split('.')
    if (parts.size != 3) {
      throw CorpAuthException(
          401,
          "CORP_SSO_INVALID_JWT",
          "Token de identidad Google inválido (formato JWS incorrecto).",
      )
    }

    val headerJson =
        runCatching {
              json
                  .parseToJsonElement(
                      String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8))
                  .jsonObject
            }
            .getOrElse {
              throw CorpAuthException(
                  401,
                  "CORP_SSO_INVALID_HEADER",
                  "Cabecera JWS de identidad Google inválida.",
              )
            }

    val alg = headerJson["alg"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val kid = headerJson["kid"]?.jsonPrimitive?.contentOrNull.orEmpty()
    if (alg != "RS256" || kid.isEmpty()) {
      throw CorpAuthException(
          401,
          "CORP_SSO_UNSUPPORTED_ALG",
          "Se requiere firma criptográfica RS256 válida de Google.",
      )
    }

    val pubKey =
        resolvePublicKey(kid)
            ?: throw CorpAuthException(
                401,
                "CORP_SSO_UNKNOWN_KID",
                "Certificado público de Google no reconocido o rotado; vuelve a iniciar sesión.",
            )

    val signingInput = "${parts[0]}.${parts[1]}".toByteArray(StandardCharsets.US_ASCII)
    val sigBytes =
        runCatching { Base64.getUrlDecoder().decode(parts[2]) }
            .getOrElse {
              throw CorpAuthException(
                  401,
                  "CORP_SSO_BAD_SIGNATURE",
                  "Firma RS256 malformada.",
              )
            }

    val sigValid =
        runCatching {
              val verifier = Signature.getInstance("SHA256withRSA")
              verifier.initVerify(pubKey)
              verifier.update(signingInput)
              verifier.verify(sigBytes)
            }
            .getOrDefault(false)
    if (!sigValid) {
      throw CorpAuthException(
          401,
          "CORP_SSO_INVALID_SIGNATURE",
          "Firma criptográfica RS256 de Google inválida.",
      )
    }

    val payload =
        runCatching {
              json
                  .parseToJsonElement(
                      String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8))
                  .jsonObject
            }
            .getOrElse {
              throw CorpAuthException(
                  401,
                  "CORP_SSO_INVALID_PAYLOAD",
                  "Carga útil de identidad Google inválida.",
              )
            }

    val expectedIss = "https://securetoken.google.com/$firebaseProjectId"
    val iss = payload["iss"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val aud = payload["aud"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val sub = payload["sub"]?.jsonPrimitive?.contentOrNull.orEmpty()
    if (iss != expectedIss || aud != firebaseProjectId || sub.isEmpty()) {
      throw CorpAuthException(
          401,
          "CORP_SSO_INVALID_ISS_AUD",
          "Emisor o audiencia de proyecto Firebase no autorizados.",
      )
    }

    val nowSec = clock().epochSecond
    val exp = payload["exp"]?.jsonPrimitive?.longOrNull ?: 0L
    val iat = payload["iat"]?.jsonPrimitive?.longOrNull ?: 0L
    if (exp <= nowSec - 30L || iat > nowSec + 60L) {
      throw CorpAuthException(
          401,
          "CORP_SSO_TOKEN_EXPIRED",
          "Tu sesión de Google expiró; vuelve a iniciar sesión.",
      )
    }

    val email = payload["email"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase(Locale.ROOT).orEmpty()
    val emailVerified = payload["email_verified"]?.jsonPrimitive?.booleanOrNull ?: false
    val domainSuffix = "@${allowedDomain.lowercase(Locale.ROOT)}"
    if (!emailVerified || !email.endsWith(domainSuffix)) {
      val shown = if (email.isNotEmpty()) email else "cuenta sin correo"
      throw CorpAuthException(
          403,
          "CORP_SSO_DOMAIN_FORBIDDEN",
          "Acceso denegado para $shown. Este entorno solo permite cuentas corporativas @$allowedDomain.",
      )
    }

    val signInProvider =
        payload["firebase"]?.jsonObject?.get("sign_in_provider")?.jsonPrimitive?.contentOrNull.orEmpty()
    if (signInProvider != "google.com") {
      throw CorpAuthException(
          403,
          "CORP_SSO_PROVIDER_FORBIDDEN",
          "Método de inicio de sesión '$signInProvider' no permitido; se requiere autenticación Google (google.com).",
      )
    }

    val name =
        payload["name"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            ?: email.substringBefore('@')
    val picture =
        payload["picture"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.startsWith("https://") && it.length <= 512 }
    val authTime = payload["auth_time"]?.jsonPrimitive?.longOrNull ?: 0L
    return VerifiedCorpGoogleIdentity(
        uid = sub,
        email = email,
        displayName = name,
        photoUrl = picture,
        authTimeEpochSec = authTime,
    )
  }

  private fun resolvePublicKey(kid: String): PublicKey? {
    publicKeysOverride?.let {
      return it[kid]
    }
    val nowMs = clock().toEpochMilli()
    val current = cachedKeysRef.get()
    if (current.isNotEmpty() && nowMs < keysExpireEpochMs.get()) {
      current[kid]?.let {
        return it
      }
    }
    return fetchGoogleJwks(nowMs, forceRefresh = current.isNotEmpty() && kid !in current)[kid]
  }

  @Synchronized
  private fun fetchGoogleJwks(nowMs: Long, forceRefresh: Boolean): Map<String, PublicKey> {
    val current = cachedKeysRef.get()
    if (!forceRefresh && current.isNotEmpty() && nowMs < keysExpireEpochMs.get()) {
      return current
    }
    val req =
        HttpRequest.newBuilder(URI.create(jwksUrl))
            .timeout(Duration.ofSeconds(5))
            .header("Accept", "application/json")
            .GET()
            .build()
    val resp =
        runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofInputStream()) }
            .getOrElse {
              return current
            }
    if (resp.statusCode() !in 200..299) {
      resp.body().close()
      return current
    }
    val body = readBoundedUtf8(resp.body(), MAX_JWKS_BYTES) ?: return current
    val keysArr =
        runCatching { json.parseToJsonElement(body).jsonObject["keys"]?.jsonArray }.getOrNull()
            ?: return current
    val kf = KeyFactory.getInstance("RSA")
    val dec = Base64.getUrlDecoder()
    val map = mutableMapOf<String, PublicKey>()
    for (el in keysArr) {
      val obj = el.jsonObject
      val kid = obj["kid"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val kty = obj["kty"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val nB64 = obj["n"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val eB64 = obj["e"]?.jsonPrimitive?.contentOrNull.orEmpty()
      if (kid.isNotEmpty() && kty == "RSA" && nB64.isNotEmpty() && eB64.isNotEmpty()) {
        runCatching {
          val modulus = BigInteger(1, dec.decode(nB64))
          val exponent = BigInteger(1, dec.decode(eB64))
          map[kid] = kf.generatePublic(RSAPublicKeySpec(modulus, exponent))
        }
      }
    }
    if (map.isNotEmpty()) {
      val cc = resp.headers().firstValue("Cache-Control").orElse("")
      val ttlSec =
          MAX_AGE_REGEX.find(cc)?.groupValues?.getOrNull(1)?.toLongOrNull()?.coerceIn(60L, 86_400L)
              ?: (DEFAULT_JWKS_TTL_MS / 1_000L)
      cachedKeysRef.set(map.toMap())
      keysExpireEpochMs.set(nowMs + ttlSec * 1_000L)
      return map
    }
    return current
  }
}

/**
 * Stateless HMAC-SHA256 corporate session cookie codec (`__Host-zensy_bolivia_corp_sid`) with
 * bounded JTI revocation list for explicit sign-out. Survives Cloud Run scaling and restarts.
 */
class CorpSsoCookieCodec(
    hmacSecret: String,
    private val allowedDomain: String = "9corps.com",
    val ttlSeconds: Long = 28_800L,
    private val clock: () -> Instant = { Instant.now() },
) {
  companion object {
    private const val MAX_REVOKED_JTIS = 2_048
    private val URL_ENCODER = Base64.getUrlEncoder().withoutPadding()
    private val URL_DECODER = Base64.getUrlDecoder()

    fun deterministicCorpUserId(emailNormalized: String): UserId {
      val digest =
          MessageDigest.getInstance("SHA-256")
              .digest(emailNormalized.trim().lowercase(Locale.ROOT).toByteArray(StandardCharsets.UTF_8))
      val hex16 = digest.take(8).joinToString("") { "%02x".format(it) }
      return UserId("corp_9corps_$hex16")
    }
  }

  private val secretBytes: ByteArray = hmacSecret.trim().toByteArray(StandardCharsets.UTF_8)
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
  }
  private val secureRandom = SecureRandom()
  private val revokedJtis = ConcurrentHashMap<String, Long>()

  init {
    require(secretBytes.size >= 32) { "CORP_SSO_HMAC_SECRET_TOO_SHORT" }
  }

  fun issueToken(identity: VerifiedCorpGoogleIdentity): Pair<String, VerifiedCorpCookieSession> {
    val nowSec = clock().epochSecond
    val expSec = nowSec + ttlSeconds
    val jtiBytes = ByteArray(16)
    secureRandom.nextBytes(jtiBytes)
    val jti = jtiBytes.joinToString("") { "%02x".format(it) }
    val emailNorm = identity.email.trim().lowercase(Locale.ROOT)
    val payload =
        CorpSessionCookiePayload(
            sub = identity.uid,
            email = emailNorm,
            displayName = identity.displayName.take(120),
            photoUrl = identity.photoUrl?.take(512),
            iat = nowSec,
            exp = expSec,
            jti = jti,
        )
    val payloadB64 =
        URL_ENCODER.encodeToString(
            json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8))
    val sigB64 = URL_ENCODER.encodeToString(computeHmac(payloadB64))
    val rawCookie = "$payloadB64.$sigB64"
    val session =
        VerifiedCorpCookieSession(
            sub = payload.sub,
            email = payload.email,
            displayName = payload.displayName,
            photoUrl = payload.photoUrl,
            jti = payload.jti,
            expEpochSec = payload.exp,
            sandboxUserId = deterministicCorpUserId(payload.email),
        )
    return rawCookie to session
  }

  fun verifyToken(rawCookie: String?): VerifiedCorpCookieSession? {
    val trimmed = rawCookie?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.length > 4_096) return null
    val dotIdx = trimmed.indexOf('.')
    if (dotIdx <= 0 || dotIdx != trimmed.lastIndexOf('.')) return null
    val payloadB64 = trimmed.substring(0, dotIdx)
    val sigB64 = trimmed.substring(dotIdx + 1)
    val providedSig = runCatching { URL_DECODER.decode(sigB64) }.getOrNull() ?: return null
    val expectedSig = computeHmac(payloadB64)
    if (!MessageDigest.isEqual(providedSig, expectedSig)) return null

    val payload =
        runCatching {
              val rawJson = String(URL_DECODER.decode(payloadB64), StandardCharsets.UTF_8)
              json.decodeFromString<CorpSessionCookiePayload>(rawJson)
            }
            .getOrNull() ?: return null

    val nowSec = clock().epochSecond
    if (payload.exp <= nowSec || payload.iat > nowSec + 60L) return null
    val emailNorm = payload.email.trim().lowercase(Locale.ROOT)
    val suffix = "@${allowedDomain.lowercase(Locale.ROOT)}"
    if (emailNorm.isEmpty() || !emailNorm.endsWith(suffix)) return null
    if (payload.jti.isEmpty() || revokedJtis.containsKey(payload.jti)) return null

    return VerifiedCorpCookieSession(
        sub = payload.sub,
        email = emailNorm,
        displayName = payload.displayName.ifBlank { emailNorm.substringBefore('@') },
        photoUrl = payload.photoUrl,
        jti = payload.jti,
        expEpochSec = payload.exp,
        sandboxUserId = deterministicCorpUserId(emailNorm),
    )
  }

  fun revokeToken(rawCookie: String?) {
    val sess = verifyToken(rawCookie) ?: return
    val nowSec = clock().epochSecond
    if (revokedJtis.size >= MAX_REVOKED_JTIS) {
      revokedJtis.entries.removeIf { it.value <= nowSec }
      if (revokedJtis.size >= MAX_REVOKED_JTIS) {
        val oldest = revokedJtis.entries.minByOrNull { it.value }?.key
        if (oldest != null) revokedJtis.remove(oldest)
      }
    }
    revokedJtis[sess.jti] = sess.expEpochSec
  }

  private fun computeHmac(data: String): ByteArray {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secretBytes, "HmacSHA256"))
    return mac.doFinal(data.toByteArray(StandardCharsets.US_ASCII))
  }
}
