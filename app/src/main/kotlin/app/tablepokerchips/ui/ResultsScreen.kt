package app.tablepokerchips.ui

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tablepokerchips.data.SavedGame
import app.tablepokerchips.export.ResultsExport
import app.tablepokerchips.ui.components.Avatar
import app.tablepokerchips.ui.components.ScreenHeader
import app.tablepokerchips.ui.components.chips
import app.tablepokerchips.ui.theme.LocalTableColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun ResultsScreen(
    game: SavedGame,
    onBack: () -> Unit,
    onResume: () -> Unit,
) {
    val context = LocalContext.current
    val table = LocalTableColors.current
    val players = ResultsExport.standings(game.state)
    val scope = rememberCoroutineScope()
    var drawing by remember { mutableStateOf(false) }

    fun shareImage() {
        drawing = true
        scope.launch {
            val uri =
                try {
                    withContext(Dispatchers.IO) { ResultsExport.writeImage(context, game) }
                } catch (failure: IOException) {
                    Log.w("ResultsScreen", "Writing the picture failed", failure)
                    null
                }
            drawing = false
            if (uri != null) {
                ResultsExport.shareImage(context, game, uri)
            } else {
                Toast.makeText(context, "Could not save the picture", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Results", onBack = onBack)

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                ResultsExport.summary(game),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            players.forEachIndexed { index, player ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (index ==
                                    0
                                ) {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                            ).padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        "${index + 1}.",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(28.dp),
                    )
                    Avatar(seat = player.id, name = player.name)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            player.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull("paid ${player.boughtIn.chips()}", ResultsExport.extraBuyIns(player)).joinToString(" \u2022 "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(player.stack.chips(), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text(
                            ResultsExport.net(player),
                            fontWeight = FontWeight.SemiBold,
                            color =
                                when {
                                    player.net > 0 -> table.gain
                                    player.net < 0 -> table.loss
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }
                }
            }
            ResultsExport.potNote(game.state)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }

        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = ::shareImage, enabled = !drawing, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text("Share as image")
                }
                Button(onClick = { ResultsExport.shareText(context, game) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Text("Share as text")
                }
            }
            if (game.finished) {
                OutlinedButton(onClick = onResume, modifier = Modifier.fillMaxWidth()) { Text("Resume this game") }
            }
        }
    }
}
