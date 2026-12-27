package com.lynxlock.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lynxlock.app.ui.model.LynxEyesState
import com.lynxlock.app.ui.theme.LynxText
import com.lynxlock.app.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay

/** Opening animation: the lynx runs through its eye states, then fades into the app. Tap to skip. */
@Composable
fun LynxSplash(onFinished: () -> Unit) {
    val context = LocalContext.current
    var eyes by remember { mutableStateOf(LynxEyesState.NORMAL) }
    val intro = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val exit = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        val scale = Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        )
        if (scale > 0f) {
            intro.animateTo(1f, tween(400))
            delay(250)
            eyes = LynxEyesState.TIMEOUT
            delay(450)
            eyes = LynxEyesState.DEEP_FOCUS
            delay(450)
            eyes = LynxEyesState.INTERCEPT
            delay(450)
            eyes = LynxEyesState.UNLOCKED
            title.animateTo(1f, tween(350))
            delay(400)
            exit.animateTo(0f, tween(250))
        }
        onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exit.value }
            .background(ObsidianBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Skip opening animation",
                onClick = onFinished,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LynxMark(
            modifier = Modifier
                .size(200.dp)
                .graphicsLayer { alpha = intro.value },
            state = eyes,
        )
        Spacer(Modifier.height(20.dp))
        Column(
            modifier = Modifier.graphicsLayer { alpha = title.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = "LynxLock", style = LynxText.wordmark)
            Spacer(Modifier.height(6.dp))
            Text(text = "Closed-Book Study", style = LynxText.meta)
        }
    }
}
