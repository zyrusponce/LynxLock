package com.lynxlock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.components.LynxEyes
import com.lynxlock.app.ui.components.LynxPrimaryButton
import com.lynxlock.app.ui.components.LynxSecondaryButton
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.theme.BorderSubtle
import com.lynxlock.app.ui.theme.CardShape
import com.lynxlock.app.ui.theme.FocusAmber
import com.lynxlock.app.ui.theme.GraphiteSlate
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import com.lynxlock.app.ui.theme.PillShape
import com.lynxlock.app.ui.theme.TextSecondary

@Composable
fun DisclosureScreen(
    onAgree: () -> Unit,
    onNotNow: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp),
        ) {
            LynxEyes(
                state = LynxEyesState.DEEP_FOCUS,
                contentDescription = "LynxLock amber lynx eyes",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
            )
            Spacer(Modifier.height(22.dp))
            Text(text = "LynxLock", style = LynxText.display)
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(3.dp)
                    .clip(PillShape)
                    .background(FocusAmber)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Close your notes. Lock out the noise.",
                style = LynxText.title,
                color = TextSecondary,
            )
            Spacer(Modifier.height(28.dp))
            Text(text = "BEFORE YOU ENABLE APP BLOCKING", style = LynxText.overline, color = FocusAmber)
            Spacer(Modifier.height(8.dp))
            Text(text = "How LynxLock uses AccessibilityService", style = LynxText.headline)
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(GraphiteSlate)
                    .border(1.dp, BorderSubtle, CardShape)
                    .padding(16.dp),
            ) {
                DisclosurePoint(
                    icon = Icons.Rounded.Apps,
                    title = "Sees the open app's package name only",
                    body = "While a lock-in is active, LynxLock checks which app is in front. If it is on your blocklist, LynxLock brings you back to your review.",
                )
                Spacer(Modifier.height(16.dp))
                DisclosurePoint(
                    icon = Icons.Rounded.Lock,
                    title = "Never reads your content",
                    body = "LynxLock does not read your messages, screen content, or passwords. Your notes and answers stay on this device.",
                )
                Spacer(Modifier.height(16.dp))
                DisclosurePoint(
                    icon = Icons.Rounded.Call,
                    title = "Phone and SMS always stay open",
                    body = "Calls and texts are never blocked. You also get one Emergency Pass per week for urgent situations.",
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "After you continue, you can turn on the service in Android accessibility settings from Settings inside LynxLock.",
                style = LynxText.meta,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "If Android says the setting is restricted, open LynxLock app info, tap the menu, and choose Allow restricted settings first.",
                style = LynxText.meta,
            )
            Spacer(Modifier.height(20.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        ) {
            LynxPrimaryButton(
                text = "Agree & Continue",
                onClick = onAgree,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            LynxSecondaryButton(
                text = "Not Now",
                onClick = onNotNow,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DisclosurePoint(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(PillShape)
                .background(com.lynxlock.app.ui.theme.AmberContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = FocusAmber,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = title, style = LynxText.title)
            Spacer(Modifier.height(4.dp))
            Text(text = body, style = LynxText.body, color = TextSecondary)
        }
    }
}
