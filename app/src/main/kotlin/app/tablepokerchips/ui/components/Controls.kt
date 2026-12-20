package app.tablepokerchips.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tablepokerchips.engine.formatChips
import app.tablepokerchips.ui.theme.SeatColors
import java.text.BreakIterator

/** The largest amount that can be typed: nine digits, so that sums of chips never overflow. */
const val MAX_AMOUNT = 999_999_999L

fun Long.chips(): String = formatChips(this)

fun digitsOnly(text: String): String = text.filter { it.isDigit() }.take(MAX_AMOUNT.toString().length)

const val MAX_NAME_LENGTH = 16

/** The first [count] characters as a reader sees them, so that an emoji or an accented letter is never cut in half. */
fun String.takeGraphemes(count: Int): String {
    val characters = BreakIterator.getCharacterInstance().also { it.setText(this) }
    var end = 0
    repeat(count) {
        val next = characters.next()
        if (next == BreakIterator.DONE) return this
        end = next
    }
    return substring(0, end)
}

/** Keeps a list picked or typed on screen through the activity being recreated. */
fun <T : Any> stateListSaver(): Saver<SnapshotStateList<T>, Any> = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })

/** Text without font padding, so that it sits in the true middle of a button. */
val CenteredText =
    TextStyle(
        textAlign = TextAlign.Center,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both),
    )

/**
 * A disc in the seat's colour: the first two letters of the player's name, or the seat
 * number for a player without a name of their own ("Player 10" shows 10).
 */
@Composable
fun Avatar(
    seat: Int,
    name: String,
    modifier: Modifier = Modifier,
) {
    val trimmed = name.trim()
    val label =
        when {
            trimmed.isEmpty() || trimmed == defaultName(seat) -> "${seat + 1}"
            else -> trimmed.takeGraphemes(2).replaceFirstChar { it.uppercase() }
        }
    Box(
        modifier = modifier.size(38.dp).clip(CircleShape).background(SeatColors[seat % SeatColors.size]),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, style = CenteredText.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
    }
}

fun defaultName(seat: Int): String = "Player ${seat + 1}"

@Composable
private fun BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconCircle(description = "Back", onClick = onClick, modifier = modifier) { color, stroke ->
        val mid = size.height / 2
        val tip = Offset(size.width * 0.1f, mid)
        drawLine(color, Offset(size.width * 0.9f, mid), tip, stroke, StrokeCap.Round)
        drawLine(color, tip, Offset(size.width * 0.45f, size.height * 0.15f), stroke, StrokeCap.Round)
        drawLine(color, tip, Offset(size.width * 0.45f, size.height * 0.85f), stroke, StrokeCap.Round)
    }
}

/** The top of a screen that is left by going back: the back button and the screen's title. */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        BackButton(onClick = onBack)
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
fun MenuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconCircle(description = "Menu", onClick = onClick, modifier = modifier) { color, stroke ->
        listOf(0.2f, 0.5f, 0.8f).forEach { y ->
            drawLine(color, Offset(size.width * 0.1f, size.height * y), Offset(size.width * 0.9f, size.height * y), stroke, StrokeCap.Round)
        }
    }
}

/** A round button with a small line drawing on it. */
@Composable
private fun IconCircle(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: DrawScope.(color: Color, stroke: Float) -> Unit,
) {
    val color = MaterialTheme.colorScheme.onSurface
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = onClick)
                .semantics { contentDescription = description },
    ) {
        Canvas(Modifier.size(20.dp)) { icon(color, 2.5.dp.toPx()) }
    }
}

@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(digitsOnly(it)) },
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = {
                onConfirm()
                onDismiss()
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
