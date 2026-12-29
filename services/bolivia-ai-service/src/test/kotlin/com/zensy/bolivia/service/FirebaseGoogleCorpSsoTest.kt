package com.zensy.bolivia.service

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class FirebaseGoogleCorpSsoTest {
  private val json = Json { ignoreUnknownKeys = true }
  private val urlEnc = Base64.getUrlEncoder().withoutPadding()

  private fun generateRsaPair() =
      KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

  private fun signTestJwt(
      privateKey: PrivateKey,
      kid: String = "kid-test-1",
      iss: String = "https://securetoken.google.com/boc-presidencia-2611",
      aud: String = "boc-presidencia-2611",
      sub: String = "uid-guillermo-01",
      email: String = "guillermo@9corps.com",
      emailVerified: Boolean = true,
      signInProvider: String = "google.com",
      name: String = "Guillermo 9Corps",
      expOffsetSec: Long = 3600L,
      iatOffsetSec: Long = -10L,
      now: Instant = Instant.now(),
  ): String {
    val header = """{"alg":"RS256","typ":"JWT","kid":"$kid"}"""
    val exp = now.epochSecond + expOffsetSec
    val iat = now.epochSecond + iatOffsetSec
    val payload =
        """{"iss":"$iss","aud":"$aud","sub":"$sub","email":"$email","email_verified":$emailVerified,"name":"$name","iat":$iat,"exp":$exp,"auth_time":$iat,"firebase":{"sign_in_provider":"$signInProvider"}}"""
    val hB64 = urlEnc.encodeToString(header.toByteArray(StandardCharsets.UTF_8))
    val pB64 = urlEnc.encodeToString(payload.toByteArray(StandardCharsets.UTF_8))
    val signingInput = "$hB64.$pB64".toByteArray(StandardCharsets.US_ASCII)
    val sig = Signature.getInstance("SHA256withRSA")
    sig.initSign(privateKey)
    sig.update(signingInput)
    val sB64 = urlEnc.encodeToString(sig.sign())
    return "$hB64.$pB64.$sB64"
  }

  @Test
  fun `fail-closed startup rejects requireCorpSso without strong HMAC secret`() {
    assertThrows<IllegalStateException> {
      BoliviaAiHttpBridgeServer(
          port = 0,
          requireCorpSso = true,
          corpFirebaseProjectId = "boc-presidencia-2611",
          corpFirebaseApiKey = "test-public-web-key-placeholder",
          corpAllowedDomain = "9corps.com",
          corpSsoHmacSecret = "too-short",
      )
    }
  }

  @Test
  fun `verifier enforces RS256 signature, issuer, expiry, google provider, and strict @9corps com suffix`() {
    val kp = generateRsaPair()
    val wrongKp = generateRsaPair()
    val verifier =
        FirebaseGoogleCorpVerifier(
            firebaseProjectId = "boc-presidencia-2611",
            allowedDomain = "9corps.com",
            publicKeysOverride = mapOf("kid-test-1" to kp.public),
        )

    // Valid @9corps.com Google account
    val ok = verifier.verify(signTestJwt(kp.private, email = "Guillermo.CTO@9corps.com"))
    assertEquals("guillermo.cto@9corps.com", ok.email)
    assertEquals("uid-guillermo-01", ok.uid)

    // Reject non-9corps domains & suffix spoofing
    for (badEmail in
        listOf("user@gmail.com", "attacker@evil9corps.com", "user@9corps.com.attacker.io")) {
      val ex =
          assertThrows<CorpAuthException> {
            verifier.verify(signTestJwt(kp.private, email = badEmail))
          }
      assertEquals(403, ex.httpStatus)
    }

    // Reject unverified email
    assertEquals(
        403,
        assertThrows<CorpAuthException> {
              verifier.verify(signTestJwt(kp.private, emailVerified = false))
            }
            .httpStatus,
    )

    // Reject password provider instead of google.com
    assertEquals(
        403,
        assertThrows<CorpAuthException> {
              verifier.verify(signTestJwt(kp.private, signInProvider = "password"))
            }
            .httpStatus,
    )

    // Reject expired JWT
    assertEquals(
        401,
        assertThrows<CorpAuthException> {
              verifier.verify(signTestJwt(kp.private, expOffsetSec = -120L, iatOffsetSec = -4000L))
            }
            .httpStatus,
    )

    // Reject forged signature from wrong RSA private key
    assertEquals(
        401,
        assertThrows<CorpAuthException> { verifier.verify(signTestJwt(wrongKp.private)) }.httpStatus,
    )
  }

  @Test
  fun `HTTP perimeter blocks all unauthenticated API routes, unlocks after @9corps com exchange, and revokes on logout`() {
    val kp = generateRsaPair()
    val verifier =
        FirebaseGoogleCorpVerifier(
            firebaseProjectId = "boc-presidencia-2611",
            allowedDomain = "9corps.com",
            publicKeysOverride = mapOf("kid-test-1" to kp.public),
        )
    val srv =
        BoliviaAiHttpBridgeServer(
            port = 0,
            allowEphemeralDemoSessions = false,
            requireCorpSso = true,
            corpFirebaseProjectId = "boc-presidencia-2611",
            corpFirebaseApiKey = "test-web-api-key-not-real",
            corpAllowedDomain = "9corps.com",
            corpSsoHmacSecret = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            corpVerifierOverride = verifier,
        )
    val boundPort = srv.start()
    val base = "http://127.0.0.1:$boundPort"
    val http = HttpClient.newHttpClient()

    try {
      // 1. /health and /api/bolivia/v1/auth/corp-sso/status remain reachable
      val healthResp =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/health")).GET().build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, healthResp.statusCode())

      val statusBefore =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/auth/corp-sso/status"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, statusBefore.statusCode())
      val statusJson = json.parseToJsonElement(statusBefore.body()).jsonObject
      assertTrue(statusJson["required"]!!.jsonPrimitive.boolean)
      assertFalse(statusJson["authenticated"]!!.jsonPrimitive.boolean)
      assertEquals("9corps.com", statusJson["allowedDomain"]!!.jsonPrimitive.content)

      // 2. Unauthenticated API calls MUST ALL return 401
      for (path in
          listOf(
              "/api/bolivia/v1/state",
              "/api/bolivia/v1/catalog/supermarket-compare?city=SCZ&q=coca",
              "/api/bolivia/v1/catalog/personal-care-compare?city=SCZ&q=solar",
              "/api/bolivia/v1/hipervale/view?token=abc",
              "/api/bolivia/v1/auth/me",
          )) {
        val r =
            http.send(
                HttpRequest.newBuilder(URI.create("$base$path")).GET().build(),
                HttpResponse.BodyHandlers.ofString(),
            )
        assertEquals(401, r.statusCode(), "Expected 401 for unauthenticated GET $path")
      }

      for (postSpec in
          listOf(
              "/api/bolivia/v1/agent/turn" to """{"city":"SCZ","messageText":"hola"}""",
              "/api/bolivia/v1/auth/otp/request" to """{"identifier":"test@example.com"}""",
          )) {
        val r =
            http.send(
                HttpRequest.newBuilder(URI.create("$base${postSpec.first}"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(postSpec.second))
                    .build(),
                HttpResponse.BodyHandlers.ofString(),
            )
        assertEquals(401, r.statusCode(), "Expected 401 for unauthenticated POST ${postSpec.first}")
      }

      // 3. Operator Bearer token still works for internal machine probes
      val opState =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/state"))
                  .header("Authorization", "Bearer ${srv.sandboxSessionToken}")
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, opState.statusCode())

      // 4. Reject personal @gmail.com at /api/bolivia/v1/auth/corp-sso/session
      val gmailJwt = signTestJwt(kp.private, email = "personal@gmail.com")
      val gmailResp =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/auth/corp-sso/session"))
                  .header("Authorization", "Bearer $gmailJwt")
                  .header("Content-Type", "application/json")
                  .header("Origin", base)
                  .POST(HttpRequest.BodyPublishers.ofString("{}"))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(403, gmailResp.statusCode())

      // 5. Accept verified @9corps.com JWT and mint HttpOnly corp session cookie
      val corpJwt = signTestJwt(kp.private, email = "guillermo@9corps.com")
      val corpResp =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/auth/corp-sso/session"))
                  .header("Authorization", "Bearer $corpJwt")
                  .header("Content-Type", "application/json")
                  .header("Origin", base)
                  .POST(HttpRequest.BodyPublishers.ofString("{}"))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, corpResp.statusCode())
      val setCookie = corpResp.headers().allValues("Set-Cookie").firstOrNull { it.contains("zensy_bolivia_corp_sid=") }
      assertNotNull(setCookie, "Expected zensy_bolivia_corp_sid Set-Cookie header")
      assertTrue(setCookie!!.contains("HttpOnly"))
      val cookieHeader = setCookie.substringBefore(';')

      // 6. Cookie unlocks /api/bolivia/v1/state, /catalog/supermarket-compare, and same-origin POST /agent/turn
      val stateOk =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/state"))
                  .header("Cookie", cookieHeader)
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, stateOk.statusCode())

      val superOk =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/catalog/supermarket-compare?city=SCZ&q=coca"))
                  .header("Cookie", cookieHeader)
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, superOk.statusCode())

      val postCrossOriginBlocked =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/agent/turn"))
                  .header("Cookie", cookieHeader)
                  .header("Origin", "https://evil.example")
                  .header("Content-Type", "application/json")
                  .POST(HttpRequest.BodyPublishers.ofString("""{"city":"SCZ","messageText":"hola"}"""))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(401, postCrossOriginBlocked.statusCode())

      val postSameOriginOk =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/agent/turn"))
                  .header("Cookie", cookieHeader)
                  .header("Origin", base)
                  .header("Content-Type", "application/json")
                  .POST(HttpRequest.BodyPublishers.ofString("""{"city":"SCZ","messageText":"quiero 2 coca colas"}"""))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, postSameOriginOk.statusCode())

      // 7. Logout revokes JTI so replaying exact old cookie immediately fails with 401
      val logoutResp =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/auth/corp-sso/logout"))
                  .header("Cookie", cookieHeader)
                  .header("Origin", base)
                  .POST(HttpRequest.BodyPublishers.ofString("{}"))
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(200, logoutResp.statusCode())

      val replayAfterLogout =
          http.send(
              HttpRequest.newBuilder(URI.create("$base/api/bolivia/v1/state"))
                  .header("Cookie", cookieHeader)
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString(),
          )
      assertEquals(401, replayAfterLogout.statusCode())
    } finally {
      srv.stop()
    }
  }
}
