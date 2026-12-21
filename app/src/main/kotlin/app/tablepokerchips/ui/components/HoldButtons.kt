package app.tablepokerchips.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Long enough that a stray touch does nothing. */
private const val HOLD_MILLIS = 600

private const val DISABLED_ALPHA = 0.3f

/**
 * The hold is a safeguard, not decoration, so it takes [HOLD_MILLIS] even when the phone shortens
 * or turns off animations, which would otherwise end it at once.
 */
private object RealTime : MotionDurationScale {
    override val scaleFactor = 1f
}

/**
 * Acts when the content is let go after being held for [HOLD_MILLIS]; [progress] runs from 0 to 1
 * meanwhile. Letting go early, or sliding the finger off, cancels.
 */
@Composable
private fun Modifier.holdToConfirm(
    progress: Animatable<Float, AnimationVector1D>,
    enabled: Boolean,
    description: String,
    onConfirm: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val confirm by rememberUpdatedState(onConfirm)
    return semantics(mergeDescendants = true) {
        role = Role.Button
        contentDescription = "$description, hold to confirm"
        if (enabled) {
            onLongClick {
                confirm()
                true
            }
        }
    }.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        detectTapGestures(
            onPress = {
                val hold =
                    scope.launch(RealTime) {
                        progress.snapTo(0f)
                        progress.animateTo(1f, tween(HOLD_MILLIS, easing = LinearEasing))
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                // False when the finger slid off the button.
                val released = tryAwaitRelease()
                hold.cancel()
                val charged = progress.value >= 1f
                progress.snapTo(0f)
                if (released && charged) confirm()
            },
        )
    }
}

@Composable
fun HoldButton(
    label: String,
    color: Color,
    contentColor: Color,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
) {
    val progress = remember { Animatable(0f) }
    Box(
        modifier =
            modifier
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clip(RoundedCornerShape(18.dp))
                .background(color)
                .drawWithContent {
                    drawRect(contentColor.copy(alpha = 0.28f), size = Size(size.width * progress.value, size.height))
                    drawContent()
                }.holdToConfirm(progress, enabled, listOfNotNull(label, detail).joinToString(" "), onConfirm)
                .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                color = contentColor,
                style = CenteredText.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    detail,
                    color = contentColor,
                    style = CenteredText.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A round hold-to-confirm button drawn as a poker chip; a ring of light runs round it while held. */
@Composable
fun RoundHoldButton(
    label: String,
    color: Color,
    contentColor: Color,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    size: Dp = 100.dp,
) {
    val progress = remember { Animatable(0f) }
    Box(
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .chipFace(color) { progress.value }
                .holdToConfirm(progress, enabled = true, listOfNotNull(label, detail).joinToString(" "), onConfirm),
        contentAlignment = Alignment.Center,
    ) {
        ChipLabel(label, detail, contentColor)
    }
}

/** The same chip for an ordinary tap, for what commits to nothing, such as opening the raise panel. */
@Composable
fun RoundTapButton(
    label: String,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 100.dp,
) {
    Box(
        modifier =
            modifier
                .size(size)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clip(CircleShape)
                .chipFace(color) { 0f }
                .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ChipLabel(label, detail = null, contentColor)
    }
}

@Composable
private fun ChipLabel(
    label: String,
    detail: String?,
    color: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            label,
            color = color,
            style = CenteredText.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp),
            maxLines = 1,
            softWrap = false,
        )
        if (detail != null) {
            Text(
                detail,
                color = color,
                style = CenteredText.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private fun Modifier.chipFace(
    color: Color,
    progress: () -> Float,
): Modifier =
    drawBehind {
        val radius = size.minDimension / 2
        drawCircle(lerp(color, Color.Black, 0.3f), radius)
        drawCircle(color, radius * 0.84f)
        repeat(8) { notch ->
            rotate(notch * 45f) {
                drawRect(
                    color = Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(center.x - radius * 0.07f, center.y - radius),
                    size = Size(radius * 0.14f, radius * 0.16f),
                )
            }
        }
        val done = progress()
        if (done > 0f) {
            val stroke = radius * 0.16f
            drawArc(
                color = Color.White,
                startAngle = -90f,
                sweepAngle = 360f * done,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke),
            )
        }
    }
