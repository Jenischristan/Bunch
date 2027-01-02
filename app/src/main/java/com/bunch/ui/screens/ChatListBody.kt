package com.bunch.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.BunchFormatting
import com.bunch.data.ChatItem
import com.bunch.data.MainTab
import com.bunch.data.PreviewMode
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.components.MessageStatusIcon
import com.bunch.ui.components.BunchAnimatedCat
import com.bunch.ui.components.BunchCatAnim
import com.bunch.ui.components.BunchStateView
import com.bunch.ui.components.ChatAvatar
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LocalUiScale



@Composable
internal fun ChatListBody(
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
            // Persistent offline status with a manual retry; the once-per-transition toast
            // still fires on the transition, but a flapping connection never spams it.
            if (state.isOffline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.fill)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = state.backendError ?: "Offline — showing saved chats",
                        fontSize = 12.5.sp,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { vm.retryLoadChats() },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Retry", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.hot)
                    }
                }
            }

            val q = state.searchQuery.trim().lowercase()
            val filtered = remember(state.chats, tab, q, state.previewMode) {
                if (state.previewMode == PreviewMode.EMPTY) emptyList()
                else state.chats
                    .filter { c ->
                        val hasMessages = c.lastMessage.isNotBlank() || c.history?.isNotEmpty() == true
                        val matchesTab = when (tab) {
                            // Newly created groups must appear immediately, even
                            // before anyone sends a chat message.
                            MainTab.GROUPS -> c.isGroup
                            MainTab.FAVOURITES -> c.isFav && hasMessages
                            else -> !c.isGroup && hasMessages
                        }
                        matchesTab && (
                            q.isEmpty() ||
                                c.name.contains(q, ignoreCase = true) ||
                                c.lastMessage.contains(q, ignoreCase = true)
                            )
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
                    items(filtered, key = { it.id }, contentType = { "chat_row" }) { item ->
                        ChatRowItem(
                            item = item,
                            isSelectedProvider = { item.id in state.selectedChatRowIds },
                            onClick = {
                                if (state.selectedChatRowIds.isNotEmpty()) {
                                    vm.toggleChatRowSelection(item.id)
                                } else {
                                    vm.openChat(item.id)
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.toggleChatRowSelection(item.id)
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

internal fun ChatRowItem(
    item: ChatItem,
    isSelectedProvider: () -> Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    val isSelected = isSelectedProvider()
    val rowBg = if (isSelected) colors.hot.copy(alpha = 0.28f) else Color.Transparent
    val avatarSize = 54.dp * uiScale

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isSelected) 8.dp else 0.dp, vertical = 3.dp)
            .clip(if (isSelected) RoundedCornerShape(16.dp) else RoundedCornerShape(0.dp))
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = if (isSelected) 8.dp else 16.dp * uiScale, vertical = 8.dp * uiScale)
            .testTag("chat_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp * uiScale),
    ) {
        Box(modifier = Modifier.size(avatarSize)) {
            ChatAvatar(
                avatars = item.avatar,
                name = item.name,
                size = avatarSize,
                colorIndex = item.colorIndex,
                isOnline = item.isOnline && !isSelected,
                onlineBorderColor = colors.bg,
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(colors.hot)
                        .border(2.dp, colors.bg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = if (colors.isDark) colors.bg else Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.name,
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = (17.3f * uiScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isMuted) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = "Muted",
                        tint = colors.soft,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (item.isBlocked) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Blocked",
                        tint = colors.danger,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(1.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item.status?.let { st ->
                    MessageStatusIcon(
                        status = st,
                        deliveredTint = colors.soft,
                        readTint = colors.hot,
                        size = 17.dp,
                    )
                }
                Text(
                    text = item.lastMessage.ifBlank {
                        if (item.isGroup) "No messages yet" else "Start a conversation"
                    },
                    color = colors.soft,
                    fontFamily = HankenGrotesk,
                    fontSize = (15.2f * uiScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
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
                fontSize = (12.8f * uiScale).sp,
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
