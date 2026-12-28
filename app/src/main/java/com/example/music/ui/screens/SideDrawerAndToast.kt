package com.example.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.music.ui.components.AppVectors
import com.example.music.ui.theme.ErrorToastBg
import com.example.music.ui.theme.ErrorToastText
import com.example.music.ui.theme.InterFont
import com.example.music.ui.theme.SurfaceToast
import com.example.music.ui.theme.TextPrimary

@Composable
fun FloatingToastBanner(
    message: String,
    isError: Boolean = false,
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val bgColor = if (isError) ErrorToastBg else SurfaceToast
    val textColor = if (isError) ErrorToastText else TextPrimary
    Row(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(bgColor.copy(alpha = 0.94f))
            .testTag(if (isError) "error_banner" else "toast_banner")
            .clickable(onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isError) {
            Icon(
                imageVector = AppVectors.Info,
                contentDescription = "Error",
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = message,
            fontFamily = InterFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
