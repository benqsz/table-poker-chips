package app.tablepokerchips.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tablepokerchips.engine.BlindLevel
import app.tablepokerchips.engine.BlindMode
import app.tablepokerchips.engine.Engine
import app.tablepokerchips.engine.GameConfig
import app.tablepokerchips.ui.components.Avatar
import app.tablepokerchips.ui.components.MAX_AMOUNT
import app.tablepokerchips.ui.components.MAX_NAME_LENGTH
import app.tablepokerchips.ui.components.NumberField
import app.tablepokerchips.ui.components.ScreenHeader
import app.tablepokerchips.ui.components.defaultName
import app.tablepokerchips.ui.components.stateListSaver
import app.tablepokerchips.ui.components.takeGraphemes
import kotlin.math.min

/** One level of the blind structure as typed: small and big blind. */
private data class LevelInput(
    val small: String,
    val big: String,
) {
    val smallValue: Long get() = small.toLongOrNull() ?: 0
    val bigValue: Long get() = big.toLongOrNull() ?: 0
    val valid: Boolean get() = smallValue >= 1 && bigValue >= smallValue

    /** The next level: both blinds doubled, up to the largest amount that can be typed. */
    fun doubled(): LevelInput = LevelInput(min(smallValue * 2, MAX_AMOUNT).toString(), min(bigValue * 2, MAX_AMOUNT).toString())

    companion object {
        /** Keeps the levels as typed through the screen being recreated, two texts per level. */
        val ListSaver =
            listSaver<SnapshotStateList<LevelInput>, String>(
                save = { levels -> levels.flatMap { listOf(it.small, it.big) } },
                restore = { texts -> texts.chunked(2) { (small, big) -> LevelInput(small, big) }.toMutableStateList() },
            )
    }
}

private const val MAX_LEVELS = 30

@Composable
fun SetupScreen(
    savedGames: Int,
    maxSavedGames: Int,
    onStart: (GameConfig, List<String>) -> Unit,
    onBack: () -> Unit,
) {
    // Seats in the order the players sit, clockwise. An empty name becomes "Player N".
    val names = rememberSaveable(saver = stateListSaver()) { mutableStateListOf("", "", "", "") }
    var chips by rememberSaveable { mutableStateOf("1000") }
    var blindMode by rememberSaveable { mutableStateOf(BlindMode.OFF) }
    var blindEvery by rememberSaveable { mutableStateOf("10") }
    val levels = rememberSaveable(saver = LevelInput.ListSaver) { mutableStateListOf(LevelInput("5", "10")) }

    val chipsValue = chips.toLongOrNull() ?: 0
    val everyValue = blindEvery.toIntOrNull() ?: 0
    // With fixed blinds only the first level is played.
    val used = if (blindMode == BlindMode.OFF) levels.take(1) else levels
    val problem =
        when {
            chipsValue < 1 -> "Enter the starting chips."
            used.any { !it.valid } -> "Each big blind must be at least its small blind."
            chipsValue < used.first().bigValue -> "Starting chips must cover the big blind."
            blindMode != BlindMode.OFF && everyValue < 1 -> "Enter how often the blinds go up."
            else -> null
        }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "New game", onBack = onBack)

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle("Players (${names.size})")
            names.forEachIndexed { seat, name ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Avatar(seat = seat, name = name)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { names[seat] = it.takeGraphemes(MAX_NAME_LENGTH) },
                        placeholder = { Text(defaultName(seat)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).padding(start = 6.dp),
                    )
                    TextButton(
                        onClick = { names.add(seat - 1, names.removeAt(seat)) },
                        enabled = seat > 0,
                        modifier = Modifier.width(44.dp),
                    ) { Text("▲") }
                    TextButton(
                        onClick = { names.removeAt(seat) },
                        enabled = names.size > Engine.MIN_PLAYERS,
                        modifier = Modifier.width(44.dp),
                    ) { Text("✕") }
                }
            }
            OutlinedButton(
                onClick = { names.add("") },
                enabled = names.size < Engine.MAX_PLAYERS,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Add player") }

            SectionTitle("Starting chips")
            NumberField(
                value = chips,
                onValueChange = { chips = it },
                label = "Chips per player",
                isError = chipsValue < 1,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle("Blinds")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = blindMode == BlindMode.OFF, onClick = { blindMode = BlindMode.OFF }, label = { Text("Fixed") })
                FilterChip(
                    selected = blindMode == BlindMode.HANDS,
                    onClick = {
                        blindMode = BlindMode.HANDS
                        if (levels.size == 1) repeat(4) { levels.add(levels.last().doubled()) }
                    },
                    label = { Text("Up by hands") },
                )
                FilterChip(
                    selected = blindMode == BlindMode.MINUTES,
                    onClick = {
                        blindMode = BlindMode.MINUTES
                        if (levels.size == 1) repeat(4) { levels.add(levels.last().doubled()) }
                    },
                    label = { Text("Up by time") },
                )
            }
            if (blindMode != BlindMode.OFF) {
                NumberField(
                    value = blindEvery,
                    onValueChange = { blindEvery = it.take(3) },
                    label = if (blindMode == BlindMode.HANDS) "Next level every … hands" else "Next level every … minutes",
                    isError = everyValue < 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            used.forEachIndexed { index, level ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (blindMode != BlindMode.OFF) {
                        Text(
                            "${index + 1}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(24.dp),
                        )
                    }
                    NumberField(
                        value = level.small,
                        onValueChange = { levels[index] = level.copy(small = it) },
                        label = "Small blind",
                        isError = level.smallValue < 1,
                        modifier = Modifier.weight(1f),
                    )
                    NumberField(
                        value = level.big,
                        onValueChange = { levels[index] = level.copy(big = it) },
                        label = "Big blind",
                        isError = level.bigValue < level.smallValue,
                        modifier = Modifier.weight(1f),
                    )
                    if (blindMode != BlindMode.OFF) {
                        TextButton(
                            onClick = { levels.removeAt(index) },
                            enabled = levels.size > 1,
                            modifier = Modifier.width(44.dp),
                        ) { Text("✕") }
                    }
                }
            }
            if (blindMode != BlindMode.OFF) {
                OutlinedButton(
                    onClick = { levels.add(levels.last().doubled()) },
                    enabled = levels.size < MAX_LEVELS,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add level") }
            }

            if (savedGames >= maxSavedGames) {
                Text(
                    "The oldest saved game will be replaced.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (problem != null) {
                Text(problem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Button(
                enabled = problem == null,
                onClick = {
                    val first = used.first()
                    onStart(
                        GameConfig(
                            startingChips = chipsValue,
                            smallBlind = first.smallValue,
                            bigBlind = first.bigValue,
                            blindMode = blindMode,
                            blindEvery = everyValue.coerceAtLeast(1),
                            laterLevels = used.drop(1).map { BlindLevel(it.smallValue, it.bigValue) },
                        ),
                        names.mapIndexed { seat, name -> name.trim().ifEmpty { defaultName(seat) } },
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Start game", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
}
