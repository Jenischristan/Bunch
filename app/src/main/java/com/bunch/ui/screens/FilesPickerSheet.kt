package com.bunch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.bunch.data.BunchFormatting
import com.bunch.data.RecentFileEntry
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk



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
                    items(recentFiles, key = { it.uriString }, contentType = { "recent_file" }) { f ->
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
                                        model = remember(f.uriString, context) {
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
internal fun FileSourceButton(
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
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            color = colors.soft,
            fontFamily = HankenGrotesk,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
