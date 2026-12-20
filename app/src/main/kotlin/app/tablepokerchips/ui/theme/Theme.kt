package app.tablepokerchips.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The colours of the table itself, beyond what Material has names for. */
data class TableColors(
    val fold: Color,
    val onFold: Color,
    val call: Color,
    val onCall: Color,
    val check: Color,
    val onCheck: Color,
    val raise: Color,
    val onRaise: Color,
    val felt: Color,
    /** The line painted on the felt, and the pot's background. */
    val feltLine: Color,
    val onFelt: Color,
    val rim: Color,
    val seat: Color,
    val onSeat: Color,
    /** The border of the seat whose turn it is, and of chosen winners. */
    val highlight: Color,
    val betChip: Color,
    val neutralBadge: Color,
    val onNeutralBadge: Color,
    val gain: Color,
    val loss: Color,
)

val LocalTableColors = staticCompositionLocalOf<TableColors> { error("No table colours provided") }

/** One per seat, so that a player is found by colour as well as by name. */
val SeatColors =
    listOf(
        Color(0xFFE5484D),
        Color(0xFF3E8EDE),
        Color(0xFFF2A93B),
        Color(0xFF30A46C),
        Color(0xFF8E4EC6),
        Color(0xFFE4588F),
        Color(0xFF12A594),
        Color(0xFFD9722B),
        Color(0xFF5B6FD6),
        Color(0xFF8D8D8D),
    )

private val Scheme =
    darkColorScheme(
        primary = Color(0xFF6FDBA8),
        onPrimary = Color(0xFF003824),
        primaryContainer = Color(0xFF005236),
        onPrimaryContainer = Color(0xFF8CF8C3),
        secondary = Color(0xFFB3CCBE),
        onSecondary = Color(0xFF1F352A),
        secondaryContainer = Color(0xFF2A3A33),
        onSecondaryContainer = Color(0xFFCFE9D9),
        tertiary = Color(0xFFFFD24A),
        onTertiary = Color(0xFF3D2F00),
        background = Color(0xFF0A0C0D),
        onBackground = Color(0xFFE6E9E7),
        surface = Color(0xFF0A0C0D),
        onSurface = Color(0xFFE6E9E7),
        surfaceVariant = Color(0xFF2B3230),
        onSurfaceVariant = Color(0xFFB4BDB8),
        surfaceContainerLowest = Color(0xFF070809),
        surfaceContainerLow = Color(0xFF131718),
        surfaceContainer = Color(0xFF1A1F21),
        surfaceContainerHigh = Color(0xFF22282A),
        surfaceContainerHighest = Color(0xFF2B3234),
        outline = Color(0xFF7D8783),
        outlineVariant = Color(0xFF353D3A),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
    )

private val Table =
    TableColors(
        fold = Color(0xFFD64545),
        onFold = Color(0xFFFFFFFF),
        call = Color(0xFF2F80ED),
        onCall = Color(0xFFFFFFFF),
        check = Color(0xFF2E9E5B),
        onCheck = Color(0xFFFFFFFF),
        raise = Color(0xFFF2A900),
        onRaise = Color(0xFF2B1D00),
        felt = Color(0xFF1C6B45),
        feltLine = Color(0xFF14573A),
        onFelt = Color(0xFFEAF7EF),
        rim = Color(0xFF4A2E1F),
        seat = Color(0xFF1D2326),
        onSeat = Color(0xFFFFFFFF),
        highlight = Color(0xFFFFD24A),
        betChip = Color(0xFFE5484D),
        neutralBadge = Color(0xFF3A4346),
        onNeutralBadge = Color(0xFFE6E9E7),
        gain = Color(0xFF7BE0A6),
        loss = Color(0xFFFF9A91),
    )

@Composable
fun PokerTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTableColors provides Table) {
        MaterialTheme(colorScheme = Scheme, content = content)
    }
}
