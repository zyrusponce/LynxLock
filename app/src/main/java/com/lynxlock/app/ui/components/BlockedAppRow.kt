package com.lynxlock.app.ui.components

import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lynxlock.app.BuildConfig
import com.lynxlock.app.ui.model.BlockableApp
import com.lynxlock.app.ui.theme.AmberContainer
import com.lynxlock.app.ui.theme.AmberOnPrimary
import com.lynxlock.app.ui.theme.AshGray
import com.lynxlock.app.ui.theme.BadgeContainerTones
import com.lynxlock.app.ui.theme.BadgeContentTones
import com.lynxlock.app.ui.theme.BorderStrong
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.LynxText

@Composable
fun AppMonogramBadge(
    app: BlockableApp,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val shape = RoundedCornerShape(12.dp)
    val container = BadgeContainerTones[app.toneIndex.mod(BadgeContainerTones.size)]
    val content = BadgeContentTones[app.toneIndex.mod(BadgeContentTones.size)]
    val packageManager = androidx.compose.ui.platform.LocalContext.current.packageManager
    // Loaded off the main thread; the monogram stays as the fallback.
    val icon = androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, app.packageName) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val drawable = packageManager.getApplicationIcon(app.packageName)
                val bitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                drawable.setBounds(0, 0, 96, 96)
                drawable.draw(android.graphics.Canvas(bitmap))
                bitmap.asImageBitmap()
            }.getOrNull()
        }
    }.value
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container)
            .border(1.dp, BorderSubtle, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            androidx.compose.foundation.Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(size))
        } else Text(
            text = app.monogram,
            style = LynxText.counter.copy(
                fontSize = if (size >= 36.dp) 13.sp else 10.sp,
                letterSpacing = 0.2.sp,
                color = content,
            ),
        )
    }
}

/** Blocklist row. Safety apps are pinned as ALWAYS ALLOWED with a disabled checked box. */
@Composable
fun BlockedAppRow(
    app: BlockableApp,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactive = !app.alwaysAllowed
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .then(
                if (interactive) {
                    Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppMonogramBadge(app = app)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.name,
                style = LynxText.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            if (app.alwaysAllowed) {
                LynxPill(
                    text = "Always allowed",
                    contentColor = FocusAmber,
                    containerColor = AmberContainer,
                    borderColor = null,
                )
            } else if (BuildConfig.DEBUG) {
                Text(
                    text = app.packageName,
                    style = LynxText.code,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Checkbox(
            checked = if (app.alwaysAllowed) true else checked,
            onCheckedChange = if (interactive) onCheckedChange else null,
            enabled = interactive,
            colors = CheckboxDefaults.colors(
                checkedColor = FocusAmber,
                uncheckedColor = BorderStrong,
                checkmarkColor = AmberOnPrimary,
                disabledCheckedColor = AshGray,
                disabledUncheckedColor = BorderSubtle,
                disabledIndeterminateColor = AshGray,
            ),
        )
    }
}
