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
    val sftTrainParquetSha256: String,
    val goldenSha256: String,
    val redTeamSha256: String,
)

/**
 * REQ-B62: Zero-dependency deterministic Apache Parquet v1 binary writer (`PAR1` + Thrift Compact
 * Protocol `PageHeader` / `FileMetaData`) producing bit-exact reproducible `.parquet` artifacts
 * readable by `pyarrow`, `DuckDB`, `Polars`, and `HuggingFace datasets` without Hadoop/JNI bloat.
 */
object SimpleParquetV1Writer {
  private data class ChunkInfo(
      val name: String,
      val parquetType: Int,
      val isUtf8: Boolean,
      val dataPageOffset: Long,
      val totalByteSize: Long,
  )

  private class CompactThriftOut {
    private val buf = java.io.ByteArrayOutputStream()
    private val fieldStack = ArrayDeque<Int>()
    private var lastFieldId = 0

    fun beginStruct(fieldIdInParent: Int? = null) {
      if (fieldIdInParent != null) {
        writeFieldHeader(fieldIdInParent, 12)
      }
      fieldStack.addLast(lastFieldId)
      lastFieldId = 0
    }

    fun endStruct() {
      buf.write(0x00)
      lastFieldId = if (fieldStack.isEmpty()) 0 else fieldStack.removeLast()
    }

    fun writeI32Field(fieldId: Int, value: Int) {
      writeFieldHeader(fieldId, 5)
      writeVarint32((value shl 1) xor (value shr 31))
    }

    fun writeI64Field(fieldId: Int, value: Long) {
      writeFieldHeader(fieldId, 6)
      writeVarint64((value shl 1) xor (value shr 63))
    }

    fun writeStringField(fieldId: Int, value: String) {
      writeFieldHeader(fieldId, 8)
      writeRawBinary(value.toByteArray(StandardCharsets.UTF_8))
    }

    fun writeListHeader(fieldId: Int, size: Int, elemCompactType: Int) {
      writeFieldHeader(fieldId, 9)
      if (size < 15) {
        buf.write((size shl 4) or (elemCompactType and 0x0F))
      } else {
        buf.write(0xF0 or (elemCompactType and 0x0F))
        writeVarint32(size)
      }
    }

    fun writeBareI32(value: Int) {
      writeVarint32((value shl 1) xor (value shr 31))
    }

    fun writeBareString(value: String) {
      writeRawBinary(value.toByteArray(StandardCharsets.UTF_8))
    }

    fun toByteArray(): ByteArray = buf.toByteArray()

    private fun writeFieldHeader(fieldId: Int, compactType: Int) {
      val delta = fieldId - lastFieldId
      if (delta in 1..15) {
        buf.write((delta shl 4) or compactType)
      } else {
        buf.write(compactType)
        writeVarint32((fieldId shl 1) xor (fieldId shr 31))
      }
      lastFieldId = fieldId
    }

    private fun writeRawBinary(bytes: ByteArray) {
      writeVarint32(bytes.size)
      buf.write(bytes)
    }

    private fun writeVarint32(v: Int) {
      var u = v
      while ((u and -128) != 0) {
        buf.write((u and 0x7F) or 0x80)
        u = u ushr 7
      }
      buf.write(u and 0x7F)
    }

    private fun writeVarint64(v: Long) {
      var u = v
      while ((u and -128L) != 0L) {
        buf.write(((u and 0x7FL) or 0x80L).toInt())
        u = u ushr 7
      }
      buf.write((u and 0x7FL).toInt())
    }
  }

  private fun writeLe32(out: java.io.ByteArrayOutputStream, v: Int) {
    out.write(v and 0xFF)
    out.write((v ushr 8) and 0xFF)
    out.write((v ushr 16) and 0xFF)
    out.write((v ushr 24) and 0xFF)
  }

  private fun writeLe64(out: java.io.ByteArrayOutputStream, v: Long) {
    for (shift in 0 until 64 step 8) {
      out.write(((v ushr shift) and 0xFFL).toInt())
    }
  }

  private fun buildDataPageHeaderBytes(numValues: Int, payloadSize: Int): ByteArray {
    val t = CompactThriftOut()
    t.beginStruct()
    t.writeI32Field(1, 0) // PageType.DATA_PAGE = 0
    t.writeI32Field(2, payloadSize)
    t.writeI32Field(3, payloadSize)
    t.beginStruct(5) // DataPageHeader
    t.writeI32Field(1, numValues)
    t.writeI32Field(2, 0) // Encoding.PLAIN = 0
    t.writeI32Field(3, 3) // Encoding.RLE = 3 (compliant with parquet.thrift!)
    t.writeI32Field(4, 3) // Encoding.RLE = 3 (compliant with parquet.thrift!)
    t.endStruct()
    t.endStruct()
    return t.toByteArray()
  }

