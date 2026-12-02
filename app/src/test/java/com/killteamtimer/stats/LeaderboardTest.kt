package com.killteamtimer.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LeaderboardTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun p(name: String, team: String?, minutes: Long) =
        RecordedPlayer(name, team, team?.uppercase(), minutes * 60_000)

    private val games = listOf(
        GameRecord("1", 1_000, listOf(p("Alice", "kommandos", 50), p("Bob", "legionaries", 70)), winnerIndex = 0),
        GameRecord("2", 2_000, listOf(p("alice ", "kommandos", 40), p("Bob", "pathfinders", 80)), winnerIndex = 1),
        GameRecord("3", 3_000, listOf(p("Alice", "kommandos", 60), p("Carl", null, 30)), winnerIndex = null),
        GameRecord("4", 4_000, listOf(p("Alice", "kommandos", 30), p("Bob", "legionaries", 90)), winnerIndex = 0),
    )

    @Test
    fun playersMergeNamesIgnoringCaseAndSpaces() {
        val alice = Leaderboard.players(games).first { it.name == "Alice" }
        assertEquals(4, alice.games)
        assertEquals(2, alice.wins)
        assertEquals(1, alice.draws)
        assertEquals(1, alice.losses)
        assertEquals(0.5, alice.winRate, 1e-9)
        assertEquals(45 * 60_000L, alice.averageTimeMs)
    }

    @Test
    fun playersSortedByWinsThenWinRate() {
        val names = Leaderboard.players(games).map { it.name }
        assertEquals(listOf("Alice", "Bob", "Carl"), names)
    }

    @Test
    fun teamsCountOnlyPlayersWithATeam() {
        val teams = Leaderboard.teams(games).associateBy { it.teamId }
        assertEquals(setOf("kommandos", "legionaries", "pathfinders"), teams.keys)
        assertEquals(4, teams.getValue("kommandos").games)
        assertEquals(2, teams.getValue("kommandos").wins)
        assertEquals(0, teams.getValue("legionaries").wins)
        assertEquals(1.0, teams.getValue("pathfinders").winRate, 1e-9)
        assertEquals("PATHFINDERS", teams.getValue("pathfinders").name)
    }

    @Test
    fun teamsSortedByWinRate() {
        assertEquals(listOf("pathfinders", "kommandos", "legionaries"), Leaderboard.teams(games).map { it.teamId })
    }

    @Test
    fun lastTeamIsMostRecent() {
        assertEquals("legionaries", Leaderboard.lastTeamOf(games, "BOB"))
        assertNull(Leaderboard.lastTeamOf(games, "Carl"))
        assertNull(Leaderboard.lastTeamOf(games, "Nobody"))
    }

    @Test
    fun storeRoundTripsAndToleratesMissingFile() {
        val store = LeaderboardStore(tmp.root.resolve("sub/leaderboard.json"))
        assertEquals(emptyList<GameRecord>(), store.load())
        store.save(games)
        assertEquals(games, store.load())
    }
}
