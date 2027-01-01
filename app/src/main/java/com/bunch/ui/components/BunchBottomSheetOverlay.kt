package com.bunch.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.bunch.data.DialogState
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import kotlin.math.max
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
fun BunchBottomSheetOverlay(
    dialog: DialogState?,
    onDismiss: () -> Unit,
    onErrorToast: (String) -> Unit,
) {
    val colors = BunchTheme.colors
    var visibleDialog by remember { mutableStateOf<DialogState?>(null) }
    var isShown by remember { mutableStateOf(false) }

    LaunchedEffect(dialog) {
        if (dialog != null) {
            visibleDialog = dialog
            isShown = true
        } else {
            isShown = false
            delay(220)
            visibleDialog = null
        }
    }

    if (visibleDialog != null) {
        BackHandler(enabled = true) { onDismiss() }
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = isShown,
                enter = fadeIn(tween(280)),
                exit = fadeOut(tween(200)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.backdrop)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onDismiss() },
                )
            }

            AnimatedVisibility(
                visible = isShown,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = tween(280, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(200, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)),
                ),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                val active = visibleDialog ?: return@AnimatedVisibility
                Surface(
                    color = if (colors.isDark) colors.surface else Color.White,
                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .imePadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {},
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .heightIn(max = 520.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                    ) {
                        when (active) {
                            is DialogState.ActionSheet -> {
                                Text(
                                    text = active.title,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
                                )
                                active.actions.forEach { action ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                onDismiss()
                                                action.onClick()
                                            }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = action.label,
                                            color = if (action.isDanger) colors.danger else colors.ink,
                                            fontFamily = HankenGrotesk,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 16.sp,
                                        )
                                    }
                                }
                            }
                            is DialogState.FormSheet -> {
                                val values = remember(active) {
                                    mutableStateListOf<String>().apply {
                                        active.fields.forEach { add(it.initialValue) }
                                    }
                                }
                                var submitting by remember(active) { mutableStateOf(false) }
                                var inlineError by remember(active) { mutableStateOf<String?>(null) }
                                val formScope = rememberCoroutineScope()
                                Text(
                                    text = active.title,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
                                )
                                active.fields.forEachIndexed { idx, spec ->
                                    TextField(
                                        value = values[idx],
                                        onValueChange = {
                                            if (spec.isMultiline || it.length <= spec.maxLength) {
                                                values[idx] = it
                                                inlineError = null
                                            }
                                        },
                                        placeholder = {
                                            Text(
                                                spec.placeholder,
                                                color = colors.soft,
                                                fontFamily = HankenGrotesk,
                                            )
                                        },
                                        singleLine = !spec.isMultiline,
                                        minLines = if (spec.isMultiline) 4 else 1,
                                        maxLines = if (spec.isMultiline) 6 else 1,
                                        visualTransformation = if (spec.isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = when {
                                                spec.isPassword -> KeyboardType.Password
                                                spec.isPhone -> KeyboardType.Phone
                                                else -> KeyboardType.Text
                                            }
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = colors.fill,
                                            unfocusedContainerColor = colors.fill,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            focusedTextColor = colors.ink,
                                            unfocusedTextColor = colors.ink,
                                            cursorColor = colors.hot,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                            .testTag("sheet_field_${spec.key}"),
                                    )
                                }
                                if (inlineError != null) {
                                    Text(
                                        text = inlineError.orEmpty(),
                                        color = colors.danger,
                                        fontFamily = HankenGrotesk,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = !submitting) {
                                            submitting = true
                                            inlineError = null
                                            formScope.launch {
                                                try {
                                                    val err = active.onSubmit(values.toList())
                                                    if (err == null) {
                                                        onDismiss()
                                                    } else {
                                                        inlineError = err
                                                        onErrorToast(err)
                                                    }
                                                } finally {
                                                    submitting = false
                                                }
                                            }
                                        }
                                        .padding(horizontal = 14.dp)
                                        .testTag("sheet_submit"),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = if (submitting) "Saving…" else active.submitLabel,
                                        color = if (DANGER_ACTION_REGEX.containsMatchIn(active.submitLabel)) {
                                            colors.danger
                                        } else {
                                            colors.ink
                                        },
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
