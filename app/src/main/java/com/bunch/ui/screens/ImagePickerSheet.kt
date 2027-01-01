package com.bunch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bunch.data.RecentFileEntry
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
fun InAppImagePickerSheet(
    knownImages: List<RecentFileEntry>,
    onBrowseDevicePhotos: () -> Unit,
    onSendSelected: (List<RecentFileEntry>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = BunchTheme.colors
    val context = LocalContext.current
    var selectedUris by remember { mutableStateOf(emptySet<String>()) }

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
                    items(
                        items = knownImages,
                        key = { it.uriString },
                        contentType = { "recent_image" },
                    ) { item ->
                        PhotoGridItem(
                            item = item,
                            imageRequest = remember(item.uriString, context) {
                                ImageRequest.Builder(context)
                                    .data(item.uriString)
                                    .size(280, 280)
                                    .build()
                            },
                            isSelectedProvider = { item.uriString in selectedUris },
                            onToggle = {
                                selectedUris = if (item.uriString in selectedUris) {
                                    selectedUris - item.uriString
                                } else {
                                    selectedUris + item.uriString
                                }
                            },
                        )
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
                            }
                            .testTag("send_selected_photos_btn"),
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
internal fun PhotoGridItem(
    item: RecentFileEntry,
    imageRequest: ImageRequest,
    isSelectedProvider: () -> Boolean,
    onToggle: () -> Unit,
) {
    val colors = BunchTheme.colors
    val isSelected = isSelectedProvider()
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.fill)
            .clickable(onClick = onToggle),
    ) {
        AsyncImage(
            model = imageRequest,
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
