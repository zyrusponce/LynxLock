package com.lynxlock.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.ButtonDefaults as M3ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.theme.AmberDisabledContainer
import com.lynxlock.app.ui.theme.AmberOnPrimary
import com.lynxlock.app.ui.theme.AshGray
import com.lynxlock.app.ui.theme.BorderStrong
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.ChipShape
import com.lynxlock.app.ui.theme.ControlShape
import com.lynxlock.app.ui.theme.CrimsonContainer
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.PillShape
import com.lynxlock.app.ui.theme.SignalCrimson
import com.lynxlock.app.ui.theme.SurfaceElevated
import com.lynxlock.app.ui.theme.TextSecondary
import com.lynxlock.app.ui.theme.Transparent
import com.lynxlock.app.ui.theme.WarmIvory
import java.util.Locale

@Composable
fun LynxPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = FocusAmber,
            contentColor = AmberOnPrimary,
            disabledContainerColor = AmberDisabledContainer,
            disabledContentColor = AshGray,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = LynxText.label, textAlign = TextAlign.Center)
    }
}

@Composable
fun LynxSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = ControlShape,
        border = BorderStroke(1.dp, if (enabled) BorderStrong else BorderSubtle),
        colors = M3ButtonDefaults.outlinedButtonColors(
            containerColor = Transparent,
            contentColor = WarmIvory,
            disabledContainerColor = Transparent,
            disabledContentColor = AshGray,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = LynxText.label, textAlign = TextAlign.Center)
    }
}

/** Crimson action, reserved for intercept and emergency moments only. */
@Composable
fun LynxCrimsonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = ControlShape,
        border = BorderStroke(1.dp, if (enabled) SignalCrimson else BorderSubtle),
        colors = M3ButtonDefaults.outlinedButtonColors(
            containerColor = if (enabled) CrimsonContainer else Transparent,
            contentColor = SignalCrimson,
            disabledContainerColor = Transparent,
            disabledContentColor = AshGray,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        Text(text = text, style = LynxText.label, textAlign = TextAlign.Center)
    }
}

/** Quiet text action, e.g. "Peek back at notes". */
@Composable
fun LynxTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = TextSecondary,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = color,
            disabledContentColor = AshGray,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Text(text = text, style = LynxText.label, textAlign = TextAlign.Center)
    }
}

/** Selectable chip used for chunk sizes, timeout durations and chunk shortcuts. */
@Composable
fun LynxChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val container = when {
        !enabled -> GraphiteSlate
        selected -> FocusAmber
        else -> SurfaceElevated
    }
    val contentColor = when {
        !enabled -> AshGray
        selected -> AmberOnPrimary
        else -> WarmIvory
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(ChipShape)
            .background(container)
            .border(1.dp, if (selected) FocusAmber else BorderSubtle, ChipShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(text = label, style = LynxText.label, color = contentColor)
        }
    }
}

/** Non-interactive status pill. */
@Composable
fun LynxPill(
    text: String,
    modifier: Modifier = Modifier,
    contentColor: Color = TextSecondary,
    containerColor: Color = SurfaceElevated,
    borderColor: Color? = BorderSubtle,
    leadingIcon: ImageVector? = null,
    textStyle: TextStyle = LynxText.overline,
    uppercase: Boolean = textStyle == LynxText.overline,
) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(containerColor)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, PillShape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = if (uppercase) text.uppercase(Locale.US) else text,
            style = textStyle,
            color = contentColor,
        )
    }
}

/** Two-option or multi-option segmented tab control. */
@Composable
fun LynxSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(ControlShape)
            .background(GraphiteSlate)
            .border(1.dp, BorderSubtle, ControlShape)
            .padding(4.dp),
    ) {
        val tabShape = RoundedCornerShape(8.dp)
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(tabShape)
                    .background(if (selected) SurfaceElevated else Transparent)
                    .then(if (selected) Modifier.border(1.dp, BorderStrong, tabShape) else Modifier)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = LynxText.label,
                    color = if (selected) WarmIvory else TextSecondary,
                )
            }
        }
    }
}

@Composable
fun LynxProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = FocusAmber,
    trackColor: Color = BorderSubtle,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "lynxProgress",
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(animated, 0f..1f) }
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = corner)
        if (animated > 0f) {
            drawRoundRect(
                color = color,
                size = Size(size.width * animated, size.height),
                cornerRadius = corner,
            )
        }
    }
}

/** Shared dark input colors. Use with shape = ControlShape. */
@Composable
fun lynxTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = WarmIvory,
    unfocusedTextColor = WarmIvory,
    disabledTextColor = AshGray,
    focusedContainerColor = GraphiteSlate,
    unfocusedContainerColor = GraphiteSlate,
    disabledContainerColor = GraphiteSlate,
    cursorColor = FocusAmber,
    focusedBorderColor = FocusAmber,
    unfocusedBorderColor = BorderStrong,
    disabledBorderColor = BorderSubtle,
    focusedLabelColor = FocusAmber,
    unfocusedLabelColor = TextSecondary,
    focusedPlaceholderColor = TextSecondary,
    unfocusedPlaceholderColor = TextSecondary,
    focusedSupportingTextColor = TextSecondary,
    unfocusedSupportingTextColor = TextSecondary,
)
