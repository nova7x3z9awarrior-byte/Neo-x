package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaFolderIcon
import com.example.ui.theme.NexaFolderLockIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor

/**
 * Centered folder illustration using KinoX's own NexaFolderIcon with a subtle lock
 * watermark and crisp accent sparkles.
 */
@Composable
fun AllFilesFolderIllustration(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val subtleLine = if (palette.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)
    val lockTint = if (palette.isDark) Color(0xFF0A0A0A).copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.28f)

    Box(
        modifier = modifier.size(width = 148.dp, height = 108.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft bottom ground shadow
            drawOval(
                color = if (palette.isDark) Color.Black.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.08f),
                topLeft = Offset(w * 0.18f, h * 0.87f),
                size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.09f)
            )

            // Diagonal motion lines (top-left & top-right)
            drawLine(
                color = subtleLine,
                start = Offset(w * 0.13f, h * 0.12f),
                end = Offset(w * 0.17f, h * 0.24f),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = subtleLine,
                start = Offset(w * 0.17f, h * 0.10f),
                end = Offset(w * 0.20f, h * 0.20f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = subtleLine,
                start = Offset(w * 0.86f, h * 0.11f),
                end = Offset(w * 0.81f, h * 0.24f),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = subtleLine,
                start = Offset(w * 0.90f, h * 0.16f),
                end = Offset(w * 0.86f, h * 0.27f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Small ring near top-center-right
            drawCircle(
                color = accentColor.copy(alpha = 0.72f),
                radius = 2.6.dp.toPx(),
                center = Offset(w * 0.60f, h * 0.12f),
                style = Stroke(width = 1.3.dp.toPx())
            )

            // Crisp filled accent dot on bottom-left
            drawCircle(
                color = accentColor,
                radius = 5.dp.toPx(),
                center = Offset(w * 0.14f, h * 0.69f)
            )

            // Small muted ring near upper-left
            drawCircle(
                color = subtleLine,
                radius = 3.2.dp.toPx(),
                center = Offset(w * 0.18f, h * 0.34f),
                style = Stroke(width = 1.3.dp.toPx())
            )

            // Crisp 4-point sparkle on right
            val sx = w * 0.86f
            val sy = h * 0.37f
            val sr = 4.6.dp.toPx()
            val sparkle = Path().apply {
                moveTo(sx, sy - sr)
                quadraticTo(sx, sy, sx + sr, sy)
                quadraticTo(sx, sy, sx, sy + sr)
                quadraticTo(sx, sy, sx - sr, sy)
                quadraticTo(sx, sy, sx, sy - sr)
                close()
            }
            drawPath(sparkle, color = accentColor)
        }

        // App's own NexaFolderIcon with subtle lock centered on the folder face
        Box(contentAlignment = Alignment.Center) {
            NexaFolderIcon(
                darkMode = palette.isDark,
                highlighted = false,
                accentColor = accentColor,
                colorIndex = 0,
                modifier = Modifier.size(92.dp)
            )
            NexaFolderLockIcon(
                tint = lockTint,
                modifier = Modifier
                    .offset(y = 8.dp)
                    .size(26.dp)
            )
        }
    }
}

/**
 * First-launch modal dialog requesting All files access permission, styled in KinoX's theme.
 */
@Composable
fun AllFilesAccessDialog(
    accentColor: Color,
    onOpenSettings: () -> Unit,
    onUseMediaPermission: (() -> Unit)? = null,
    onNotNow: () -> Unit
) {
    val palette = NexaTheme.colors
    val buttonInk = onAccentColor(accentColor)

    Dialog(
        onDismissRequest = onNotNow,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 336.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceElevated)
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .testTag("all_files_access_dialog"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AllFilesFolderIllustration(accentColor = accentColor)

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        "To play video, audio & subtitle, we need access to all files on your device."
                    } else {
                        "To play video, audio & subtitle, we need storage access to files on your device."
                    },
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = palette.inkSilver,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = buttonInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("all_files_dialog_open_settings")
                ) {
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "OPEN SETTINGS" else "ALLOW ACCESS",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 0.5.sp
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && onUseMediaPermission != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onUseMediaPermission,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("all_files_dialog_media_only")
                    ) {
                        Text(
                            text = "USE MEDIA PERMISSION ONLY",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            letterSpacing = 0.3.sp,
                            color = palette.inkSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                TextButton(
                    onClick = onNotNow,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("all_files_dialog_not_now")
                ) {
                    Text(
                        text = "NOT NOW",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        letterSpacing = 0.4.sp,
                        color = accentColor
                    )
                }
            }
        }
    }
}

/**
 * Fallback Library empty-state screen shown after dismissing the first-launch popup
 * or while All files access permission has not yet been granted.
 */
@Composable
fun AllFilesAccessEmptyScreen(
    accentColor: Color,
    onAllowAccess: () -> Unit,
    onUseMediaPermission: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val buttonInk = onAccentColor(accentColor)
    var showWhyDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .testTag("all_files_access_empty_screen"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AllFilesFolderIllustration(accentColor = accentColor)

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                "KinoX requires \"All files access\" permission to discover media and subtitles on your device due to a change in security policy in Android 11 and later versions."
            } else {
                "KinoX requires storage permission to discover media and subtitles on your device."
            },
            fontFamily = InterFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = palette.inkSilver,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 310.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onAllowAccess,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = buttonInk
            ),
            modifier = Modifier
                .widthIn(max = 264.dp)
                .fillMaxWidth()
                .height(48.dp)
                .testTag("all_files_screen_allow_access")
        ) {
            Text(
                text = "ALLOW ACCESS",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 0.5.sp
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && onUseMediaPermission != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onUseMediaPermission,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("all_files_screen_media_only")
            ) {
                Text(
                    text = "Allow videos permission instead",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = accentColor
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .heightIn(min = 48.dp)
                .clickable { showWhyDialog = true }
                .padding(horizontal = 12.dp)
                .testTag("all_files_why_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "Why do we need this?",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Why do we need this?",
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = accentColor
            )
        }

        Spacer(modifier = Modifier.height(42.dp))
    }

    if (showWhyDialog) {
        AllFilesWhyDialog(
            accentColor = accentColor,
            onOpenSettings = {
                showWhyDialog = false
                onAllowAccess()
            },
            onDismiss = { showWhyDialog = false }
        )
    }
}

@Composable
private fun AllFilesWhyDialog(
    accentColor: Color,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val buttonInk = onAccentColor(accentColor)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceElevated)
                    .padding(horizontal = 22.dp, vertical = 22.dp)
                    .testTag("all_files_why_dialog")
            ) {
                Text(
                    text = "Why All files access?",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = palette.inkPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Android 11 and later restrict apps from automatically detecting external subtitle files (.srt, .ass, .vtt), audio tracks, and nested video folders across your storage.\n\nKinoX uses this permission only on your device to list, play, rename, hide, and organize your local media files.",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = palette.inkSilver
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = buttonInk
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("all_files_why_open_settings")
                ) {
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "OPEN SETTINGS" else "ALLOW ACCESS",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        letterSpacing = 0.4.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "CLOSE",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = palette.inkSecondary
                    )
                }
            }
        }
    }
}
