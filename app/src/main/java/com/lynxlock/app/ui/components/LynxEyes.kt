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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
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
private const val EYE_GAP = 0.30f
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
        Offset(0.03f, 0.44f),
        Offset(0.24f, 0.33f), Offset(0.50f, 0.30f), Offset(0.74f, 0.32f),
        Offset(0.86f, 0.34f), Offset(0.95f, 0.46f), Offset(0.99f, 0.62f),
        Offset(0.74f, 0.69f), Offset(0.36f, 0.69f), Offset(0.05f, 0.57f),
        Offset(0.02f, 0.54f), Offset(0.01f, 0.49f), Offset(0.03f, 0.44f),
    ),
    pupilCenter = Offset(0.57f, 0.50f),
    pupilHalfWidth = 0.050f,
    pupilHalfHeight = 0.150f,
    tilt = 6f,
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
    points = listOf(
        Offset(0.00f, 0.30f),
        Offset(0.26f, 0.10f), Offset(0.50f, 0.02f), Offset(0.74f, 0.02f),
        Offset(0.83f, 0.18f), Offset(0.92f, 0.42f), Offset(1.00f, 0.82f),
        Offset(0.72f, 0.92f), Offset(0.34f, 0.86f), Offset(0.02f, 0.56f),
        Offset(0.00f, 0.48f), Offset(0.00f, 0.38f), Offset(0.00f, 0.30f),
    ),
    pupilCenter = Offset(0.53f, 0.44f),
    pupilHalfWidth = 0.055f,
    pupilHalfHeight = 0.240f,
    tilt = 12f,
)

private val InterceptShape = EyeShape(
    points = listOf(
        Offset(0.00f, 0.26f),
        Offset(0.26f, 0.12f), Offset(0.52f, 0.08f), Offset(0.76f, 0.08f),
        Offset(0.86f, 0.22f), Offset(0.95f, 0.48f), Offset(1.00f, 0.86f),
        Offset(0.78f, 0.80f), Offset(0.36f, 0.64f), Offset(0.02f, 0.46f),
        Offset(0.00f, 0.40f), Offset(0.00f, 0.32f), Offset(0.00f, 0.26f),
    ),
    pupilCenter = Offset(0.55f, 0.42f),
    pupilHalfWidth = 0.045f,
    pupilHalfHeight = 0.210f,
    tilt = 14f,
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
        LynxEyesState.TIMEOUT -> "Timeout mode lynx eyes, wide and alert"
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

private fun DrawScope.drawEyePair(shape: EyeShape, color: Color) {
    val unit = min(size.width / CONTENT_W, size.height / CONTENT_H)
    if (unit <= 0f) return
    val startX = (size.width - unit * CONTENT_W) / 2f + unit * PAD_X
    val startY = (size.height - unit * CONTENT_H) / 2f + unit * PAD_Y
    val eyePath = buildSingleEyePath(shape)

    fun drawOneEye() {
        drawPath(eyePath, color)
        if (shape.capRadius > 0.001f) {
            drawCircle(color, radius = shape.capRadius, center = shape.capA)
            drawCircle(color, radius = shape.capRadius, center = shape.capB)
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

    val breathAlpha = if (state == LynxEyesState.TIMEOUT && motionEnabled) {
        val transition = rememberInfiniteTransition(label = "timeoutBreath")
        val alpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "timeoutBreathAlpha",
        )
        alpha
    } else {
        1f
    }

    val description = contentDescription ?: state.defaultContentDescription

    Canvas(
        modifier = modifier.semantics { this.contentDescription = description }
    ) {
        val shape = blend(fromShape, toShape, morph.value)
        drawEyePair(shape, eyeColor.copy(alpha = eyeColor.alpha * breathAlpha))
    }
}

private fun buildLynxHeadPath(): Path = Path().apply {
    moveTo(50f, 27f)
    cubicTo(44f, 27f, 38f, 25f, 33f, 22f)
    cubicTo(30f, 15f, 27f, 9f, 24f, 5f)
    cubicTo(22f, 13f, 19f, 18f, 16f, 23f)
    cubicTo(10f, 36f, 8f, 50f, 9f, 62f)
    cubicTo(9f, 66f, 10f, 68f, 12f, 69f)
    cubicTo(22f, 77f, 34f, 87f, 42f, 91f)
    cubicTo(45f, 93f, 48f, 94f, 50f, 94f)
    cubicTo(52f, 94f, 55f, 93f, 58f, 91f)
    cubicTo(66f, 87f, 78f, 77f, 88f, 69f)
    cubicTo(90f, 68f, 91f, 66f, 91f, 62f)
    cubicTo(92f, 50f, 90f, 36f, 84f, 23f)
    cubicTo(81f, 18f, 78f, 13f, 76f, 5f)
    cubicTo(73f, 9f, 70f, 15f, 67f, 22f)
    cubicTo(62f, 25f, 56f, 27f, 50f, 27f)
    close()
}

/** Compact brand mark: lynx head silhouette with a live pair of [LynxEyes] inside it. */
@Composable
fun LynxMark(
    modifier: Modifier = Modifier,
    state: LynxEyesState = LynxEyesState.NORMAL,
    headColor: Color = GraphiteSlate,
    eyesContentDescription: String? = null,
) {
    val headPath = remember { buildLynxHeadPath() }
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
            }
        }
        val eyesWidth = maxWidth * 0.58f
        val eyesHeight = eyesWidth / LYNX_EYES_ASPECT_RATIO
        LynxEyes(
            state = state,
            contentDescription = eyesContentDescription ?: state.defaultContentDescription,
            modifier = Modifier
                .offset(x = (maxWidth - eyesWidth) / 2f, y = maxHeight * 0.58f - eyesHeight / 2f)
                .size(eyesWidth, eyesHeight),
        )
    }
}
