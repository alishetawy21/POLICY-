package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.engine.SearchOutcome
import com.example.ui.PolicySearchScreen
import com.example.ui.PolicySearchViewModel
import com.example.ui.theme.PolicySearchTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `read app name string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Policy Search AI", appName)
  }

  @Test
  fun `search screen displays header and shows no-evidence message when no policies uploaded`() {
    val viewModel = PolicySearchViewModel()
    composeTestRule.setContent {
      PolicySearchTheme {
        PolicySearchScreen(viewModel = viewModel)
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("POLICY SEARCH AI").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_query_input").performTextInput("central line care")
    composeTestRule.onNodeWithTag("search_policies_button").performClick()

    composeTestRule.waitUntil(timeoutMillis = 5000) {
      viewModel.uiState.value.searchOutcome is SearchOutcome.NoEvidence
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("search_results_list")
      .performScrollToNode(hasTestTag("no_evidence_card"))
    composeTestRule.onNodeWithTag("no_evidence_card").assertIsDisplayed()
    composeTestRule
      .onNodeWithText(
        "No supporting evidence was found in the uploaded policies. Please consult the original policy or the responsible department."
      )
      .assertIsDisplayed()
  }
}