  fun writeSftRecordsParquet(records: List<Gemma4ChatSftRecord>): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val magic = "PAR1".toByteArray(StandardCharsets.US_ASCII)
    out.write(magic)

    val stringCols: List<Pair<String, (Gemma4ChatSftRecord) -> String>> =
        listOf(
            "id" to { it.id },
            "domain" to { it.domain },
            "licenseSpdx" to { it.licenseSpdx },
            "provenance" to { it.provenance.name },
            "targetBaseModel" to { it.targetBaseModel },
            "textGemma4Chat" to { it.textGemma4Chat },
            "recordSha256" to { it.recordSha256 },
        )
    val chunks = ArrayList<ChunkInfo>(stringCols.size + 1)

    for ((colName, getter) in stringCols) {
      val pageBody = java.io.ByteArrayOutputStream()
      for (r in records) {
        val utf8 = getter(r).toByteArray(StandardCharsets.UTF_8)
        writeLe32(pageBody, utf8.size)
        pageBody.write(utf8)
      }
      val payload = pageBody.toByteArray()
      val header = buildDataPageHeaderBytes(records.size, payload.size)
      val offset = out.size().toLong()
      out.write(header)
      out.write(payload)
      chunks.add(
          ChunkInfo(
              name = colName,
              parquetType = 6, // BYTE_ARRAY
              isUtf8 = true,
              dataPageOffset = offset,
              totalByteSize = (header.size + payload.size).toLong(),
          ))
    }

    // `metricTokenCount` as REQUIRED INT64 (Parquet Type = 2)
    val intBody = java.io.ByteArrayOutputStream()
    for (r in records) {
      writeLe64(intBody, r.metricTokenCount.toLong())
    }
    val intPayload = intBody.toByteArray()
    val intHeader = buildDataPageHeaderBytes(records.size, intPayload.size)
    val intOffset = out.size().toLong()
    out.write(intHeader)
    out.write(intPayload)
    chunks.add(
        ChunkInfo(
            name = "metricTokenCount",
            parquetType = 2, // INT64
            isUtf8 = false,
            dataPageOffset = intOffset,
            totalByteSize = (intHeader.size + intPayload.size).toLong(),
        ))

    // `zeroPiiVerified` as REQUIRED BOOLEAN (Parquet Type = 0, LSB-first bit-packed PLAIN)
    val boolPacked = ByteArray((records.size + 7) / 8)
    for ((idx, r) in records.withIndex()) {
      if (r.zeroPiiVerified) {
        boolPacked[idx / 8] = (boolPacked[idx / 8].toInt() or (1 shl (idx % 8))).toByte()
      }
    }
    val boolHeader = buildDataPageHeaderBytes(records.size, boolPacked.size)
    val boolOffset = out.size().toLong()
    out.write(boolHeader)
    out.write(boolPacked)
    chunks.add(
        ChunkInfo(
            name = "zeroPiiVerified",
            parquetType = 0, // BOOLEAN
            isUtf8 = false,
            dataPageOffset = boolOffset,
            totalByteSize = (boolHeader.size + boolPacked.size).toLong(),
        ))

    // FileMetaData in Thrift Compact Protocol
    val meta = CompactThriftOut()
    meta.beginStruct()
    meta.writeI32Field(1, 1) // version = 1
    meta.writeListHeader(2, 1 + chunks.size, 12) // schema: list<SchemaElement>
    // Root SchemaElement
    meta.beginStruct()
    meta.writeStringField(4, "schema")
    meta.writeI32Field(5, chunks.size)
    meta.endStruct()
    // Leaf SchemaElements
    for (ch in chunks) {
      meta.beginStruct()
      meta.writeI32Field(1, ch.parquetType)
      meta.writeI32Field(3, 0) // REQUIRED = 0
      meta.writeStringField(4, ch.name)
      if (ch.isUtf8) {
        meta.writeI32Field(6, 0) // ConvertedType.UTF8 = 0
      }
      meta.endStruct()
    }
    meta.writeI64Field(3, records.size.toLong())
    meta.writeListHeader(4, 1, 12) // row_groups: list<RowGroup> (1)
    meta.beginStruct() // RowGroup 0
    meta.writeListHeader(1, chunks.size, 12) // columns: list<ColumnChunk>
    for (ch in chunks) {
      meta.beginStruct() // ColumnChunk
      meta.writeI64Field(2, ch.dataPageOffset)
      meta.beginStruct(3) // ColumnMetaData
      meta.writeI32Field(1, ch.parquetType)
      meta.writeListHeader(2, 1, 5) // encodings: [PLAIN(0)]
      meta.writeBareI32(0)
      meta.writeListHeader(3, 1, 8) // path_in_schema: [ch.name]
      meta.writeBareString(ch.name)
      meta.writeI32Field(4, 0) // UNCOMPRESSED = 0
      meta.writeI64Field(5, records.size.toLong())
      meta.writeI64Field(6, ch.totalByteSize)
      meta.writeI64Field(7, ch.totalByteSize)
      meta.writeI64Field(9, ch.dataPageOffset)
      meta.endStruct()
      meta.endStruct()
    }
    meta.writeI64Field(2, chunks.sumOf { it.totalByteSize })
    meta.writeI64Field(3, records.size.toLong())
    meta.endStruct() // end RowGroup 0
    meta.writeStringField(6, "zensy-nubefin-parquet-kt version 1.0.0 (build deterministic)")
    meta.endStruct() // end FileMetaData

