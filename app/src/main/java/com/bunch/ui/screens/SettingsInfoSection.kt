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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.BunchAnimatedCat
import com.bunch.ui.components.BunchCatAnim
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BricolageGrotesque
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
internal fun SettingsInfoSection(
    screenKey: String,
    state: BunchUiState,
    vm: BunchViewModel,
) {
    val colors = BunchTheme.colors
    val s = state.settings
    val meInfo = state.personInfo[state.meName]
    when (screenKey) {
        "help" -> {
            SettingsRow("App info") { vm.openSettingsScreen("app") }
            SettingsRow("Contact us") { vm.openSettingsScreen("contact") }
            SettingsRow("About us") { vm.openSettingsScreen("about") }
            SettingsRow("Send feedback") { vm.openFeedbackSheet() }
        }
        "app" -> {
            Text(
                text = "Bunch\nVersion 1.0",
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontSize = 18.sp,
                lineHeight = 26.sp,
                modifier = Modifier.padding(12.dp),
            )
        }
        "about" -> {
            var animIndex by remember { mutableIntStateOf(0) }
            val anims = remember { BunchCatAnim.entries }
            val currentAnim = anims[animIndex % anims.size]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(148.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(colors.top)
                        .clickable { animIndex = (animIndex + 1) % anims.size }
                        .testTag("about_animated_cat"),
                    contentAlignment = Alignment.Center,
                ) {
                    BunchAnimatedCat(
                        anim = currentAnim,
                        modifier = Modifier.size(132.dp),
                        fxColor = Color.White,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(colors.fill)
                        .clickable { animIndex = (animIndex + 1) % anims.size }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${currentAnim.label} · tap to switch",
                        color = colors.soft,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Bunch",
                    color = colors.ink,
                    fontFamily = BricolageGrotesque,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp,
                )
                Text(
                    text = "Version 1.0",
                    color = colors.soft,
                    fontFamily = HankenGrotesk,
                    fontSize = 15.sp,
                )
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                AboutBlock("What is Bunch?", "A messaging app for your people and your groups, made to keep plans and conversations in one cosy place.")
                AboutBlock("What you can do", "Chat one to one or in groups, keep favourites close, pin and react to messages, and switch between light and dark.")
                AboutBlock("Help", "Open Contact us to message Bunch support.")
                Text(
                    text = "Legal",
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { vm.openSettingsScreen("terms") }
                        .padding(end = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "Terms and Conditions",
                        color = colors.hot,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        textDecoration = TextDecoration.Underline,
                    )
                }
                AboutBlock("Credits", "Icons: MingCute (Apache License 2.0).")
            }
        }
        "terms" -> {
            Column(modifier = Modifier.padding(12.dp)) {
                TermsLegalContent()
            }
        }
        "blocked" -> {
            val blockedList = state.allPeople().filter { state.isBlockedName(it) }
            if (blockedList.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BunchAnimatedCat(
                        anim = BunchCatAnim.SLEEPING,
                        modifier = Modifier.size(156.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No blocked accounts",
                        color = colors.ink,
                        fontFamily = BricolageGrotesque,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the person icon above to block someone.",
                        color = colors.soft,
                        fontFamily = HankenGrotesk,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                blockedList.forEach { n ->
                    SettingsRow(n, "Unblock") { vm.unblockPerson(n) }
                }
            }
        }
        "pick" -> {
            val candidates = state.allPeople().filter { !state.isBlockedName(it) }
            candidates.forEach { n ->
                val checked = n in state.blockedPickerSelected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { vm.toggleBlockedPicker(n) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { vm.toggleBlockedPicker(n) },
                        colors = CheckboxDefaults.colors(checkedColor = colors.hot),
                    )
                    Text(
                        text = n,
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = FontWeight.Medium,
                        fontSize = 17.5.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            SettingsRow(
                label = "Block selected (${state.blockedPickerSelected.size})",
                icon = BunchIcons.ForbidCircleLine,
                isDanger = true,
                onClick = { vm.commitBlockedPicker() },
            )
        }
    }
}
