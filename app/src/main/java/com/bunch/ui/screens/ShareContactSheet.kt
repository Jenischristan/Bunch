package com.bunch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.SharedContactData
import com.bunch.ui.BunchUiState
import com.bunch.ui.components.AvatarPhoto
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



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
                items(people, key = { it }, contentType = { "contact" }) { person ->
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
internal fun SheetOverlayContainer(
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
                .imePadding()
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
