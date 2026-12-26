package com.example.ui.screens.library

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme
import kotlin.math.roundToInt

/**
 * Slim left-to-right glowing accent wave bar shown directly below the library sub-header
 * whenever media scanning is active.
 */
@Composable
internal fun ScanningWaveProgressBar(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "scanning_top_wave")
    val progress by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanning_top_wave_progress"
    )
    val trackColor = if (palette.isDark) Color(0xFF1A1C20) else palette.lineSubtle

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .clip(CircleShape)
            .background(trackColor)
            .testTag("scanning_wave_progress_bar")
    ) {
        val density = LocalDensity.current
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val segmentWidthDp = (maxWidth * 0.36f).coerceAtLeast(64.dp)
        val offsetX = (progress * trackWidthPx).roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX, 0) }
                .width(segmentWidthDp)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            accentColor.copy(alpha = 0.65f),
                            accentColor,
                            accentColor.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

/**
 * First-install / cleared-data scanning state featuring a smooth left-to-right wave shimmer
 * sweeping across the search icon card, directly inside the "Scanning media…" text, and
 * along a compact progress bar below it.
 */
@Composable
internal fun MediaScanningWaveState(
    accentColor: Color
) {
    val palette = NexaTheme.colors
    val density = LocalDensity.current
    val infiniteTransition = rememberInfiniteTransition(label = "media_scanning_wave")
    val waveProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_progress"
    )

    val textSpanPx = with(density) { 210.dp.toPx() }
    val textStartX = -textSpanPx * 0.4f + waveProgress * (textSpanPx * 1.8f)
    val textWaveBrush = Brush.linearGradient(
        colors = listOf(
            palette.inkPrimary.copy(alpha = 0.42f),
            palette.inkPrimary,
            accentColor.copy(alpha = 0.92f),
            palette.inkPrimary,
            palette.inkPrimary.copy(alpha = 0.42f)
        ),
        start = Offset(textStartX, 0f),
        end = Offset(textStartX + textSpanPx * 0.65f, 0f)
    )

    val cardSpanPx = with(density) { 120.dp.toPx() }
    val cardStartX = -cardSpanPx * 0.5f + waveProgress * (cardSpanPx * 2.0f)
    val cardWaveBrush = Brush.linearGradient(
        colors = listOf(
            Color.Transparent,
            accentColor.copy(alpha = 0.22f),
            Color.Transparent
        ),
        start = Offset(cardStartX, 0f),
        end = Offset(cardStartX + cardSpanPx * 0.55f, cardSpanPx * 0.35f)
    )

    val barTrackColor = if (palette.isDark) Color(0xFF1F2227) else palette.lineSubtle

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("media_scanning_wave_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.borderPopover, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cardWaveBrush)
                )
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(id = R.string.scanning_media),
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp,
                    brush = textWaveBrush
                ),
                modifier = Modifier.testTag("media_scanning_label")
            )
            Spacer(modifier = Modifier.height(12.dp))
            BoxWithConstraints(
                modifier = Modifier
                    .width(148.dp)
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(barTrackColor)
            ) {
                val trackPx = with(density) { maxWidth.toPx() }
                val segWidth = maxWidth * 0.42f
                val segPx = with(density) { segWidth.toPx() }
                val offsetX = (-segPx + waveProgress * (trackPx + segPx)).roundToInt()

                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetX, 0) }
                        .width(segWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    accentColor.copy(alpha = 0.7f),
                                    accentColor,
                                    accentColor.copy(alpha = 0.7f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }
    }
}
