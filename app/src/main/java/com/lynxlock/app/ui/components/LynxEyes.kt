package com.lynxlock.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.theme.AshGray
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.SignalCrimson
import kotlin.math.min

// Shared eye-pair layout in abstract units: two 1x1 eye boxes plus a gap and a small safe margin.
private const val EYE_GAP = 0.70f
private const val PAD_X = 0.06f
private const val PAD_Y = 0.08f
private const val CONTENT_W = 2f + EYE_GAP + PAD_X * 2f
private const val CONTENT_H = 1f + PAD_Y * 2f
const val LYNX_EYES_ASPECT_RATIO = CONTENT_W / CONTENT_H

private val DEFAULT_CAP_A = Offset(0.06f, 0.74f)
private val DEFAULT_CAP_B = Offset(0.94f, 0.74f)

/**
 * A single eye as four cubic segments (13 points: start point + 3 control/end pairs).
 * Every state shares the same structure, so states morph into each other point by point.
 */
private data class EyeShape(
    val points: List<Offset>,
    val pupilCenter: Offset,
    val pupilHalfWidth: Float,
    val pupilHalfHeight: Float,
    val tilt: Float,
    val capA: Offset = DEFAULT_CAP_A,
    val capB: Offset = DEFAULT_CAP_B,
    val capRadius: Float = 0f,
)

// Left eye box: x = 0 is the outer corner, x = 1 is the inner corner. The right eye is mirrored.

private val NormalShape = EyeShape(
    points = listOf(
        Offset(0.02f, 0.32f),
        Offset(0.25f, 0.14f), Offset(0.55f, 0.12f), Offset(0.76f, 0.20f),
        Offset(0.88f, 0.32f), Offset(0.96f, 0.52f), Offset(0.99f, 0.70f),
        Offset(0.76f, 0.88f), Offset(0.36f, 0.90f), Offset(0.08f, 0.62f),
        Offset(0.04f, 0.52f), Offset(0.02f, 0.42f), Offset(0.02f, 0.32f),
    ),
    pupilCenter = Offset(0.52f, 0.50f),
    pupilHalfWidth = 0.085f,
    pupilHalfHeight = 0.340f,
    tilt = 4f,
)

private val TimeoutShape = EyeShape(
    points = listOf(
        Offset(0.03f, 0.20f),
        Offset(0.26f, 0.02f), Offset(0.54f, 0.00f), Offset(0.76f, 0.05f),
        Offset(0.88f, 0.18f), Offset(0.96f, 0.42f), Offset(0.99f, 0.68f),
        Offset(0.78f, 0.96f), Offset(0.36f, 1.00f), Offset(0.05f, 0.68f),
        Offset(0.00f, 0.52f), Offset(0.00f, 0.32f), Offset(0.03f, 0.20f),
    ),
    pupilCenter = Offset(0.53f, 0.49f),
    pupilHalfWidth = 0.075f,
    pupilHalfHeight = 0.300f,
    tilt = 3f,
)

private val DeepFocusShape = EyeShape(
    points = listOf(Offset(0.00f, 0.14f), Offset(0.20f, 0.14f), Offset(0.38f, 0.18f), Offset(0.52f, 0.23f), Offset(0.70f, 0.30f), Offset(0.82f, 0.42f), Offset(0.91f, 0.58f), Offset(1.00f, 0.86f), Offset(0.82f, 0.66f), Offset(0.50f, 0.96f), Offset(0.22f, 0.78f), Offset(0.04f, 0.50f), Offset(0.00f, 0.14f)),
    pupilCenter = Offset(0.50f, 0.34f),
    pupilHalfWidth = 0.080f,
    pupilHalfHeight = 0.380f,
    tilt = 0f,
)

