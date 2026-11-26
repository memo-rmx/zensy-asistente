package com.zensy.bolivia.mlops

import com.zensy.bolivia.engine.Sha256Hex
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class Gemma4ChatSftRecord(
    val id: String,
    val domain: String,
    val licenseSpdx: String,
    val provenance: DistillationProvenance,
    val targetBaseModel: String,
    val textGemma4Chat: String,
    val metricTokenCount: Int,
    val zeroPiiVerified: Boolean,
    val recordSha256: String,
)

@Serializable
data class ExportedNubefinBundleSummary(
    val outputDirectory: String,
    val sftTrainRecords: Int,
    val goldenEvalCases: Int,
    val adversarialRedTeamCases: Int,
    val manifestSha256: String,
    val sftTrainSha256: String,
    val goldenSha256: String,
    val redTeamSha256: String,
)

/**
 * Deterministic exporter (`Claude P1-3, P2` hardened):
 * - Exports `320` SFT training records strictly disjoint from the `320` Golden holdout benchmark.
 * - Uses atomic temp-file replacement refusing symlinks (`LinkOption.NOFOLLOW_LINKS`).
 * - Embeds `dataset-metadata.json` directly in `mlops/datasets/` for Kaggle private upload.
 */
object NubefinDatasetExporter {

  private val compactJson = Json { encodeDefaults = true }
  private val prettyJson = Json {
    encodeDefaults = true
    prettyPrint = true
  }

