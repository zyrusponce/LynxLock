package com.lynxlock.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.AmberOnPrimary
import com.lynxlock.app.ui.theme.AshGray
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.PillShape

/**
 * Read-only looking switch shown in the Active Study header during Timeout and Deep Focus.
 * The thumb snaps right with a padlock while apps are locked. Taps are reported through [onTap]
 * so the screen can answer with a snackbar. When a Timeout ends, pass [locked] = false: the thumb
 * returns left and tapping it leaves the session.
 */
@Composable
fun LockedSwitchPill(
    locked: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val description = contentDescription ?: if (locked) {
        "Switch locked on. Tap for details."
    } else {
        "Switch unlocked. Tap to end the study session."
    }
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(PillShape)
            .clickable(role = Role.Switch, onClick = onTap)
            .semantics { this.contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(PillShape)
                .background(if (locked) AmberContainer else GraphiteSlate)
                .border(1.dp, BorderSubtle, PillShape),
        ) {
            Box(
                modifier = Modifier
                    .align(if (locked) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(4.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (locked) FocusAmber else AshGray),
                contentAlignment = Alignment.Center,
            ) {
                if (locked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = AmberOnPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

/** Small 48dp square icon button used in top bars and list rows. */
@Composable
fun LynxIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = com.lynxlock.app.ui.theme.WarmIvory,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else AshGray,
            modifier = Modifier.size(24.dp),
        )
    }
}
