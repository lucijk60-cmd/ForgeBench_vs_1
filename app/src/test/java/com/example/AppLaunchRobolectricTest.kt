package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import com.example.model.DiagramNodeId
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
@Config(sdk = [35])
class AppLaunchRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_launchesWithoutCrash() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }
}
