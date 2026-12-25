package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.BunchFormatting
import com.example.data.PollData
import com.example.data.PollOption
import com.example.data.RecentFileEntry
import com.example.data.SharedContactData
import com.example.ui.BunchUiState
import com.example.ui.components.AvatarPhoto
import com.example.ui.components.BunchIcons
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk

enum class ChatAttachSheet {
    IMAGE,
    FILES,
    POLL,
    CONTACT,
}

@Composable
fun AttachMenuPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickFiles: () -> Unit,
    onCreatePoll: () -> Unit,
    onShareContact: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)) + scaleIn(
            initialScale = 0.86f,
            transformOrigin = TransformOrigin(0.85f, 1f),
            animationSpec = tween(180),
        ),
        exit = fadeOut(tween(110)) + scaleOut(
            targetScale = 0.9f,
            transformOrigin = TransformOrigin(0.85f, 1f),
            animationSpec = tween(140),
        ),
        modifier = modifier,
    ) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(min = 216.dp, max = 272.dp)
                .border(1.dp, colors.fill, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AttachOptionTile(
                        icon = Icons.Rounded.Image,
                        label = "Image",
                        badgeColor = Color(0xFF0E9F6E),
                        testTag = "attach_opt_image",
                        onClick = { onDismiss(); onPickImage() },
                        modifier = Modifier.weight(1f),
                    )
                    AttachOptionTile(
                        icon = Icons.Rounded.Description,
                        label = "Files",
                        badgeColor = Color(0xFF3F83F8),
                        testTag = "attach_opt_files",
                        onClick = { onDismiss(); onPickFiles() },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AttachOptionTile(
                        icon = Icons.Rounded.Poll,
                        label = "Polls",
                        badgeColor = Color(0xFFE3A008),
                        testTag = "attach_opt_poll",
                        onClick = { onDismiss(); onCreatePoll() },
                        modifier = Modifier.weight(1f),
                    )
                    AttachOptionTile(
                        icon = Icons.Rounded.Person,
                        label = "Contact",
                        badgeColor = Color(0xFFE05260),
                        testTag = "attach_opt_contact",
                        onClick = { onDismiss(); onShareContact() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachOptionTile(
    icon: ImageVector,
    label: String,
    badgeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = if (colors.isDark) 0.28f else 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = badgeColor,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun InAppImagePickerSheet(
    knownImages: List<RecentFileEntry>,
    onBrowseDevicePhotos: () -> Unit,
    onSendSelected: (List<RecentFileEntry>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current
    val selectedUris = remember { mutableStateListOf<String>() }

    BackHandler(onBack = onDismiss)

    SheetOverlayContainer(title = "Photos", onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Zero-permission Photo Picker launch button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.hot.copy(alpha = 0.13f))
                    .clickable(onClick = onBrowseDevicePhotos)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("browse_device_photos_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PermMedia,
                    contentDescription = "Browse device photos",
                    tint = colors.hot,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Browse all device photos",
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = "Opens Android Photo Picker with no broad gallery access",
                        color = colors.soft,
                        fontFamily = HankenGrotesk,
                        fontSize = 12.sp,
                    )
                }
            }

            if (knownImages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = colors.soft.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap above to pick photos from your device.\nRecently selected photos also appear right here.",
                            color = colors.soft,
                            fontFamily = HankenGrotesk,
                            fontSize = 13.8.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                Text(
                    text = "Recent in Bunch",
                    color = colors.soft,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp),
                ) {
                    items(knownImages, key = { it.uriString }) { item ->
                        val isSelected = item.uriString in selectedUris
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.fill)
                                .clickable {
                                    if (isSelected) selectedUris.remove(item.uriString)
                                    else selectedUris.add(item.uriString)
                                },
                        ) {
                            AsyncImage(
                                model = remember(item.uriString) {
                                    ImageRequest.Builder(context)
                                        .data(item.uriString)
                                        .size(280, 280)
                                        .build()
                                },
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) colors.hot else Color.Black.copy(alpha = 0.4f))
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = BunchIcons.CheckLine,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (selectedUris.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.hot)
                            .clickable {
                                val chosen = knownImages.filter { it.uriString in selectedUris }
                                onSendSelected(chosen)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Send ${selectedUris.size} photo${if (selectedUris.size == 1) "" else "s"}",
                            color = Color.White,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun FilesPickerSheet(
    recentFiles: List<RecentFileEntry>,
    onBrowseInternalStorage: () -> Unit,
    onBrowseGalleryUncompressed: () -> Unit,
    onSelectRecent: (RecentFileEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current
    BackHandler(onBack = onDismiss)

    SheetOverlayContainer(title = "Send files (no compression)", onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FileSourceButton(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Internal storage",
                    subtitle = "Any file, original",
                    onClick = onBrowseInternalStorage,
                    modifier = Modifier.weight(1f),
                    testTag = "files_internal_storage_btn",
                )
                FileSourceButton(
                    icon = Icons.Rounded.PermMedia,
                    title = "Gallery HD",
                    subtitle = "Video & photo raw",
                    onClick = onBrowseGalleryUncompressed,
                    modifier = Modifier.weight(1f),
                    testTag = "files_gallery_raw_btn",
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Recent files",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            if (recentFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Files you send will show up here for quick sharing.",
                        color = colors.soft,
                        fontFamily = HankenGrotesk,
                        fontSize = 13.8.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 270.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(recentFiles, key = { it.uriString }) { f ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectRecent(f)
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.fill),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (f.isImage) {
                                    AsyncImage(
                                        model = remember(f.uriString) {
                                            ImageRequest.Builder(context)
                                                .data(f.uriString)
                                                .size(120, 120)
                                                .build()
                                        },
                                        contentDescription = f.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (f.isVideo) Icons.Rounded.PlayCircle else BunchIcons.FileFill,
                                        contentDescription = null,
                                        tint = colors.hot,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = f.name,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val ext = BunchFormatting.fileExtension(f.name)
                                Text(
                                    text = listOfNotNull(ext.takeIf { it.isNotBlank() }, f.size.takeIf { it.isNotBlank() }).joinToString(" · "),
                                    color = colors.soft,
                                    fontFamily = HankenGrotesk,
                                    fontSize = 12.2.sp,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun FileSourceButton(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.fill)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = colors.hot,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = title,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 14.2.sp,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            color = colors.soft,
            fontFamily = HankenGrotesk,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun CreatePollSheet(
    onSendPoll: (PollData) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = BunchTheme.colors
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var showVoters by remember { mutableStateOf(true) }
    var allowRevote by remember { mutableStateOf(true) }
    var allowMultiple by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }

    BackHandler(onBack = onDismiss)

    SheetOverlayContainer(title = "Create poll", onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .imePadding(),
        ) {
            Text(
                text = "Question",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            PollInputBox(
                value = question,
                placeholder = "Ask a question...",
                onValueChange = { if (it.length <= 160) question = it },
                testTag = "poll_question_input",
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Options (${options.size}/5)",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            options.forEachIndexed { idx, value ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        PollInputBox(
                            value = value,
                            placeholder = "Option ${idx + 1}",
                            onValueChange = { if (it.length <= 80) options[idx] = it },
                            testTag = "poll_option_$idx",
                        )
                    }
                    if (options.size > 2) {
                        IconButton(onClick = { options.removeAt(idx) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove option",
                                tint = colors.soft,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (options.size < 5) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.fill)
                        .clickable { options.add("") }
                        .padding(horizontal = 12.dp)
                        .testTag("poll_add_option_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add option",
                        tint = colors.hot,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Add option",
                        color = colors.hot,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            PollToggleRow("Show who votes", showVoters) { showVoters = it }
            PollToggleRow("Allow revoting", allowRevote) { allowRevote = it }
            PollToggleRow("Allow multiple answers", allowMultiple) { allowMultiple = it }

            if (errorMsg.isNotBlank()) {
                Text(
                    text = errorMsg,
                    color = colors.danger,
                    fontFamily = HankenGrotesk,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.hot)
                    .clickable {
                        val q = question.trim()
                        val opts = options.map { it.trim() }.filter { it.isNotEmpty() }
                        when {
                            q.isEmpty() -> errorMsg = "Enter a question for your poll."
                            opts.size < 2 -> errorMsg = "Add at least 2 options."
                            else -> {
                                onSendPoll(
                                    PollData(
                                        question = q,
                                        options = opts.map { PollOption(text = it) },
                                        showVoters = showVoters,
                                        allowRevote = allowRevote,
                                        allowMultiple = allowMultiple,
                                    )
                                )
                                onDismiss()
                            }
                        }
                    }
                    .testTag("poll_send_btn"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Send poll",
                    color = Color.White,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PollInputBox(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    testTag: String,
) {
    val colors = BunchTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.fill)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = colors.soft.copy(alpha = 0.75f),
                fontFamily = HankenGrotesk,
                fontSize = 14.8.sp,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontSize = 14.8.sp,
            ),
            cursorBrush = SolidColor(colors.hot),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}

@Composable
private fun PollToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = BunchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontSize = 14.8.sp,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.hot,
            ),
        )
    }
}

@Composable
fun ShareBunchContactSheet(
    state: BunchUiState,
    onSelectContact: (SharedContactData) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = BunchTheme.colors
    var search by remember { mutableStateOf("") }
    val people = remember(state.chats, state.baseContacts, state.extraContacts, search) {
        val q = search.trim().lowercase()
        state.allPeople()
            .filter { it != state.meName && (q.isEmpty() || it.lowercase().contains(q) || state.usernameFor(it).lowercase().contains(q)) }
    }

    BackHandler(onBack = onDismiss)

    SheetOverlayContainer(title = "Share Bunch contact", onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(colors.fill)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (search.isEmpty()) {
                    Text(
                        text = "Search Bunch contacts",
                        color = colors.soft,
                        fontFamily = HankenGrotesk,
                        fontSize = 14.5.sp,
                    )
                }
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.ink, fontFamily = HankenGrotesk, fontSize = 14.5.sp),
                    cursorBrush = SolidColor(colors.hot),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(people, key = { it }) { person ->
                    val pic = state.picFor(person)
                    val uname = state.usernameFor(person)
                    val colorIdx = kotlin.math.abs(person.hashCode()) % 6
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectContact(
                                    SharedContactData(
                                        name = person,
                                        username = uname,
                                        avatarRef = pic,
                                        colorIndex = colorIdx,
                                    )
                                )
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AvatarPhoto(
                            photoRef = pic,
                            name = person,
                            size = 44.dp,
                            colorIndex = colorIdx,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = person,
                                color = colors.ink,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                            Text(
                                text = uname,
                                color = colors.soft,
                                fontFamily = HankenGrotesk,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SheetOverlayContainer(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = BunchTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp, bottom = 4.dp)
                        .size(width = 38.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(colors.soft.copy(alpha = 0.35f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = title,
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = colors.soft,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                content()
            }
        }
    }
}

@Composable
fun ImageLightboxOverlay(
    uriString: String,
    title: String,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AsyncImage(
            model = remember(uriString) {
                ImageRequest.Builder(context)
                    .data(uriString)
                    .build()
            },
            contentDescription = title,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close preview",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                color = Color.White,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
            IconButton(onClick = onOpenExternal) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = "Open externally",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
