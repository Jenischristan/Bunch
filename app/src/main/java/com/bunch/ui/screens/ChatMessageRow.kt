package com.bunch.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.bunch.data.BunchFormatting
import com.bunch.data.DELETED_MESSAGE_TEXT
import com.bunch.data.ChatItem
import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import com.bunch.ui.components.AvatarPhoto
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.components.DownloadActionBadge
import com.bunch.ui.components.DownloadBadgeState
import com.bunch.ui.components.MessageStatusIcon
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LocalUiScale
import com.bunch.ui.theme.senderColor
import kotlinx.coroutines.launch



@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChatMessageRow(
    chat: ChatItem,
    message: ChatMessage,
    dateHeader: String?,
    isSelectedProvider: () -> Boolean,
    showPickerProvider: () -> Boolean,
    isFirstVisibleProvider: () -> Boolean,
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
    downloadProgress: Float? = null,
    downloadHasTotalSize: Boolean = true,
    isDownloaded: Boolean = false,
    showDoneTick: Boolean = false,
    onDownloadClick: () -> Unit = onFileClick,
    onPendingStatusClick: () -> Unit = {},
    onEntranceDone: () -> Unit = {},
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    val isSelected = isSelectedProvider()
    val showPicker = showPickerProvider()
    val highlightedText = remember(message.text, searchQuery) {
        highlightQuery(message.text, searchQuery)
    }
    val slideOffset = remember(message.id) { Animatable(if (animateEntrance) 16f else 0f) }
    val alphaAnim = remember(message.id) { Animatable(if (animateEntrance) 0.3f else 1f) }

    LaunchedEffect(animateEntrance) {
        if (animateEntrance) {
            val j1 = launch { slideOffset.animateTo(0f, tween(280, easing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f))) }
            val j2 = launch { alphaAnim.animateTo(1f, tween(260)) }
            j1.join()
            j2.join()
            onEntranceDone()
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
                val popupOffsetY = with(density) {
                    (if (isFirstVisibleProvider()) 52.dp else (-54).dp).roundToPx()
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
                        clippingEnabled = true,
                        dismissOnClickOutside = false,
                    ),
                ) {
                    ReactionPickerPill(
                        defaultEmoji = defaultEmoji,
                        showReactions = !chat.isSupport && !message.isSecurityAlert,
                        showReply = !chat.isSupport && !message.isSecurityAlert,
                        showCopy = message.text.isNotBlank() && message.poll == null && message.sharedContact == null,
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
                    modifier = Modifier
                        .padding(
                            start = if (message.isMe) 32.dp else 0.dp,
                            end = if (message.isMe) 0.dp else 32.dp,
                        )
                        .widthIn(max = if (chat.isGroup) 350.dp else 320.dp),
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
                            val displayName = file.fileName.ifBlank {
                                message.text.takeIf { it.isNotBlank() && it != "attachment" } ?: "Attachment"
                            }
                            val highlightedFileName = remember(displayName, searchQuery) {
                                highlightQuery(displayName, searchQuery)
                            }
                            val ext = remember(displayName) { BunchFormatting.fileExtension(displayName) }
                            val dlState = when {
                                downloadProgress != null -> DownloadBadgeState.DOWNLOADING
                                isDownloaded -> DownloadBadgeState.DONE
                                else -> DownloadBadgeState.IDLE
                            }
                            val dlPercent = ((downloadProgress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                            val showDownloadBadge = !message.isMe && !file.isVisualMedia
                            val renderDownloadBadge = showDownloadBadge && (dlState != DownloadBadgeState.DONE || showDoneTick)
                            val mediaDetail = remember(ext, file.size) {
                                listOfNotNull(
                                    ext.takeIf { it.isNotBlank() },
                                    file.size.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                            }
                            val fileCardBg = if (message.isMe) Color.White.copy(alpha = 0.16f) else colors.fill
                            when {
                                file.isImage || file.isGif -> {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 160.dp * uiScale, max = 250.dp * uiScale)
                                            .clickable { onFileClick() },
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 148.dp, max = 250.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x2A000000)),
                                        ) {
                                            if (!file.uriString.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = remember(file.uriString) {
                                                        ImageRequest.Builder(context)
                                                            .data(file.uriString)
                                                            .size(640, 640)
                                                            .build()
                                                    },
                                                    contentDescription = displayName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 148.dp, max = 250.dp),
                                                )
                                            } else {
                                                Column(
                                                    modifier = Modifier
                                                        .align(Alignment.Center)
                                                        .padding(16.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = BunchIcons.FileFill,
                                                        contentDescription = displayName,
                                                        tint = bubbleFg.copy(alpha = 0.8f),
                                                        modifier = Modifier.size(34.dp),
                                                    )
                                                    Text(
                                                        text = displayName,
                                                        color = bubbleFg.copy(alpha = 0.9f),
                                                        fontFamily = HankenGrotesk,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 13.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            if (file.isGif || file.size.isNotBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(6.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(Color.Black.copy(alpha = 0.55f))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                                ) {
                                                    Text(
                                                        text = if (file.isGif) "GIF" else file.size,
                                                        color = Color.White,
                                                        fontFamily = HankenGrotesk,
                                                        fontWeight = if (file.isGif) FontWeight.Bold else FontWeight.Normal,
                                                        fontSize = 11.sp,
                                                    )
                                                }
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
                                            .widthIn(min = 168.dp * uiScale)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(fileCardBg)
                                            .clickable { onFileClick() }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                        Column(modifier = Modifier.weight(1f, fill = false)) {
                                            Text(
                                                text = highlightedFileName,
                                                color = bubbleFg,
                                                fontFamily = HankenGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.4.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = if (mediaDetail.isNotBlank()) "Video · $mediaDetail" else "Video",
                                                color = bubbleFg.copy(alpha = 0.8f),
                                                fontFamily = HankenGrotesk,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Row(
                                        modifier = Modifier
                                            .widthIn(min = 168.dp * uiScale)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(fileCardBg)
                                            .clickable { onFileClick() }
                                            .padding(start = 10.dp, end = if (renderDownloadBadge) 6.dp else 12.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = BunchIcons.FileFill,
                                            contentDescription = "File",
                                            tint = bubbleFg,
                                            modifier = Modifier.size(30.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f, fill = false)) {
                                            Text(
                                                text = highlightedFileName,
                                                color = bubbleFg,
                                                fontFamily = HankenGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.4.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = if (!showDownloadBadge) {
                                                    if (mediaDetail.isNotBlank()) "$mediaDetail" else "File"
                                                } else when (dlState) {
                                                    DownloadBadgeState.DOWNLOADING -> if (downloadHasTotalSize && dlPercent > 0) "Downloading… $dlPercent%" else "Downloading…"
                                                    DownloadBadgeState.DONE -> "Saved · Tap to open"
                                                    DownloadBadgeState.IDLE -> if (mediaDetail.isNotBlank()) "$ext file, ${file.size}" else file.size
                                                },
                                                color = bubbleFg.copy(alpha = 0.78f),
                                                fontFamily = HankenGrotesk,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        AnimatedVisibility(
                                            visible = renderDownloadBadge,
                                            enter = fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.8f),
                                            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.8f),
                                        ) {
                                            DownloadActionBadge(
                                                state = dlState,
                                                progress = downloadProgress ?: 0f,
                                                hasTotalSize = downloadHasTotalSize,
                                                onClick = onDownloadClick,
                                                containerColor = colors.hot.copy(alpha = 0.14f),
                                                doneContainerColor = colors.hot,
                                                contentColor = colors.hot,
                                                doneContentColor = if (colors.isDark) colors.bg else Color.White,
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
                                fontSize = (16f * fontScale * uiScale).sp,
                                lineHeight = (22f * fontScale * uiScale).sp,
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
                        val formattedTime = remember(message.time) {
                            BunchFormatting.formatTime12(message.time)
                        }
                        Text(
                            text = formattedTime,
                            color = bubbleFg.copy(alpha = 0.8f),
                            fontFamily = HankenGrotesk,
                            fontSize = 11.2.sp,
                        )
                    }
                }

                if (message.isMe) {
                    val st = message.status ?: MsgStatus.SENT
                    if (st == MsgStatus.PENDING) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onPendingStatusClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            MessageStatusIcon(
                                status = st,
                                deliveredTint = colors.soft,
                                readTint = colors.hot,
                                size = 18.dp,
                            )
                        }
                    } else {
                        MessageStatusIcon(
                            status = st,
                            deliveredTint = colors.soft,
                            readTint = colors.hot,
                            size = 16.dp,
                        )
                    }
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
                    FlowRow(
                        modifier = Modifier
                            .padding(
                                top = 4.dp,
                                start = if (chat.isGroup && !message.isMe) 34.dp else 8.dp,
                                end = if (chat.isGroup && message.isMe) 34.dp else 8.dp,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        message.reactions.forEach { (emoji, count) ->
                            val isMine = message.myReaction == emoji
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 28.dp)
                                    .clip(CircleShape)
                                    .background(if (isMine) colors.hot.copy(alpha = 0.24f) else colors.chip)
                                    .clickable { onReact(emoji) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$emoji $count",
                                    color = if (isMine) colors.hot else colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = if (isMine) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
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
    if (query.isBlank() || text.isEmpty()) return AnnotatedString(text)
    val style = SpanStyle(
        background = Color(0xFFFFE58F),
        color = Color(0xFF062B33),
    )
    val firstIdx = text.indexOf(query, startIndex = 0, ignoreCase = true)
    if (firstIdx < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var idx = firstIdx
        val qLen = query.length
        while (idx >= 0) {
            val end = (idx + qLen).coerceAtMost(text.length)
            if (end > idx) {
                addStyle(style = style, start = idx, end = end)
            }
            idx = text.indexOf(query, startIndex = end, ignoreCase = true)
        }
    }
}
