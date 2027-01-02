package com.bunch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.MainTab
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.components.BunchLogoWordmark
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LagoonChatDanger
import com.bunch.ui.theme.LightSearchBg
import com.bunch.ui.theme.LightSearchPlaceholder
import com.bunch.ui.theme.LocalUiScale



@Composable
fun MainShellScreen(
    state: BunchUiState,
    vm: BunchViewModel,
    onToggleThemeWithReveal: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val themeBtnCoords = remember { ThemeCoordinatesHolder() }
    val selectedRows = state.selectedChatRows
    val isSelecting = selectedRows.isNotEmpty()
    val actionableRows = selectedRows.filterNot { it.isSupport }

    BackHandler(enabled = state.showMainMenu || isSelecting || state.currentTab == MainTab.FAVOURITES) {
        when {
            state.showMainMenu -> vm.setMainMenuOpen(false)
            isSelecting -> vm.clearSelectedChatRows()
            state.currentTab == MainTab.FAVOURITES -> vm.selectTab(MainTab.CHATS)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { if (state.showMainMenu) vm.setMainMenuOpen(false) },
    ) {
        // Exact Lagoon top gradient behind header + top of list
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 170.dp)
                .background(
                    Brush.verticalGradient(
                        0f to colors.top,
                        0.44f to colors.mid,
                        0.71f to colors.low,
                        1f to colors.bg,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
        ) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        start = (if (isSelecting) 6.dp else 16.dp * uiScale),
                        end = (if (isSelecting) 6.dp else 16.dp * uiScale),
                        top = 12.dp * uiScale,
                        bottom = 10.dp * uiScale,
                    ),
            ) {
                AnimatedContent(
                    targetState = when {
                        isSelecting -> "sel"
                        state.currentTab == MainTab.FAVOURITES -> "fav"
                        else -> "main"
                    },
                    transitionSpec = {
                        (fadeIn(tween(200)) + slideInVertically(tween(250)) { -16 }) togetherWith fadeOut(tween(150))
                    },
                    label = "header_bar",
                ) { mode ->
                    when (mode) {
                        "fav" -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { vm.selectTab(MainTab.CHATS) },
                                modifier = Modifier.testTag("fav_back_button"),
                            ) {
                                Icon(
                                    imageVector = BunchIcons.ArrowLeftLine,
                                    contentDescription = "Back to chats",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Text(
                                text = "Favourites",
                                color = Color.White,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.5.sp,
                            )
                        }

                        "sel" -> {
                            val singleRow = selectedRows.singleOrNull()
                            val allPinned = actionableRows.isNotEmpty() && actionableRows.all { it.isPinned }
                            val allFav = actionableRows.isNotEmpty() && actionableRows.all { it.isFav }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { vm.clearSelectedChatRows() }) {
                                    Icon(
                                        imageVector = BunchIcons.CloseLine,
                                        contentDescription = "Cancel selection",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Text(
                                    text = if (singleRow != null) singleRow.name else "${selectedRows.size} selected",
                                    color = Color.White,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (17f * uiScale).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (actionableRows.isNotEmpty()) {
                                    IconButton(
                                        onClick = { vm.deleteSelectedRow() },
                                        modifier = Modifier.testTag("sel_delete"),
                                    ) {
                                        Icon(
                                            imageVector = BunchIcons.Delete2Fill,
                                            contentDescription = if (actionableRows.size == 1) "Delete chat" else "Delete selected chats",
                                            tint = LagoonChatDanger,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.togglePinSelectedRow() },
                                        modifier = Modifier.testTag("sel_pin"),
                                    ) {
                                        Icon(
                                            imageVector = if (allPinned) BunchIcons.PinLine else BunchIcons.PinFill,
                                            contentDescription = if (allPinned) "Unpin chat" else "Pin chat",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.toggleFavSelectedRow() },
                                        modifier = Modifier.testTag("sel_fav"),
                                    ) {
                                        Icon(
                                            imageVector = if (allFav) BunchIcons.HeartFill else BunchIcons.HeartLine,
                                            contentDescription = if (allFav) "Remove from favourites" else "Add to favourites",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.openSelectedRowMore() },
                                        modifier = Modifier.testTag("sel_more"),
                                    ) {
                                        Icon(
                                            imageVector = BunchIcons.More2Fill,
                                            contentDescription = "More options",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                        }

                        else -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BunchLogoWordmark(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .height(40.dp * uiScale)
                                    .widthIn(max = 195.dp * uiScale),
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    val coords = themeBtnCoords.coordinates
                                    val center = if (coords != null && coords.isAttached) {
                                        val bounds = coords.boundsInRoot()
                                        Offset(bounds.center.x, bounds.center.y)
                                    } else {
                                        Offset.Zero
                                    }
                                    onToggleThemeWithReveal(center)
                                },
                                modifier = Modifier
                                    .themeToggleCoordinates(themeBtnCoords)
                                    .testTag("theme_toggle_button"),
                            ) {
                                Icon(
                                    imageVector = if (colors.isDark) BunchIcons.SunFill else BunchIcons.MoonFill,
                                    contentDescription = if (colors.isDark) "Switch to light theme" else "Switch to dark theme",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(
                                onClick = { vm.setMainMenuOpen(!state.showMainMenu) },
                                modifier = Modifier.testTag("more_options_button"),
                            ) {
                                Icon(
                                    imageVector = BunchIcons.More2Fill,
                                    contentDescription = "More options",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                // Search bar (hidden on Settings tab and while selecting a row)
                if (state.currentTab != MainTab.SETTINGS && !isSelecting) {
                    Spacer(modifier = Modifier.height(10.dp * uiScale))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((48f * uiScale).coerceAtLeast(44f).dp)
                            .clip(CircleShape)
                            .background(LightSearchBg)
                            .padding(start = 16.dp, end = if (state.searchQuery.isNotEmpty()) 4.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = BunchIcons.SearchLine,
                            contentDescription = "Search",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "Search for things",
                                    color = LightSearchPlaceholder,
                                    fontFamily = HankenGrotesk,
                                    fontSize = (15.5f * uiScale).sp,
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = { vm.setMainSearchQuery(it) },
                                singleLine = true,
                                cursorBrush = SolidColor(Color.White),
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontFamily = HankenGrotesk,
                                    fontSize = (15.5f * uiScale).sp,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("main_search_input"),
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { vm.setMainSearchQuery("") }) {
                                Icon(
                                    imageVector = BunchIcons.CloseLine,
                                    contentDescription = "Clear search",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Tab body with directional horizontal slide matching HTML `slide($('#list'), dir>0?'60px':'-60px')`
            AnimatedContent(
                targetState = state.currentTab,
                transitionSpec = {
                    val dir = if (state.tabSlideDir >= 0) 1 else -1
                    (fadeIn(tween(260)) + slideInHorizontally(
                        tween(280, easing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f))
                    ) { 60 * dir }) togetherWith fadeOut(tween(150))
                },
                modifier = Modifier.weight(1f),
                label = "main_tab_body",
            ) { activeTab ->
                if (activeTab == MainTab.SETTINGS) {
                    SettingsHomeList(onSelect = { vm.openSettingsScreen(it) })
                } else {
                    ChatListBody(
                        tab = activeTab,
                        state = state,
                        vm = vm,
                    )
                }
            }
        }

        // FAB (visible on Chats & Groups only)
        AnimatedVisibility(
            visible = state.currentTab == MainTab.CHATS || state.currentTab == MainTab.GROUPS,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 84.dp),
        ) {
            Box(
                modifier = Modifier
                    .size((60f * uiScale).coerceAtLeast(50f).dp)
                    .clip(CircleShape)
                    .background(colors.fab)
                    .clickable { vm.openNewChatList() }
                    .testTag("new_chat_fab"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = BunchIcons.AddFill,
                    contentDescription = "Start something new",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        // Overflow menu matching `.menu`
        AnimatedVisibility(
            visible = state.showMainMenu,
            enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.92f, animationSpec = tween(200, easing = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f))),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 58.dp, end = 8.dp),
        ) {
            Surface(
                color = if (colors.isDark) colors.surface else Color.White,
                shape = RoundedCornerShape(9.dp),
                shadowElevation = 8.dp,
                modifier = Modifier.width(220.dp),
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    val items = listOf(
                        "Read all" to false,
                        "Favourites" to false,
                        "About us" to false,
                        "Contact us" to false,
                        "Report a problem" to false,
                        "Log out" to true,
                    )
                    items.forEach { (label, isDanger) ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    vm.setMainMenuOpen(false)
                                    when (label) {
                                        "Read all" -> vm.markAllRead()
                                        "Favourites" -> vm.selectTab(MainTab.FAVOURITES)
                                        "About us" -> vm.openSettingsScreen("about")
                                        "Contact us" -> vm.openSettingsScreen("contact")
                                        "Report a problem" -> vm.openFeedbackSheet()
                                        "Log out" -> vm.promptLogout()
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = label,
                                color = if (isDanger) colors.danger else colors.ink,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.5.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
