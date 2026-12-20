package app.tablepokerchips.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tablepokerchips.data.SavedGame
import app.tablepokerchips.export.ResultsExport
import app.tablepokerchips.ui.components.ConfirmDialog

@Composable
fun HomeScreen(
    games: List<SavedGame>,
    onNewGame: () -> Unit,
    onResume: (SavedGame) -> Unit,
    onResults: (SavedGame) -> Unit,
    onDelete: (SavedGame) -> Unit,
    onAbout: () -> Unit,
) {
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        SavedGames(
            games = games,
            onNewGame = onNewGame,
            onResume = onResume,
            onResults = onResults,
            onDelete = { deletingId = it.id },
            modifier = Modifier.weight(1f),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        ) {
            Text("Made by $AUTHOR", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onAbout) { Text("About") }
        }
    }

    games.firstOrNull { it.id == deletingId }?.let { game ->
        ConfirmDialog(
            title = "Delete this game?",
            text = ResultsExport.summary(game),
            confirmLabel = "Delete",
            onConfirm = { onDelete(game) },
            onDismiss = { deletingId = null },
        )
    }
}

@Composable
private fun SavedGames(
    games: List<SavedGame>,
    onNewGame: () -> Unit,
    onResume: (SavedGame) -> Unit,
    onResults: (SavedGame) -> Unit,
    onDelete: (SavedGame) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Table Poker Chips", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("New game", fontWeight = FontWeight.Bold)
        }

        if (games.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Saved games", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        games.forEach { game ->
            SavedGameCard(
                game = game,
                onResume = { onResume(game) },
                onResults = { onResults(game) },
                onDelete = { onDelete(game) },
            )
        }
    }
}

@Composable
private fun SavedGameCard(
    game: SavedGame,
    onResume: () -> Unit,
    onResults: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                game.state.players.joinToString(", ") { it.name },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ResultsExport.summary(game),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Button(onClick = onResults, contentPadding = PaddingValues(horizontal = 18.dp), modifier = Modifier.height(36.dp)) {
                    Text("Results")
                }
                FilledTonalButton(
                    onClick = onResume,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text("Resume")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete, modifier = Modifier.height(36.dp)) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
