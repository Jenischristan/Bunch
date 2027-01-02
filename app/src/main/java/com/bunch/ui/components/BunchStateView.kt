package com.bunch.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LocalUiScale



@Composable
fun BunchStateView(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    buttonLabel: String? = null,
    onButtonClick: (() -> Unit)? = null,
    catAnim: BunchCatAnim? = null,
) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp * uiScale, vertical = (if (catAnim != null) 36.dp else 56.dp) * uiScale),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (catAnim != null) {
            BunchAnimatedCat(
                anim = catAnim,
                modifier = Modifier.size(144.dp * uiScale),
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Text(
            text = title,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = (19.2f * uiScale).sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = colors.soft,
            fontFamily = HankenGrotesk,
            fontSize = (15.5f * uiScale).sp,
            textAlign = TextAlign.Center,
        )
        if (buttonLabel != null && onButtonClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.tabActive)
                    .clickable(onClick = onButtonClick)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = buttonLabel,
                    color = Color.White,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}
