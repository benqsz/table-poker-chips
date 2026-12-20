package app.tablepokerchips.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tablepokerchips.engine.GameState
import app.tablepokerchips.engine.LegalActions
import app.tablepokerchips.ui.components.HoldButton
import app.tablepokerchips.ui.components.chips
import app.tablepokerchips.ui.components.digitsOnly
import app.tablepokerchips.ui.theme.LocalTableColors
import kotlin.math.roundToLong

/** Picking the size of a bet or raise; holding the button at the bottom makes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaiseSheet(
    state: GameState,
    legal: LegalActions,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val table = LocalTableColors.current
    val player = state.players[legal.seat]
    val min = legal.minTotal
    val max = legal.maxTotal
    // The amount as typed, in digits; the field shows it with thousands separators.
    val field = rememberTextFieldState(min.toString())
    val typed = field.text.toString().toLongOrNull()
    val valid = typed != null && typed in min..max
    val amount = typed?.coerceIn(min, max) ?: min
    val focus = LocalFocusManager.current
    // What the amount was before typing began: shown faintly while the field is empty, and kept when nothing is typed.
    var before by rememberSaveable { mutableLongStateOf(min) }

    fun pick(value: Long) {
        field.setTextAndPlaceCursorAtEnd(value.toString())
        focus.clearFocus()
    }

    // Steps of the small blind where the blinds allow it; both ends stay reachable.
    val unit = if (state.bigBlind % state.smallBlind == 0L) state.smallBlind else 1L

    fun snap(value: Long): Long = (value / unit * unit).coerceIn(min, max)

    val style = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)

    val potAfterCall = state.potTotal + (state.currentBet - player.streetBet).coerceAtLeast(0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicTextField(
                state = field,
                inputTransformation = DigitsOnly,
                outputTransformation = ThousandsSeparators,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle =
                    style.copy(
                        color =
                            if (valid ||
                                field.text.isEmpty()
                            ) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                    ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                onKeyboardAction = { focus.clearFocus() },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(vertical = 8.dp)
                        .onFocusChanged { state ->
                            // Typing starts from an empty field; leaving it with nothing valid typed brings the amount back.
                            if (state.isFocused) {
                                before = amount
                                field.clearText()
                            } else if (!valid) {
                                field.setTextAndPlaceCursorAtEnd(before.toString())
                            }
                        },
                decorator = { text ->
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                        if (field.text.isEmpty()) {
                            Text(
                                before.chips(),
                                style = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                            )
                        }
                        text()
                    }
                },
            )
            if (max > min) {
                val slider = remember { SliderState() }
                slider.value = (amount - min).toFloat() / (max - min).toFloat()
                Slider(
                    state = slider,
                    onValueChange = { fraction ->
                        pick(
                            when {
                                fraction <= 0f -> min
                                fraction >= 1f -> max
                                else -> snap(min + ((max - min) * fraction.toDouble()).roundToLong())
                            },
                        )
                    },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetButton(
                    "−",
                    onClick = { pick((amount - state.bigBlind).coerceIn(min, max)) },
                    modifier = Modifier.weight(1f),
                    enabled =
                        amount > min,
                )
                SheetButton(
                    "+",
                    onClick = { pick((amount + state.bigBlind).coerceIn(min, max)) },
                    modifier = Modifier.weight(1f),
                    enabled =
                        amount < max,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetButton("Min", onClick = { pick(min) }, modifier = Modifier.weight(1f))
                SheetButton("½ pot", onClick = { pick(snap(state.currentBet + potAfterCall / 2)) }, modifier = Modifier.weight(1f))
                SheetButton("Pot", onClick = { pick(snap(state.currentBet + potAfterCall)) }, modifier = Modifier.weight(1f))
                SheetButton("Max", onClick = { pick(max) }, modifier = Modifier.weight(1f))
            }
            HoldButton(
                label =
                    when {
                        amount == max -> "ALL-IN"
                        state.currentBet == 0L -> "BET"
                        else -> "RAISE TO"
                    },
                detail = amount.chips(),
                color = table.raise,
                contentColor = table.onRaise,
                enabled = valid,
                onConfirm = { onConfirm(amount) },
                modifier = Modifier.fillMaxWidth().height(72.dp),
            )
        }
    }
}

@Composable
private fun SheetButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 4.dp),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp),
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1)
    }
}

private val DigitsOnly =
    InputTransformation {
        val text = asCharSequence().toString()
        val digits = digitsOnly(text)
        if (digits != text) replace(0, length, digits)
    }

private val ThousandsSeparators =
    OutputTransformation {
        for (index in length - 3 downTo 1 step 3) insert(index, ",")
    }
