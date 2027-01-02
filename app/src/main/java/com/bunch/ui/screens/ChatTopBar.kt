package com.bunch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.BunchFormatting
import com.bunch.data.ChatItem
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.components.ChatAvatar
import com.bunch.ui.theme.AvatarLightBg0
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LagoonChatDanger
import com.bunch.ui.theme.LightSearchBg
import com.bunch.ui.theme.LightSearchPlaceholder
import androidx.compose.runtime.Composable



@Composable
internal fun ChatTopBar(
    chat: ChatItem,
    state: BunchUiState,
    vm: BunchViewModel,
) {
    val colors = BunchTheme.colors
    val selId = state.selectedMessageId
    val history = chat.history.orEmpty()
    if (selId != null) {
        val selMsg = history.firstOrNull { it.id == selId }
        val actionable = selMsg != null && !selMsg.isDeleted && !selMsg.isSystem
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 2.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { vm.selectMessageById(null) },
                modifier = Modifier.testTag("msg_selection_close_btn"),
            ) {
                Icon(
                    imageVector = BunchIcons.CloseLine,
                    contentDescription = "Clear selection",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = "1 selected",
                color = Color.White,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            if (actionable && !selMsg.isSecurityAlert) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(end = 2.dp)
                        .clip(CircleShape)
                        .clickable { vm.openForwardOverlay(selMsg) }
                        .padding(horizontal = 4.dp)
                        .testTag("msg_forward_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = BunchIcons.ShareForwardLine,
                            contentDescription = "Forward message",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Forward",
                            color = Color.White,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (actionable && !chat.isSupport && !selMsg.isSecurityAlert) {
                IconButton(
                    onClick = { vm.togglePinSelectedMessage() },
                    modifier = Modifier.testTag("msg_pin_btn"),
                ) {
                    Icon(
                        imageVector = if (selMsg.pinned) BunchIcons.PinLine else BunchIcons.PinFill,
                        contentDescription = if (selMsg.pinned) "Unpin message" else "Pin message",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (actionable) {
                IconButton(
                    onClick = { vm.deleteSelectedMessage() },
                    modifier = Modifier.testTag("msg_delete_btn"),
                ) {
                    Icon(
                        imageVector = BunchIcons.Delete2Fill,
                        contentDescription = "Delete message",
                        tint = LagoonChatDanger,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = { vm.closeChat() },
            modifier = Modifier.testTag("chat_back_button"),
        ) {
            Icon(
                imageVector = BunchIcons.ArrowLeftLine,
                contentDescription = "Back to chats",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }

        if (state.chatSearchOpen) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(LightSearchBg)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (state.chatSearchQuery.isEmpty()) {
                        Text(
                            text = "Search in this chat",
                            color = LightSearchPlaceholder,
                            fontFamily = HankenGrotesk,
                            fontSize = 15.sp,
                        )
                    }
                    BasicTextField(
                        value = state.chatSearchQuery,
                        onValueChange = { vm.setChatSearchQuery(it) },
                        singleLine = true,
                        cursorBrush = SolidColor(Color.White),
                        textStyle = TextStyle(
                            color = Color.White,
                            fontFamily = HankenGrotesk,
                            fontSize = 15.sp,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_search_input"),
                    )
                }
            }
            IconButton(onClick = { vm.toggleChatSearch() }) {
                Icon(
                    imageVector = BunchIcons.CloseLine,
                    contentDescription = "Close search",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { vm.openProfile(chat.id) }
                    .padding(vertical = 4.dp)
                    .testTag("chat_header_profile"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChatAvatar(
                    avatars = chat.avatar,
                    name = chat.name,
                    size = 40.dp,
                    colorIndex = chat.colorIndex,
                    forceColors = AvatarLightBg0 to colors.tabActive,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chat.name,
                        color = Color.White,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            chat.isSupport -> "Support"
                            chat.isGroup -> if (chat.members.size == 1) "1 member" else "${chat.members.size} members"
                            chat.isOnline -> "Online"
                            chat.lastSeen != null -> {
                                val raw = chat.lastSeen.trim()
                                if (raw.startsWith("last seen", ignoreCase = true)) {
                                    raw.replaceFirstChar { it.uppercaseChar() }
                                } else {
                                    "Last seen ${BunchFormatting.formatTime12(raw)}"
                                }
                            }
                            else -> "Offline"
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        fontFamily = HankenGrotesk,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(
                onClick = { vm.toggleChatSearch() },
                modifier = Modifier.testTag("chat_search_button"),
            ) {
                Icon(
                    imageVector = BunchIcons.SearchLine,
                    contentDescription = "Search messages",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = { vm.toggleActiveChatFav() },
                modifier = Modifier.testTag("chat_fav_button"),
            ) {
                Icon(
                    imageVector = if (chat.isFav) BunchIcons.HeartFill else BunchIcons.HeartLine,
                    contentDescription = "Favourite",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = { vm.openChatMoreSheet() },
                modifier = Modifier.testTag("chat_more_button"),
            ) {
                Icon(
                    imageVector = BunchIcons.More2Fill,
                    contentDescription = "Chat options",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
