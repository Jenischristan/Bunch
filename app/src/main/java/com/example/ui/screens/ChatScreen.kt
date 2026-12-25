package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.example.data.ChatItem
import com.example.data.ChatMessage
import com.example.data.MsgStatus
import com.example.data.PollData
import com.example.data.SharedContactData
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.AvatarPhoto
import com.example.ui.components.BunchCatAnim
import com.example.ui.components.BunchIcons
import com.example.ui.components.BunchStateView
import com.example.ui.components.ChatAvatar
import com.example.ui.components.ChatDoodleBackground
import com.example.ui.theme.AvatarLightBg0
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import com.example.ui.theme.LagoonChatDanger
import com.example.ui.theme.LightSearchBg
import com.example.ui.theme.LightSearchPlaceholder
import com.example.ui.theme.senderColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    chat: ChatItem,
    state: BunchUiState,
    vm: BunchViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val history = chat.history.orEmpty()
    val listState = rememberLazyListState()
    var composerText by remember(chat.id) { mutableStateOf("") }
    var highlightedMsgIdx by remember { mutableStateOf<Int?>(null) }
    var attachMenuOpen by remember { mutableStateOf(false) }
    var activeAttachSheet by remember { mutableStateOf<ChatAttachSheet?>(null) }
    var previewImage by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { vm.attachFileUri(it) }
        if (uris.isNotEmpty()) activeAttachSheet = null
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        uris.forEach { vm.attachFileUri(it) }
        if (uris.isNotEmpty()) activeAttachSheet = null
    }

    val galleryRawLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        uris.forEach { vm.attachFileUri(it) }
        if (uris.isNotEmpty()) activeAttachSheet = null
    }

    // Scroll to bottom when opening chat or sending a new message
    LaunchedEffect(chat.id, history.size, state.chatSearchQuery) {
        if (history.isNotEmpty() && state.selectedMessageIndex == null) {
            listState.scrollToItem(history.lastIndex)
        }
    }

    BackHandler {
        when {
            previewImage != null -> previewImage = null
            activeAttachSheet != null -> activeAttachSheet = null
            attachMenuOpen -> attachMenuOpen = false
            state.selectedMessageIndex != null -> vm.selectMessage(null)
            state.chatSearchOpen -> vm.toggleChatSearch()
            else -> vm.closeChat()
        }
    }

    val pinnedIndex = remember(history) { history.indexOfFirst { it.pinned } }
    val endColor = if (colors.isDark) colors.bg else colors.fill
    val selIdx = state.selectedMessageIndex
    val q = state.chatSearchQuery.trim()
    val visibleEntries = remember(history, q) {
        history.mapIndexed { idx, m -> idx to m }
            .filter { (_, m) -> q.isEmpty() || m.text.contains(q, ignoreCase = true) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to colors.top,
                    0.18f to colors.mid,
                    0.34f to colors.low,
                    0.56f to endColor,
                    1f to endColor,
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { if (selIdx != null) vm.selectMessage(null) },
    ) {
        // Exact Lagoon gradient top zone matching CSS .chat
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 230.dp)
                .background(
                    Brush.verticalGradient(
                        0f to colors.top,
                        0.33f to colors.mid,
                        0.61f to colors.low,
                        1f to endColor,
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusBarTop + 230.dp)
                .background(endColor),
        )

        // Repeating themed doodle wallpaper masked at 0.11 opacity
        ChatDoodleBackground(
            tint = colors.ink,
            styleLabel = state.settings.doodleStyle,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Top bar (.cbar)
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
                                    chat.isGroup -> "${chat.members.size} members"
                                    chat.isOnline -> "Online"
                                    else -> "Last seen ${BunchFormatting.formatTime12(chat.lastTime)}"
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

            // Pinned message bar (.pinbar)
            AnimatedVisibility(
                visible = pinnedIndex >= 0,
                enter = fadeIn(tween(220)) + slideInVertically(initialOffsetY = { 20 }, animationSpec = tween(250)),
                exit = fadeOut(tween(150)),
            ) {
                if (pinnedIndex >= 0) {
                    val pinnedMsg = history[pinnedIndex]
                    Surface(
                        color = colors.chip,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .heightIn(min = 48.dp)
                            .clickable {
                                if (state.chatSearchOpen) vm.toggleChatSearch()
                                vm.selectMessage(null)
                                scope.launch {
                                    listState.animateScrollToItem(pinnedIndex)
                                    highlightedMsgIdx = pinnedIndex
                                    delay(1200)
                                    highlightedMsgIdx = null
                                }
                            }
                            .testTag("pinbar"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = BunchIcons.PinFill,
                                contentDescription = "Pinned",
                                tint = colors.hot,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = pinnedMsg.text,
                                color = colors.ink,
                                fontFamily = HankenGrotesk,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Messages list with top fade mask (`-webkit-mask-image: linear-gradient(transparent,#000 22px)`)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val fadePx = 22.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to Color.Black,
                                startY = 0f,
                                endY = fadePx,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                if (visibleEntries.isEmpty()) {
                    BunchStateView(
                        title = if (q.isNotEmpty()) "No matches" else "No messages yet",
                        subtitle = if (q.isNotEmpty()) "Try another word." else "Say hello to start the chat.",
                        catAnim = if (q.isNotEmpty()) BunchCatAnim.ROLLING else BunchCatAnim.SLEEPING,
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_messages_list"),
                        contentPadding = PaddingValues(top = 18.dp, bottom = 16.dp),
                    ) {
                        itemsIndexed(
                            items = visibleEntries,
                            key = { _, pair -> pair.second.id },
                        ) { listPos, (originalIdx, msg) ->
                            // Compute effective date header even when filtering
                            val showDate = msg.dateHeader?.takeIf { listPos == 0 || it != visibleEntries[listPos - 1].second.dateHeader }
                            ChatMessageRow(
                                chat = chat,
                                message = msg,
                                dateHeader = showDate,
                                isSelected = selIdx == originalIdx || highlightedMsgIdx == originalIdx,
                                showPicker = selIdx == originalIdx,
                                isFirstVisible = listPos == 0,
                                animateEntrance = msg.id == state.lastSentMessageId,
                                searchQuery = q,
                                fontScale = state.settings.fontScale,
                                defaultEmoji = state.settings.defaultEmoji,
                                meName = state.meName,
                                mePhoto = state.mePhoto,
                                senderPic = state.picFor(msg.sender),
                                onSelect = { vm.selectMessage(originalIdx) },
                                onTapBubble = {
                                    if (selIdx != null) vm.selectMessage(null)
                                },
                                onDoubleTapBubble = {
                                    vm.reactToMessage(originalIdx, state.settings.defaultEmoji)
                                },
                                onReact = { emoji -> vm.reactToMessage(originalIdx, emoji) },
                                onReply = { vm.startReply(originalIdx) },
                                onCopy = {
                                    vm.copyToClipboard(msg.text, "Copied")
                                    vm.selectMessage(null)
                                },
                                onFileClick = {
                                    val file = msg.file
                                    val uriStr = file?.uriString
                                    if (uriStr.isNullOrBlank()) {
                                        vm.showToast("This is a sample file")
                                    } else if (file.isImage) {
                                        previewImage = uriStr to msg.text
                                    } else {
                                        try {
                                            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
                                                if (!file.mimeType.isNullOrBlank() && file.mimeType != "*/*") {
                                                    setDataAndType(Uri.parse(uriStr), file.mimeType)
                                                }
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(viewIntent)
                                        } catch (_: Exception) {
                                            vm.showToast("No app found to open this file")
                                        }
                                    }
                                },
                                onVotePoll = { optionId -> vm.votePoll(originalIdx, optionId) },
                                onOpenSharedContact = { name -> vm.startChatWithPerson(name) },
                            )
                        }
                    }
                }
            }

            // Reply preview bar (.reply)
            AnimatedVisibility(
                visible = state.replyQuote != null,
                enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { 16 }, animationSpec = tween(250)),
                exit = fadeOut(tween(140)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.chip)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Replying to: ${state.replyQuote.orEmpty()}",
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { vm.cancelReply() }) {
                        Icon(
                            imageVector = BunchIcons.CloseLine,
                            contentDescription = "Cancel reply",
                            tint = colors.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Blocked banner or Composer
            if (chat.isBlocked) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { vm.unblockActiveChat() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "You blocked this chat. Tap to unblock.",
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.field)
                            .padding(start = 18.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp, max = 140.dp)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (composerText.isEmpty()) {
                                Text(
                                    text = "Message",
                                    color = colors.soft,
                                    fontFamily = HankenGrotesk,
                                    fontSize = 16.sp,
                                )
                            }
                            BasicTextField(
                                value = composerText,
                                onValueChange = { composerText = it },
                                cursorBrush = SolidColor(colors.hot),
                                textStyle = TextStyle(
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                ),
                                keyboardOptions = KeyboardOptions(
                                    imeAction = if (state.settings.enterSends) ImeAction.Send else ImeAction.Default,
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val trimmed = composerText.trim()
                                        if (trimmed.isNotEmpty()) {
                                            composerText = ""
                                            vm.sendMessage(trimmed)
                                        }
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_composer_input"),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (selIdx != null) vm.selectMessage(null)
                                attachMenuOpen = !attachMenuOpen
                            },
                            modifier = Modifier.testTag("chat_attach_button"),
                        ) {
                            Icon(
                                imageVector = BunchIcons.AttachmentLine,
                                contentDescription = "Attach",
                                tint = if (attachMenuOpen) colors.hot else colors.soft,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    val sendInteraction = remember { MutableInteractionSource() }
                    val sendPressed by sendInteraction.collectIsPressedAsState()
                    val sendScale by animateFloatAsState(if (sendPressed) 0.9f else 1f, tween(150), label = "send_scale")
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .scale(sendScale)
                            .clip(CircleShape)
                            .background(colors.fab)
                            .clickable(
                                interactionSource = sendInteraction,
                                indication = null,
                            ) {
                                val trimmed = composerText.trim()
                                if (trimmed.isNotEmpty()) {
                                    composerText = ""
                                    vm.sendMessage(trimmed)
                                }
                            }
                            .testTag("chat_send_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = BunchIcons.SendPlaneFill,
                            contentDescription = "Send",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // Dismiss scrim for paperclip menu
        if (attachMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { attachMenuOpen = false },
            )
        }

        // Floating attachment menu above paperclip button
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(end = 68.dp, bottom = 72.dp),
            contentAlignment = Alignment.BottomEnd,
        ) {
            AttachMenuPopup(
                visible = attachMenuOpen,
                onDismiss = { attachMenuOpen = false },
                onPickImage = { activeAttachSheet = ChatAttachSheet.IMAGE },
                onPickFiles = { activeAttachSheet = ChatAttachSheet.FILES },
                onCreatePoll = { activeAttachSheet = ChatAttachSheet.POLL },
                onShareContact = { activeAttachSheet = ChatAttachSheet.CONTACT },
            )
        }

        // Attachment modal sheets
        when (activeAttachSheet) {
            ChatAttachSheet.IMAGE -> {
                val knownImages = remember(state.recentFiles) {
                    state.recentFiles.filter { it.isImage }
                }
                InAppImagePickerSheet(
                    knownImages = knownImages,
                    onBrowseDevicePhotos = {
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSendSelected = { chosen -> chosen.forEach { vm.attachRecentFile(it) } },
                    onDismiss = { activeAttachSheet = null },
                )
            }
            ChatAttachSheet.FILES -> {
                FilesPickerSheet(
                    recentFiles = state.recentFiles,
                    onBrowseInternalStorage = { filePicker.launch(arrayOf("*/*")) },
                    onBrowseGalleryUncompressed = {
                        galleryRawLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onSelectRecent = { entry -> vm.attachRecentFile(entry) },
                    onDismiss = { activeAttachSheet = null },
                )
            }
            ChatAttachSheet.POLL -> {
                CreatePollSheet(
                    onSendPoll = { poll -> vm.sendPoll(poll) },
                    onDismiss = { activeAttachSheet = null },
                )
            }
            ChatAttachSheet.CONTACT -> {
                ShareBunchContactSheet(
                    state = state,
                    onSelectContact = { contact -> vm.sendSharedContact(contact) },
                    onDismiss = { activeAttachSheet = null },
                )
            }
            null -> {}
        }

        // Fullscreen zoomable image preview
        previewImage?.let { (uriStr, title) ->
            ImageLightboxOverlay(
                uriString = uriStr,
                title = title,
                onOpenExternal = {
                    try {
                        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)).apply {
                            setDataAndType(Uri.parse(uriStr), "image/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(viewIntent)
                    } catch (_: Exception) {
                        vm.showToast("No app found to open this image")
                    }
                },
                onDismiss = { previewImage = null },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageRow(
    chat: ChatItem,
    message: ChatMessage,
    dateHeader: String?,
    isSelected: Boolean,
    showPicker: Boolean,
    isFirstVisible: Boolean,
    animateEntrance: Boolean,
    searchQuery: String,
    fontScale: Float,
    defaultEmoji: String,
    meName: String,
    mePhoto: String?,
    senderPic: String?,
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
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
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
                    properties = PopupProperties(focusable = false, clippingEnabled = false),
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
                    val bubbleBg = if (message.isMe) colors.bubbleMe else colors.chip
                    val bubbleFg = if (message.isMe) Color.White else colors.ink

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
                                                text = highlightQuery(message.text, searchQuery),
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
                                                text = highlightQuery(message.text, searchQuery),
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
                                                text = highlightQuery(message.text, searchQuery),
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
                                text = highlightQuery(message.text, searchQuery),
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
                    Icon(
                        imageVector = if (st == MsgStatus.SENT) BunchIcons.CheckLine else BunchIcons.ChecksLine,
                        contentDescription = st.name.lowercase(),
                        tint = if (st == MsgStatus.READ) colors.hot else colors.soft,
                        modifier = Modifier.size(16.dp),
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

@Composable
private fun PollBubbleContent(
    poll: PollData,
    meName: String,
    bubbleFg: Color,
    isMe: Boolean,
    onVote: (String) -> Unit,
) {
    val colors = BunchTheme.colors
    val totalVotes = remember(poll) { poll.options.sumOf { it.voters.size } }
    val trackBg = if (isMe) Color.White.copy(alpha = 0.2f) else colors.fill
    val fillBg = if (isMe) Color.White.copy(alpha = 0.36f) else colors.hot.copy(alpha = 0.24f)

    Column(
        modifier = Modifier
            .widthIn(min = 230.dp, max = 270.dp)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Poll,
                contentDescription = "Poll",
                tint = bubbleFg.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = poll.question,
                color = bubbleFg,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 15.2.sp,
                lineHeight = 20.sp,
            )
        }

        val hint = buildList {
            add(if (poll.allowMultiple) "Multiple answers" else "Single choice")
            if (!poll.allowRevote) add("No revoting")
            if (poll.showVoters) add("Public votes")
        }.joinToString(" · ")
        Text(
            text = hint,
            color = bubbleFg.copy(alpha = 0.68f),
            fontFamily = HankenGrotesk,
            fontSize = 11.5.sp,
        )

        poll.options.forEach { opt ->
            val votedByMe = meName in opt.voters
            val pct = if (totalVotes == 0) 0f else opt.voters.size.toFloat() / totalVotes.toFloat()
            val animPct by animateFloatAsState(
                targetValue = pct,
                animationSpec = tween(260),
                label = "poll_bar",
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(trackBg)
                        .clickable { onVote(opt.id) },
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                scaleX = animPct
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            }
                            .background(fillBg),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (votedByMe) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = bubbleFg.copy(alpha = if (votedByMe) 1f else 0.7f),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = opt.text,
                            color = bubbleFg,
                            fontFamily = HankenGrotesk,
                            fontWeight = if (votedByMe) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (totalVotes > 0) "${(pct * 100).toInt()}%" else "${opt.voters.size}",
                            color = bubbleFg.copy(alpha = 0.85f),
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        )
                    }
                }
                if (poll.showVoters && opt.voters.isNotEmpty()) {
                    Text(
                        text = opt.voters.joinToString(", "),
                        color = bubbleFg.copy(alpha = 0.72f),
                        fontFamily = HankenGrotesk,
                        fontSize = 11.2.sp,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }

        Text(
            text = "$totalVotes vote${if (totalVotes == 1) "" else "s"}",
            color = bubbleFg.copy(alpha = 0.72f),
            fontFamily = HankenGrotesk,
            fontSize = 11.5.sp,
        )
    }
}

@Composable
private fun SharedContactBubbleContent(
    contact: SharedContactData,
    bubbleFg: Color,
    isMe: Boolean,
    onClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    Row(
        modifier = Modifier
            .widthIn(min = 215.dp, max = 260.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isMe) Color.White.copy(alpha = 0.16f) else colors.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AvatarPhoto(
            photoRef = contact.avatarRef,
            name = contact.name,
            size = 44.dp,
            colorIndex = contact.colorIndex,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.name,
                color = bubbleFg,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = contact.username,
                color = bubbleFg.copy(alpha = 0.78f),
                fontFamily = HankenGrotesk,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Tap to message",
                color = bubbleFg.copy(alpha = 0.9f),
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open contact",
            tint = bubbleFg.copy(alpha = 0.8f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ReactionPickerPill(
    defaultEmoji: String,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
) {
    val colors = BunchTheme.colors
    val emojis = remember(defaultEmoji) {
        (listOf(defaultEmoji, "👍", "❤️", "😂", "😮", "😢", "🙏")).distinct().take(6)
    }
    val visibleState = remember {
        androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true }
    }
    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = tween(200)),
    ) {
        Surface(
            color = colors.surface,
            shape = CircleShape,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                emojis.forEach { e ->
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 38.dp)
                            .clip(CircleShape)
                            .clickable { onReact(e) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = e, fontSize = 16.sp)
                    }
                }
                Text(text = "|", color = colors.soft.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 3.dp))
                Text(
                    text = "Reply",
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onReply() }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                )
                Text(text = "|", color = colors.soft.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 3.dp))
                Text(
                    text = "Copy",
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCopy() }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private fun highlightQuery(text: String, query: String): AnnotatedString {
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
