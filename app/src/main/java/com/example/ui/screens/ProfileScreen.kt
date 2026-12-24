package com.example.ui.screens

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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BunchFormatting
import com.example.data.BunchSeedData
import com.example.data.ChatItem
import com.example.data.MainTab
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.AvatarPhoto
import com.example.ui.components.BunchIcons
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import com.example.ui.theme.LagoonOnline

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
            chat.history ?: BunchSeedData.buildHistoryFor(chat)
        } else {
            state.chats.flatMap { (it.history ?: BunchSeedData.buildHistoryFor(it)).filter { m -> m.isMe } }
        }
    }
    val docs = remember(allMessages) { allMessages.filter { it.file != null }.reversed() }
    val urlRegex = remember { Regex("https?://\\S+") }
    val links = remember(allMessages) {
        allMessages.filter { it.file == null }
            .flatMap { m -> urlRegex.findAll(m.text).map { it.value }.toList() }
            .reversed()
    }

    val barInk by remember {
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
                                                    if (uriStr.isNullOrBlank()) vm.showToast("This is a sample file")
                                                    else {
                                                        try {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(uriStr))
                                                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            )
                                                        } catch (_: Exception) {
                                                            vm.showToast("This is a sample file")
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
                                        ProfileQuickAction(
                                            icon = BunchIcons.Edit2Line,
                                            label = "Edit",
                                            onClick = {
                                                if (chat.isGroup) vm.openEditGroupOverlay(chat.id)
                                                else vm.openEditContactNameOverlay(chat.id)
                                            },
                                        )
                                        ProfileQuickAction(
                                            icon = BunchIcons.SearchLine,
                                            label = "Search",
                                            onClick = {
                                                if (state.activeChatId != chat.id) vm.openChat(chat.id)
                                                vm.openChatSearchDirectly()
                                            },
                                        )
                                        ProfileQuickAction(
                                            icon = if (chat.isFav) BunchIcons.HeartFill else BunchIcons.HeartLine,
                                            label = "Favourite",
                                            onClick = { vm.toggleProfileFav(chat.id) },
                                        )
                                        ProfileQuickAction(
                                            icon = if (chat.isMuted) BunchIcons.NotificationOffLine else BunchIcons.NotificationLine,
                                            label = if (chat.isMuted) "Unmute" else "Mute",
                                            onClick = { vm.toggleMute(chat.id) },
                                        )
                                    } else {
                                        ProfileQuickAction(
                                            icon = BunchIcons.Edit2Line,
                                            label = "Edit",
                                            onClick = { vm.openEditMeOverlay() },
                                        )
                                        ProfileQuickAction(
                                            icon = BunchIcons.ShareForwardLine,
                                            label = "Share",
                                            onClick = { vm.shareUsername(name) },
                                        )
                                        ProfileQuickAction(
                                            icon = BunchIcons.HeartLine,
                                            label = "Favourites",
                                            onClick = { vm.selectTab(MainTab.FAVOURITES) },
                                        )
                                        ProfileQuickAction(
                                            icon = BunchIcons.NotificationLine,
                                            label = "Alerts",
                                            onClick = { vm.openSettingsScreen("notify") },
                                        )
                                    }
                                }

                                // Info section
                                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                                    if (!info?.bio.isNullOrBlank()) {
                                        ProfileInfoRow(
                                            icon = BunchIcons.InformationLine,
                                            value = info!!.bio,
                                            label = if (chat?.isGroup == true) "About" else "Bio",
                                        )
                                    }
                                    if (!info?.birthday.isNullOrBlank()) {
                                        ProfileInfoRow(
                                            icon = BunchIcons.CakeLine,
                                            value = info!!.birthday,
                                            label = "Birthday",
                                        )
                                    }
                                    if (!info?.phone.isNullOrBlank()) {
                                        ProfileInfoRow(
                                            icon = BunchIcons.PhoneLine,
                                            value = info!!.phone,
                                            label = "Phone",
                                        )
                                    }
                                }

                                // Secondary actions section
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                    if (chat != null) {
                                        if (!chat.isGroup) {
                                            ProfileRowButton(
                                                icon = BunchIcons.UserAddLine,
                                                label = "Add to group",
                                                onClick = { vm.openAddPersonToGroupSheet(chat.name) },
                                            )
                                        }
                                        ProfileRowButton(
                                            icon = BunchIcons.ShareForwardLine,
                                            label = if (chat.isGroup) "Share group" else "Share profile",
                                            onClick = { vm.shareUsername(chat.name) },
                                        )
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
                                        if (uriStr.isNullOrBlank()) vm.showToast("This is a sample file")
                                        else {
                                            try {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(uriStr))
                                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                )
                                            } catch (_: Exception) {
                                                vm.showToast("This is a sample file")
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
                                    if (chat != null) {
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
                                    } else {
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

@Composable
private fun ProfileQuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    Column(
        modifier = Modifier
            .widthIn(min = 66.dp)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.hot,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            color = colors.hot,
            fontFamily = HankenGrotesk,
            fontSize = 13.5.sp,
        )
    }
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    value: String,
    label: String,
) {
    val colors = BunchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.soft,
            modifier = Modifier.size(22.dp),
        )
        Column {
            Text(
                text = value,
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontSize = 15.5.sp,
            )
            Text(
                text = label,
                color = colors.ink.copy(alpha = 0.7f),
                fontFamily = HankenGrotesk,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun ProfileRowButton(
    icon: ImageVector,
    label: String,
    trailingValue: String? = null,
    isDanger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    val tint = if (isDanger) colors.danger else colors.soft
    val textColor = if (isDanger) colors.danger else colors.ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            color = textColor,
            fontFamily = HankenGrotesk,
            fontSize = 15.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingValue != null) {
            Text(
                text = trailingValue,
                color = colors.ink.copy(alpha = 0.65f),
                fontFamily = HankenGrotesk,
                fontSize = 13.5.sp,
            )
        }
    }
}

@Composable
private fun ProfileMediaStrip(
    title: String,
    items: List<Pair<String, ImageVector>>,
    onSeeAll: () -> Unit,
    onItemClick: (Int) -> Unit,
) {
    val colors = BunchTheme.colors
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSeeAll)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
            )
            Icon(
                imageVector = BunchIcons.RightLine,
                contentDescription = "See all",
                tint = colors.soft,
                modifier = Modifier.size(20.dp),
            )
        }
        if (items.isEmpty()) {
            Text(
                text = "Nothing shared yet.",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontSize = 14.5.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { idx, (label, icon) ->
                    Column(
                        modifier = Modifier
                            .width(92.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.fill)
                            .clickable { onItemClick(idx) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = colors.soft,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = label,
                            color = colors.ink,
                            fontFamily = HankenGrotesk,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
