package com.killteamtimer.ui.leaderboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.killteamtimer.stats.GameRecord
import com.killteamtimer.stats.Leaderboard
import com.killteamtimer.stats.PlayerStats
import com.killteamtimer.ui.components.Segmented
import com.killteamtimer.ui.components.formatTime
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private enum class Tab(val label: String) { PLAYERS("Players"), TEAMS("Teams"), HISTORY("History") }

private enum class PlayerSort(val label: String) { WINS("Wins"), WIN_RATE("Win %"), TIME("Slowest") }

@Composable
fun LeaderboardScreen(records: List<GameRecord>, onDelete: (String) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.PLAYERS) }
    var sort by rememberSaveable { mutableStateOf(PlayerSort.WINS) }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Leaderboard", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("Back") }
        }
        Segmented(Tab.entries.map { it to it.label }, tab, { tab = it })

        if (records.isEmpty()) {
            Text(
                "No games recorded yet. When a game ends, the host picks the winner and teams on the end screen.",
                color = MaterialTheme.colorScheme.secondary,
            )
            return@Column
        }

        when (tab) {
            Tab.PLAYERS -> {
                Segmented(PlayerSort.entries.map { it to it.label }, sort, { sort = it })
                val players = Leaderboard.players(records).let { list ->
                    when (sort) {
                        PlayerSort.WINS -> list
                        PlayerSort.WIN_RATE -> list.sortedWith(compareByDescending<PlayerStats> { it.winRate }.thenByDescending { it.games })
                        PlayerSort.TIME -> list.sortedByDescending { it.averageTimeMs }
                    }
                }
                StatsTable(
                    headers = listOf("Player", "W-L-D", "Win %", "Avg time"),
                    rows = players.map { listOf(it.name, "${it.wins}-${it.losses}-${it.draws}", percent(it.winRate), formatTime(it.averageTimeMs)) },
                )
                Text(
                    "Avg time is each player's total clock time per game.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Tab.TEAMS -> {
                val teams = Leaderboard.teams(records)
                if (teams.isEmpty()) {
                    Text("No teams recorded yet.", color = MaterialTheme.colorScheme.secondary)
                } else {
                    StatsTable(
                        headers = listOf("Team", "Games", "Win %", "Avg time"),
                        rows = teams.map { listOf(it.name, "${it.games}", percent(it.winRate), formatTime(it.averageTimeMs)) },
                    )
                }
            }

            Tab.HISTORY -> History(records, onDelete)
        }
    }
}

private fun percent(rate: Double) = "${(rate * 100).roundToInt()}%"

/** First column takes the spare width; the rest are fixed and right-aligned. */
@Composable
private fun StatsTable(headers: List<String>, rows: List<List<String>>) {
    LazyColumn {
        item {
            TableRow(headers, bold = true)
            HorizontalDivider()
        }
        items(rows) { row ->
            TableRow(row, bold = false)
            HorizontalDivider()
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, bold: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { i, cell ->
            val weight = if (i == 0) Modifier.weight(1f) else Modifier.padding(start = 12.dp).width(72.dp)
            Text(
                cell,
                weight,
                fontWeight = if (bold) FontWeight.Bold else null,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun History(records: List<GameRecord>, onDelete: (String) -> Unit) {
    var confirm by remember { mutableStateOf<GameRecord?>(null) }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(records.sortedByDescending { it.playedAt }, key = { it.id }) { record ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            dateFormat.format(Date(record.playedAt)),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        TextButton(onClick = { confirm = record }) { Text("Delete") }
                    }
                    Text(
                        record.winner?.let { "${it.name} won" } ?: "Draw",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    record.players.forEachIndexed { i, p ->
                        Row {
                            Text(
                                (if (record.winnerIndex == i) "★ " else "   ") + p.name + (p.teamName?.let { " · $it" } ?: ""),
                                Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(formatTime(p.timeMs))
                        }
                    }
                }
            }
        }
    }
    confirm?.let { record ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Delete this game?") },
            text = { Text("It will no longer count towards the leaderboard.") },
            confirmButton = { TextButton(onClick = { onDelete(record.id); confirm = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}
