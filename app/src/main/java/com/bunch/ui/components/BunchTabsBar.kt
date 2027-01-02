package com.bunch.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.MainTab
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LocalUiScale
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
fun BunchTabsBar(
    currentTab: MainTab,
    meName: String,
    mePhoto: String?,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    val tabItems = remember {
        listOf(
            MainTab.CHATS to "Chats",
            MainTab.GROUPS to "Groups",
            MainTab.SETTINGS to "Settings",
            MainTab.PROFILE to "Profile",
        )
    }
    val activeIdx = tabItems.indexOfFirst { it.first == currentTab }
    val showPill = activeIdx >= 0
    val pillAlpha by animateFloatAsState(
        targetValue = if (showPill) 1f else 0f,
        animationSpec = tween(200),
        label = "tab_pill_alpha",
    )
    val indicatorIndex by animateFloatAsState(
        targetValue = activeIdx.coerceAtLeast(0).toFloat(),
        animationSpec = tween(
            durationMillis = 350,
            easing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f),
        ),
        label = "tab_pill_x",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = colors.chip,
            shadowElevation = 0.dp,
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .padding(horizontal = if (uiScale < 0.95f) 8.dp else 14.dp)
                .testTag("bottom_tabs"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(5.dp),
            ) {
                val gap = 2.dp
                // Animated index is read inside Layout, so moving the pill never
                // triggers Composition and no BoxWithConstraints subcomposition is needed.
                Box(
                    modifier = Modifier
                        .graphicsLayer { alpha = pillAlpha }
                        .layout { measurable, constraints ->
                            val gapPx = gap.roundToPx()
                            val tabWidth = ((constraints.maxWidth - gapPx * 3) / 4f).roundToInt().coerceAtLeast(0)
                            val pillHeight = 52.dp.roundToPx()
                            val placeable = measurable.measure(
                                constraints.copy(
                                    minWidth = tabWidth,
                                    maxWidth = tabWidth,
                                    minHeight = pillHeight,
                                    maxHeight = pillHeight,
                                ),
                            )
                            val x = ((tabWidth + gapPx) * indicatorIndex).roundToInt()
                            layout(constraints.maxWidth, pillHeight) {
                                placeable.placeRelative(x, 0)
                            }
                        }
                        .clip(CircleShape)
                        .background(colors.tabActive),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    tabItems.forEach { (tab, label) ->
                        val selected = currentTab == tab
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (pressed) 0.94f else 1f,
                            animationSpec = tween(150),
                            label = "tab_press",
                        )
                        val contentColor = if (selected) Color.White else colors.ink

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                }
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                ) { onSelect(tab) }
                                .testTag("tab_${label.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            when (tab) {
                                MainTab.CHATS -> Icon(
                                    imageVector = BunchIcons.Chat3Fill,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp),
                                )
                                MainTab.GROUPS -> Icon(
                                    imageVector = BunchIcons.GroupFill,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp),
                                )
                                MainTab.SETTINGS -> Icon(
                                    imageVector = BunchIcons.Settings3Fill,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp),
                                )
                                MainTab.PROFILE -> AvatarPhoto(
                                    photoRef = mePhoto,
                                    name = meName,
                                    size = 23.dp,
                                    colorIndex = 0,
                                )
                                MainTab.FAVOURITES -> Unit
                            }
                            Text(
                                text = label,
                                color = contentColor,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = (11.5f * uiScale).sp,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
