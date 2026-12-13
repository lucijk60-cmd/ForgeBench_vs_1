package com.example.ui

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiReconstructionProvider
import com.example.data.FirestoreRepository
import com.example.data.RenderBridgeClient
import com.example.data.RenderBuildCheckRequest
import com.example.data.RenderInspectRequest
import com.example.engine.CliAction
import com.example.engine.CliDispatcher
import com.example.engine.InspectionEngine
import com.example.inspection.EvidenceLedger
import com.example.inspection.InspectionTools
import com.example.inspection.OriginalTarget
import com.example.model.BuildCheckStatus
import com.example.model.CliLine
import com.example.model.DiagramNodeId
import com.example.model.EvidenceCategory
import com.example.model.EvidenceEntry
import com.example.model.EvidenceSeverity
import com.example.model.ProjectPhase
import com.example.model.TargetFormat
import com.example.model.TargetInspectionResult
import com.example.model.WorkbenchDestination
import com.example.model.WorkbenchSettings
import com.example.model.WorkflowSession
import com.example.reconstruction.AiProviders
import com.example.reconstruction.BuildChecks
import com.example.reconstruction.RebuildWorkflow
import com.example.workflow.ProjectStateManager
import com.example.workflow.SessionEngine
import com.example.workflow.SettingsManager
import com.example.workflow.TargetManager
import com.example.workflow.ToolRegistry
import com.example.workflow.WorkspaceManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "WorkbenchVM"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Success(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

class WorkbenchViewModel(
    private val repository: FirestoreRepository,
    private val aiProvider: AiReconstructionProvider,
    private val renderBridge: RenderBridgeClient,
    private val currentUserId: String
) : ViewModel() {

    val sessionEngine: SessionEngine = SessionEngine(
        targetManager = TargetManager(repository),
        projectState = ProjectStateManager(repository),
        workspace = WorkspaceManager(repository),
        settings = SettingsManager(repository),
        toolRegistry = ToolRegistry(),
        inspectionTools = InspectionTools(),
        evidenceLedger = EvidenceLedger(repository),
        rebuildWorkflow = RebuildWorkflow(
            aiProviders = AiProviders(aiProvider),
            buildChecks = BuildChecks()
        )
    )

    val sessionsState: StateFlow<UiState<List<WorkflowSession>>> = repository.observeSessions(currentUserId)
        .map<List<WorkflowSession>, UiState<List<WorkflowSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing sessions", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load workflow sessions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val evidenceState: StateFlow<UiState<List<EvidenceEntry>>> = repository.observeEvidence(currentUserId)
        .map<List<EvidenceEntry>, UiState<List<EvidenceEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing evidence", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load evidence ledger"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val settingsState: StateFlow<UiState<WorkbenchSettings>> = repository.observeSettings(currentUserId)
        .map<WorkbenchSettings?, UiState<WorkbenchSettings>> { loaded ->
            UiState.Success(
                loaded ?: WorkbenchSettings(
                    userId = currentUserId,
                    preferredModel = "gemini-4-hydrogen",
                    thinkingDepth = "LOW",
                    renderBackendUrl = "",
                    githubRepoSlug = "lucijk60-cmd/forgebench_vs_1",
                    autoRecordEvidence = true
                )
            )
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing settings", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load settings"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _selectedSessionId = MutableStateFlow<String?>(null)
    val selectedSessionId: StateFlow<String?> = _selectedSessionId.asStateFlow()

    private val _selectedDiagramNode = MutableStateFlow(DiagramNodeId.SESSION)
    val selectedDiagramNode: StateFlow<DiagramNodeId> = _selectedDiagramNode.asStateFlow()

    private val _currentInspection = MutableStateFlow<TargetInspectionResult?>(null)
    val currentInspection: StateFlow<TargetInspectionResult?> = _currentInspection.asStateFlow()

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    private val _cliHistory = MutableStateFlow<List<CliLine>>(
        listOf(
            CliLine(
                id = 1L,
                prompt = "forge --version",
                output = "lm ai Workflow Engine v1.0 (session.rs | deep.rs | providers.rs | testing.rs)\nType 'help' for interactive commands."
            )
        )
    )
    val cliHistory: StateFlow<List<CliLine>> = _cliHistory.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _renderStatus = MutableStateFlow<String>("Not checked")
    val renderStatus: StateFlow<String> = _renderStatus.asStateFlow()

    private var rebuildJob: Job? = null

    /**
     * Bumped whenever the active session changes. The inspection buffer and AI stream belong to a
     * single session, so a rebuild that finishes after a switch must not overwrite the new session's state.
     */
    private var sessionEpoch = 0

    private fun resetSessionScopedState() {
        sessionEpoch++
        _currentInspection.value = null
        _aiStreamState.value = AiStreamState.Idle
    }

    fun selectSession(sessionId: String) {
        if (_selectedSessionId.value != sessionId) {
            resetSessionScopedState()
        }
        _selectedSessionId.value = sessionId
    }

    fun selectDiagramNode(node: DiagramNodeId) {
        _selectedDiagramNode.value = node
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun activeSession(): WorkflowSession? {
        val list = (sessionsState.value as? UiState.Success)?.data.orEmpty()
        val chosen = _selectedSessionId.value
        return list.firstOrNull { it.id == chosen } ?: list.firstOrNull()
    }

    fun currentSettings(): WorkbenchSettings {
        return (settingsState.value as? UiState.Success)?.data ?: WorkbenchSettings(userId = currentUserId)
    }

    fun createSampleSession(presetName: String, fileName: String, content: String) {
        viewModelScope.launch {
            _selectedDiagramNode.value = DiagramNodeId.TARGET_MGMT
            val target = sessionEngine.inspectText(fileName, content)
            val inspection = target.inspection ?: return@launch
            _currentInspection.value = inspection
            persistNewSessionAndEvidence(presetName, target, inspection)
        }
    }

    fun importAndInspectFile(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _selectedDiagramNode.value = DiagramNodeId.INSPECTION_TOOLS
            try {
                // File IO + hashing must not run on the main thread.
                val target = withContext(Dispatchers.IO) {
                    sessionEngine.inspectUri(contentResolver, uri)
                }
                val inspection = target.inspection ?: return@launch
                _currentInspection.value = inspection
                val sessionName = inspection.targetName.substringBeforeLast('.').ifBlank { "Imported Target" }
                persistNewSessionAndEvidence(sessionName, target, inspection)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "File import failed", e)
                _statusBanner.value = "Failed to read file: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    private suspend fun persistNewSessionAndEvidence(
        sessionName: String,
        target: OriginalTarget,
        inspection: TargetInspectionResult
    ) {
        val result = sessionEngine.targetManager.registerTargetSession(
            userId = currentUserId,
            name = sessionName,
            target = target,
            workspaceLabel = "workspace/${inspection.targetName.lowercase().replace(' ', '_')}",
            summary = "${inspection.headerSummary} | Entropy: ${inspection.shannonEntropy} bits/byte"
        )
        result.onSuccess { newId ->
            _selectedSessionId.value = newId
            if (currentSettings().autoRecordEvidence) {
                sessionEngine.recordEvidence(
                    userId = currentUserId,
                    sessionId = newId,
                    toolModule = "verify.rs",
                    category = EvidenceCategory.FORMAT_PARSE,
                    title = "Parsed ${inspection.targetName} (${inspection.format.wireName})",
                    detail = "${inspection.headerSummary}\nMagic: ${inspection.magicHex}\nEntropy: ${inspection.shannonEntropy} bits/byte",
                    digest = inspection.sha256,
                    severity = EvidenceSeverity.PASS
                )
                sessionEngine.recordEvidence(
                    userId = currentUserId,
                    sessionId = newId,
                    toolModule = "program.rs",
                    category = EvidenceCategory.DISASSEMBLY,
                    title = "Decoded ${inspection.disassembly.size} offsets",
                    detail = inspection.disassembly.take(6).joinToString("\n") {
                        "${it.offsetHex} ${it.mnemonic} ${it.operands}"
                    },
                    digest = inspection.sha256.take(24),
                    severity = EvidenceSeverity.INFO
                )
            }
            _statusBanner.value = "Session '${sessionName}' created and synced to Firestore."
            syncRenderInspectIfConfigured(newId, inspection)
        }.onFailure { err ->
            _statusBanner.value = "Could not create session: ${err.localizedMessage ?: "Firestore error"}"
        }
    }

    fun inspectActiveTargetAgain() {
        val session = activeSession() ?: run {
            _statusBanner.value = "Create or select a session first."
            return
        }
        viewModelScope.launch {
            _selectedDiagramNode.value = DiagramNodeId.INSPECTION_TOOLS
            // The original bytes are not persisted, so without a loaded inspection there is nothing
            // authentic to re-analyze. Never fabricate a stand-in: it would be recorded as evidence
            // with a hash that doesn't match the target.
            val inspection = _currentInspection.value ?: run {
                _statusBanner.value = "Original file isn't loaded. Re-import '${session.targetName}' from the Workbench tab to inspect it again."
                return@launch
            }
            sessionEngine.projectState.transitionPhase(
                userId = currentUserId,
                sessionId = session.id,
                phase = ProjectPhase.INSPECTING,
                activeTool = "deep.rs",
                extraUpdates = mapOf(
                    "summary" to "${inspection.headerSummary} | Entropy: ${inspection.shannonEntropy} bits/byte"
                )
            )
            if (currentSettings().autoRecordEvidence) {
                sessionEngine.recordEvidence(
                    userId = currentUserId,
                    sessionId = session.id,
                    toolModule = "native.rs",
                    category = EvidenceCategory.FILE_ANALYSIS,
                    title = "Re-analyzed ${inspection.targetName}",
                    detail = "Strings extracted: ${inspection.printableStrings.size}, Entropy: ${inspection.shannonEntropy}",
                    digest = inspection.sha256,
                    severity = EvidenceSeverity.INFO
                )
            }
            syncRenderInspectIfConfigured(session.id, inspection)
        }
    }

    private suspend fun syncRenderInspectIfConfigured(sessionId: String, inspection: TargetInspectionResult) {
        val url = currentSettings().renderBackendUrl
        if (url.isBlank()) return
        val res = renderBridge.dispatchInspect(
            url,
            RenderInspectRequest(
                sessionId = sessionId,
                targetName = inspection.targetName,
                targetFormat = inspection.format.wireName,
                targetSha256 = inspection.sha256,
                targetSizeBytes = inspection.sizeBytes,
                magicHex = inspection.magicHex,
                shannonEntropy = inspection.shannonEntropy
            )
        )
        res.onSuccess { resp ->
            _renderStatus.value = "Worker ${resp.workerId}: ${resp.report}"
            sessionEngine.recordEvidence(
                userId = currentUserId,
                sessionId = sessionId,
                toolModule = "render_worker",
                category = EvidenceCategory.RENDER_SYNC,
                title = "Render Worker Verified ${inspection.targetName}",
                detail = resp.report,
                digest = resp.verifiedDigest.ifBlank { inspection.sha256 },
                severity = EvidenceSeverity.PASS
            )
        }.onFailure { err ->
            _renderStatus.value = "Render sync failed: ${err.localizedMessage}"
        }
    }

    fun runAiReconstruction(changeRequest: String) {
        val session = activeSession() ?: run {
            _statusBanner.value = "Create or select a session before running AI rebuild."
            return
        }
        if (changeRequest.isBlank()) {
            _statusBanner.value = "Enter a change request or reconstruction prompt."
            return
        }
        rebuildJob?.cancel()
        val epoch = sessionEpoch
        rebuildJob = viewModelScope.launch {
            _selectedDiagramNode.value = DiagramNodeId.REBUILD_WORKFLOW
            _aiStreamState.value = AiStreamState.Loading
            sessionEngine.projectState.transitionPhase(
                userId = currentUserId,
                sessionId = session.id,
                phase = ProjectPhase.RECONSTRUCTING,
                activeTool = "providers.rs"
            )
            val preferFastLite = currentSettings().preferredModel == "gemini-3.5-flash-lite"
            try {
                var latestCode = ""
                val original = OriginalTarget(
                    name = session.targetName,
                    format = session.parsedFormat,
                    sizeBytes = session.targetSizeBytes,
                    sha256 = session.targetSha256,
                    inspection = _currentInspection.value
                )
                sessionEngine.coordinateRebuild(
                    session = session,
                    original = original,
                    changeRequest = changeRequest,
                    preferFastLite = preferFastLite
                ).collect { chunked ->
                    latestCode = chunked
                    if (epoch == sessionEpoch) _aiStreamState.value = AiStreamState.Streaming(chunked)
                }

                if (epoch == sessionEpoch) _aiStreamState.value = AiStreamState.Success(latestCode)
                sessionEngine.workspace.saveReconstructedArtifact(
                    userId = currentUserId,
                    sessionId = session.id,
                    code = latestCode,
                    summary = "AI reconstruction complete (${latestCode.lines().size} lines)"
                )
                if (currentSettings().autoRecordEvidence) {
                    sessionEngine.recordEvidence(
                        userId = currentUserId,
                        sessionId = session.id,
                        toolModule = "providers.rs",
                        category = EvidenceCategory.AI_REBUILD,
                        title = "AI Rebuild: ${changeRequest.take(60)}",
                        detail = latestCode.take(2000),
                        digest = session.targetSha256.take(24),
                        severity = EvidenceSeverity.PASS
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI rebuild timed out", e)
                if (epoch == sessionEpoch) {
                    _aiStreamState.value = AiStreamState.Error("AI reconstruction timed out. Please try again.")
                }
                // Don't leave the session stuck in RECONSTRUCTING in Firestore.
                sessionEngine.projectState.transitionPhase(
                    userId = currentUserId,
                    sessionId = session.id,
                    phase = ProjectPhase.FAILED,
                    activeTool = "mod.rs"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI rebuild failed", e)
                if (epoch == sessionEpoch) {
                    _aiStreamState.value = AiStreamState.Error(e.localizedMessage ?: "AI reconstruction failed.")
                }
                sessionEngine.projectState.transitionPhase(
                    userId = currentUserId,
                    sessionId = session.id,
                    phase = ProjectPhase.FAILED,
                    activeTool = "mod.rs"
                )
            }
        }
    }

    fun runBuildChecks() {
        val session = activeSession() ?: run {
            _statusBanner.value = "Select a session first."
            return
        }
        val code = when (val ai = _aiStreamState.value) {
            is AiStreamState.Success -> ai.text
            is AiStreamState.Streaming -> ai.text
            else -> session.reconstructedCode
        }
        viewModelScope.launch {
            _selectedDiagramNode.value = DiagramNodeId.BUILD_CHECKS
            val original = OriginalTarget(
                name = session.targetName,
                format = session.parsedFormat,
                sizeBytes = session.targetSizeBytes,
                sha256 = session.targetSha256,
                inspection = _currentInspection.value
            )
            val (localStatus, localReport) = sessionEngine.runBuildChecks(original, code)

            var finalReport = localReport
            var finalStatus = localStatus

            if (code.isNotBlank()) {
                try {
                    val preferFastLite = currentSettings().preferredModel == "gemini-3.5-flash-lite"
                    val aiAudit = sessionEngine.rebuildWorkflow.aiProviders.auditBuild(session, code, preferFastLite)
                    finalReport = buildString {
                        appendLine(localReport)
                        appendLine("5. AI Parity Audit (${aiAudit.verdict}, ${aiAudit.confidenceScore}% confidence): ${aiAudit.paritySummary}")
                        aiAudit.findings.take(4).forEach { f -> appendLine("   • $f") }
                    }.trim()
                    if (aiAudit.verdict == "FAILED" && localStatus == BuildCheckStatus.PASSED) {
                        finalStatus = BuildCheckStatus.FAILED
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "AI build audit skipped/failed, keeping local checks", e)
                    finalReport = "$localReport\n5. AI Parity Audit note: ${e.localizedMessage ?: "Skipped"}"
                }
            }

            val renderUrl = currentSettings().renderBackendUrl
            if (renderUrl.isNotBlank() && code.isNotBlank()) {
                renderBridge.dispatchBuildCheck(
                    renderUrl,
                    RenderBuildCheckRequest(
                        sessionId = session.id,
                        targetName = session.targetName,
                        targetSha256 = session.targetSha256,
                        reconstructedCode = code.take(16000)
                    )
                ).onSuccess { resp ->
                    finalReport += "\n6. Render Worker Check: ${if (resp.passed) "PASS" else "FAIL"} (${resp.parityScore}% parity) — ${resp.summary}"
                    _renderStatus.value = "Build check synced via Render (${resp.parityScore}%)"
                }.onFailure { err ->
                    finalReport += "\n6. Render Worker Check: Unavailable (${err.localizedMessage})"
                }
            }

            val nextPhase = if (finalStatus == BuildCheckStatus.PASSED) ProjectPhase.VERIFIED else ProjectPhase.FAILED
            sessionEngine.projectState.transitionPhase(
                userId = currentUserId,
                sessionId = session.id,
                phase = nextPhase,
                activeTool = "testing.rs",
                extraUpdates = mapOf(
                    "buildCheckStatus" to finalStatus.wireName,
                    "buildCheckReport" to finalReport.take(4000)
                )
            )
            if (currentSettings().autoRecordEvidence) {
                sessionEngine.recordEvidence(
                    userId = currentUserId,
                    sessionId = session.id,
                    toolModule = "testing.rs",
                    category = EvidenceCategory.BUILD_CHECK,
                    title = "Build Check: ${finalStatus.label}",
                    detail = finalReport,
                    digest = session.targetSha256.take(24),
                    severity = if (finalStatus == BuildCheckStatus.PASSED) EvidenceSeverity.PASS else EvidenceSeverity.FAIL
                )
            }
            _statusBanner.value = "Build check finished: ${finalStatus.label}"
        }
    }

    fun executeCliCommand(
        rawCommand: String,
        onNavigate: (WorkbenchDestination) -> Unit
    ) {
        val evidenceCount = (evidenceState.value as? UiState.Success)?.data?.size ?: 0
        val action = CliDispatcher.dispatch(rawCommand, activeSession(), _currentInspection.value, evidenceCount)
        when (action) {
            is CliAction.Output -> appendCli(rawCommand, action.text, action.isError)
            CliAction.RunInspect -> {
                appendCli(rawCommand, "Dispatching deep.rs + verify.rs + native.rs...")
                inspectActiveTargetAgain()
            }
            CliAction.RunBuildCheck -> {
                appendCli(rawCommand, "Dispatching testing.rs build verification...")
                runBuildChecks()
            }
            is CliAction.RunRebuild -> {
                appendCli(rawCommand, "Dispatching mod.rs -> providers.rs: \"${action.instruction}\"")
                runAiReconstruction(action.instruction)
                onNavigate(WorkbenchDestination.REBUILD)
            }
            CliAction.PingRender -> {
                appendCli(rawCommand, "Pinging Render backend bridge...")
                pingRenderBackend()
            }
        }
    }

    private fun appendCli(prompt: String, output: String, isError: Boolean = false) {
        _cliHistory.update { current ->
            // CliLine.id is the LazyColumn key; two commands in the same millisecond would crash it.
            val id = maxOf(System.currentTimeMillis(), (current.lastOrNull()?.id ?: 0L) + 1L)
            (current + CliLine(id, prompt, output, isError)).takeLast(40)
        }
    }

    fun pingRenderBackend() {
        val url = currentSettings().renderBackendUrl
        if (url.isBlank()) {
            _renderStatus.value = "No Render URL configured"
            _statusBanner.value = "Enter your Render.com HTTPS URL in Settings first."
            return
        }
        viewModelScope.launch {
            _renderStatus.value = "Connecting..."
            renderBridge.ping(url)
                .onSuccess { health ->
                    _renderStatus.value = "Online (${health.service}, uptime ${health.uptimeSeconds.toInt()}s)"
                    _statusBanner.value = "Connected to Render backend: ${health.service}"
                }
                .onFailure { err ->
                    _renderStatus.value = "Offline / Error: ${err.localizedMessage ?: "Unreachable"}"
                    _statusBanner.value = "Render ping failed: ${err.localizedMessage}"
                }
        }
    }

    fun saveSettings(
        preferredModel: String,
        thinkingDepth: String,
        renderBackendUrl: String,
        githubRepoSlug: String,
        autoRecordEvidence: Boolean
    ) {
        viewModelScope.launch {
            _selectedDiagramNode.value = DiagramNodeId.SETTINGS
            sessionEngine.settings.save(
                userId = currentUserId,
                preferredModel = preferredModel,
                thinkingDepth = thinkingDepth,
                renderBackendUrl = renderBackendUrl,
                githubRepoSlug = githubRepoSlug,
                autoRecordEvidence = autoRecordEvidence
            ).onSuccess {
                _statusBanner.value = "Settings saved to Firestore."
            }.onFailure { err ->
                _statusBanner.value = "Failed to save settings: ${err.localizedMessage}"
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(currentUserId, sessionId).onSuccess {
                val wasActive = _selectedSessionId.value == sessionId
                if (wasActive) {
                    _selectedSessionId.value = null
                }
                // Deleting the active session (or the implicit first one when nothing is selected)
                // changes which session is active, so its inspection/AI state no longer applies.
                if (wasActive || _selectedSessionId.value == null) {
                    resetSessionScopedState()
                }
                _statusBanner.value = "Session deleted."
            }
        }
    }

    fun deleteEvidence(entryId: String) {
        viewModelScope.launch {
            repository.deleteEvidence(currentUserId, entryId)
        }
    }
}
