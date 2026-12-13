package com.example.workflow

import android.content.ContentResolver
import android.net.Uri
import com.example.data.FirestoreRepository
import com.example.engine.InspectionEngine
import com.example.inspection.EvidenceLedger
import com.example.inspection.InspectionTools
import com.example.inspection.OriginalTarget
import com.example.model.BuildCheckStatus
import com.example.model.EvidenceCategory
import com.example.model.EvidenceSeverity
import com.example.model.ProjectPhase
import com.example.model.TargetFormat
import com.example.model.ToolDescriptor
import com.example.model.WorkflowSession
import com.example.reconstruction.RebuildWorkflow
import kotlinx.coroutines.flow.Flow

/**
 * Target management (target.rs)
 */
class TargetManager(private val repository: FirestoreRepository) {
    suspend fun registerTargetSession(
        userId: String,
        name: String,
        target: OriginalTarget,
        workspaceLabel: String,
        summary: String
    ): Result<String> = repository.createSession(
        userId = userId,
        name = name,
        targetName = target.name,
        targetFormat = target.format,
        targetSha256 = target.sha256,
        targetSizeBytes = target.sizeBytes,
        workspaceLabel = workspaceLabel,
        summary = summary
    )
}

/**
 * Project state (project.rs)
 */
class ProjectStateManager(private val repository: FirestoreRepository) {
    suspend fun transitionPhase(
        userId: String,
        sessionId: String,
        phase: ProjectPhase,
        activeTool: String,
        extraUpdates: Map<String, Any> = emptyMap()
    ): Result<Unit> {
        val updates = extraUpdates.toMutableMap().apply {
            put("projectPhase", phase.wireName)
            put("activeTool", activeTool)
        }
        return repository.updateSession(userId, sessionId, updates)
    }
}

/**
 * Workspace (workspace.rs)
 */
class WorkspaceManager(private val repository: FirestoreRepository) {
    suspend fun saveReconstructedArtifact(
        userId: String,
        sessionId: String,
        code: String,
        summary: String
    ): Result<Unit> = repository.updateSession(
        userId = userId,
        sessionId = sessionId,
        updates = mapOf(
            "projectPhase" to ProjectPhase.CHECKING.wireName,
            "activeTool" to "mod.rs",
            "reconstructedCode" to code.take(32000),
            "summary" to summary.take(2000)
        )
    )
}

/**
 * Settings (settings.rs)
 */
class SettingsManager(private val repository: FirestoreRepository) {
    suspend fun save(
        userId: String,
        preferredModel: String,
        thinkingDepth: String,
        renderBackendUrl: String,
        githubRepoSlug: String,
        autoRecordEvidence: Boolean
    ): Result<Unit> = repository.saveSettings(
        userId = userId,
        preferredModel = preferredModel,
        thinkingDepth = thinkingDepth,
        renderBackendUrl = renderBackendUrl,
        githubRepoSlug = githubRepoSlug,
        autoRecordEvidence = autoRecordEvidence
    )
}

/**
 * Tool registry (tool.rs)
 */
class ToolRegistry {
    val registeredTools: List<ToolDescriptor> = InspectionEngine.toolRegistry
}

/**
 * Session (session.rs) — central Workflow Engine orchestrator driven by Workbench UI and CLI.
 */
class SessionEngine(
    val targetManager: TargetManager,
    val projectState: ProjectStateManager,
    val workspace: WorkspaceManager,
    val settings: SettingsManager,
    val toolRegistry: ToolRegistry,
    val inspectionTools: InspectionTools,
    val evidenceLedger: EvidenceLedger,
    val rebuildWorkflow: RebuildWorkflow
) {
    fun inspectUri(contentResolver: ContentResolver, uri: Uri): OriginalTarget =
        inspectionTools.inspectUri(contentResolver, uri)

    fun inspectText(name: String, content: String): OriginalTarget =
        inspectionTools.inspectText(name, content)

    fun coordinateRebuild(
        session: WorkflowSession,
        original: OriginalTarget?,
        changeRequest: String,
        preferFastLite: Boolean
    ): Flow<String> = rebuildWorkflow.executeRebuild(
        session = session,
        inspection = original?.inspection,
        changeRequest = changeRequest,
        preferFastLite = preferFastLite
    )

    fun runBuildChecks(
        original: OriginalTarget?,
        reconstructedCode: String
    ): Pair<BuildCheckStatus, String> =
        rebuildWorkflow.buildChecks.compareWithOriginal(original, reconstructedCode)

    suspend fun recordEvidence(
        userId: String,
        sessionId: String,
        toolModule: String,
        category: EvidenceCategory,
        title: String,
        detail: String,
        digest: String,
        severity: EvidenceSeverity
    ): Result<Unit> = evidenceLedger.record(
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