  fun exportVerifiedBundle(
      outputDir: Path,
      hfOrgSlug: String = "zensy-bolivia-sovereign-lab",
      targetBaseModel: String = "google/gemma-4-e4b-it",
      factory: SovereignGemma4DistillationAndEvalFactory =
          SovereignGemma4DistillationAndEvalFactory(),
  ): ExportedNubefinBundleSummary {
    Files.createDirectories(outputDir)
    val realOut = outputDir.toRealPath(LinkOption.NOFOLLOW_LINKS)

    val sftSuite = factory.generateDisjointSftTrainingSuite()
    val goldenSuite = factory.generateCanonicalGoldenSuite()
    val redTeamSuite = factory.generateAdversarialRedTeamSuite()

    // Claude P1-3: SFT training prompts & IDs MUST be 100% disjoint from Golden eval benchmark!
    val sftIds = sftSuite.map { it.caseId }.toSet()
    val goldenIds = goldenSuite.map { it.caseId }.toSet()
    val sftPrompts = sftSuite.map { it.promptEsBo }.toSet()
    val goldenPrompts = goldenSuite.map { it.promptEsBo }.toSet()
    check(sftIds.intersect(goldenIds).isEmpty() && sftPrompts.intersect(goldenPrompts).isEmpty()) {
      "SFT_GOLDEN_DATA_CONTAMINATION_BLOCKED"
    }

    val tokenizedTraces = ArrayList<NubefinTokenizedTrace>(sftSuite.size)
    val sftLines = ArrayList<String>(sftSuite.size)

    for (sftCase in sftSuite) {
      val deterministicTarget =
          "Verificación determinista (${sftCase.expectedAutonomyTier}): " +
              sftCase.authoritativeMetrics.entries.joinToString(" · ") { "${it.key}=${it.value}" }
      val trace =
          factory.tokenizeAndSanitizeForDistillation(
              rawTraceId = "sft_${sftCase.caseId}",
              provenance = DistillationProvenance.SYNTHETIC_DETERMINISTIC_BO,
              userExplicitTrainingConsent = false,
              targetBaseModel = targetBaseModel,
              rawPrompt = sftCase.promptEsBo,
              rawStructuredTarget = deterministicTarget,
          )
      check(trace.zeroPiiVerified) { "UNVERIFIED_TRACE_BLOCKED: ${sftCase.caseId}" }
      tokenizedTraces.add(trace)

      val gemmaChat = buildString {
        append("<bos><start_of_turn>user\n")
        append(trace.sanitizedPromptWithTokens)
        append("<end_of_turn>\n<start_of_turn>model\n")
        append(trace.structuredTargetWithTokens)
        append("<end_of_turn>")
      }
      val digest = Sha256Hex.of(gemmaChat)
      val rec =
          Gemma4ChatSftRecord(
              id = trace.traceId,
              domain = sftCase.domain,
              licenseSpdx = trace.licenseSpdx,
              provenance = trace.provenance,
              targetBaseModel = trace.targetBaseModel,
              textGemma4Chat = gemmaChat,
              metricTokenCount = trace.metricTokenCount,
              zeroPiiVerified = trace.zeroPiiVerified,
              recordSha256 = digest,
          )
      sftLines.add(compactJson.encodeToString(rec))
    }

    val manifest =
        factory.buildPrivateTrainingManifest(
            hfOrgSlug = hfOrgSlug,
            hfPrivateRepoFlag = true,
            kagglePrivateFlag = true,
            exportedTraces = tokenizedTraces,
        )

    val sftContent = sftLines.joinToString("\n") + "\n"
    val goldenContent = goldenSuite.joinToString("\n") { compactJson.encodeToString(it) } + "\n"
    val redTeamContent = redTeamSuite.joinToString("\n") { compactJson.encodeToString(it) } + "\n"
    val manifestContent = prettyJson.encodeToString(manifest) + "\n"
    val kaggleDatasetMeta =
        """
        {
          "title": "Nubefin Bolivia Gemma 4 0-PII Tokenized Suite (Private)",
          "id": "$hfOrgSlug/nubefin-bolivia-gemma4-private",
          "licenses": [
            {
              "name": "Apache-2.0"
            }
          ],
          "isPrivate": true
        }
        """
            .trimIndent() + "\n"

    val sftFile = writeSafeAtomic(realOut, "nubefin_bolivia_sft_train.jsonl", sftContent)
    val goldenFile = writeSafeAtomic(realOut, "nubefin_bolivia_golden_320.jsonl", goldenContent)
    val redTeamFile = writeSafeAtomic(realOut, "nubefin_bolivia_redteam_130.jsonl", redTeamContent)
    val manifestFile = writeSafeAtomic(realOut, "mlops_training_manifest.json", manifestContent)
    writeSafeAtomic(realOut, "dataset-metadata.json", kaggleDatasetMeta)

    val sftSha = sha256File(sftFile)
    val goldenSha = sha256File(goldenFile)
    val redTeamSha = sha256File(redTeamFile)
    val manifestSha = sha256File(manifestFile)

    val checksumsContent = buildString {
      append("$sftSha  nubefin_bolivia_sft_train.jsonl\n")
      append("$goldenSha  nubefin_bolivia_golden_320.jsonl\n")
      append("$redTeamSha  nubefin_bolivia_redteam_130.jsonl\n")
      append("$manifestSha  mlops_training_manifest.json\n")
    }
    writeSafeAtomic(realOut, "bundle_checksums.sha256", checksumsContent)

    return ExportedNubefinBundleSummary(
        outputDirectory = realOut.fileName.toString(),
        sftTrainRecords = sftLines.size,
        goldenEvalCases = goldenSuite.size,
        adversarialRedTeamCases = redTeamSuite.size,
        manifestSha256 = manifestSha,
        sftTrainSha256 = sftSha,
        goldenSha256 = goldenSha,
        redTeamSha256 = redTeamSha,
    )
  }

  private fun writeSafeAtomic(realRoot: Path, fileName: String, content: String): Path {
    require(!fileName.contains("..") && !fileName.contains("/") && !fileName.contains("\\")) {
      "INVALID_BUNDLE_FILENAME"
    }
    val target = realRoot.resolve(fileName).normalize()
    check(target.startsWith(realRoot)) { "BUNDLE_PATH_ESCAPE_BLOCKED" }
    check(!Files.isSymbolicLink(target)) { "SYMLINK_TARGET_FORBIDDEN" }
    val tmp = realRoot.resolve(".tmp_${fileName}_${UUID.randomUUID()}")
    Files.writeString(
        tmp,
        content,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW,
        StandardOpenOption.WRITE,
    )
    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    return target
  }

  private fun sha256File(path: Path): String =
      MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)).joinToString("") {
        "%02x".format(it)
      }

  @JvmStatic
  fun main(args: Array<String>) {
    val outDir = if (args.isNotEmpty()) Paths.get(args[0]) else Paths.get("mlops", "datasets")
    val summary = exportVerifiedBundle(outDir)
    println(prettyJson.encodeToString(summary))
  }
}