private val InterceptShape = EyeShape(
    points = listOf(Offset(0.00f, 0.10f), Offset(0.18f, 0.16f), Offset(0.36f, 0.24f), Offset(0.52f, 0.32f), Offset(0.70f, 0.40f), Offset(0.84f, 0.50f), Offset(0.92f, 0.62f), Offset(1.00f, 0.86f), Offset(0.82f, 0.68f), Offset(0.48f, 0.96f), Offset(0.22f, 0.78f), Offset(0.05f, 0.48f), Offset(0.00f, 0.10f)),
    pupilCenter = Offset(0.50f, 0.34f),
    pupilHalfWidth = 0.080f,
    pupilHalfHeight = 0.380f,
    tilt = 0f,
)

// Upward curved arc: a constant-thickness band with flat vertical ends that round caps soften.
private val UnlockedShape = EyeShape(
    points = listOf(
        Offset(0.06f, 0.65f),
        Offset(0.28f, 0.13f), Offset(0.72f, 0.13f), Offset(0.94f, 0.65f),
        Offset(0.94f, 0.71f), Offset(0.94f, 0.77f), Offset(0.94f, 0.83f),
        Offset(0.72f, 0.31f), Offset(0.28f, 0.31f), Offset(0.06f, 0.83f),
        Offset(0.06f, 0.77f), Offset(0.06f, 0.71f), Offset(0.06f, 0.65f),
    ),
    pupilCenter = Offset(0.50f, 0.50f),
    pupilHalfWidth = 0f,
    pupilHalfHeight = 0f,
    tilt = 0f,
    capA = DEFAULT_CAP_A,
    capB = DEFAULT_CAP_B,
    capRadius = 0.09f,
)

private fun shapeFor(state: LynxEyesState): EyeShape = when (state) {
    LynxEyesState.NORMAL -> NormalShape
    LynxEyesState.TIMEOUT -> TimeoutShape
    LynxEyesState.DEEP_FOCUS -> DeepFocusShape
    LynxEyesState.INTERCEPT -> InterceptShape
    LynxEyesState.UNLOCKED -> UnlockedShape
}

val LynxEyesState.eyeColor: Color
    get() = when (this) {
        LynxEyesState.NORMAL -> AshGray
        LynxEyesState.TIMEOUT, LynxEyesState.DEEP_FOCUS, LynxEyesState.UNLOCKED -> FocusAmber
        LynxEyesState.INTERCEPT -> SignalCrimson
    }

val LynxEyesState.defaultContentDescription: String
    get() = when (this) {
        LynxEyesState.NORMAL -> "Normal mode lynx eyes, relaxed and half closed"
        LynxEyesState.TIMEOUT -> "Time Out Mode lynx eyes, wide and alert"
        LynxEyesState.DEEP_FOCUS -> "Deep Focus mode active, narrowed lynx eyes"
        LynxEyesState.INTERCEPT -> "Crimson lynx eyes, blocked app or missed item"
        LynxEyesState.UNLOCKED -> "Unlocked, softened amber arc eyes"
    }

private fun blendF(from: Float, to: Float, t: Float): Float = from + (to - from) * t

private fun blendOffset(from: Offset, to: Offset, t: Float): Offset =
    Offset(blendF(from.x, to.x, t), blendF(from.y, to.y, t))

private fun blend(from: EyeShape, to: EyeShape, t: Float): EyeShape {
    if (t >= 1f) return to
    if (t <= 0f) return from
    return EyeShape(
        points = from.points.zip(to.points) { a, b -> blendOffset(a, b, t) },
        pupilCenter = blendOffset(from.pupilCenter, to.pupilCenter, t),
        pupilHalfWidth = blendF(from.pupilHalfWidth, to.pupilHalfWidth, t),
        pupilHalfHeight = blendF(from.pupilHalfHeight, to.pupilHalfHeight, t),
        tilt = blendF(from.tilt, to.tilt, t),
        capA = blendOffset(from.capA, to.capA, t),
        capB = blendOffset(from.capB, to.capB, t),
        capRadius = blendF(from.capRadius, to.capRadius, t),
    )
}

