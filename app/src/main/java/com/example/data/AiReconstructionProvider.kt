package com.example.data

import android.util.Log
import com.example.model.TargetInspectionResult
import com.example.model.WorkflowSession
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiProvider"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class StructuredBuildAudit(
    val verdict: String,
    val confidenceScore: Int,
    val findings: List<String>,
    val paritySummary: String
)

class AiReconstructionProvider {

    private val systemPrompt = content {
        text(
            "You are the ForgeBench Coding Agent and Rebuild Workflow engine (providers.rs + mod.rs). " +
                "Given binary/source inspection evidence (format headers, SHA-256, entropy, strings, disassembly) " +
                "and a user change or reconstruction request, produce clean, well-structured, authentic code " +
                "and concise technical rationale. Never invent fake hardware readings."
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val auditSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(listOf("PASSED", "FAILED"), "Overall build verification verdict"),
            "confidenceScore" to Schema.integer("Confidence percentage 0 to 100"),
            "paritySummary" to Schema.string("Concise comparison between reconstructed output and original target"),
            "findings" to Schema.array(
                items = Schema.string(),
                description = "List of concrete structural, safety, or parity findings"
            )
        )
    )

    private fun createAuditModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = auditSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryAuditModel by lazy {
        createAuditModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackAuditModel by lazy {
        createAuditModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        preferFastLite: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): T {
        if (preferFastLite) {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamReconstruction(
        session: WorkflowSession,
        inspection: TargetInspectionResult?,
        changeRequest: String,
        preferFastLite: Boolean
    ): Flow<String> = flow {
        val evidenceContext = buildString {
            appendLine("Target: ${session.targetName} (${session.targetFormat})")
            appendLine("SHA-256: ${session.targetSha256}")
            appendLine("Size: ${session.targetSizeBytes} bytes")
            if (inspection != null) {
                appendLine("Header: ${inspection.headerSummary}")
                appendLine("Magic: ${inspection.magicHex}")
                appendLine("Entropy: ${inspection.shannonEntropy} bits/byte")
                if (inspection.printableStrings.isNotEmpty()) {
                    appendLine("Extracted strings: ${inspection.printableStrings.take(16).joinToString(", ")}")
                }
                if (inspection.disassembly.isNotEmpty()) {
                    appendLine("Disassembly preview:")
                    inspection.disassembly.take(10).forEach { line ->
                        appendLine("  ${line.offsetHex} ${line.mnemonic} ${line.operands} // ${line.annotation}")
                    }
                }
                if (inspection.rawExcerpt.isNotBlank()) {
                    appendLine("Source/Text excerpt:\n${inspection.rawExcerpt.take(1800)}")
                }
            }
            if (session.reconstructedCode.isNotBlank()) {
                appendLine("Current workspace draft:\n${session.reconstructedCode.take(1800)}")
            }
        }

        val prompt = """
            Rebuild Workflow Request (mod.rs -> providers.rs -> Coding Agent):
            User request: $changeRequest

            Inspection & Evidence Context:
            $evidenceContext

            Return clean, modular reconstructed source code or patch implementation matching the target's structure and the user's request.
        """.trimIndent()

        val accumulated = StringBuilder()
        runWithFallback(primaryTextModel, fallbackTextModel, preferFastLite) { model ->
            accumulated.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("AI provider returned an empty response.")
        }
    }

    suspend fun runStructuredBuildAudit(
        session: WorkflowSession,
        reconstructedCode: String,
        preferFastLite: Boolean
    ): StructuredBuildAudit {
        val prompt = """
            Compare the reconstructed workspace code against the original target metadata and verify structural completeness.
            Original target: ${session.targetName} (${session.targetFormat}, ${session.targetSizeBytes} bytes, sha256=${session.targetSha256.take(16)})
            Reconstructed code excerpt:
            ${reconstructedCode.take(3000)}
        """.trimIndent()

        val jsonString = runWithFallback(primaryAuditModel, fallbackAuditModel, preferFastLite) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Build audit returned empty JSON.")
        }
        val json = JSONObject(jsonString)
        val verdict = json.optString("verdict", "PASSED")
        val score = json.optInt("confidenceScore", 80).coerceIn(0, 100)
        val summary = json.optString("paritySummary", "Structural parity evaluated.")
        val arr = json.optJSONArray("findings")
        val findings = if (arr != null) {
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } else emptyList()

        return StructuredBuildAudit(
            verdict = verdict,
            confidenceScore = score,
            findings = findings,
            paritySummary = summary
        )
    }
}
