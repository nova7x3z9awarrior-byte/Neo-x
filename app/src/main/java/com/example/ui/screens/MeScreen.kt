package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme

@Composable
fun MeScreen(
    totalVideosCount: Int,
    vaultCount: Int,
    playlistsCount: Int,
    isVaultLocked: Boolean,
    hasVaultPin: Boolean,
    accentColor: Color,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val vaultSubtitle = when {
        !hasVaultPin -> "Set a 4-digit PIN & recovery key"
        isVaultLocked -> "Locked • $vaultCount protected video${if (vaultCount == 1) "" else "s"}"
        else -> "Unlocked • $vaultCount video${if (vaultCount == 1) "" else "s"}"
    }
    val settingsSubtitle = "Theme, accent color, security, decoder & subtitles"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(
                text = "Me",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$totalVideosCount videos • $playlistsCount playlist${if (playlistsCount == 1) "" else "s"} • $vaultCount in Vault",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                color = palette.inkSecondary
            )
        }

        HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)

        MeRow(
            icon = Icons.Rounded.Lock,
            title = "Private Vault",
            subtitle = vaultSubtitle,
            accentColor = accentColor,
            onClick = onOpenVault,
            testTag = "me_private_vault_row"
        )

        HorizontalDivider(
            color = palette.lineSubtle,
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        MeRow(
            icon = Icons.Rounded.Settings,
            title = "Settings",
            subtitle = settingsSubtitle,
            accentColor = accentColor,
            onClick = onOpenSettings,
            testTag = "me_settings_row"
        )

        HorizontalDivider(
            color = palette.lineSubtle,
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

@Composable
private fun MeRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = NexaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.pillBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = palette.inkPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.5.sp,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.inkSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}
