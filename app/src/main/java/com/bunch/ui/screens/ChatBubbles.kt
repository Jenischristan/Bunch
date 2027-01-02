package com.bunch.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.PollData
import com.bunch.data.SharedContactData
import com.bunch.ui.components.AvatarPhoto
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LocalUiScale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
internal fun PollBubbleContent(
    poll: PollData,
    meName: String,
    bubbleFg: Color,
    isMe: Boolean,
    onVote: (String) -> Unit,
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    val totalVotes = remember(poll) { poll.options.sumOf { it.voters.size } }
    val trackBg = if (isMe) Color.White.copy(alpha = 0.2f) else colors.fill
    val fillBg = if (isMe) Color.White.copy(alpha = 0.36f) else colors.hot.copy(alpha = 0.24f)

    Column(
        modifier = Modifier
            .widthIn(min = 180.dp * uiScale, max = 270.dp * uiScale)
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
                        .heightIn(min = 48.dp)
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
                            text = "${(pct * 100).toInt()}%",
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
internal fun SharedContactBubbleContent(
    contact: SharedContactData,
    bubbleFg: Color,
    isMe: Boolean,
    onClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    Row(
        modifier = Modifier
            .widthIn(min = 175.dp * uiScale, max = 260.dp * uiScale)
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
internal fun ReactionPickerPill(
    defaultEmoji: String,
    showReactions: Boolean = true,
    showReply: Boolean = true,
    showCopy: Boolean = true,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
) {
    if (!showReactions && !showReply && !showCopy) return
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
            modifier = Modifier.widthIn(max = 336.dp),
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showReactions) {
                    emojis.forEach { e ->
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 44.dp)
                                .clip(CircleShape)
                                .clickable { onReact(e) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = e, fontSize = 17.sp)
                        }
                    }
                }
                if (showReply) {
                    if (showReactions) {
                        Text(text = "|", color = colors.soft.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 3.dp))
                    }
                    Text(
                        text = "Reply",
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onReply() }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    )
                }
                if (showCopy) {
                    if (showReactions || showReply) {
                        Text(text = "|", color = colors.soft.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 3.dp))
                    }
                    Text(
                        text = "Copy",
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onCopy() }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