    val metaBytes = meta.toByteArray()
    out.write(metaBytes)
    writeLe32(out, metaBytes.size)
    out.write(magic)
    return out.toByteArray()
  }
}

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
    val sftRecords = ArrayList<Gemma4ChatSftRecord>(sftSuite.size)
    val sftLines = ArrayList<String>(sftSuite.size)

    for (sftCase in sftSuite) {
      val metricSummary =
          sftCase.authoritativeMetrics.entries
              .filter { it.key != "tool" }
              .joinToString(" · ") { "${it.key}=${it.value}" }
      val deterministicTarget =
          """{"tool":"${sftCase.domain}","tier":"${sftCase.expectedAutonomyTier}","summary":"$metricSummary"}"""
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
      sftRecords.add(rec)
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
    val parquetBytes = SimpleParquetV1Writer.writeSftRecordsParquet(sftRecords)
    val goldenContent = goldenSuite.joinToString("\n") { compactJson.encodeToString(it) } + "\n"
    val redTeamContent = redTeamSuite.joinToString("\n") { compactJson.encodeToString(it) } + "\n"
    val manifestContent = prettyJson.encodeToString(manifest) + "\n"
    val kaggleOwnerSlug =
        System.getenv("BOLIVIA_KAGGLE_OWNER_SLUG")?.trim()?.takeIf { it.isNotEmpty() } ?: "memormx"
    val kaggleDatasetMeta =
        """
        {
          "title": "Nubefin Bolivia Gemma 4 Private",
          "id": "$kaggleOwnerSlug/nubefin-bolivia-gemma4-private",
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
    val parquetFile =
        writeSafeAtomicBytes(realOut, "nubefin_bolivia_sft_train.parquet", parquetBytes)
    val goldenFile = writeSafeAtomic(realOut, "nubefin_bolivia_golden_320.jsonl", goldenContent)
    val redTeamFile = writeSafeAtomic(realOut, "nubefin_bolivia_redteam_130.jsonl", redTeamContent)
    val manifestFile = writeSafeAtomic(realOut, "mlops_training_manifest.json", manifestContent)
    writeSafeAtomic(realOut, "dataset-metadata.json", kaggleDatasetMeta)

    val sftSha = sha256File(sftFile)
    val parquetSha = sha256File(parquetFile)
    val goldenSha = sha256File(goldenFile)
    val redTeamSha = sha256File(redTeamFile)
    val manifestSha = sha256File(manifestFile)

    val checksumsContent = buildString {
      append("$sftSha  nubefin_bolivia_sft_train.jsonl\n")
      append("$parquetSha  nubefin_bolivia_sft_train.parquet\n")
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
        sftTrainParquetSha256 = parquetSha,
        goldenSha256 = goldenSha,
        redTeamSha256 = redTeamSha,
    )
  }

  private fun writeSafeAtomic(realRoot: Path, fileName: String, content: String): Path =
      writeSafeAtomicBytes(realRoot, fileName, content.toByteArray(StandardCharsets.UTF_8))

  private fun writeSafeAtomicBytes(realRoot: Path, fileName: String, content: ByteArray): Path {
    require(!fileName.contains("..") && !fileName.contains("/") && !fileName.contains("\\")) {
      "INVALID_BUNDLE_FILENAME"
    }
    val target = realRoot.resolve(fileName).normalize()
    check(target.startsWith(realRoot)) { "BUNDLE_PATH_ESCAPE_BLOCKED" }
    check(!Files.isSymbolicLink(target)) { "SYMLINK_TARGET_FORBIDDEN" }
    val tmp = realRoot.resolve(".tmp_${fileName}_${UUID.randomUUID()}")
    Files.write(
        tmp,
        content,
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
