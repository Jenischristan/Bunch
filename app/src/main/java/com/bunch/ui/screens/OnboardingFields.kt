package com.bunch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.theme.BricolageGrotesque
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
internal fun OnboardingHeading(title: String, subtitle: String) {
    val colors = BunchTheme.colors
    Text(
        text = title,
        color = colors.ink,
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 23.sp,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = subtitle,
        color = colors.soft,
        fontFamily = HankenGrotesk,
        fontSize = 14.5.sp,
    )
}

@Composable
internal fun OnboardingFieldCard(
    label: String,
    modifier: Modifier = Modifier,
    focused: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = BunchTheme.colors
    val bg = if (focused) {
        androidx.compose.ui.graphics.lerp(colors.fill, colors.hot, 0.16f)
    } else {
        colors.fill
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (focused) colors.hot else colors.soft,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
        )
        Spacer(modifier = Modifier.height(2.dp))
        content()
    }
}

@Composable
internal fun OnboardingTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    testTag: String? = null,
) {
    val colors = BunchTheme.colors
    var focused by remember { mutableStateOf(false) }
    OnboardingFieldCard(label = label, focused = focused, modifier = modifier) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            cursorBrush = SolidColor(colors.hot),
            textStyle = TextStyle(
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontSize = 16.sp,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                capitalization = capitalization,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp)
                .onFocusChanged { focused = it.isFocused }
                .let { if (testTag != null) it.testTag(testTag) else it },
        )
    }
}

@Composable
internal fun OnboardingPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String? = null,
) {
    val colors = BunchTheme.colors
    var focused by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    OnboardingFieldCard(label = label, focused = focused) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(colors.hot),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                textStyle = TextStyle(
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontSize = 16.sp,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 28.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .let { if (testTag != null) it.testTag(testTag) else it },
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { visible = !visible }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (visible) "Hide" else "Show",
                    color = colors.hot,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                )
            }
        }
    }
}

@Composable
fun TermsLegalContent() {
    val colors = BunchTheme.colors
    val sections = remember {
        listOf(
            "1. Using Bunch" to "You must be at least 13. If you are under 18, use Bunch only with permission from a parent or guardian.",
            "2. Your account" to "Give accurate details, keep your password private and tell us if someone else uses your account. You are responsible for what happens on it.",
            "3. Acceptable use" to "Do not harass, threaten or impersonate anyone, send spam or malware, share illegal or harmful content, or try to break or misuse the app.",
            "4. Your content" to "What you send stays yours. You allow Bunch to store and display it only as needed to run the app. Share only what you have the right to share.",
            "5. Privacy" to "Bunch uses your phone number, name, username, date of birth, password (kept in scrambled form), photo and bio to run your account. In this version they are saved only on your device. We do not sell them. You can delete your account in Settings.",
            "6. Suspension and ending" to "You may stop using Bunch at any time. Accounts that break these terms may be restricted or removed.",
            "7. No warranty" to "Bunch is provided as it is. It may change, have errors or be unavailable. To the extent the law allows, we are not liable for indirect loss.",
            "8. Changes and contact" to "We may update these terms and will show the new date. Questions go to Contact us in the app.",
        )
    }
    Text(
        text = "Last updated 24 December 2026. By using Bunch you agree to these terms.",
        color = colors.ink,
        fontFamily = HankenGrotesk,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    )
    sections.forEach { (heading, body) ->
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = heading,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontSize = 14.sp,
            lineHeight = 22.sp,
        )
    }
}
