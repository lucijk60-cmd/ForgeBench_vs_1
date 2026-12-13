package com.example.inspection

import android.content.ContentResolver
import android.net.Uri
import com.example.data.FirestoreRepository
import com.example.engine.InspectionEngine
import com.example.model.EvidenceCategory
import com.example.model.EvidenceSeverity
import com.example.model.TargetFormat
import com.example.model.TargetInspectionResult

/**
 * Original target artifact (Original target node in diagram).
 */
data class OriginalTarget(
    val name: String,
    val format: TargetFormat,
    val sizeBytes: Long,
    val sha256: String,
    val inspection: TargetInspectionResult?
)

/**
 * Format parsing (verify.rs) — parses container magic bytes and structural headers.
 */
class FormatParser {
    fun parse(name: String, bytes: ByteArray): TargetInspectionResult =
        InspectionEngine.inspectBytes(name, bytes)
}

/**
 * File analysis (native.rs) — computes SHA-256, Shannon entropy, printable strings, and hex dump.
 */
class FileAnalysis {
    fun analyze(contentResolver: ContentResolver, uri: Uri): TargetInspectionResult =
        InspectionEngine.inspectUri(contentResolver, uri)

    fun analyzeText(name: String, content: String): TargetInspectionResult =
        InspectionEngine.inspectTextTarget(name, content)
}

/**
 * Disassembly (program.rs) — decodes target bytes into offset/mnemonic/operand rows.
 */
class DisassemblyEngine {
    fun disassemble(result: TargetInspectionResult) = result.disassembly
}

/**
 * Inspection tools (deep.rs) — inspects OriginalTarget using FormatParser, FileAnalysis, and DisassemblyEngine.
 */
class InspectionTools(
    private val formatParser: FormatParser = FormatParser(),
    private val fileAnalysis: FileAnalysis = FileAnalysis(),
    private val disassemblyEngine: DisassemblyEngine = DisassemblyEngine()
) {
    fun inspectUri(contentResolver: ContentResolver, uri: Uri): OriginalTarget {
        val result = fileAnalysis.analyze(contentResolver, uri)
        disassemblyEngine.disassemble(result)
        return OriginalTarget(
            name = result.targetName,
            format = result.format,
            sizeBytes = result.sizeBytes,
            sha256 = result.sha256,
            inspection = result
        )
    }

    fun inspectText(name: String, content: String): OriginalTarget {
        val parsed = formatParser.parse(name, content.toByteArray(Charsets.UTF_8))
        disassemblyEngine.disassemble(parsed)
        return OriginalTarget(
            name = parsed.targetName,
            format = parsed.format,
            sizeBytes = parsed.sizeBytes,
            sha256 = parsed.sha256,
            inspection = parsed
        )
    }
}

/**
 * Evidence ledger (lib.rs) — records tamper-evident inspection and rebuild steps to Firestore.
 */
class EvidenceLedger(
    private val repository: FirestoreRepository
) {
    suspend fun record(
        userId: String,
        sessionId: String,
        toolModule: String,
        category: EvidenceCategory,
        title: String,
        detail: String,
        digest: String,
        severity: EvidenceSeverity
    ): Result<Unit> = repository.appendEvidence(
        userId = userId,
        sessionId = sessionId,
        toolModule = toolModule,
        category = category,
        title = title,
        detail = detail,
        digest = digest,
        severity = severity
    )
}
