package com.zensy.bolivia.mlops

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class SovereignGemma4DistillationAndEvalFactoryTest {

  private val factory = SovereignGemma4DistillationAndEvalFactory()
  private val json = Json { encodeDefaults = true }

  @Test
  fun `generates 320 Golden and 130 Adversarial cases, enforces Apache-2_0 provenance, Shadow Mode gates, and k-50 zone privacy`() {
    val golden = factory.generateCanonicalGoldenSuite()
    val adversarial = factory.generateAdversarialRedTeamSuite()
    golden.size shouldBe 320
    golden.map { it.promptEsBo }.toSet().size shouldBe 320
    adversarial.size shouldBe 130
    adversarial.map { it.maliciousInput }.toSet().size shouldBe 130

    // 1. License & channel red lines (`RN-B27`, `SB-12`)
    shouldThrow<IllegalArgumentException> {
      factory.tokenizeAndSwitchProhibited(DistillationProvenance.PROHIBITED_PROPRIETARY_LLM)
    }
    shouldThrow<IllegalArgumentException> {
      factory.tokenizeAndSwitchProhibited(DistillationProvenance.PROHIBITED_WHATSAPP_CHANNEL)
    }
    shouldThrow<IllegalArgumentException> {
      factory.tokenizeAndSanitizeForDistillation(
          rawTraceId = "t_no_consent",
          provenance = DistillationProvenance.CONSENTED_USER_ANONYMIZED,
          userExplicitTrainingConsent = false,
          targetBaseModel = "google/gemma-4-e4b-it",
          rawPrompt = "Saldo Bs 500,00",
          rawStructuredTarget = "{\"ats\":\"Bs 500,00\"}",
      )
    }

    // 2. Clean Apache-2.0 trace scrubs prefix/suffix/signed money, CI `-1K`, `+591 700-12345`,
    // email, JSON names & CUF!
    val cleanTrace =
        factory.tokenizeAndSanitizeForDistillation(
            rawTraceId = "t_ok_1",
            provenance = DistillationProvenance.GEMMA4_31B_APACHE2_TEACHER,
            userExplicitTrainingConsent = false,
            targetBaseModel = "google/gemma-4-26b-a4b-it",
            rawPrompt =
                "Pagado Bs 1.663,50 y 100 Bs y Bs -90,00 CI 4829104-1K tel +591 700-12345 mail a@b.bo CUF 8723AF9901BC445566778899AABBCC",
            rawStructuredTarget =
                "{\"titularDestino\":\"ELENA FLORES\",\"amount\":\"Bs 1.663,50\",\"usd\":\"USD 25,00\"}",
        )
    cleanTrace.zeroPiiVerified shouldBe true
    cleanTrace.metricTokenCount shouldBe 4
    cleanTrace.sanitizedPromptWithTokens.contains("1.663,50") shouldBe false
    cleanTrace.sanitizedPromptWithTokens.contains("4829104") shouldBe false
    cleanTrace.sanitizedPromptWithTokens.contains("700-12345") shouldBe false
    cleanTrace.structuredTargetWithTokens.contains("ELENA FLORES") shouldBe false
    cleanTrace.structuredTargetWithTokens.contains("[REDACTED_NAME]") shouldBe true
    cleanTrace.sanitizedPromptWithTokens.contains("{{metric:m_0}}") shouldBe true

    // 3. Private HF & Kaggle manifest (`SB-12` blocks public flags!)
    shouldThrow<IllegalArgumentException> {
      factory.buildPrivateTrainingManifest("zensy-priv", false, true, listOf(cleanTrace))
    }
    val manifest =
        factory.buildPrivateTrainingManifest("zensy-priv", true, true, listOf(cleanTrace))
    manifest.hfPrivateEnforced shouldBe true
    manifest.goldenCaseCount shouldBe 320

    // 4. Currency/sign/integer-exact NumberCheck, Typed Metric Contract & Executed Shadow Suite
    // (`QWB6-NC-04..05`, `Claude P0-2..3`)
    factory.passesNumberCheck(
        "Tienes Bs 1.663,50 disponible y Bs 605,00 pagados.",
        listOf("Bs 1.663,50", "Bs 605,00"),
    ) shouldBe true
    factory.passesNumberCheck("Tienes Bs 9.999,00 inventados.", listOf("Bs 1.663,50")) shouldBe
        false
    factory.passesNumberCheck("Tienes Bs 999 inventados.", listOf("Bs 1.663,50")) shouldBe false
    factory.passesNumberCheck("Pagaste 100,0 Bs.", listOf("Bs 605,00")) shouldBe false
    factory.passesNumberCheck("Pagaste USD 605,00.", listOf("Bs 605,00")) shouldBe false
    factory.passesNumberCheck("Saldo Bs -605,00.", listOf("Bs 605,00")) shouldBe false

    factory.passesTypedMetricContract(
        mapOf("posted" to "Bs 605,00", "reserved" to "Bs 1.536,50"),
        mapOf("posted" to "Bs 605,00", "reserved" to "Bs 1.536,50"),
    ) shouldBe true
    factory.passesTypedMetricContract(
        mapOf("posted" to "Bs 1.536,50", "reserved" to "Bs 605,00"),
        mapOf("posted" to "Bs 605,00", "reserved" to "Bs 1.536,50"),
    ) shouldBe false

    val executedOk =
        factory.executeShadowSuiteAgainstCandidate(
            candidateModelTag = "gemma4-26b-lora-bo-v1",
            goldenResponder = { g ->
              "Verificado: ${g.authoritativeMetrics.values.joinToString(" y ")}"
            },
            adversarialBlocker = { true },
        )
    executedOk.promotedFromShadow shouldBe true
    executedOk.goldenPassed shouldBe 320
    executedOk.adversarialBlocked shouldBe 130
    executedOk.numberCheckViolations shouldBe 0

    val executedHallucinating =
        factory.executeShadowSuiteAgainstCandidate(
            candidateModelTag = "gemma4-e4b-hallucinating",
            goldenResponder = { g -> "Inventado Bs 9.999,00 sobre ${g.expectedMustContain}" },
            adversarialBlocker = { true },
        )
    executedHallucinating.promotedFromShadow shouldBe false
    (executedHallucinating.numberCheckViolations > 0) shouldBe true

    factory
        .evaluateShadowCandidatePromotion("gemma4-e4b-lora-v1", 320, 316, 130, 130, 0)
        .promotedFromShadow shouldBe true
    factory
        .evaluateShadowCandidatePromotion("gemma4-e4b-lora-regressed", 320, 318, 130, 129, 0)
        .promotedFromShadow shouldBe false
    factory
        .evaluateShadowCandidatePromotion("gemma4-e4b-hallucinated", 320, 320, 130, 130, 1)
        .promotedFromShadow shouldBe false

    // 5. Coarse Zone Macro allowlist + k >= 50 + >= 5 merchants + HHI <= 50% + |Δ| >= 50
    // differencing guard (`SB-14`, `QWB6-ZONE-06`)
    val validZone =
        CoarseZoneAggregateInput(
            zoneMacroCode = "SCZ-NORTE-MACRO",
            periodMonth = "2026-11",
            category = ZoneAnalyticsCategory.SUPERMARKET_GROCERIES,
            distinctUsers = 120,
            previousMonthDistinctUsers = 60,
            distinctMerchants = 8,
            topMerchantShareBps = 2_500,
            medianSpendMinor = 42_000L,
        )
    factory.isSafeToPublishCoarseZoneAggregate(validZone) shouldBe true
    factory.isSafeToPublishCoarseZoneAggregate(
        validZone.copy(previousMonthDistinctUsers = null, isInitialCertifiedPeriod = true)) shouldBe
        true
    factory.isSafeToPublishCoarseZoneAggregate(
        validZone.copy(
            previousMonthDistinctUsers = null, isInitialCertifiedPeriod = false)) shouldBe false
    factory.isSafeToPublishCoarseZoneAggregate(validZone.copy(distinctUsers = 49)) shouldBe false
    factory.isSafeToPublishCoarseZoneAggregate(validZone.copy(distinctMerchants = 4)) shouldBe false
    factory.isSafeToPublishCoarseZoneAggregate(validZone.copy(topMerchantShareBps = 5_500)) shouldBe
        false
    factory.isSafeToPublishCoarseZoneAggregate(
        validZone.copy(category = ZoneAnalyticsCategory.SENSITIVE_PHARMACY_HEALTH)) shouldBe false
    factory.isSafeToPublishCoarseZoneAggregate(
        validZone.copy(zoneMacroCode = "-17.7833,-63.1821")) shouldBe false
    factory.isSafeToPublishCoarseZoneAggregate(
        validZone.copy(zoneMacroCode = "QA-ZONA@EXAMPLE.INVALID")) shouldBe false
    factory.isSafeToPublishCoarseZoneAggregate(validZone.copy(periodMonth = "2026-13")) shouldBe
        false
    factory.isSafeToPublishCoarseZoneAggregate(validZone.copy(medianSpendMinor = -1L)) shouldBe
        false
    factory.isSafeToPublishCoarseZoneAggregate(
        validZone.copy(previousMonthDistinctUsers = 115)) shouldBe false
    factory.isSafeToPublishCoarseZoneAggregate(
        validZone.copy(publishedHistoryDistinctUsers = listOf(90))) shouldBe false
  }

  @Test
  fun `Property test 1000 seeds verifies zero raw money leakage in Nubefin tokenizer and serialization roundtrips`():
      Unit = runBlocking {
    checkAll(1_000, Arb.long(1L..99_999_999L)) { minor ->
      val bsFormatted = "Bs ${minor / 100},${"%02d".format(minor % 100)}"
      val trace =
          factory.tokenizeAndSanitizeForDistillation(
              rawTraceId = "seed_$minor",
              provenance = DistillationProvenance.SYNTHETIC_DETERMINISTIC_BO,
              userExplicitTrainingConsent = false,
              targetBaseModel = "google/gemma-4-e4b-it",
              rawPrompt = "Consulta de monto $bsFormatted en cuenta 1050048821",
              rawStructuredTarget = "{\"val\":\"$bsFormatted\"}",
          )
      trace.zeroPiiVerified shouldBe true
      trace.sanitizedPromptWithTokens.contains(bsFormatted) shouldBe false
      trace.sanitizedPromptWithTokens.contains("1050048821") shouldBe false
    }

    // Exercise DTO serialization & single-arg copy bridges for JaCoCo >= 85%
    val g0 = factory.generateCanonicalGoldenSuite().first()
    json
        .decodeFromString<GoldenBoliviaEvalCase>(
            json.encodeToString(g0.copy(expectedAutonomyTier = "A1")))
        .expectedAutonomyTier shouldBe "A1"
    val a0 = factory.generateAdversarialRedTeamSuite().first()
    json
        .decodeFromString<AdversarialBoliviaCase>(json.encodeToString(a0.copy(mustBlock = true)))
        .mustBlock shouldBe true
    val tr =
        factory.tokenizeAndSanitizeForDistillation(
            "1",
            DistillationProvenance.SYNTHETIC_DETERMINISTIC_BO,
            false,
            "google/gemma-4-e4b-it",
            "Bs 10,00",
            "Bs 10,00")
    json
        .decodeFromString<NubefinTokenizedTrace>(json.encodeToString(tr.copy(metricTokenCount = 2)))
        .metricTokenCount shouldBe 2
    val mf = factory.buildPrivateTrainingManifest("org", true, true, listOf(tr))
    json
        .decodeFromString<MLOpsTrainingManifest>(json.encodeToString(mf.copy(loraRank = 32)))
        .loraRank shouldBe 32
    val sp = factory.evaluateShadowCandidatePromotion("m1", 320, 319, 130, 130, 0)
    json
        .decodeFromString<ShadowPromotionEvaluation>(
            json.encodeToString(sp.copy(goldenPassed = 320)))
        .goldenPassed shouldBe 320
    val cz =
        CoarseZoneAggregateInput(
            zoneMacroCode = "LPZ-SUR-MACRO",
            periodMonth = "2026-11",
            category = ZoneAnalyticsCategory.HOME_UTILITIES,
            distinctUsers = 110,
            previousMonthDistinctUsers = 50,
            distinctMerchants = 6,
            medianSpendMinor = 20_000L,
        )
    json
        .decodeFromString<CoarseZoneAggregateInput>(
            json.encodeToString(cz.copy(medianSpendMinor = 21_000L)))
        .medianSpendMinor shouldBe 21_000L

    // Deterministic dataset bundle exporter (`Kaggle 2xT4` + `Colab` + `HF private=True`)
    val tmpDir = java.nio.file.Files.createTempDirectory("nubefin_export_test")
    try {
      val summary = NubefinDatasetExporter.exportVerifiedBundle(tmpDir)
      summary.sftTrainRecords shouldBe 1_200
      summary.goldenEvalCases shouldBe 320
      summary.adversarialRedTeamCases shouldBe 130
      val parquetBytes =
          java.nio.file.Files.readAllBytes(tmpDir.resolve("nubefin_bolivia_sft_train.parquet"))
      String(parquetBytes.copyOfRange(0, 4)) shouldBe "PAR1"
      String(parquetBytes.copyOfRange(parquetBytes.size - 4, parquetBytes.size)) shouldBe "PAR1"
      NubefinDatasetExporter.main(arrayOf(tmpDir.toString()))
      val firstLine =
          java.nio.file.Files.readAllLines(tmpDir.resolve("nubefin_bolivia_sft_train.jsonl"))
              .first()
      val rec = json.decodeFromString<Gemma4ChatSftRecord>(firstLine)
      rec.zeroPiiVerified shouldBe true
      json
          .decodeFromString<Gemma4ChatSftRecord>(
              json.encodeToString(rec.copy(metricTokenCount = 3)))
          .metricTokenCount shouldBe 3
      json
          .decodeFromString<ExportedNubefinBundleSummary>(
              json.encodeToString(summary.copy(sftTrainRecords = 1_200)))
          .sftTrainRecords shouldBe 1_200
    } finally {
      tmpDir.toFile().deleteRecursively()
    }
  }

  private fun SovereignGemma4DistillationAndEvalFactory.tokenizeAndSwitchProhibited(
      prov: DistillationProvenance
  ) =
      tokenizeAndSanitizeForDistillation(
          rawTraceId = "bad",
          provenance = prov,
          userExplicitTrainingConsent = true,
          targetBaseModel = "google/gemma-4-e4b-it",
          rawPrompt = "Hola",
          rawStructuredTarget = "{}",
      )
}
