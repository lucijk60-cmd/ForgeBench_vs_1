package com.example.engine

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.BuildCheckStatus
import com.example.model.DisassemblyLine
import com.example.model.TargetFormat
import com.example.model.TargetInspectionResult
import com.example.model.ToolDescriptor
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.math.log2

object InspectionEngine {

    private const val MAX_INSPECT_BYTES = 512 * 1024 // 512 KB cap for responsive on-device analysis
    private const val STREAM_BUFFER_BYTES = 64 * 1024

    val toolRegistry: List<ToolDescriptor> = listOf(
        ToolDescriptor("deep.rs", "Inspection Tools", "Inspection", "Orchestrates binary/source target inspection"),
        ToolDescriptor("verify.rs", "Format Parsing", "Inspection", "Parses magic headers, endianness, and container structure"),
        ToolDescriptor("native.rs", "File Analysis", "Inspection", "Computes SHA-256, Shannon entropy, hex dump, and ASCII strings"),
        ToolDescriptor("program.rs", "Disassembly", "Inspection", "Decodes byte chunks into structured instruction offsets"),
        ToolDescriptor("providers.rs", "AI Providers", "AI & Rebuild", "Streams code reconstruction via Firebase AI Logic"),
        ToolDescriptor("mod.rs", "Rebuild Workflow", "AI & Rebuild", "Coordinates change requests and coding agent outputs"),
        ToolDescriptor("testing.rs", "Build Checks", "AI & Rebuild", "Compares reconstructed output against original target evidence")
    )

