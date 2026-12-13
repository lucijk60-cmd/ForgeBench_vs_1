package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertTrue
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
        val hasSignIn = composeRule
            .onAllNodesWithTag("google_sign_in_button")
            .fetchSemanticsNodes()
            .isNotEmpty()
        val hasMissingFirebaseNotice = composeRule
            .onAllNodesWithTag("firebase_not_initialized_card")
            .fetchSemanticsNodes()
            .isNotEmpty()

        assertTrue(
            "Expected either AuthScreen or Firebase configuration notice on launch",
            hasSignIn || hasMissingFirebaseNotice
        )

        if (hasSignIn) {
            composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        } else {
            composeRule.onNodeWithTag("firebase_not_initialized_card").assertIsDisplayed()
        }
    }
}
