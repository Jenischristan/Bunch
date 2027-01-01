package com.bunch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.PollData
import com.bunch.data.PollOption
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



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
                .padding(horizontal = 16.dp),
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
                onValueChange = {
                    if (it.length <= 160) {
                        question = it
                        errorMsg = ""
                    }
                },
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
                            onValueChange = {
                                if (it.length <= 80) {
                                    options[idx] = it
                                    errorMsg = ""
                                }
                            },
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
internal fun PollInputBox(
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
internal fun PollToggleRow(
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
