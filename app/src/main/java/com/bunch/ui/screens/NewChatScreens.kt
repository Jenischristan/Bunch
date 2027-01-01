package com.bunch.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.NewChatRoute
import com.bunch.ui.components.AvatarPhoto
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.components.ChatAvatar
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import java.util.Calendar
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NewChatOverlayScreen(
    route: NewChatRoute,
    state: BunchUiState,
    vm: BunchViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BackHandler { vm.closeNewChatOverlay() }

    val title = when (route) {
        is NewChatRoute.List -> if (state.newChatPickMode) {
            "New group${if (state.newChatSelectedPeople.isNotEmpty()) " · ${state.newChatSelectedPeople.size}" else ""}"
        } else "New chat"
        is NewChatRoute.Contact -> "New contact"
        is NewChatRoute.GroupName -> "Name your group"
        is NewChatRoute.Forward -> "Forward to"
        is NewChatRoute.AddMembers -> "Add members${if (state.newChatSelectedPeople.isNotEmpty()) " · ${state.newChatSelectedPeople.size}" else ""}"
        is NewChatRoute.EditGroup -> "Edit group"
        is NewChatRoute.EditName -> "Edit name"
        is NewChatRoute.EditMe -> "Edit profile"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 96.dp)
                .background(
                    Brush.verticalGradient(
                        0f to colors.top,
                        0.5f to colors.mid,
                        1f to colors.bg,
                    )
                ),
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
            // Header (.pbar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { vm.closeNewChatOverlay() },
                    modifier = Modifier.testTag("nx_back_button"),
                ) {
                    Icon(
                        imageVector = BunchIcons.ArrowLeftLine,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.widthIn(min = 48.dp),
                ) {
                    when (route) {
                        is NewChatRoute.List -> {
                            IconButton(
                                onClick = { vm.toggleNewChatSearch() },
                                modifier = Modifier.testTag("nx_search_button"),
                            ) {
                                Icon(
                                    imageVector = if (state.newChatSearchOpen) BunchIcons.CloseLine else BunchIcons.SearchLine,
                                    contentDescription = "Search",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            if (state.newChatPickMode) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { vm.proceedToGroupName() }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Next",
                                        color = Color.White,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                    )
                                }
                            }
                        }
                        is NewChatRoute.AddMembers -> {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { vm.commitAddMembers(route.chatId) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Add",
                                    color = Color.White,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                )
                            }
                        }
                        else -> Spacer(modifier = Modifier.size(48.dp))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
            ) {
                when (route) {
                    is NewChatRoute.List -> {
                        if (state.newChatSearchOpen) {
                            NxField(
                                label = "Search name or username",
                                value = state.newChatSearchQuery,
                                onValueChange = { vm.setNewChatSearchQuery(it) },
                                modifier = Modifier.padding(horizontal = 12.dp),
                                testTag = "nx_search_input",
                            )
                        } else if (!state.newChatPickMode) {
                            NxActionRow(
                                icon = BunchIcons.GroupFill,
                                label = "New group",
                                onClick = { vm.setNewChatPickMode(true) },
                            )
                            NxActionRow(
                                icon = BunchIcons.UserAddLine,
                                label = "New contact",
                                onClick = { vm.setNewChatRoute(NewChatRoute.Contact) },
                            )
                            NxActionRow(
                                icon = BunchIcons.Chat3Fill,
                                label = "Message yourself",
                                onClick = { vm.openSelfChat() },
                            )
                        }
                        Text(
                            text = "Contacts",
                            color = colors.soft,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.4.sp,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
                        )
                        val q = state.newChatSearchQuery.trim().lowercase()
                        val ppl = state.allPeople().filter {
                            !state.isBlockedName(it) && (it + " " + state.usernameFor(it)).lowercase().contains(q)
                        }
                        if (ppl.isEmpty()) {
                            Text(
                                text = "No one found.",
                                color = colors.soft,
                                fontFamily = HankenGrotesk,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ppl.forEach { n ->
                                    val selected = n in state.newChatSelectedPeople
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 68.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (selected) colors.hot.copy(alpha = 0.18f) else Color.Transparent)
                                            .combinedClickable(
                                                onClick = {
                                                    if (state.newChatPickMode) vm.toggleNewChatSelectedPerson(n)
                                                    else vm.startChatWithPerson(n)
                                                },
                                                onLongClick = { vm.toggleNewChatSelectedPerson(n, enterPickMode = true) },
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        AvatarPhoto(
                                            photoRef = state.picFor(n),
                                            name = n,
                                            size = 48.dp,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = n,
                                                color = colors.ink,
                                                fontFamily = HankenGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                            )
                                            Text(
                                                text = state.usernameFor(n),
                                                color = colors.soft,
                                                fontFamily = HankenGrotesk,
                                                fontSize = 13.5.sp,
                                            )
                                        }
                                        if (selected) {
                                            Text(
                                                text = "✓",
                                                color = colors.ink.copy(alpha = 0.7f),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is NewChatRoute.Contact -> {
                        var idText by remember { mutableStateOf("") }
                        var first by remember { mutableStateOf("") }
                        var last by remember { mutableStateOf("") }
                        var lastAuto by remember { mutableStateOf("" to "") }
                        val hit = remember(idText) { if (idText.isBlank()) null else vm.lookupContact(idText) }

                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            NxField("Username or phone number", idText, { next ->
                                idText = next
                                val found = if (next.isBlank()) null else vm.lookupContact(next)
                                val parts = found?.first?.split(" ")
                                val autoF = parts?.firstOrNull().orEmpty()
                                val autoL = parts?.drop(1)?.joinToString(" ").orEmpty()
                                if (first == lastAuto.first) first = autoF
                                if (last == lastAuto.second) last = autoL
                                lastAuto = autoF to autoL
                            })
                            Text(
                                text = if (hit != null) "Found: ${hit.first}" else "Their own names fill in when found. You can change them.",
                                color = colors.soft,
                                fontFamily = HankenGrotesk,
                                fontSize = 13.8.sp,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                            NxField("First name", first, { first = it })
                            NxField("Last name", last, { last = it })
                            Spacer(modifier = Modifier.height(6.dp))
                            NxPrimaryButton("Save contact") {
                                vm.saveNewContact(idText, first, last)
                            }
                        }
                    }

                    is NewChatRoute.GroupName -> {
                        var groupName by remember { mutableStateOf("") }
                        var desc by remember { mutableStateOf("") }
                        var photoUri by remember { mutableStateOf<String?>(null) }
                        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                            if (uri != null) photoUri = uri.toString()
                        }
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(colors.fill)
                                    .clickable {
                                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (photoUri != null) {
                                    AsyncImage(
                                        model = photoUri,
                                        contentDescription = "Group photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = "Add photo",
                                        color = colors.ink,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            NxField("Group name", groupName, { if (it.length <= 40) groupName = it }, testTag = "nx_group_name")
                            NxField("Description (optional)", desc, { if (it.length <= 140) desc = it }, testTag = "nx_group_desc")
                            Text(
                                text = "Members: " + state.newChatSelectedPeople.joinToString(", "),
                                color = colors.soft,
                                fontFamily = HankenGrotesk,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 14.dp),
                            )
                            NxPrimaryButton("Create group") {
                                vm.createGroup(groupName, desc, photoUri)
                            }
                        }
                    }

                    is NewChatRoute.Forward -> {
                        state.chats.filter { !it.isBlocked }.forEach { target ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { vm.forwardMessageTo(target.id, route.message) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                ChatAvatar(
                                    avatars = target.avatar,
                                    name = target.name,
                                    size = 48.dp,
                                    colorIndex = target.colorIndex,
                                )
                                Text(
                                    text = target.name,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    is NewChatRoute.AddMembers -> {
                        val group = state.chats.firstOrNull { it.id == route.chatId }
                        val candidates = state.allPeople().filter { n ->
                            !state.isBlockedName(n) && group?.members?.none { it.name == n } == true
                        }
                        if (candidates.isEmpty()) {
                            Text(
                                text = "Everyone is already in this group.",
                                color = colors.soft,
                                fontFamily = HankenGrotesk,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                candidates.forEach { n ->
                                    val selected = n in state.newChatSelectedPeople
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 68.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (selected) colors.hot.copy(alpha = 0.18f) else Color.Transparent)
                                            .clickable { vm.toggleNewChatSelectedPerson(n) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        AvatarPhoto(photoRef = state.picFor(n), name = n, size = 48.dp)
                                        Text(
                                            text = n,
                                            color = colors.ink,
                                            fontFamily = HankenGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selected) {
                                            Text(
                                                text = "✓",
                                                color = colors.ink.copy(alpha = 0.7f),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is NewChatRoute.EditGroup -> {
                        val group = state.chats.firstOrNull { it.id == route.chatId } ?: return@Column
                        var groupName by remember(group.id) { mutableStateOf(group.name) }
                        var desc by remember(group.id) { mutableStateOf(state.personInfo[group.name]?.bio.orEmpty()) }
                        var newPhoto by remember(group.id) { mutableStateOf<String?>(null) }
                        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                            if (uri != null) newPhoto = uri.toString()
                        }
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(colors.fill)
                                    .clickable {
                                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (newPhoto != null) {
                                    AsyncImage(
                                        model = newPhoto,
                                        contentDescription = "Group photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = "Change photo",
                                        color = colors.ink,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            NxField("Group name", groupName, { if (it.length <= 40) groupName = it })
                            NxField("Description", desc, { if (it.length <= 140) desc = it })
                            Spacer(modifier = Modifier.height(6.dp))
                            NxPrimaryButton("Save group") {
                                vm.saveEditGroup(group.id, groupName, desc, newPhoto)
                            }
                        }
                    }

                    is NewChatRoute.EditName -> {
                        val c = state.chats.firstOrNull { it.id == route.chatId } ?: return@Column
                        val parts = c.name.split(" ")
                        var first by remember(c.id) { mutableStateOf(parts.firstOrNull().orEmpty()) }
                        var last by remember(c.id) { mutableStateOf(parts.drop(1).joinToString(" ")) }
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            NxField("First name", first, { if (it.length <= 30) first = it })
                            NxField("Last name", last, { if (it.length <= 30) last = it })
                            val origName = c.originalName
                            if (origName != null && origName != c.name) {
                                Text(
                                    text = "Use their own name: $origName",
                                    color = colors.hot,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { vm.saveContactName(c.id, origName) }
                                        .padding(vertical = 8.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            NxPrimaryButton("Save") {
                                vm.saveContactName(c.id, "$first $last")
                            }
                        }
                    }

                    is NewChatRoute.EditMe -> {
                        val parts = state.meName.split(" ")
                        var first by remember { mutableStateOf(state.meFirst.ifBlank { parts.firstOrNull().orEmpty() }) }
                        var last by remember { mutableStateOf(state.meLast.ifBlank { parts.drop(1).joinToString(" ") }) }
                        var uname by remember { mutableStateOf(state.settings.uname) }
                        var bio by remember { mutableStateOf(state.personInfo[state.meName]?.bio.orEmpty()) }
                        var dob by remember { mutableStateOf(state.meDob) }
                        var photoUri by remember { mutableStateOf(state.mePhoto) }
                        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                            if (uri != null) photoUri = uri.toString()
                        }
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(colors.fill)
                                    .clickable {
                                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!photoUri.isNullOrBlank()) {
                                    AvatarPhoto(photoRef = photoUri, name = first.ifBlank { state.meName }, size = 88.dp)
                                } else {
                                    Text(
                                        text = "Add photo",
                                        color = colors.ink,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            NxField("First name", first, { first = it })
                            NxField("Last name", last, { last = it })
                            NxField("Username", uname, { if (it.length <= 20) uname = it })
                            NxField("Bio", bio, { if (it.length <= 140) bio = it })
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.fill)
                                    .clickable {
                                        val maxCal = Calendar.getInstance().apply { add(Calendar.YEAR, -13) }
                                        val iy = dob.take(4).toIntOrNull() ?: maxCal.get(Calendar.YEAR) - 5
                                        val im = (dob.drop(5).take(2).toIntOrNull() ?: 6) - 1
                                        val id = dob.drop(8).take(2).toIntOrNull() ?: 2
                                        DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                dob = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                            },
                                            iy,
                                            im,
                                            id,
                                        ).apply { datePicker.maxDate = maxCal.timeInMillis }.show()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "Date of birth",
                                    color = colors.soft,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                )
                                Text(
                                    text = dob,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontSize = 16.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            NxPrimaryButton("Save changes") {
                                vm.saveEditMe(first, last, uname, bio, dob, photoUri)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(60.dp))
            }
        }
    }
}
