package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.BunchFormatting
import com.example.data.DELETED_MESSAGE_TEXT
import com.example.data.ChatItem
import com.example.data.ChatMessage
import com.example.data.MsgStatus
import com.example.ui.components.AvatarPhoto
import com.example.ui.components.BunchIcons
import com.example.ui.components.MessageStatusIcon
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import com.example.ui.theme.senderColor
import kotlinx.coroutines.launch



@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatMessageRow(
    chat: ChatItem,
    message: ChatMessage,
    dateHeader: String?,
    isSelectedProvider: () -> Boolean,
    showPickerProvider: () -> Boolean,
    isFirstVisible: Boolean,
    animateEntrance: Boolean,
    searchQuery: String,
    fontScale: Float,
    defaultEmoji: String,
    meName: String,
    mePhoto: String?,
    senderPic: String?,
    context: Context,
    density: Density,
    haptics: HapticFeedback,
    onSelect: () -> Unit,
    onTapBubble: () -> Unit,
    onDoubleTapBubble: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onFileClick: () -> Unit,
    onVotePoll: (String) -> Unit,
    onOpenSharedContact: (String) -> Unit,
) {
    val colors = BunchTheme.colors
    val isSelected = isSelectedProvider()
    val showPicker = showPickerProvider()
    val highlightedText = remember(message.text, searchQuery) {
        highlightQuery(message.text, searchQuery)
    }
    val slideOffset = remember(message.id) { Animatable(if (animateEntrance) 16f else 0f) }
    val alphaAnim = remember(message.id) { Animatable(if (animateEntrance) 0.3f else 1f) }

    LaunchedEffect(animateEntrance) {
        if (animateEntrance) {
            launch { slideOffset.animateTo(0f, tween(280, easing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f))) }
            launch { alphaAnim.animateTo(1f, tween(260)) }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!dateHeader.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.chip)
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = dateHeader,
                        color = colors.soft,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.8.sp,
                    )
                }
            }
        }

        if (message.isDeleted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = message.text.ifBlank { DELETED_MESSAGE_TEXT },
                    color = colors.soft.copy(alpha = 0.75f),
                    fontFamily = HankenGrotesk,
                    fontStyle = FontStyle.Italic,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
            return
        }

        if (message.isSystem) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = message.text,
                    color = colors.soft,
                    fontFamily = HankenGrotesk,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
            return
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isSelected) colors.hot.copy(alpha = 0.22f) else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .graphicsLayer {
                    translationY = slideOffset.value.dp.toPx()
                    alpha = alphaAnim.value
                },
        ) {
            // Floating reaction picker rendered in a Popup so surrounding bubbles NEVER shift
            if (showPicker) {
                val popupOffsetY = remember(isFirstVisible, density) {
                    with(density) { (if (isFirstVisible) 52.dp else (-54).dp).roundToPx() }
                }
                Popup(
                    alignment = if (message.isMe) Alignment.TopEnd else Alignment.TopStart,
                    offset = IntOffset(0, popupOffsetY),
                    onDismissRequest = onTapBubble,
                    // Compose's PopupLayout consumes outside ACTION_OUTSIDE touches when
                    // dismissOnClickOutside=true and calls onDismissRequest (which clears
                    // selection). On some OEM Android builds (e.g. Xiaomi) that popup touch
                    // is swallowed before the underlying window sees it, so taps on the
                    // header's forward/pin/delete buttons only dismiss the picker instead
                    // of firing the button. Outside taps still clear selection through the
                    // screen's own click handlers, so keep outside touches pass-through.
                    properties = PopupProperties(
                        focusable = false,
                        clippingEnabled = false,
                        dismissOnClickOutside = false,
                    ),
                ) {
                    ReactionPickerPill(
                        defaultEmoji = defaultEmoji,
                        onReact = onReact,
                        onReply = onReply,
                        onCopy = onCopy,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = if (message.isMe) Alignment.End else Alignment.Start,
            ) {

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.widthIn(max = if (chat.isGroup) 350.dp else 320.dp),
                ) {
                    if (chat.isGroup && !message.isMe) {
                        AvatarPhoto(
                            photoRef = senderPic,
                            name = message.sender,
                            size = 30.dp,
                            colorIndex = kotlin.math.abs(message.sender.hashCode()) % 6,
                        )
                    }

                    // Message bubble
                    val bubbleShape = if (message.isMe) {
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
                    } else {
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
                    }
                    val bubbleBg = when {
                        message.isSecurityAlert -> colors.danger.copy(alpha = if (colors.isDark) 0.28f else 0.13f)
                        message.isMe -> colors.bubbleMe
                        else -> colors.chip
                    }
                    val bubbleFg = when {
                        message.isSecurityAlert -> colors.danger
                        message.isMe -> Color.White
                        else -> colors.ink
                    }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(bubbleShape)
                        .background(bubbleBg)
                        .combinedClickable(
                            onClick = onTapBubble,
                            onDoubleClick = onDoubleTapBubble,
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelect()
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    if (chat.isGroup && !message.isMe && message.sender.isNotBlank()) {
                        Text(
                            text = message.sender,
                            color = senderColor(message.sender, colors.isDark),
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.4.sp,
                        )
                    }
                    if (message.forwarded) {
                        Text(
                            text = "Forwarded",
                            color = bubbleFg.copy(alpha = 0.7f),
                            fontFamily = HankenGrotesk,
                            fontStyle = FontStyle.Italic,
                            fontSize = 12.sp,
                        )
                    }
                    if (message.isSecurityAlert) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 4.dp),
                        ) {
                            Icon(
                                imageVector = BunchIcons.ForbidCircleLine,
                                contentDescription = "Security alert",
                                tint = colors.danger,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Bunch · Security alert",
                                color = colors.danger,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                    if (!message.quote.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x33888888))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = message.quote,
                                color = bubbleFg,
                                fontFamily = HankenGrotesk,
                                fontSize = 13.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    when {
                        message.poll != null -> {
                            PollBubbleContent(
                                poll = message.poll,
                                meName = meName,
                                bubbleFg = bubbleFg,
                                isMe = message.isMe,
                                onVote = onVotePoll,
                            )
                        }
                        message.sharedContact != null -> {
                            SharedContactBubbleContent(
                                contact = message.sharedContact,
                                bubbleFg = bubbleFg,
                                isMe = message.isMe,
                                onClick = { onOpenSharedContact(message.sharedContact.name) },
                            )
                        }
                        message.file != null -> {
                            val file = message.file
                            val ext = BunchFormatting.fileExtension(message.text)
                            when {
                                file.isImage && !file.uriString.isNullOrBlank() -> {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 180.dp, max = 250.dp)
                                            .clickable { onFileClick() },
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 140.dp, max = 250.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x22000000)),
                                        ) {
                                            AsyncImage(
                                                model = remember(file.uriString) {
                                                    ImageRequest.Builder(context)
                                                        .data(file.uriString)
                                                        .size(640, 640)
                                                        .build()
                                                },
                                                contentDescription = message.text,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 140.dp, max = 250.dp),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(6.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.Black.copy(alpha = 0.55f))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = file.size,
                                                    color = Color.White,
                                                    fontFamily = HankenGrotesk,
                                                    fontSize = 11.sp,
                                                )
                                            }
                                        }
                                        if (message.text.isNotBlank() && message.text != "attachment") {
                                            Text(
                                                text = highlightedText,
                                                color = bubbleFg.copy(alpha = 0.9f),
                                                fontFamily = HankenGrotesk,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                file.isVideo -> {
                                    Row(
                                        modifier = Modifier
                                            .widthIn(min = 210.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0x33888888))
                                            .clickable { onFileClick() }
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.Black.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayCircle,
                                                contentDescription = "Play video",
                                                tint = bubbleFg,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = highlightedText,
                                                color = bubbleFg,
                                                fontFamily = HankenGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.4.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "Video · $ext · ${file.size}",
                                                color = bubbleFg.copy(alpha = 0.78f),
                                                fontFamily = HankenGrotesk,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Row(
                                        modifier = Modifier
                                            .widthIn(min = 200.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x33888888))
                                            .clickable { onFileClick() }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = BunchIcons.FileFill,
                                            contentDescription = "File",
                                            tint = bubbleFg,
                                            modifier = Modifier.size(32.dp),
                                        )
                                        Column {
                                            Text(
                                                text = highlightedText,
                                                color = bubbleFg,
                                                fontFamily = HankenGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.4.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "$ext file, ${file.size}",
                                                color = bubbleFg.copy(alpha = 0.75f),
                                                fontFamily = HankenGrotesk,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = highlightedText,
                                color = bubbleFg,
                                fontFamily = HankenGrotesk,
                                fontSize = (16f * fontScale).sp,
                                lineHeight = (22f * fontScale).sp,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (message.pinned) {
                            Icon(
                                imageVector = BunchIcons.PinFill,
                                contentDescription = "Pinned",
                                tint = bubbleFg.copy(alpha = 0.8f),
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Text(
                            text = BunchFormatting.formatTime12(message.time),
                            color = bubbleFg.copy(alpha = 0.8f),
                            fontFamily = HankenGrotesk,
                            fontSize = 11.2.sp,
                        )
                    }
                }

                if (message.isMe) {
                    val st = message.status ?: MsgStatus.SENT
                    MessageStatusIcon(
                        status = st,
                        deliveredTint = colors.soft,
                        readTint = colors.hot,
                        size = 16.dp,
                    )
                    if (chat.isGroup) {
                        AvatarPhoto(
                            photoRef = mePhoto,
                            name = meName,
                            size = 30.dp,
                            colorIndex = 0,
                        )
                    }
                }
                }

                if (message.reactions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .padding(top = 2.dp, start = if (chat.isGroup && !message.isMe) 34.dp else 8.dp, end = if (chat.isGroup && message.isMe) 34.dp else 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        message.reactions.forEach { (emoji, count) ->
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 24.dp)
                                    .clip(CircleShape)
                                    .background(colors.chip)
                                    .clickable { onReact(emoji) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$emoji $count",
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontSize = 11.5.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun messageContentType(message: ChatMessage): String = when {
    message.isDeleted -> "deleted"
    message.isSystem -> "system"
    message.poll != null -> "poll"
    message.sharedContact != null -> "shared_contact"
    message.file?.isImage == true -> "image"
    message.file?.isVideo == true -> "video"
    message.file != null -> "file"
    else -> "text"
}

internal fun highlightQuery(text: String, query: String): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var start = 0
        val lowerText = text.lowercase()
        val lowerQ = query.lowercase()
        while (true) {
            val idx = lowerText.indexOf(lowerQ, start)
            if (idx < 0) break
            addStyle(
                style = SpanStyle(
                    background = Color(0xFFFFE58F),
                    color = Color(0xFF062B33),
                ),
                start = idx,
                end = idx + lowerQ.length,
            )
            start = idx + lowerQ.length
        }
    }
}
