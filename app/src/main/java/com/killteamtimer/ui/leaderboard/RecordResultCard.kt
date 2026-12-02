package com.killteamtimer.ui.leaderboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.killteamtimer.engine.GameState
import com.killteamtimer.rules.RulesData
import com.killteamtimer.stats.GameRecord
import com.killteamtimer.stats.RecordedPlayer
import com.killteamtimer.ui.components.ColorDot
import com.killteamtimer.ui.components.formatTime
import com.killteamtimer.ui.rules.TeamPicker
import java.util.UUID

/** Draw is offered alongside the players as the winner choice. */
private const val DRAW = -1

/**
 * Host's form on the end screen: pick the overall winner and each player's kill team, then save
 * the result with everyone's final times. [suggestedTeam] is shown until the host picks another, so
 * a team a player chooses on their own phone after the game ends still shows up. Choices are kept
 * per [session], not per [game] state, which can still change.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordResultCard(
    game: GameState,
    session: Any,
    saved: Boolean,
    suggestedTeam: (playerId: Int, name: String) -> String?,
    onSave: (GameRecord) -> Unit,
) {
    val data = RulesData.load(LocalContext.current)
    var winner by remember(session) { mutableStateOf<Int?>(null) }
    /** Teams the host picked here, by player id; they win over [suggestedTeam]. */
    val picked = remember(session) { mutableStateMapOf<Int, String>() }
    var picking by remember(session) { mutableStateOf<Int?>(null) }
    val teams = game.players.map { picked[it.id] ?: suggestedTeam(it.id, it.name) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Record result", style = MaterialTheme.typography.titleMedium)
            if (saved) {
                Text("Saved to the leaderboard.", color = MaterialTheme.colorScheme.primary)
                return@Column
            }

            Text("Who won?", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                game.players.forEachIndexed { i, p ->
                    FilterChip(
                        selected = winner == i,
                        onClick = { winner = i },
                        label = { Text(p.name) },
                        leadingIcon = { ColorDot(p.colorIndex) },
                    )
                }
                FilterChip(selected = winner == DRAW, onClick = { winner = DRAW }, label = { Text("Draw") })
            }

            Text("Kill teams", style = MaterialTheme.typography.bodyMedium)
            game.players.forEachIndexed { i, p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorDot(p.colorIndex)
                    Spacer(Modifier.width(8.dp))
                    Text(p.name, Modifier.weight(0.4f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    OutlinedButton(onClick = { picking = i }, Modifier.weight(0.6f)) {
                        Text(data.team(teams[i])?.name ?: "Choose team", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            val chosen = winner
            Button(
                onClick = {
                    val players = game.players.mapIndexed { i, p ->
                        RecordedPlayer(p.name, teams[i], data.team(teams[i])?.name, p.accumulatedMs)
                    }
                    onSave(
                        GameRecord(
                            id = UUID.randomUUID().toString(),
                            playedAt = System.currentTimeMillis(),
                            players = players,
                            winnerIndex = chosen?.takeIf { it != DRAW },
                        ),
                    )
                },
                enabled = chosen != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (chosen == null) "Pick a winner to save" else "Save result")
            }
            Text(
                "Times: " + game.players.joinToString(" · ") { "${it.name} ${formatTime(it.accumulatedMs)}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }

    picking?.let { i ->
        TeamPicker(
            data,
            onPick = { picked[game.players[i].id] = it; picking = null },
            onDismiss = { picking = null },
            title = "${game.players[i].name}'s kill team",
        )
    }
}
