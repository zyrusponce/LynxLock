package com.lynxlock.app.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

/** Formats remaining milliseconds as MM:SS, rounding up so 00:00 appears only when time is up. */
fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1000L
    return String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
}

/** Formats elapsed time as MM:SS or H:MM:SS. */
fun formatElapsed(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Counts down to [endAtElapsed] using SystemClock.elapsedRealtime(), so it stays correct even if
 * the wall clock changes. Read the returned state inside the smallest composable that needs it.
 */
@Composable
fun rememberMonotonicRemaining(endAtElapsed: Long): State<Long> {
    val remaining = remember(endAtElapsed) {
        mutableLongStateOf((endAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
    }
    LaunchedEffect(endAtElapsed) {
        while (true) {
            val now = (endAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            remaining.longValue = now
            if (now <= 0L) break
            delay(if (now <= 1000L) 50L else 200L)
        }
    }
    return remaining
}

@Composable
fun MonotonicRingTimer(
    remainingMs: Long,
    totalMs: Long,
    modifier: Modifier = Modifier,
    diameter: Dp = 180.dp,
    strokeWidth: Dp = 8.dp,
    color: Color = FocusAmber,
    caption: String? = null,
) {
    val fraction = (remainingMs.toFloat() / totalMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val secondsLeft = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
    val readoutStyle = LynxText.timerDisplay.copy(
        fontSize = if (diameter < 200.dp) 36.sp else 40.sp,
        color = color,
    )

    Box(
        modifier = modifier
            .size(diameter)
            .semantics { contentDescription = "$secondsLeft seconds remaining" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = BorderSubtle,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (fraction > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = formatCountdown(remainingMs), style = readoutStyle, textAlign = TextAlign.Center)
            if (caption != null) {
                Text(text = caption.uppercase(Locale.US), style = LynxText.overline, color = TextSecondary)
            }
        }
    }
}
