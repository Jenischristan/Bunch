package com.bunch.ui.screens

import androidx.core.net.toUri
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.AttachmentDownloader
import com.bunch.data.ChatItem
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.BunchCatAnim
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.components.BunchStateView
import com.bunch.ui.components.ChatDoodleBackground
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle



@Composable
fun ChatScreen(
    chat: ChatItem,
    state: BunchUiState,
    vm: BunchViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val history = chat.history.orEmpty()
    val listState = rememberLazyListState()
    var composerText by remember(chat.id) { mutableStateOf("") }
    var highlightedMsgId by remember(chat.id) { mutableStateOf<String?>(null) }
    var attachMenuOpen by remember(chat.id) { mutableStateOf(false) }
    var activeAttachSheet by remember(chat.id) { mutableStateOf<ChatAttachSheet?>(null) }
    var previewImage by remember(chat.id) { mutableStateOf<Pair<String, String>?>(null) }
    var previewImageMsgId by remember(chat.id) { mutableStateOf<String?>(null) }
    // Real download state lives in the ViewModel; read it per file row or on demand so
    // download progress ticks never recompose the entire chat screen.
    val pendingOpenIds = remember(chat.id) { mutableStateMapOf<String, Boolean>() }

    fun openSavedFile(uriStr: String, mimeType: String?) {
        try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uriStr.toUri(), mimeType?.takeIf { it.isNotBlank() && it != "*/*" } ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            vm.showToast("No app found to open this file")
        }
    }

    fun requestAttachment(msg: com.bunch.data.ChatMessage, openWhenDone: Boolean) {
        val file = msg.file ?: return
        if (msg.isMe || file.isVisualMedia) {
            file.uriString?.takeIf { it.isNotBlank() }?.let { openSavedFile(it, file.mimeType) }
            return
        }
        val saved = vm.downloads.value[msg.id]?.savedUri
        if (saved != null) {
            openSavedFile(saved, file.mimeType)
            return
        }
        val localUri = file.uriString
        if (openWhenDone && localUri != null && (localUri.startsWith("content:") || localUri.startsWith("file:"))) {
            openSavedFile(localUri, file.mimeType)
            return
        }
        if (openWhenDone) pendingOpenIds[msg.id] = true
        vm.downloadAttachment(msg.id, file)
    }

    val incomingFileCount = remember(history) {
        history.count { !it.isMe && it.file != null && !it.file.isVisualMedia }
    }

    // Recognize files already stored inside app internal storage after opening a chat or restarting.
    LaunchedEffect(chat.id, incomingFileCount) {
        if (incomingFileCount > 0) vm.hydrateSavedDownloads(history)
    }

    // Auto-download incoming non-media files when the user's Auto-download setting allows it.
    LaunchedEffect(chat.id, incomingFileCount, state.settings.autoDownload, state.isOffline) {
        if (state.isOffline || incomingFileCount == 0) return@LaunchedEffect
        if (!AttachmentDownloader.shouldAutoDownload(context, state.settings.autoDownload)) return@LaunchedEffect
        val currentDownloads = vm.downloads.value
        history.forEach { msg ->
            val file = msg.file ?: return@forEach
            if (msg.isMe || file.isVisualMedia) return@forEach
            val url = file.uriString ?: return@forEach
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                return@forEach
            }
            if (currentDownloads[msg.id] == null) {
                vm.downloadAttachment(msg.id, file, silent = true)
            }
        }
    }

    // Open the file as soon as its download finishes, if the tap asked for that.
    val hasPendingOpens = pendingOpenIds.isNotEmpty()
    LaunchedEffect(chat.id, hasPendingOpens) {
        if (!hasPendingOpens) return@LaunchedEffect
        vm.downloads.collect { currentDownloads ->
            val keys = pendingOpenIds.keys.toList()
            keys.forEach { id ->
                val download = currentDownloads[id] ?: return@forEach
                if (download.savedUri != null) {
                    pendingOpenIds.remove(id)
                    val mime = history.firstOrNull { it.id == id }?.file?.mimeType
                    openSavedFile(download.savedUri, mime)
                } else if (download.failed) {
                    pendingOpenIds.remove(id)
                }
            }
        }
    }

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

    var anchorId by remember(chat.id) { mutableStateOf<String?>(null) }
    var lastHistorySize by remember(chat.id) { mutableIntStateOf(0) }
    var initialScrollDone by remember(chat.id) { mutableStateOf(false) }
    var lastPaginatedSize by remember(chat.id) { mutableIntStateOf(-1) }
    val pinnedIndex = remember(history) { history.indexOfFirst { it.pinned } }
    val endColor = if (colors.isDark) colors.bg else colors.fill
    val q = state.chatSearchQuery.trim()
    val visibleEntries = remember(history, q) {
        history.mapIndexed { idx, m -> idx to m }
            .filter { (_, m) ->
                q.isEmpty() ||
                    m.text.contains(q, ignoreCase = true) ||
                    m.file?.fileName?.contains(q, ignoreCase = true) == true ||
                    m.poll?.question?.contains(q, ignoreCase = true) == true ||
                    m.sharedContact?.name?.contains(q, ignoreCase = true) == true
            }
    }
    val selectedMessageId = state.selectedMessageId

    // Scroll to bottom when opening chat, sending a new message, or receiving
    // a new message while already near the bottom; keep the viewport anchored
    // when older history is prepended and never yank while searching.
    LaunchedEffect(chat.id, history.size, state.lastSentMessageId) {
        val prevSize = lastHistorySize
        lastHistorySize = history.size
        val anchor = anchorId
        if (anchor != null && history.size > prevSize) {
            val idx = visibleEntries.indexOfFirst { it.second.id == anchor }
            if (idx >= 0) listState.scrollToItem(idx)
            anchorId = null
        } else if (q.isEmpty() && visibleEntries.isNotEmpty() && selectedMessageId == null && anchor == null) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val isNearBottom = !initialScrollDone ||
                lastVisible >= (prevSize - 3).coerceAtLeast(0) ||
                history.lastOrNull()?.id == state.lastSentMessageId
            if (isNearBottom) {
                listState.scrollToItem(visibleEntries.lastIndex)
                initialScrollDone = true
            }
        }
    }
    LaunchedEffect(chat.loadingOlderHistory) {
        if (!chat.loadingOlderHistory && anchorId != null && history.size == lastHistorySize) {
            anchorId = null
        }
    }

    BackHandler {
        when {
            previewImage != null -> {
                previewImage = null
                previewImageMsgId = null
            }
            activeAttachSheet != null -> activeAttachSheet = null
            attachMenuOpen -> attachMenuOpen = false
            selectedMessageId != null -> vm.selectMessageById(null)
            state.chatSearchOpen -> vm.toggleChatSearch()
            else -> vm.closeChat()
        }
    }

    val firstVisibleIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    LaunchedEffect(firstVisibleIndex, chat.hasMoreHistory, chat.loadingOlderHistory, q, chat.id, initialScrollDone) {
        if (initialScrollDone && q.isEmpty() && chat.hasMoreHistory && !chat.loadingOlderHistory &&
            firstVisibleIndex <= 3 && visibleEntries.isNotEmpty() && lastPaginatedSize != history.size
        ) {
            lastPaginatedSize = history.size
            anchorId = visibleEntries.getOrNull(listState.firstVisibleItemIndex)?.second?.id
            vm.loadOlderMessages(chat.id)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_background")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                keyboardController?.hide()
                if (state.selectedMessageId != null) vm.selectMessageById(null)
            },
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
            // Top bar (.cbar) — selection state is read here, not in the parent
            // ChatScreen scope, so selecting a message does not recompose the list.
            ChatTopBar(chat = chat, state = state, vm = vm)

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
                                val wasSearching = state.chatSearchOpen
                                if (wasSearching) vm.toggleChatSearch()
                                vm.selectMessageById(null)
                                scope.launch {
                                    if (wasSearching) delay(60)
                                    val targetIdx = if (wasSearching) {
                                        pinnedIndex
                                    } else {
                                        visibleEntries.indexOfFirst { it.second.id == pinnedMsg.id }.takeIf { it >= 0 } ?: pinnedIndex
                                    }
                                    if (targetIdx >= 0) listState.animateScrollToItem(targetIdx)
                                    highlightedMsgId = pinnedMsg.id
                                    delay(1200)
                                    if (highlightedMsgId == pinnedMsg.id) highlightedMsgId = null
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
                                text = pinnedMsg.text.ifBlank {
                                    when {
                                        pinnedMsg.poll != null -> "Poll: ${pinnedMsg.poll.question}"
                                        pinnedMsg.sharedContact != null -> "Contact: ${pinnedMsg.sharedContact.name}"
                                        pinnedMsg.file != null -> pinnedMsg.file.fileName.ifBlank { "Attachment" }
                                        else -> "Pinned message"
                                    }
                                },
                                color = colors.ink,
                                fontFamily = HankenGrotesk,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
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
                    .drawWithCache {
                        val fadeBrush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black,
                            startY = 0f,
                            endY = 22.dp.toPx(),
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
                        }
                    },
            ) {
                if (visibleEntries.isEmpty()) {
                    BunchStateView(
                        title = if (q.isNotEmpty()) "No matches" else "No messages yet",
                        subtitle = if (q.isNotEmpty()) "Try another word." else "Say hello to start the chat.",
                        catAnim = if (q.isNotEmpty()) BunchCatAnim.ROLLING else BunchCatAnim.SLEEPING,
                        modifier = Modifier.align(Alignment.Center),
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
                            contentType = { _, pair -> messageContentType(pair.second) },
                        ) { listPos, (originalIdx, msg) ->
                            // Compute effective date header even when filtering
                            val showDate = msg.dateHeader?.takeIf { listPos == 0 || it != visibleEntries[listPos - 1].second.dateHeader }
                            val tracksDownload = !msg.isMe && msg.file != null && !msg.file.isVisualMedia
                            val rowDownload = if (tracksDownload) {
                                remember(vm.downloads, msg.id) {
                                    vm.downloads.map { it[msg.id] }.distinctUntilChanged()
                                }.collectAsStateWithLifecycle(initialValue = vm.downloads.value[msg.id]).value
                            } else {
                                null
                            }
                            ChatMessageRow(
                                chat = chat,
                                message = msg,
                                dateHeader = showDate,
                                isSelectedProvider = {
                                    state.selectedMessageId == msg.id || highlightedMsgId == msg.id
                                },
                                showPickerProvider = {
                                    state.selectedMessageId == msg.id && !msg.isDeleted && !msg.isSystem
                                },
                                // Read scroll state only when a reaction picker opens, not on every scroll frame.
                                isFirstVisibleProvider = { listPos == 0 || listPos <= listState.firstVisibleItemIndex + 1 },
                                animateEntrance = msg.id == state.lastSentMessageId,
                                searchQuery = q,
                                fontScale = state.settings.fontScale,
                                defaultEmoji = state.settings.defaultEmoji,
                                meName = state.meName,
                                mePhoto = state.mePhoto,
                                senderPic = state.picFor(msg.sender),
                                context = context,
                                density = density,
                                haptics = haptics,
                                onSelect = { vm.selectMessageById(msg.id) },
                                onTapBubble = {
                                    if (state.selectedMessageId != null) vm.selectMessageById(null)
                                },
                                onDoubleTapBubble = {
                                    if (!chat.isSupport && !msg.isSecurityAlert) {
                                        vm.reactToMessage(originalIdx, state.settings.defaultEmoji)
                                    }
                                },
                                onReact = { emoji -> vm.reactToMessage(originalIdx, emoji) },
                                onReply = { vm.startReply(originalIdx) },
                                onCopy = {
                                    vm.copyToClipboard(msg.text, "Copied")
                                    vm.selectMessageById(null)
                                },
                                onFileClick = {
                                    val file = msg.file
                                    when {
                                        file == null -> Unit
                                        (file.isImage || file.isGif) && !file.uriString.isNullOrBlank() -> {
                                            previewImage = file.uriString to file.fileName.ifBlank { msg.text }
                                            previewImageMsgId = msg.id
                                        }
                                        file.isVideo || msg.isMe -> {
                                            file.uriString?.takeIf { it.isNotBlank() }?.let {
                                                openSavedFile(it, file.mimeType)
                                            }
                                        }
                                        else -> {
                                            // Non-media incoming files are fetched into internal storage and opened locally.
                                            requestAttachment(msg, openWhenDone = true)
                                        }
                                    }
                                },
                                downloadProgress = rowDownload
                                    ?.takeIf { it.savedUri == null && !it.failed }
                                    ?.progress,
                                downloadHasTotalSize = rowDownload?.hasTotalSize ?: true,
                                isDownloaded = rowDownload?.savedUri != null,
                                showDoneTick = rowDownload?.showDoneTick == true,
                                onDownloadClick = { requestAttachment(msg, openWhenDone = false) },
                                onVotePoll = { optionId -> vm.votePoll(originalIdx, optionId) },
                                onOpenSharedContact = { name -> vm.startChatWithPerson(name) },
                                onPendingStatusClick = { vm.openPendingMessageSheet(chat.id, msg.id) },
                                onEntranceDone = { vm.clearLastSentMessageId(msg.id) },
                            )
                        }
                    }
                }
                if (chat.loadingOlderHistory) {
                    Text(
                        text = "Loading earlier messages…",
                        color = colors.soft,
                        fontFamily = HankenGrotesk,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .testTag("chat_loading_older"),
                    )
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
                        .background(colors.chip)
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
                        val composerScroll = rememberScrollState()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp, max = 140.dp)
                                .verticalScroll(composerScroll)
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
                                            keyboardController?.hide()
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
                                if (state.selectedMessageId != null) vm.selectMessageById(null)
                                keyboardController?.hide()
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
                            .graphicsLayer {
                                scaleX = sendScale
                                scaleY = sendScale
                            }
                            .clip(CircleShape)
                            .background(colors.fab)
                            .clickable(
                                interactionSource = sendInteraction,
                                indication = null,
                            ) {
                                val trimmed = composerText.trim()
                                if (trimmed.isNotEmpty()) {
                                    composerText = ""
                                    keyboardController?.hide()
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
            val msgId = previewImageMsgId ?: uriStr
            val savedUri = vm.downloads.value[msgId]?.savedUri
            ImageLightboxOverlay(
                uriString = uriStr,
                title = title,
                downloadProgress = null,
                isDownloaded = false,
                onDownload = null,
                onOpenExternal = {
                    if (savedUri != null) {
                        openSavedFile(savedUri, "image/*")
                    } else {
                        try {
                            val viewIntent = Intent(Intent.ACTION_VIEW, uriStr.toUri()).apply {
                                setDataAndType(uriStr.toUri(), "image/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(viewIntent)
                        } catch (_: Exception) {
                            vm.showToast("No app found to open this image")
                        }
                    }
                },
                onDismiss = {
                    previewImage = null
                    previewImageMsgId = null
                },
            )
        }
    }
}
