package com.bunch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.AppLockMode
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.components.BunchKittyMascot
import com.bunch.ui.theme.BricolageGrotesque
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LocalUiScale
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun AppLockScreen(
    mode: AppLockMode,
    errorMessage: String,
    errorNonce: Int,
    onSubmitPin: (String) -> Unit,
    onCancel: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val haptics = LocalHapticFeedback.current
    var digits by remember(mode) { mutableStateOf("") }
    var lastErrorNonce by remember { mutableIntStateOf(errorNonce) }
    val shakeX = remember { Animatable(0f) }

    val canCancel = mode != AppLockMode.UNLOCK

    BackHandler(enabled = true) {
        if (canCancel) onCancel()
    }

    LaunchedEffect(errorNonce) {
        if (errorNonce != lastErrorNonce) {
            lastErrorNonce = errorNonce
            digits = ""
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val offsets = listOf(18f, -18f, 14f, -14f, 8f, -8f, 0f)
            for (target in offsets) {
                shakeX.animateTo(target, animationSpec = tween(42))
            }
        }
    }

    val title = when (mode) {
        AppLockMode.UNLOCK -> "Bunch is locked"
        AppLockMode.SETUP_CREATE -> "Create a 4-digit PIN"
        AppLockMode.SETUP_CONFIRM -> "Confirm your PIN"
        AppLockMode.CHANGE_VERIFY -> "Enter current PIN"
        AppLockMode.CHANGE_CREATE -> "Enter new PIN"
        AppLockMode.CHANGE_CONFIRM -> "Confirm new PIN"
        AppLockMode.DISABLE_VERIFY -> "Enter PIN to turn off"
    }

    val currentSubmitPin by rememberUpdatedState(onSubmitPin)

    val subtitle = when (mode) {
        AppLockMode.UNLOCK -> "Enter your PIN to continue"
        AppLockMode.SETUP_CREATE -> "You’ll use this PIN whenever Bunch locks"
        AppLockMode.SETUP_CONFIRM -> "Type the same 4 digits again"
        AppLockMode.CHANGE_VERIFY -> "Verify your identity before changing PIN"
        AppLockMode.CHANGE_CREATE -> "Choose a new 4-digit PIN"
        AppLockMode.CHANGE_CONFIRM -> "Type your new PIN again"
        AppLockMode.DISABLE_VERIFY -> "Confirm your PIN to disable app lock"
    }

    fun appendDigit(d: String) {
        if (digits.length >= 4) return
        if (errorMessage.isNotEmpty()) onClearError()
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        digits += d
    }

    LaunchedEffect(digits, mode) {
        if (digits.length == 4) {
            delay(90)
            currentSubmitPin(digits)
        }
    }

    val uiScale = LocalUiScale.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("app_lock_screen"),
    ) {
        val compact = maxHeight < 680.dp || uiScale < 0.94f
        val keySize = if (compact) 58.dp else 72.dp
        val keyGap = if (compact) 10.dp else 14.dp
        val badgeSize = if (compact) 58.dp else 72.dp
        // Subtle Lagoon gradient halo at the top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 200.dp else 260.dp)
                .background(
                    Brush.verticalGradient(
                        0f to colors.top.copy(alpha = if (colors.isDark) 0.85f else 0.14f),
                        1f to Color.Transparent,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp * uiScale, vertical = if (compact) 8.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canCancel) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("app_lock_cancel_button"),
                    ) {
                        Icon(
                            imageVector = BunchIcons.ArrowLeftLine,
                            contentDescription = "Cancel",
                            tint = colors.ink,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Mascot / lock badge
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(colors.top),
                contentAlignment = Alignment.Center,
            ) {
                if (mode == AppLockMode.UNLOCK) {
                    BunchKittyMascot(
                        modifier = Modifier.fillMaxSize(),
                        animateWhiskers = true,
                        showEyesAndFx = true,
                        backgroundColor = colors.top,
                    )
                } else {
                    Icon(
                        imageVector = BunchIcons.LockFill,
                        contentDescription = "App lock",
                        tint = colors.catFur,
                        modifier = Modifier.size(if (compact) 26.dp else 32.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 14.dp else 20.dp))

            Text(
                text = title,
                color = colors.ink,
                fontFamily = BricolageGrotesque,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (24f * uiScale).sp,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = errorMessage.ifEmpty { subtitle },
                color = if (errorMessage.isNotEmpty()) colors.danger else colors.soft,
                fontFamily = HankenGrotesk,
                fontSize = (14.5f * uiScale).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .heightIn(min = 22.dp)
                    .padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(if (compact) 18.dp else 28.dp))

            // 4-dot PIN indicator
            Row(
                modifier = Modifier
                    .offset { IntOffset(shakeX.value.roundToInt(), 0) }
                    .testTag("app_lock_dots"),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(4) { idx ->
                    val filled = idx < digits.length
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            errorMessage.isNotEmpty() -> colors.danger
                            filled -> colors.hot
                            else -> Color.Transparent
                        },
                        animationSpec = tween(140),
                        label = "pin_dot",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = when {
                            errorMessage.isNotEmpty() -> colors.danger
                            filled -> colors.hot
                            else -> colors.soft.copy(alpha = 0.5f)
                        },
                        animationSpec = tween(140),
                        label = "pin_dot_border",
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .drawWithCache {
                                val strokeWidth = 2.dp.toPx()
                                val radius = (minOf(size.width, size.height) - strokeWidth) / 2f
                                onDrawBehind {
                                    // Animated colors are read in Draw, avoiding per-frame recomposition.
                                    drawCircle(color = dotColor, radius = radius + strokeWidth / 2f)
                                    drawCircle(
                                        color = borderColor,
                                        radius = radius,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                    )
                                }
                            },
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.9f))

            // Numeric keypad
            val rows = remember {
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL"),
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .fillMaxWidth()
                    .padding(bottom = if (compact) 10.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(keyGap),
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(modifier = Modifier.size(keySize))
                                "DEL" -> {
                                    Box(
                                        modifier = Modifier
                                            .size(keySize)
                                            .clip(CircleShape)
                                            .clickable(
                                                enabled = digits.isNotEmpty(),
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = true),
                                            ) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                digits = digits.dropLast(1)
                                            }
                                            .testTag("pin_key_backspace"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Delete digit",
                                            tint = if (digits.isNotEmpty()) colors.ink else colors.soft.copy(alpha = 0.4f),
                                            modifier = Modifier.size(if (compact) 22.dp else 24.dp),
                                        )
                                    }
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .size(keySize)
                                            .clip(CircleShape)
                                            .background(colors.fill)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = true),
                                            ) { appendDigit(key) }
                                            .testTag("pin_key_$key"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = key,
                                            color = colors.ink,
                                            fontFamily = BricolageGrotesque,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = (if (compact) 22f else 26f).sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
