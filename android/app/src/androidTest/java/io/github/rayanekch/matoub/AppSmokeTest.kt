package io.github.rayanekch.matoub

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun shellShowsLogoAndBottomTabs() {
        rule.onNodeWithContentDescription("Logo Matoub Lounès", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Accueil").assertIsDisplayed()
        rule.onNodeWithText("Recherche").assertIsDisplayed()
        rule.onNodeWithText("Index").assertIsDisplayed()
        rule.onNodeWithText("Bibliothèque").assertIsDisplayed()
    }

    @Test
    fun searchTabOpensOnTheSearchScreen() {
        rule.onNodeWithText("Recherche").performClick()
        // The bundled library parses on a background thread on cold start, so wait
        // for the search screen to replace the loading spinner.
        rule.waitUntil(timeoutMillis = 45_000) {
            rule.onAllNodesWithText("Recherchez un titre", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Recherchez un titre", substring = true).assertIsDisplayed()
        // The bottom tab stays selected after switching.
        rule.onNodeWithText("Accueil").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Accueil").assertCountEquals(1)
    }
}