private fun rotateAroundCenter(point: Offset, degrees: Float): Offset {
    if (degrees == 0f) return point
    val radians = Math.toRadians(degrees.toDouble())
    val cos = kotlin.math.cos(radians).toFloat()
    val sin = kotlin.math.sin(radians).toFloat()
    val dx = point.x - 0.5f
    val dy = point.y - 0.5f
    return Offset(0.5f + dx * cos - dy * sin, 0.5f + dx * sin + dy * cos)
}

private fun buildSingleEyePath(shape: EyeShape): Path {
    val p = shape.points.map { rotateAroundCenter(it, shape.tilt) }
    val eye = Path().apply {
        moveTo(p[0].x, p[0].y)
        cubicTo(p[1].x, p[1].y, p[2].x, p[2].y, p[3].x, p[3].y)
        cubicTo(p[4].x, p[4].y, p[5].x, p[5].y, p[6].x, p[6].y)
        cubicTo(p[7].x, p[7].y, p[8].x, p[8].y, p[9].x, p[9].y)
        cubicTo(p[10].x, p[10].y, p[11].x, p[11].y, p[12].x, p[12].y)
        close()
    }

    if (shape.pupilHalfWidth <= 0.001f || shape.pupilHalfHeight <= 0.001f) return eye

    val cx = shape.pupilCenter.x
    val cy = shape.pupilCenter.y
    val w = shape.pupilHalfWidth
    val h = shape.pupilHalfHeight
    val top = rotateAroundCenter(Offset(cx, cy - h), shape.tilt)
    val bottom = rotateAroundCenter(Offset(cx, cy + h), shape.tilt)
    val upLeft = rotateAroundCenter(Offset(cx - w * 1.15f, cy - h * 0.5f), shape.tilt)
    val downLeft = rotateAroundCenter(Offset(cx - w * 1.15f, cy + h * 0.5f), shape.tilt)
    val upRight = rotateAroundCenter(Offset(cx + w * 1.15f, cy - h * 0.5f), shape.tilt)
    val downRight = rotateAroundCenter(Offset(cx + w * 1.15f, cy + h * 0.5f), shape.tilt)
    val pupil = Path().apply {
        moveTo(top.x, top.y)
        cubicTo(upLeft.x, upLeft.y, downLeft.x, downLeft.y, bottom.x, bottom.y)
        cubicTo(downRight.x, downRight.y, upRight.x, upRight.y, top.x, top.y)
        close()
    }

    val cut = Path()
    cut.op(eye, pupil, PathOperation.Difference)
    return cut
}

/** 0..1..0 bump over [start, end] of the loop. */
private fun bump(p: Float, start: Float, end: Float): Float =
    if (p <= start || p >= end) 0f else kotlin.math.sin(Math.PI * (p - start) / (end - start)).toFloat()

private fun DrawScope.sparkle(center: Offset, r: Float, color: Color) {
    if (r <= 0f) return
    drawLine(color, center - Offset(r, 0f), center + Offset(r, 0f), strokeWidth = r * 0.16f, cap = StrokeCap.Round)
    drawLine(color, center - Offset(0f, r), center + Offset(0f, r), strokeWidth = r * 0.16f, cap = StrokeCap.Round)
    drawCircle(color, radius = r * 0.2f, center = center)
}

/** Per-state motion from the brand GIF. [p] is the position in a 3s loop, or -1 when motion is off. */
private fun DrawScope.drawGlow(state: LynxEyesState, p: Float, color: Color) {
    if (state == LynxEyesState.NORMAL) return
    val pulse = if (p < 0f) 0.5f else 0.5f - 0.5f * kotlin.math.cos(2.0 * Math.PI * p).toFloat()
    val strength = if (state == LynxEyesState.INTERCEPT) 0.45f else 0.28f
    val c = Offset(0.5f, 0.55f)
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = strength * (0.5f + 0.5f * pulse)), Color.Transparent), c, 0.85f),
        radius = 0.85f, center = c,
    )
}

