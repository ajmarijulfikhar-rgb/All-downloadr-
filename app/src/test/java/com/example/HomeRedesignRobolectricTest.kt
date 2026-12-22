package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.ui.AnalyzerUiState
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.AjmeriDownloaderTheme
import com.example.ui.theme.AppThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeRedesignRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `minimal white home screen displays only four tabs yellow title and search bar`() {
        composeTestRule.setContent {
            AjmeriDownloaderTheme(themeMode = AppThemeMode.LIGHT) {
                HomeScreen(
                    urlInput = "",
                    analyzerState = AnalyzerUiState.Idle,
                    authState = com.example.data.AuthUiState.SignedOut,
                    onUrlChange = {},
                    onClearUrl = {},
                    onDismissPreview = {},
                    onAnalyzeClick = {},
                    onBatchQueueClick = {},
                    onDownloadAnalyzed = { _, _ -> },
                    onAddAnalyzedToQueue = { _, _ -> },
                    onOpenDownloads = {},
                    onOpenAssistant = {},
                    onSignInClick = {},
                    onSignOutClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Four exact top tabs + small top-right AI logo icon
        composeTestRule.onNodeWithText("खोजें").assertIsDisplayed()
        composeTestRule.onNodeWithText("YouTube").assertIsDisplayed()
        composeTestRule.onNodeWithText("संगीत").assertIsDisplayed()
        composeTestRule.onNodeWithText("और").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_ai_logo_button").assertIsDisplayed()

        // Centered brand title & single search bar
        composeTestRule.onNodeWithText("AJMERI DOWNLOADER").assertIsDisplayed()
        composeTestRule.onNodeWithText("Paste link here").assertIsDisplayed()
        composeTestRule.onNodeWithTag("main_search_bar_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analyze_link_button").assertIsDisplayed()

        // Confirm removed clutter does NOT exist on Home screen
        composeTestRule.onNodeWithText("Sample MP4").assertDoesNotExist()
        composeTestRule.onNodeWithText("Recent Downloads").assertDoesNotExist()
        composeTestRule.onNodeWithText("View Queue").assertDoesNotExist()
        composeTestRule.onNodeWithText("VERSION 10.0.0").assertDoesNotExist()
    }
}
