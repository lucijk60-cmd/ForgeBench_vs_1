package com.example.reconstruction

import com.example.data.AiReconstructionProvider
import com.example.data.StructuredBuildAudit
import com.example.engine.InspectionEngine
import com.example.inspection.OriginalTarget
import com.example.model.BuildCheckStatus
import com.example.model.TargetInspectionResult
import com.example.model.WorkflowSession
import kotlinx.coroutines.flow.Flow

/**
 * Coding agent — receives directions from RebuildWorkflow and calls from AiProviders.
 */
class CodingAgent(
    private val provider: AiReconstructionProvider
) {
    fun synthesize(
        session: WorkflowSession,
        inspection: TargetInspectionResult?,
        changeRequest: String,
        preferFastLite: Boolean
    ): Flow<String> = provider.streamReconstruction(
        session = session,
        inspection = inspection,
        changeRequest = changeRequest,
        preferFastLite = preferFastLite
    )
}

/**
 * AI providers (providers.rs) — routes model calls through Firebase AI Logic (Gemini).
 */
class AiProviders(
    private val provider: AiReconstructionProvider
) {
    val codingAgent: CodingAgent = CodingAgent(provider)

    suspend fun auditBuild(
        session: WorkflowSession,
        reconstructedCode: String,
        preferFastLite: Boolean
    ): StructuredBuildAudit = provider.runStructuredBuildAudit(
        session = session,
        reconstructedCode = reconstructedCode,
        preferFastLite = preferFastLite
    )
}

/**
 * Build checks (testing.rs) — compares reconstructed output against OriginalTarget.
 */
class BuildChecks {
    fun compareWithOriginal(
        original: OriginalTarget?,
        reconstructedCode: String
    ): Pair<BuildCheckStatus, String> =
        InspectionEngine.runBuildCheck(original?.inspection, reconstructedCode)
}

/**
 * Rebuild workflow (mod.rs) — coordinates CodingAgent, AiProviders, and BuildChecks.
 */
class RebuildWorkflow(
    val aiProviders: AiProviders,
    val buildChecks: BuildChecks = BuildChecks()
) {
    fun executeRebuild(
        session: WorkflowSession,
        inspection: TargetInspectionResult?,
        changeRequest: String,
        preferFastLite: Boolean
    ): Flow<String> = aiProviders.codingAgent.synthesize(
        session = session,
        inspection = inspection,
        changeRequest = changeRequest,
        preferFastLite = preferFastLite
    )
}
