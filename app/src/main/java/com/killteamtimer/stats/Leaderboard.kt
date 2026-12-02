package com.killteamtimer.stats

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** One player's part in a recorded game. [teamId] is a [com.killteamtimer.rules.Team] id, if chosen. */
@Serializable
data class RecordedPlayer(
    val name: String,
    val teamId: String? = null,
    /** Team name at the time, so the history still reads right if the rules data renames or drops it. */
    val teamName: String? = null,
    val timeMs: Long,
)

/** A finished game as entered on the host's end screen. */
@Serializable
data class GameRecord(
    val id: String,
    /** Wall-clock time the result was saved, epoch ms. */
    val playedAt: Long,
    val players: List<RecordedPlayer>,
    /** Index into [players] of the overall winner; null for a draw. */
    val winnerIndex: Int?,
) {
    val winner: RecordedPlayer? get() = winnerIndex?.let { players.getOrNull(it) }
}

data class PlayerStats(
    val name: String,
    val games: Int,
    val wins: Int,
    val draws: Int,
    val totalTimeMs: Long,
) {
    val losses: Int get() = games - wins - draws
    val winRate: Double get() = if (games == 0) 0.0 else wins.toDouble() / games
    val averageTimeMs: Long get() = if (games == 0) 0 else totalTimeMs / games
}

data class TeamStats(
    val teamId: String,
    val name: String,
    val games: Int,
    val wins: Int,
    val totalTimeMs: Long,
) {
    val winRate: Double get() = if (games == 0) 0.0 else wins.toDouble() / games
    val averageTimeMs: Long get() = if (games == 0) 0 else totalTimeMs / games
}

object Leaderboard {

    /** Players are the same person when their names match, ignoring case and surrounding spaces. */
    fun playerKey(name: String): String = name.trim().lowercase()

    /** Per-player totals, most wins first, then best win rate. Shown under each name's latest spelling. */
    fun players(records: List<GameRecord>): List<PlayerStats> {
        val byKey = linkedMapOf<String, PlayerStats>()
        records.sortedByDescending { it.playedAt }.forEach { record ->
            record.players.forEachIndexed { i, p ->
                val key = playerKey(p.name)
                val s = byKey[key] ?: PlayerStats(p.name.trim(), 0, 0, 0, 0)
                byKey[key] = s.copy(
                    games = s.games + 1,
                    wins = s.wins + if (record.winnerIndex == i) 1 else 0,
                    draws = s.draws + if (record.winnerIndex == null) 1 else 0,
                    totalTimeMs = s.totalTimeMs + p.timeMs,
                )
            }
        }
        return byKey.values.sortedWith(
            compareByDescending<PlayerStats> { it.wins }.thenByDescending { it.winRate }.thenBy { it.name.lowercase() },
        )
    }

    /** Per-team totals for players who had a team chosen, best win rate first, then most games. */
    fun teams(records: List<GameRecord>): List<TeamStats> {
        val byId = linkedMapOf<String, TeamStats>()
        records.sortedByDescending { it.playedAt }.forEach { record ->
            record.players.forEachIndexed { i, p ->
                val id = p.teamId ?: return@forEachIndexed
                val s = byId[id] ?: TeamStats(id, p.teamName ?: id, 0, 0, 0)
                byId[id] = s.copy(
                    games = s.games + 1,
                    wins = s.wins + if (record.winnerIndex == i) 1 else 0,
                    totalTimeMs = s.totalTimeMs + p.timeMs,
                )
            }
        }
        return byId.values.sortedWith(
            compareByDescending<TeamStats> { it.winRate }.thenByDescending { it.games }.thenBy { it.name.lowercase() },
        )
    }

    /** The team [name] used in their most recent recorded game, to prefill the next result. */
    fun lastTeamOf(records: List<GameRecord>, name: String): String? {
        val key = playerKey(name)
        return records.sortedByDescending { it.playedAt }
            .firstNotNullOfOrNull { r -> r.players.firstOrNull { playerKey(it.name) == key && it.teamId != null }?.teamId }
    }
}

/** Recorded games, kept as JSON in one file on this phone. */
class LeaderboardStore(private val file: File) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    @Serializable
    private data class Saved(val version: Int = 1, val games: List<GameRecord> = emptyList())

    /** Saved games, or none if the file is missing or unreadable. */
    fun load(): List<GameRecord> =
        runCatching { json.decodeFromString<Saved>(file.readText()).games }.getOrDefault(emptyList())

    /** Writes to a temporary file first so a crash mid-write can't lose the existing results. */
    fun save(games: List<GameRecord>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(Saved.serializer(), Saved(games = games)))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}
