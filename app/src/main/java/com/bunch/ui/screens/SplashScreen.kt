package com.bunch.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.bunch.ui.components.BunchKittyMascot
import com.bunch.ui.components.BunchWordmarkText
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.LocalUiScale
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
fun SplashScreen(
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    var wordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(120)
        wordVisible = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onSkip() }
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BunchKittyMascot(
                modifier = Modifier
                    .width(210.dp * uiScale)
                    .height(150.dp * uiScale),
                animateWhiskers = true,
            )
            Spacer(modifier = Modifier.height(28.dp * uiScale))
            AnimatedVisibility(
                visible = wordVisible,
                enter = fadeIn(tween(320)) + scaleIn(initialScale = 0.94f, animationSpec = tween(320)),
            ) {
                BunchWordmarkText(
                    tint = colors.ink,
                    modifier = Modifier
                        .width(210.dp * uiScale)
                        .height(60.dp * uiScale),
                )
            }
        }
    }
}
