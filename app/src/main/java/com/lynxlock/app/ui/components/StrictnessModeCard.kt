package com.lynxlock.app.ui.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.model.StrictnessMode
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.BorderStrong
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.WarmIvory

private val StrictnessMode.eyesState: LynxEyesState
    get() = when (this) {
        StrictnessMode.NORMAL -> LynxEyesState.NORMAL
        StrictnessMode.TIMEOUT -> LynxEyesState.TIMEOUT
        StrictnessMode.DEEP_FOCUS -> LynxEyesState.DEEP_FOCUS
    }

@Composable
fun StrictnessModeCard(
    mode: StrictnessMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: (@Composable () -> Unit)? = null,
) {
    val borderColor = if (selected) FocusAmber else BorderSubtle
    val borderWidth = if (selected) 1.5.dp else 1.dp
    val containerColor = if (selected) AmberContainer else GraphiteSlate

    Column(
        modifier = modifier
            .fillMaxWidth()
            // Soft amber halo around the selected card, drawn as flat strokes.
            .drawBehind {
                if (selected) {
                    for (step in 1..3) {
                        val grow = (step * 2).dp.toPx()
                        drawRoundRect(
                            color = FocusAmber.copy(alpha = 0.18f / step),
                            topLeft = androidx.compose.ui.geometry.Offset(-grow, -grow),
                            size = androidx.compose.ui.geometry.Size(size.width + grow * 2, size.height + grow * 2),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx() + grow),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                        )
                    }
                }
            }
            .clip(CardShape)
            .background(containerColor)
            .border(borderWidth, borderColor, CardShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(com.lynxlock.app.ui.theme.ObsidianBlack)
                    .border(1.5.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                LynxEyes(state = mode.eyesState, modifier = Modifier.width(52.dp).height(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = mode.title,
                    style = LynxText.title,
                    color = if (selected) FocusAmber else WarmIvory,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = mode.description,
                    style = LynxText.meta,
                    color = if (selected) WarmIvory else TextSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            LynxRadioMark(selected = selected)
        }
        if (content != null) {
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun LynxRadioMark(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(1.5.dp, if (selected) FocusAmber else BorderStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(FocusAmber)
            )
        }
    }
}
