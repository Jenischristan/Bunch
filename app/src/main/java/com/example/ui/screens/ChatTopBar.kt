package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.example.data.BunchFormatting
import com.example.data.ChatItem
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.BunchIcons
import com.example.ui.components.ChatAvatar
import com.example.ui.theme.AvatarLightBg0
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import com.example.ui.theme.LagoonChatDanger
import com.example.ui.theme.LightSearchBg
import com.example.ui.theme.LightSearchPlaceholder
import androidx.compose.runtime.Composable



@Composable
internal fun ChatTopBar(
    chat: ChatItem,
    state: BunchUiState,
    vm: BunchViewModel,
) {
    val colors = BunchTheme.colors
    val selIdx = state.selectedMessageIndex
    val history = chat.history.orEmpty()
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
                            chat.isGroup -> "${chat.members.size} members"
                            chat.isOnline -> "Online"
                            chat.lastSeen != null -> "Last seen ${BunchFormatting.formatTime12(chat.lastSeen!!)}"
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

            if (selIdx != null) {
                val selMsg = history.getOrNull(selIdx)
                IconButton(
                    onClick = { if (selMsg != null) vm.openForwardOverlay(selMsg) },
                    modifier = Modifier.testTag("msg_forward_btn"),
                ) {
                    Icon(
                        imageVector = BunchIcons.ShareForwardLine,
                        contentDescription = "Forward message",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = { vm.togglePinSelectedMessage() },
                    modifier = Modifier.testTag("msg_pin_btn"),
                ) {
                    Icon(
                        imageVector = if (selMsg?.pinned == true) BunchIcons.PinLine else BunchIcons.PinFill,
                        contentDescription = if (selMsg?.pinned == true) "Unpin message" else "Pin message",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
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
            } else {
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
}
