package com.bunch.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.BunchFormatting
import com.bunch.data.ChatItem
import com.bunch.data.MainTab
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.AvatarPhoto
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LagoonOnline
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
fun ProfileScreen(
    chat: ChatItem?, // null = own profile
    state: BunchUiState,
    vm: BunchViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isOwn = chat == null
    val name = chat?.name ?: state.meName
    val info = state.personInfo[name]
    val docsOrLinks = state.profileDocsOrLinksView

    BackHandler { vm.closeProfile() }

    val allMessages = remember(chat, state.chats) {
        if (chat != null) {
            chat.history.orEmpty()
        } else {
            state.chats.flatMap { it.history.orEmpty().filter { m -> m.isMe } }
        }
    }
    val docs = remember(allMessages) { allMessages.filter { it.file != null }.reversed() }
    val links = remember(allMessages) {
        allMessages.filter { it.file == null }
            .flatMap { m -> URL_REGEX.findAll(m.text).map { it.value }.toList() }
            .reversed()
    }

    // Do not pass scrollState.value as a remember key: derivedStateOf tracks it internally.
    val barInk by remember(docsOrLinks, colors.ink) {
        derivedStateOf {
            val threshold = if (docsOrLinks != null) 30 else 70
            if (scrollState.value > threshold) colors.ink else Color.White
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(scrollState),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Exact gradient height from CSS `#page`
                val gradH = if (docsOrLinks != null) statusBarTop + 96.dp else statusBarTop + 170.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gradH)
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
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(bottom = if (isOwn) 110.dp else 24.dp),
                ) {
                    Spacer(modifier = Modifier.height(if (docsOrLinks != null) 88.dp else 56.dp))

                    AnimatedContent(
                        targetState = docsOrLinks,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 2 }) togetherWith fadeOut(tween(150))
                        },
                        label = "profile_view",
                    ) { subView ->
                        if (subView != null) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                                if (subView == "Docs") {
                                    if (docs.isEmpty()) {
                                        Text(
                                            text = "Nothing shared yet.",
                                            color = colors.soft,
                                            fontFamily = HankenGrotesk,
                                            fontSize = 14.5.sp,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    } else {
                                        docs.forEach { m ->
                                            ProfileRowButton(
                                                icon = BunchIcons.FileFill,
                                                label = m.text,
                                                onClick = {
                                                    val uriStr = m.file?.uriString
                                                    if (uriStr.isNullOrBlank()) vm.showToast("File isn’t available")
                                                    else {
                                                        try {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(uriStr))
                                                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            )
                                                        } catch (_: Exception) {
                                                            vm.showToast("File isn’t available")
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                } else {
                                    if (links.isEmpty()) {
                                        Text(
                                            text = "Nothing shared yet.",
                                            color = colors.soft,
                                            fontFamily = HankenGrotesk,
                                            fontSize = 14.5.sp,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    } else {
                                        links.forEach { u ->
                                            ProfileRowButton(
                                                icon = BunchIcons.LinkLine,
                                                label = u,
                                                onClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                                                    } catch (_: Exception) {
                                                        vm.copyToClipboard(u, "Copied")
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Hero
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AvatarPhoto(
                                        photoRef = if (chat != null) chat.avatar.firstOrNull() else state.mePhoto,
                                        name = name,
                                        size = 112.dp,
                                        colorIndex = chat?.colorIndex ?: 0,
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = name,
                                        color = colors.ink,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.8.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = state.usernameFor(name),
                                        color = colors.soft,
                                        fontFamily = HankenGrotesk,
                                        fontSize = 14.sp,
                                    )
                                }

                                // 4 Quick Action Buttons (.acts)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    if (chat != null) {
                                        if (!chat.isSupport) {
                                            ProfileQuickAction(
                                                icon = BunchIcons.Edit2Line,
                                                label = "Edit",
                                                onClick = {
                                                    if (chat.isGroup) vm.openEditGroupOverlay(chat.id)
                                                    else vm.openEditContactNameOverlay(chat.id)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        ProfileQuickAction(
                                            icon = BunchIcons.SearchLine,
                                            label = "Search",
                                            onClick = {
                                                if (state.activeChatId != chat.id) vm.openChat(chat.id)
                                                vm.openChatSearchDirectly()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!chat.isSupport) {
                                            ProfileQuickAction(
                                                icon = if (chat.isFav) BunchIcons.HeartFill else BunchIcons.HeartLine,
                                                label = "Favourite",
                                                onClick = { vm.toggleProfileFav(chat.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                            ProfileQuickAction(
                                                icon = if (chat.isMuted) BunchIcons.NotificationOffLine else BunchIcons.NotificationLine,
                                                label = if (chat.isMuted) "Unmute" else "Mute",
                                                onClick = { vm.toggleMute(chat.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    } else {
                                        ProfileQuickAction(
                                            icon = BunchIcons.Edit2Line,
                                            label = "Edit",
                                            onClick = { vm.openEditMeOverlay() },
                                            modifier = Modifier.weight(1f),
                                        )
                                        ProfileQuickAction(
                                            icon = BunchIcons.ShareForwardLine,
                                            label = "Share",
                                            onClick = { vm.shareUsername(name) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        ProfileQuickAction(
                                            icon = BunchIcons.HeartLine,
                                            label = "Favourites",
                                            onClick = { vm.selectTab(MainTab.FAVOURITES) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        ProfileQuickAction(
                                            icon = BunchIcons.NotificationLine,
                                            label = "Alerts",
                                            onClick = { vm.openSettingsScreen("notify") },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                // Info section
                                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                                    if (!info?.bio.isNullOrBlank()) {
                                        ProfileInfoRow(
                                            icon = BunchIcons.InformationLine,
                                            value = info.bio,
                                            label = if (chat?.isGroup == true) "About" else "Bio",
                                        )
                                    }
                                    if (!info?.birthday.isNullOrBlank()) {
                                        ProfileInfoRow(
                                            icon = BunchIcons.CakeLine,
                                            value = BunchFormatting.formatBirthdayLong(info.birthday),
                                            label = "Birthday",
                                        )
                                    }
                                    if (!info?.phone.isNullOrBlank()) {
                                        ProfileInfoRow(
                                            icon = BunchIcons.PhoneLine,
                                            value = info.phone,
                                            label = "Phone",
                                        )
                                    }
                                }

                                // Secondary actions section
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                    if (chat != null) {
                                        if (!chat.isGroup && !chat.isSupport) {
                                            ProfileRowButton(
                                                icon = BunchIcons.UserAddLine,
                                                label = "Add to group",
                                                onClick = { vm.openAddPersonToGroupSheet(chat.name) },
                                            )
                                        }
                                        if (!chat.isSupport) {
                                            ProfileRowButton(
                                                icon = BunchIcons.ShareForwardLine,
                                                label = if (chat.isGroup) "Share group" else "Share profile",
                                                onClick = { vm.shareUsername(chat.name) },
                                            )
                                        }
                                        ProfileRowButton(
                                            icon = BunchIcons.FileFill,
                                            label = "Export chat",
                                            onClick = { vm.exportChats(listOf(chat)) },
                                        )
                                    } else {
                                        ProfileRowButton(
                                            icon = BunchIcons.LockFill,
                                            label = "Privacy",
                                            onClick = { vm.openSettingsScreen("privacy") },
                                        )
                                        ProfileRowButton(
                                            icon = BunchIcons.Settings3Fill,
                                            label = "Account",
                                            onClick = { vm.openSettingsScreen("account") },
                                        )
                                        ProfileRowButton(
                                            icon = BunchIcons.LockFill,
                                            label = "Recovery code",
                                            onClick = { vm.regenerateRecoveryCode() },
                                        )
                                        ProfileRowButton(
                                            icon = BunchIcons.FileFill,
                                            label = "Export chats",
                                            onClick = { vm.exportChats(state.chats) },
                                        )
                                    }
                                }

                                // Group Members section
                                if (chat != null && chat.isGroup) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                        Text(
                                            text = "Members · ${chat.members.size}",
                                            color = colors.ink,
                                            fontFamily = HankenGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.5.sp,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                        chat.members.forEachIndexed { i, member ->
                                            val displayName = if (member.name == state.meName) "You" else member.name
                                            val flare = chat.flares[member.name]
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { vm.openMemberSheet(chat.id, i) }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Icon(
                                                    imageVector = BunchIcons.GroupFill,
                                                    contentDescription = null,
                                                    tint = colors.soft,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = displayName,
                                                        color = colors.ink,
                                                        fontFamily = HankenGrotesk,
                                                        fontSize = 15.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    if (!flare.isNullOrBlank()) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(LagoonOnline.copy(alpha = 0.2f))
                                                                .padding(horizontal = 7.dp, vertical = 1.dp),
                                                        ) {
                                                            Text(
                                                                text = flare,
                                                                color = colors.ink,
                                                                fontFamily = HankenGrotesk,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.5.sp,
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = if (member.isAdmin) "Admin" else "Member",
                                                    color = colors.ink.copy(alpha = 0.65f),
                                                    fontFamily = HankenGrotesk,
                                                    fontSize = 13.5.sp,
                                                )
                                            }
                                        }
                                        ProfileRowButton(
                                            icon = BunchIcons.UserAddLine,
                                            label = "Add members",
                                            onClick = { vm.openAddMembersOverlay(chat.id) },
                                        )
                                        ProfileRowButton(
                                            icon = BunchIcons.Flag3Line,
                                            label = "My flare in this group",
                                            trailingValue = chat.flares[state.meName].orEmpty().ifBlank { "None" },
                                            onClick = { vm.openFlareSheet(chat.id) },
                                        )
                                    }
                                }

                                // Shared Docs strip
                                ProfileMediaStrip(
                                    title = "Docs · ${docs.size}",
                                    items = docs.take(8).map { it.text to BunchIcons.FileFill },
                                    onSeeAll = { vm.openProfileDocsOrLinks("Docs") },
                                    onItemClick = { idx ->
                                        val m = docs[idx]
                                        val uriStr = m.file?.uriString
                                        if (uriStr.isNullOrBlank()) vm.showToast("File isn’t available")
                                        else {
                                            try {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(uriStr))
                                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                )
                                            } catch (_: Exception) {
                                                vm.showToast("File isn’t available")
                                            }
                                        }
                                    },
                                )

                                // Shared Links strip
                                ProfileMediaStrip(
                                    title = "Links · ${links.size}",
                                    items = links.take(8).map { BunchFormatting.cleanUrlDisplay(it) to BunchIcons.LinkLine },
                                    onSeeAll = { vm.openProfileDocsOrLinks("Links") },
                                    onItemClick = { idx ->
                                        val u = links[idx]
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                                        } catch (_: Exception) {
                                            vm.copyToClipboard(u, "Copied")
                                        }
                                    },
                                )

                                // Danger actions
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                    if (chat != null && !chat.isSupport) {
                                        ProfileRowButton(
                                            icon = BunchIcons.ForbidCircleLine,
                                            label = when {
                                                chat.isBlocked -> "Unblock"
                                                chat.isGroup -> "Block group"
                                                else -> "Block user"
                                            },
                                            isDanger = true,
                                            onClick = { vm.askBlock(chat.id) },
                                        )
                                        ProfileRowButton(
                                            icon = BunchIcons.Flag3Line,
                                            label = if (chat.isGroup) "Report group" else "Report user",
                                            isDanger = true,
                                            onClick = { vm.askReport(chat.id) },
                                        )
                                        if (chat.isGroup) {
                                            ProfileRowButton(
                                                icon = BunchIcons.CloseLine,
                                                label = "Leave group",
                                                isDanger = true,
                                                onClick = { vm.promptLeaveGroup(chat.id) },
                                            )
                                        }
                                    } else if (chat == null) {
                                        ProfileRowButton(
                                            icon = BunchIcons.CloseLine,
                                            label = "Log out",
                                            isDanger = true,
                                            onClick = { vm.promptLogout() },
                                        )
                                        ProfileRowButton(
                                            icon = BunchIcons.Delete2Fill,
                                            label = "Delete account",
                                            isDanger = true,
                                            onClick = { vm.promptDeleteAccount() },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transparent sticky top bar matching CSS `.pbar`
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { vm.closeProfile() },
                modifier = Modifier.testTag("profile_back_button"),
            ) {
                Icon(
                    imageVector = BunchIcons.ArrowLeftLine,
                    contentDescription = "Back",
                    tint = barInk,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (docsOrLinks != null) {
                Text(
                    text = docsOrLinks,
                    color = barInk,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.size(48.dp))
            }
        }
    }
}
