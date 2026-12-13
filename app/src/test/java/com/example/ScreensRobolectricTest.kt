package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.engine.InspectionEngine
import com.example.model.CliLine
import com.example.model.DiagramNodeId
import com.example.model.EvidenceCategory
import com.example.model.EvidenceEntry
import com.example.model.EvidenceSeverity
import com.example.model.WorkbenchSettings
import com.example.model.WorkflowSession
import com.example.ui.AiStreamState
import com.example.ui.UiState
import com.example.ui.screens.CliAndLedgerTabScreen
import com.example.ui.screens.InspectTabScreen
import com.example.ui.screens.RebuildTabScreen
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.WorkbenchTabScreen
import com.example.ui.theme.ForgeBenchTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScreensRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleSession = WorkflowSession(
        id = "sess-1",
        userId = "user-1",
        name = "Sample Session",
        targetName = "session.rs",
        targetFormat = "RUST_SRC",
        targetSha256 = "abcdef1234567890",
        targetSizeBytes = 128L,
        projectPhase = "INSPECTING",
        reconstructedCode = "fn main() {}",
        buildCheckStatus = "PASSED",
        buildCheckReport = "All checks passed"
    )

    @Test
    fun workbenchScreen_andDiagram_renderCleanly() {
        composeRule.setContent {
            ForgeBenchTheme {
                WorkbenchTabScreen(
                    sessionsState = UiState.Success(listOf(sampleSession)),
                    activeSession = sampleSession,
                    selectedNode = DiagramNodeId.SESSION,
                    onSelectNode = {},
                    onSelectSession = {},
                    onDeleteSession = {},
                    onImportFile = {},
                    onCreatePresetSession = { _, _, _ -> },
                    onNavigate = {}
                )
            }
        }
        composeRule.onNodeWithTag("import_target_button").assertIsDisplayed()
        composeRule.onNodeWithTag("load_rust_preset_button").assertIsDisplayed()
        composeRule.onNodeWithText("Architecture Diagram (Tap any node)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun inspectScreen_rendersCleanly() {
        val inspection = InspectionEngine.inspectTextTarget("session.rs", "fn main() {}")
        composeRule.setContent {
            ForgeBenchTheme {
                InspectTabScreen(
                    activeSession = sampleSession,
                    inspection = inspection,
                    onReInspect = {}
                )
            }
        }
        composeRule.onNodeWithTag("run_inspect_button").assertIsDisplayed()
    }

    @Test
    fun rebuildScreen_rendersCleanly() {
        composeRule.setContent {
            ForgeBenchTheme {
                RebuildTabScreen(
                    activeSession = sampleSession,
                    aiStreamState = AiStreamState.Idle,
                    onRunRebuild = {},
                    onRunBuildChecks = {}
                )
            }
        }
        composeRule.onNodeWithTag("run_ai_rebuild_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun cliAndLedgerScreen_rendersCleanly() {
        val entry = EvidenceEntry(
            id = "ev-1",
            userId = "user-1",
            sessionId = "sess-1",
            toolModule = "verify.rs",
            category = EvidenceCategory.FORMAT_PARSE.wireName,
            title = "Parsed session.rs",
            detail = "Header ok",
            digest = "abcdef",
            severity = EvidenceSeverity.PASS.wireName
        )
        composeRule.setContent {
            ForgeBenchTheme {
                CliAndLedgerTabScreen(
                    cliHistory = listOf(CliLine(1L, "status", "ok")),
                    evidenceState = UiState.Success(listOf(entry)),
                    onExecuteCli = {},
                    onDeleteEvidence = {}
                )
            }
        }
        composeRule.onNodeWithTag("cli_command_input").assertIsDisplayed()
        composeRule.onNodeWithText("CLI (main.rs)").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_rendersCleanly() {
        composeRule.setContent {
            ForgeBenchTheme {
                SettingsTabScreen(
                    userEmail = "dev@example.com",
                    settingsState = UiState.Success(WorkbenchSettings(userId = "user-1")),
                    renderStatus = "Not checked",
                    onSaveSettings = { _, _, _, _, _ -> },
                    onPingRender = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.onNodeWithTag("save_settings_button").performScrollTo().assertIsDisplayed()
    }
}
