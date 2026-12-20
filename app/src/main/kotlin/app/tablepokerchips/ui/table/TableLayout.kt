package app.tablepokerchips.ui.table

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.tablepokerchips.ui.theme.LocalTableColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A card table seen from above: a stadium-shaped felt with the seats spread evenly around its
 * edge, clockwise from the bottom, and room in the middle for the board and the pot.
 */
@Composable
fun PokerTableLayout(
    seats: Int,
    seatSize: DpSize,
    modifier: Modifier = Modifier,
    center: @Composable () -> Unit = {},
    bet: @Composable (seat: Int) -> Unit = {},
    seat: @Composable (seat: Int) -> Unit,
) {
    val colors = LocalTableColors.current
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val seatWidth = with(density) { seatSize.width.toPx() }
        val seatHeight = with(density) { seatSize.height.toPx() }
        // The felt leaves half a seat of room on every side, so that seats on its edge stay on screen.
        val felt = Felt(left = seatWidth / 2, top = seatHeight / 2, width = width - seatWidth, height = height - seatHeight)
        val rimWidth = with(density) { 10.dp.toPx() }
        val betGap = with(density) { 22.dp.toPx() }

        Canvas(Modifier.fillMaxSize()) {
            val radius = CornerRadius(felt.radius, felt.radius)
            drawRoundRect(colors.rim, Offset(felt.left, felt.top), Size(felt.width, felt.height), radius)
            drawRoundRect(
                colors.felt,
                Offset(felt.left + rimWidth, felt.top + rimWidth),
                Size(felt.width - 2 * rimWidth, felt.height - 2 * rimWidth),
                CornerRadius(felt.radius - rimWidth, felt.radius - rimWidth),
            )
            // The betting line, a third of the way in.
            val inset = min(felt.width, felt.height) * 0.2f
            drawRoundRect(
                colors.feltLine,
                Offset(felt.left + inset, felt.top + inset),
                Size(felt.width - 2 * inset, felt.height - 2 * inset),
                CornerRadius(felt.radius - inset, felt.radius - inset),
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        val centerX = felt.left + felt.width / 2
        val centerY = felt.top + felt.height / 2
        Box(Modifier.centeredAt(centerX, centerY).widthIn(max = with(density) { (felt.width * 0.62f).toDp() })) { center() }

        repeat(seats) { index ->
            val point = felt.pointAt(felt.perimeter * index / seats)
            // Bets lie on the felt between the seat and the middle of the table.
            val dx = centerX - point.x
            val dy = centerY - point.y
            val length = hypot(dx, dy).coerceAtLeast(1f)
            val reach = abs(dx / length) * seatWidth / 2 + abs(dy / length) * seatHeight / 2 + betGap
            Box(Modifier.centeredAt(point.x + dx / length * reach, point.y + dy / length * reach)) { bet(index) }
            Box(Modifier.centeredAt(point.x, point.y).size(seatSize)) { seat(index) }
        }
    }
}

/** Places the content with its centre at ([x], [y]) of the parent, whatever its size. */
private fun Modifier.centeredAt(
    x: Float,
    y: Float,
): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(placeable.width, placeable.height) {
            placeable.place((x - placeable.width / 2f).roundToInt(), (y - placeable.height / 2f).roundToInt())
        }
    }

/** A rectangle with fully rounded short ends, and a way to walk round its edge. */
private class Felt(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val radius = min(width, height) / 2
    private val straightX = width - 2 * radius
    private val straightY = height - 2 * radius
    private val quarter = (PI * radius / 2).toFloat()
    val perimeter = 2 * straightX + 2 * straightY + 4 * quarter

    /** The point [distance] along the edge, starting at the bottom middle and going clockwise on screen. */
    fun pointAt(distance: Float): Offset {
        val cxLeft = left + radius
        val cxRight = left + width - radius
        val cyTop = top + radius
        val cyBottom = top + height - radius
        var d = distance.mod(perimeter)

        fun arc(
            cx: Float,
            cy: Float,
            fromDegrees: Double,
            walked: Float,
        ): Offset {
            val angle = Math.toRadians(fromDegrees) + walked / radius
            return Offset(cx + radius * cos(angle).toFloat(), cy + radius * sin(angle).toFloat())
        }

        // Each segment in turn: when the distance ends inside it, that is the point.
        if (d <= straightX / 2) return Offset(left + width / 2 - d, top + height)
        d -= straightX / 2
        if (d <= quarter) return arc(cxLeft, cyBottom, 90.0, d)
        d -= quarter
        if (d <= straightY) return Offset(left, cyBottom - d)
        d -= straightY
        if (d <= quarter) return arc(cxLeft, cyTop, 180.0, d)
        d -= quarter
        if (d <= straightX) return Offset(cxLeft + d, top)
        d -= straightX
        if (d <= quarter) return arc(cxRight, cyTop, 270.0, d)
        d -= quarter
        if (d <= straightY) return Offset(left + width, cyTop + d)
        d -= straightY
        if (d <= quarter) return arc(cxRight, cyBottom, 0.0, d)
        d -= quarter
        return Offset(cxRight - d, top + height)
    }
}