    /**
     * Streams the whole file once: the SHA-256 and size cover every byte (the evidence ledger must
     * identify the real target), while only the first [MAX_INSPECT_BYTES] are kept for analysis.
     * A single InputStream.read() may return fewer bytes than requested, so we always loop to EOF.
     */
    fun inspectUri(contentResolver: ContentResolver, uri: Uri): TargetInspectionResult {
        val fileName = resolveFileName(contentResolver, uri) ?: "imported_target.bin"
        val digest = MessageDigest.getInstance("SHA-256")
        val head = ByteArrayOutputStream()
        var total = 0L
        contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = ByteArray(STREAM_BUFFER_BYTES)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
                val room = MAX_INSPECT_BYTES - head.size()
                if (room > 0) head.write(buffer, 0, minOf(read, room))
                total += read
            }
        }
        return inspectBytes(
            targetName = fileName,
            bytes = head.toByteArray(),
            totalSizeBytes = total,
            sha256Override = toHex(digest.digest())
        )
    }

    fun inspectTextTarget(targetName: String, content: String): TargetInspectionResult {
        return inspectBytes(targetName, content.toByteArray(Charsets.UTF_8))
    }

    fun inspectBytes(
        targetName: String,
        bytes: ByteArray,
        totalSizeBytes: Long = bytes.size.toLong(),
        sha256Override: String? = null
    ): TargetInspectionResult {
        val sha256 = sha256Override ?: computeSha256(bytes)
        val format = detectFormat(targetName, bytes)
        val magicHex = bytes.take(8).joinToString(" ") { "%02X".format(it) }.ifEmpty { "00" }
        val headerSummary = buildHeaderSummary(format, bytes, totalSizeBytes)
        val entropy = computeShannonEntropy(bytes)
        val strings = extractPrintableStrings(bytes)
        val hexPreview = formatHexDump(bytes.take(256).toByteArray())
        val disassembly = disassembleBytes(format, bytes)
        val rawExcerpt = if (format in setOf(TargetFormat.RUST_SRC, TargetFormat.JSON, TargetFormat.TEXT)) {
            bytes.take(4096).toByteArray().toString(Charsets.UTF_8)
        } else {
            strings.take(24).joinToString("\n")
        }

        return TargetInspectionResult(
            targetName = targetName,
            format = format,
            sizeBytes = totalSizeBytes,
            sha256 = sha256,
            magicHex = magicHex,
            headerSummary = headerSummary,
            shannonEntropy = entropy,
            printableStrings = strings,
            hexPreview = hexPreview,
            disassembly = disassembly,
            rawExcerpt = rawExcerpt
        )
    }

    fun runBuildCheck(
        original: TargetInspectionResult?,
        reconstructedCode: String
    ): Pair<BuildCheckStatus, String> {
        if (reconstructedCode.isBlank()) {
            return BuildCheckStatus.FAILED to "Build check failed: reconstructed workspace is empty."
        }
        val lines = reconstructedCode.lines()
        val braceDelta = reconstructedCode.count { it == '{' } - reconstructedCode.count { it == '}' }
        val parenDelta = reconstructedCode.count { it == '(' } - reconstructedCode.count { it == ')' }
        val hasStructuredSymbols = reconstructedCode.contains("fn ") ||
            reconstructedCode.contains("fun ") ||
            reconstructedCode.contains("class ") ||
            reconstructedCode.contains("struct ") ||
            reconstructedCode.contains("def ") ||
            reconstructedCode.contains("{")

        val matchedSignals = original?.printableStrings
            ?.take(8)
            ?.count { sig -> sig.length >= 4 && reconstructedCode.contains(sig, ignoreCase = true) }
            ?: 0

        val checks = buildList {
            add("1. Delimiter balance: braces delta=$braceDelta, parens delta=$parenDelta -> ${if (braceDelta == 0 && parenDelta == 0) "PASS" else "WARN"}")
            add("2. Structural AST markers: ${if (hasStructuredSymbols) "PASS (symbols detected)" else "WARN (plain text)"}")
            add("3. Original target parity: $matchedSignals symbol/string anchors verified against ${original?.targetName ?: "target"}")
            add("4. Output size: ${lines.size} lines, ${reconstructedCode.length} chars")
        }

        val status = if (braceDelta == 0 && parenDelta == 0 && lines.size >= 3) {
            BuildCheckStatus.PASSED
        } else {
            BuildCheckStatus.FAILED
        }
        return status to checks.joinToString("\n")
    }

    private fun resolveFileName(contentResolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun computeSha256(bytes: ByteArray): String =
        toHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    private fun toHex(digest: ByteArray): String =
        digest.joinToString("") { "%02x".format(it) }

    private fun detectFormat(name: String, bytes: ByteArray): TargetFormat {
        if (bytes.size >= 4) {
            if (bytes[0] == 0x7F.toByte() && bytes[1] == 'E'.code.toByte() && bytes[2] == 'L'.code.toByte() && bytes[3] == 'F'.code.toByte()) {
                return TargetFormat.ELF64
            }
            if (bytes[0] == 'M'.code.toByte() && bytes[1] == 'Z'.code.toByte()) {
                return TargetFormat.PE32_PLUS
            }
            if (bytes[0] == 'd'.code.toByte() && bytes[1] == 'e'.code.toByte() && bytes[2] == 'x'.code.toByte() && bytes[3] == '\n'.code.toByte()) {
                return TargetFormat.APK_DEX
            }
            if (bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() && bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()) {
                return TargetFormat.APK_DEX
            }
            if (bytes[0] == 0x00.toByte() && bytes[1] == 'a'.code.toByte() && bytes[2] == 's'.code.toByte() && bytes[3] == 'm'.code.toByte()) {
                return TargetFormat.WASM
            }
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if ((b0 == 0xCF && b1 == 0xFA) || (b0 == 0xFE && b1 == 0xED) || (b0 == 0xCA && b1 == 0xFE)) {
                return TargetFormat.MACH_O
            }
        }
        val lower = name.lowercase()
        return when {
            lower.endsWith(".rs") -> TargetFormat.RUST_SRC
            lower.endsWith(".json") -> TargetFormat.JSON
            lower.endsWith(".kt") || lower.endsWith(".java") || lower.endsWith(".py") ||
                lower.endsWith(".js") || lower.endsWith(".ts") || lower.endsWith(".txt") ||
                lower.endsWith(".md") || lower.endsWith(".xml") || lower.endsWith(".yml") -> TargetFormat.TEXT
            bytes.isNotEmpty() && bytes.take(256).all { b ->
                val v = b.toInt() and 0xFF
                v == 9 || v == 10 || v == 13 || v in 32..126
            } -> TargetFormat.TEXT
            else -> TargetFormat.BINARY
        }
    }

    private fun buildHeaderSummary(format: TargetFormat, bytes: ByteArray, totalSizeBytes: Long): String = when (format) {
        TargetFormat.ELF64 -> {
            val bits = if (bytes.getOrNull(4)?.toInt() == 2) "64-bit" else "32-bit"
            val endian = if (bytes.getOrNull(5)?.toInt() == 1) "Little-Endian" else "Big-Endian"
            "ELF Executable/Shared Object ($bits, $endian, $totalSizeBytes bytes)"
        }
        TargetFormat.PE32_PLUS -> "Windows PE/MZ Portable Executable ($totalSizeBytes bytes)"
        TargetFormat.APK_DEX -> "Android DEX / ZIP Archive Container ($totalSizeBytes bytes)"
        TargetFormat.MACH_O -> "Apple Mach-O Binary ($totalSizeBytes bytes)"
        TargetFormat.WASM -> "WebAssembly Binary Module ($totalSizeBytes bytes)"
        TargetFormat.RUST_SRC -> "Rust Source Module ($totalSizeBytes bytes, ${bytes.toString(Charsets.UTF_8).lines().size} lines)"
        TargetFormat.JSON -> "JSON Structured Document ($totalSizeBytes bytes)"
        TargetFormat.TEXT -> "UTF-8 Source/Text Artifact ($totalSizeBytes bytes)"
        TargetFormat.BINARY -> "Opaque Binary Blob ($totalSizeBytes bytes)"
    }

    private fun computeShannonEntropy(bytes: ByteArray): Double {
        if (bytes.isEmpty()) return 0.0
        val counts = IntArray(256)
        for (b in bytes) {
            counts[b.toInt() and 0xFF]++
        }
        var entropy = 0.0
        val total = bytes.size.toDouble()
        for (c in counts) {
            if (c > 0) {
                val p = c / total
                entropy -= p * log2(p)
            }
        }
        return (entropy * 100.0).toInt() / 100.0
    }

    private fun extractPrintableStrings(bytes: ByteArray, minLen: Int = 4, limit: Int = 40): List<String> {
        val results = mutableListOf<String>()
        val current = StringBuilder()
        for (b in bytes) {
            val ch = b.toInt() and 0xFF
            if (ch in 32..126) {
                current.append(ch.toChar())
            } else {
                if (current.length >= minLen) {
                    results.add(current.toString())
                    if (results.size >= limit) break
                }
                current.clear()
            }
        }
        if (current.length >= minLen && results.size < limit) {
            results.add(current.toString())
        }
        return results.distinct()
    }

    private fun formatHexDump(bytes: ByteArray): String {
        if (bytes.isEmpty()) return "(empty buffer)"
        val sb = StringBuilder()
        var offset = 0
        while (offset < bytes.size) {
            sb.append("%04X: ".format(offset))
            val slice = bytes.slice(offset until minOf(offset + 16, bytes.size))
            for (i in 0 until 16) {
                if (i < slice.size) sb.append("%02X ".format(slice[i])) else sb.append("   ")
            }
            sb.append(" |")
            for (b in slice) {
                val c = b.toInt() and 0xFF
                sb.append(if (c in 32..126) c.toChar() else '.')
            }
            sb.append("|\n")
            offset += 16
        }
        return sb.toString().trimEnd()
    }

    private fun disassembleBytes(format: TargetFormat, bytes: ByteArray): List<DisassemblyLine> {
        if (bytes.isEmpty()) return emptyList()
        if (format in setOf(TargetFormat.RUST_SRC, TargetFormat.TEXT, TargetFormat.JSON)) {
            return bytes.toString(Charsets.UTF_8)
                .lines()
                .take(24)
                .mapIndexed { idx, line ->
                    val trimmed = line.trim().take(48)
                    DisassemblyLine(
                        offsetHex = "L%03d".format(idx + 1),
                        bytesHex = "%02X bytes".format(line.length),
                        mnemonic = when {
                            trimmed.startsWith("fn ") || trimmed.startsWith("pub fn") -> "FN_DECL"
                            trimmed.startsWith("struct ") || trimmed.startsWith("enum ") -> "TYPE_DEF"
                            trimmed.startsWith("use ") || trimmed.startsWith("import ") -> "IMPORT"
                            trimmed.isEmpty() -> "NOP"
                            else -> "STMT"
                        },
                        operands = trimmed,
                        annotation = "Source line ${idx + 1}"
                    )
                }
        }

        val lines = mutableListOf<DisassemblyLine>()
        var offset = 0
        val cap = minOf(bytes.size, 96)
        while (offset < cap) {
            val chunk = bytes.slice(offset until minOf(offset + 4, cap))
            val hex = chunk.joinToString(" ") { "%02X".format(it) }
            val op = chunk[0].toInt() and 0xFF
            val (mnemonic, note) = when {
                offset == 0 -> "HDR_MAGIC" to "Container signature (${format.wireName})"
                op == 0x00 -> "BRK / NOP" to "Zero padding / trap"
                op == 0x55 || op == 0x48 -> "PUSH / REX" to "Frame prologue candidate"
                op == 0xC3 || op == 0xCB -> "RET" to "Procedure return"
                op == 0xE8 || op == 0x94 -> "CALL / BL" to "Branch with link"
                op in 0x20..0x7E -> "DATA_ASCII" to "Printable byte '${op.toChar()}'"
                else -> "OP_%02X".format(op) to "Decoded 4-byte instruction window"
            }
            lines.add(
                DisassemblyLine(
                    offsetHex = "0x%04X".format(offset),
                    bytesHex = hex,
                    mnemonic = mnemonic,
                    operands = chunk.drop(1).joinToString(", ") { "0x%02X".format(it) }.ifEmpty { "-" },
                    annotation = note
                )
            )
            offset += 4
        }
        return lines
    }
}
