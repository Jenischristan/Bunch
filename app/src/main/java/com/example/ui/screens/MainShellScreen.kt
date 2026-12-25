package com.example.ui.screens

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
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BunchFormatting
import com.example.data.ChatItem
import com.example.data.MainTab
import com.example.data.MsgStatus
import com.example.data.PreviewMode
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.BunchIcons
import com.example.ui.components.BunchLogoWordmark
import com.example.ui.components.BunchAnimatedCat
import com.example.ui.components.BunchCatAnim
import com.example.ui.components.BunchStateView
import com.example.ui.components.ChatAvatar
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import com.example.ui.theme.LagoonChatDanger
import com.example.ui.theme.LightSearchBg
import com.example.ui.theme.LightSearchPlaceholder

@Composable
fun MainShellScreen(
    state: BunchUiState,
    vm: BunchViewModel,
    onToggleThemeWithReveal: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var themeBtnCenter by remember { mutableStateOf(Offset.Zero) }
    val selectedRow = state.selectedChatRow

    BackHandler(enabled = state.showMainMenu || selectedRow != null || state.currentTab == MainTab.FAVOURITES) {
        when {
            state.showMainMenu -> vm.setMainMenuOpen(false)
            selectedRow != null -> vm.selectChatRow(null)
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
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            ) {
                AnimatedContent(
                    targetState = when {
                        selectedRow != null -> "sel"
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
                            val row = selectedRow
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { vm.selectChatRow(null) }) {
                                    Icon(
                                        imageVector = BunchIcons.CloseLine,
                                        contentDescription = "Cancel selection",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Text(
                                    text = row?.name.orEmpty(),
                                    color = Color.White,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { vm.deleteSelectedRow() },
                                    modifier = Modifier.testTag("sel_delete"),
                                ) {
                                    Icon(
                                        imageVector = BunchIcons.Delete2Fill,
                                        contentDescription = "Delete chat",
                                        tint = LagoonChatDanger,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { vm.togglePinSelectedRow() },
                                    modifier = Modifier.testTag("sel_pin"),
                                ) {
                                    Icon(
                                        imageVector = if (row?.isPinned == true) BunchIcons.PinLine else BunchIcons.PinFill,
                                        contentDescription = if (row?.isPinned == true) "Unpin chat" else "Pin chat",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { vm.toggleFavSelectedRow() },
                                    modifier = Modifier.testTag("sel_fav"),
                                ) {
                                    Icon(
                                        imageVector = if (row?.isFav == true) BunchIcons.HeartFill else BunchIcons.HeartLine,
                                        contentDescription = if (row?.isFav == true) "Remove from favourites" else "Add to favourites",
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

                        else -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BunchLogoWordmark(
                                modifier = Modifier
                                    .height(40.dp)
                                    .width(195.dp),
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { onToggleThemeWithReveal(themeBtnCenter) },
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        val pos = coords.positionInRoot()
                                        themeBtnCenter = Offset(
                                            pos.x + coords.size.width / 2f,
                                            pos.y + coords.size.height / 2f,
                                        )
                                    }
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

                // Search bar (hidden on Settings tab)
                if (state.currentTab != MainTab.SETTINGS) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(LightSearchBg)
                            .padding(horizontal = 16.dp),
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
                                    fontSize = 15.5.sp,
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
                                    fontSize = 15.5.sp,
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
                    .size(60.dp)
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
                shadowElevation = 0.dp,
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

@Composable
private fun ChatListBody(
    tab: MainTab,
    state: BunchUiState,
    vm: BunchViewModel,
) {
    val colors = BunchTheme.colors
    val haptics = LocalHapticFeedback.current

    when (state.previewMode) {
        PreviewMode.LOADING -> {
            Column(
                modifier = Modifier.fillMaxSize().padding(top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BunchAnimatedCat(
                    anim = BunchCatAnim.RUNNING,
                    modifier = Modifier.size(128.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                repeat(5) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(54.dp).clip(CircleShape).background(colors.fill))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.fill),
                        )
                    }
                }
            }
        }

        PreviewMode.ERROR -> {
            BunchStateView(
                title = "Chats didn’t load",
                subtitle = "Check your connection, then try again.",
                buttonLabel = "Try again",
                onButtonClick = { vm.retryLoadChats() },
                catAnim = BunchCatAnim.ROLLING,
            )
        }

        else -> {
            val q = state.searchQuery.trim().lowercase()
            val filtered = remember(state.chats, tab, q, state.previewMode) {
                if (state.previewMode == PreviewMode.EMPTY) emptyList()
                else state.chats
                    .filter { c ->
                        val matchesTab = when (tab) {
                            MainTab.GROUPS -> c.isGroup
                            MainTab.FAVOURITES -> c.isFav
                            else -> true
                        }
                        matchesTab && (c.name + c.lastMessage).lowercase().contains(q)
                    }
                    .sortedByDescending { if (it.isPinned) 1 else 0 }
            }

            if (filtered.isEmpty()) {
                val (h, p, anim) = if (q.isNotEmpty()) {
                    Triple("No matches", "Try a different name or word.", BunchCatAnim.ROLLING)
                } else when (tab) {
                    MainTab.GROUPS -> Triple("No groups yet", "Tap + to start a group.", BunchCatAnim.SLEEPING)
                    MainTab.FAVOURITES -> Triple("No favourites yet", "Touch and hold a chat to add it.", BunchCatAnim.LOVE_JUMP)
                    else -> Triple("No chats yet", "Tap + to start your first one.", BunchCatAnim.SLEEPING)
                }
                BunchStateView(title = h, subtitle = p, catAnim = anim)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_list"),
                    contentPadding = PaddingValues(top = 22.dp, bottom = 104.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ChatRowItem(
                            item = item,
                            isSelected = state.selectedChatRowId == item.id,
                            onClick = {
                                if (state.selectedChatRowId != null) {
                                    vm.selectChatRow(if (state.selectedChatRowId == item.id) null else item.id)
                                } else {
                                    vm.openChat(item.id)
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.selectChatRow(item.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRowItem(
    item: ChatItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    val rowBg = if (isSelected) colors.hot.copy(alpha = 0.28f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(if (isSelected) RoundedCornerShape(16.dp) else RoundedCornerShape(0.dp))
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("chat_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChatAvatar(
            avatars = item.avatar,
            name = item.name,
            size = 54.dp,
            colorIndex = item.colorIndex,
            isOnline = item.isOnline,
            onlineBorderColor = colors.bg,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 17.3.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item.status?.let { st ->
                    val icon = if (st == MsgStatus.SENT) BunchIcons.CheckLine else BunchIcons.ChecksLine
                    val tint = if (st == MsgStatus.READ) colors.hot else colors.soft
                    Icon(
                        imageVector = icon,
                        contentDescription = st.name.lowercase(),
                        tint = tint,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = item.lastMessage,
                    color = colors.soft,
                    fontFamily = HankenGrotesk,
                    fontSize = 15.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Text(
                text = BunchFormatting.formatTime12(item.lastTime),
                color = if (item.unreadCount > 0) colors.hot else colors.soft,
                fontFamily = HankenGrotesk,
                fontWeight = if (item.unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                fontSize = 12.8.sp,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.height(22.dp),
            ) {
                if (item.isPinned) {
                    Icon(
                        imageVector = BunchIcons.PinFill,
                        contentDescription = "Pinned",
                        tint = colors.soft,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (item.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .widthIn(min = 22.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.tabActive)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (item.unreadCount > 99) "99+" else item.unreadCount.toString(),
                            color = Color.White,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHomeList(onSelect: (String) -> Unit) {
    val colors = BunchTheme.colors
    val menu: List<Triple<String, String, ImageVector>> = remember {
        listOf(
            Triple("devices", "Manage devices", BunchIcons.PhoneLine),
            Triple("account", "Account", BunchIcons.Edit2Line),
            Triple("privacy", "Privacy", BunchIcons.LockFill),
            Triple("chat", "Chat", BunchIcons.Chat3Fill),
            Triple("appearance", "Appearance", BunchIcons.SunFill),
            Triple("notify", "Notifications", BunchIcons.NotificationLine),
            Triple("storage", "Storage and data", BunchIcons.FileFill),
            Triple("help", "Help and feedback", BunchIcons.InformationLine),
        )
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_home_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 108.dp),
    ) {
        items(menu, key = { it.first }) { (key, label, icon) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(key) }
                    .padding(horizontal = 14.dp, vertical = 16.dp)
                    .testTag("settings_item_$key"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colors.ink,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = label,
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Medium,
                    fontSize = 19.sp,
                )
            }
        }
    }
}