private fun DrawScope.drawEffects(state: LynxEyesState, p: Float, color: Color) {
    if (p < 0f) return
    when (state) {
        LynxEyesState.NORMAL -> Unit
        LynxEyesState.TIMEOUT -> drawCircle(Color.White.copy(alpha = 0.85f), radius = 0.07f, center = Offset(0.34f, 0.34f))
        LynxEyesState.DEEP_FOCUS -> sparkle(Offset(0.36f, 0.48f), 0.34f * bump(p, 0.35f, 0.75f), Color.White)
        LynxEyesState.INTERCEPT -> repeat(3) { i ->
            val t = (p * 2f + i / 3f) % 1f
            val x = 0.18f + i * 0.16f
            val y = 0.30f - t * 0.55f
            val wisp = Path().apply {
                moveTo(x, y + 0.34f)
                cubicTo(x - 0.20f, y + 0.20f, x + 0.14f, y + 0.12f, x - 0.14f, y - 0.06f)
            }
            drawPath(wisp, color.copy(alpha = 0.55f * (1f - t)), style = Stroke(0.07f * (1f - t * 0.5f), cap = StrokeCap.Round))
        }
        LynxEyesState.UNLOCKED -> listOf(Offset(0.05f, 0.15f), Offset(0.55f, -0.02f), Offset(0.95f, 0.30f), Offset(0.35f, 0.95f))
            .forEachIndexed { i, o -> sparkle(o, 0.16f * bump((p + i * 0.23f) % 1f, 0.1f, 0.6f), color) }
    }
}

private fun DrawScope.drawEyePair(shape: EyeShape, color: Color, state: LynxEyesState, p: Float) {
    val unit = min(size.width / CONTENT_W, size.height / CONTENT_H)
    if (unit <= 0f) return
    val startX = (size.width - unit * CONTENT_W) / 2f + unit * PAD_X
    val startY = (size.height - unit * CONTENT_H) / 2f + unit * PAD_Y
    val eyePath = buildSingleEyePath(shape)

    // Normal blinks shut; Time Out narrows to a squint and reopens.
    val open = when {
        p < 0f -> 1f
        state == LynxEyesState.NORMAL -> 1f - 0.94f * bump(p, 0.22f, 0.50f)
        state == LynxEyesState.TIMEOUT -> 1f - 0.65f * bump(p, 0.38f, 0.64f)
        else -> 1f
    }

    fun DrawScope.drawOneEye() {
        drawGlow(state, p, color)
        withTransform({ scale(1f, open, pivot = Offset(0.5f, 0.55f)) }) {
            drawPath(eyePath, color)
            if (shape.capRadius > 0.001f) {
                drawCircle(color, radius = shape.capRadius, center = shape.capA)
                drawCircle(color, radius = shape.capRadius, center = shape.capB)
            }
            drawEffects(state, p, color)
        }
    }

    withTransform({
        translate(startX, startY)
        scale(unit, unit, pivot = Offset.Zero)
    }) { drawOneEye() }

    val rightEdge = startX + unit * (2f + EYE_GAP)
    withTransform({
        translate(rightEdge, startY)
        scale(-unit, unit, pivot = Offset.Zero)
    }) { drawOneEye() }
}

/**
 * Pure Compose Canvas lynx eyes with the five DESIGN.md states.
 *
 * Motion: morph + color travel per state (240ms Intercept, 350ms Unlocked, 260ms others) and a
 * gentle 0.88–1.0 opacity breath in Timeout. The breath is skipped when the system animator
 * duration scale is 0.
 */
