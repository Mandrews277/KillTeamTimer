package com.killteamtimer

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.killteamtimer.rules.RulesData
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Plays a one-phone game end to end on a device: start, end, record the winner and a team, then
 * check the leaderboard. Runs with `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class LeaderboardFlowTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launchWithEmptyLeaderboard() {
        File(context.filesDir, "leaderboard.json").delete()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun cleanUp() {
        scenario.close()
        File(context.filesDir, "leaderboard.json").delete()
    }

    @Test
    fun recordedGameShowsOnLeaderboard() {
        val team = RulesData.load(context).teams.first().name

        // Start a two-player game on one phone and end it from the menu.
        compose.onNodeWithText("One phone (2–4 players)").performClick()
        compose.onNodeWithText("Start").performScrollTo().performClick()
        compose.onAllNodesWithText("I go first").onFirst().performClick()
        compose.onNodeWithText("☰").performClick()
        compose.onNodeWithText("End game").performClick()

        // Record result: Player 1 wins, playing the first team in the rules data.
        compose.onNodeWithText("Record result").performScrollTo()
        compose.onNode(hasText("Player 1") and hasClickAction()).performScrollTo().performClick()
        compose.onAllNodesWithText("Choose team").onFirst().performScrollTo().performClick()
        compose.onNode(hasText(team) and hasClickAction()).performClick()
        compose.onNodeWithText("Save result").performScrollTo().performClick()
        compose.onNodeWithText("Saved to the leaderboard.").assertExists()

        // Leaderboard reflects it.
        compose.onNodeWithText("Back to home").performScrollTo().performClick()
        compose.onNodeWithText("Leaderboard").performClick()
        compose.onNodeWithText("1-0-0").assertExists() // Player 1
        compose.onNodeWithText("0-1-0").assertExists() // Player 2
        compose.onNodeWithText("Teams").performClick()
        compose.onNodeWithText(team).assertExists()
        compose.onNodeWithText("100%").assertExists()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Player 1 won").assertExists()
    }
}