@Composable
fun LynxEyes(
    state: LynxEyesState,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val motionEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
    }

    val targetShape = remember(state) { shapeFor(state) }
    var fromShape by remember { mutableStateOf(targetShape) }
    var toShape by remember { mutableStateOf(targetShape) }
    val morph = remember { Animatable(1f) }

    LaunchedEffect(state) {
        if (targetShape != toShape) {
            fromShape = blend(fromShape, toShape, morph.value)
            toShape = targetShape
            val duration = when (state) {
                LynxEyesState.INTERCEPT -> 240
                LynxEyesState.UNLOCKED -> 350
                else -> 260
            }
            morph.snapTo(0f)
            morph.animateTo(1f, tween(durationMillis = duration, easing = FastOutSlowInEasing))
        }
    }

    val targetColor = state.eyeColor
    val eyeColor by androidx.compose.animation.animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(
            durationMillis = if (state == LynxEyesState.INTERCEPT) 240 else 280,
            easing = FastOutSlowInEasing,
        ),
        label = "lynxEyeColor",
    )

    val loop = if (motionEnabled) {
        rememberInfiniteTransition(label = "eyeLoop").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 3000, easing = LinearEasing)),
            label = "eyeLoopPhase",
        )
    } else {
        null
    }

    val description = contentDescription ?: state.defaultContentDescription

    Canvas(
        modifier = modifier.semantics { this.contentDescription = description }
    ) {
        val shape = blend(fromShape, toShape, morph.value)
        drawEyePair(shape, eyeColor, state, loop?.value ?: -1f)
    }
}

private const val HEAD_PATH =
    "M9.6,0.0 C10.6,3.1 13.5,8.8 18.0,13.1 C23.8,17.2 30.5,23.4 35.9,30.0 C45.0,27.8 55.1,27.8 64.1,30.0 C69.6,23.4 76.2,17.2 82.0,13.1 C86.5,8.8 89.4,3.1 90.4,0.0 C90.6,4.0 89.9,7.3 88.8,10.3 C90.1,9.4 91.4,7.7 92.6,6.0 C92.1,8.9 90.9,11.8 89.1,14.5 C91.8,26.3 91.1,35.5 87.1,47.9 C90.1,56.2 91.3,63.6 94.9,72.8 L88.0,73.4 L92.4,77.2 C84.3,81.9 76.8,85.6 69.4,90.1 C64.4,93.5 64.4,96.4 55.3,99.1 C52.8,99.8 51.2,100.0 50.0,100.0 C48.8,100.0 47.2,99.8 44.7,99.1 C35.6,96.4 35.6,93.5 30.6,90.1 C23.2,85.6 15.7,81.9 7.6,77.2 L12.0,73.4 L5.1,72.8 C8.7,63.6 9.9,56.2 12.9,47.9 C8.9,35.5 8.2,26.3 10.9,14.5 C9.1,11.8 7.9,8.9 7.4,6.0 C8.6,7.7 9.9,9.4 11.2,10.3 C10.1,7.3 9.4,4.0 9.6,0.0 Z"

@Composable
fun LynxMark(
    modifier: Modifier = Modifier,
    state: LynxEyesState = LynxEyesState.NORMAL,
    headColor: Color = GraphiteSlate,
    eyesContentDescription: String? = null,
) {
    val headPath = remember { PathParser().parsePathString(HEAD_PATH).toPath() }
    BoxWithConstraints(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val side = min(size.width, size.height)
            if (side <= 0f) return@Canvas
            val scale = side / 100f
            withTransform({
                translate((size.width - side) / 2f, (size.height - side) / 2f)
                scale(scale, scale, Offset.Zero)
            }) {
                drawPath(headPath, headColor)
                if (state != LynxEyesState.NORMAL) {
                    // Static glow around each eye, as in the brand art. No blur.
                    listOf(30f, 70f).forEach { x ->
                        val c = Offset(x, 64f)
                        drawCircle(
                            Brush.radialGradient(
                                listOf(state.eyeColor.copy(alpha = 0.22f), Color.Transparent), c, 22f,
                            ),
                            radius = 22f, center = c,
                        )
                    }
                }
            }
        }
        val eyesWidth = minOf(maxWidth, maxHeight) * 0.60f
        val eyesHeight = eyesWidth / LYNX_EYES_ASPECT_RATIO
        LynxEyes(
            state = state,
            contentDescription = eyesContentDescription ?: state.defaultContentDescription,
            modifier = Modifier
                .offset(x = (maxWidth - eyesWidth) / 2f, y = maxHeight * 0.64f - eyesHeight / 2f)
                .size(eyesWidth, eyesHeight),
        )
    }
}
