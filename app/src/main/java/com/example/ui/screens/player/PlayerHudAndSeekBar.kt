package com.example.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.os.SystemClock
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.utils.formatDurationSeconds
import com.example.utils.formatSignedDeltaSeconds

internal enum class GestureHudType {
    NONE, BRIGHTNESS, VOLUME, SEEK, DOUBLE_TAP_REW, DOUBLE_TAP_FWD, ZOOM, DECODER
}

/**
 * Isolated observable state holder so high-frequency brightness/volume/seek gestures
 * NEVER recompose PlayerScreen, AndroidView, or the OSD controls.
 */
@Stable
internal class GestureHudState {
    var type by mutableStateOf(GestureHudType.NONE)
    var floatValue by mutableFloatStateOf(0f)
    var intValue by mutableIntStateOf(0)
    var seekTargetSec by mutableDoubleStateOf(0.0)
    var seekDeltaSec by mutableDoubleStateOf(0.0)
    var badgeText by mutableStateOf("")
    var eventTick by mutableLongStateOf(0L)

    fun update(
        type: GestureHudType,
        floatVal: Float = 0f,
        intVal: Int = 0,
        seekTarget: Double = 0.0,
        seekDelta: Double = 0.0,
        timedAutoHide: Boolean = false
    ) {
        this.type = type
        this.floatValue = floatVal
        this.intValue = intVal
        this.seekTargetSec = seekTarget
        this.seekDeltaSec = seekDelta
        if (timedAutoHide) eventTick = SystemClock.elapsedRealtime()
    }

    fun showBadge(text: String) {
        this.type = GestureHudType.DECODER
        this.badgeText = text
        this.eventTick = SystemClock.elapsedRealtime()
    }

    fun clear() {
        this.type = GestureHudType.NONE
    }
}

@Composable
internal fun LongPress2xPill(
    visible: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SurfaceCarbon)
                .border(1.5.dp, accentColor, RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.FastForward,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "2.0x  SPEED BOOST",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun UnlockScreenPill(
    visible: Boolean,
    accentColor: Color,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(50))
                .background(SurfaceCarbon)
                .border(1.2.dp, accentColor, RoundedCornerShape(50))
                .clickable(onClick = onUnlock)
                .padding(horizontal = 14.dp)
                .testTag("unlock_screen_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = "Unlock",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Unlock",
                style = MaterialTheme.typography.labelLarge,
                color = InkPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Minimalist cardless vertical strip indicator for brightness (right side) & volume (left side).
 * Fills bottom-to-top with zero background box/card so it stays unobtrusive and collision-free.
 */
@Composable
internal fun VerticalGestureStrip(
    isBrightness: Boolean,
    fraction: Float,
    percentValue: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isBoosted = !isBrightness && percentValue > 100
    val activeColor = if (isBoosted) SignalCoral else accentColor
    val trackBg = remember { Color.White.copy(alpha = 0.28f) }
    val trackEdge = remember { Color.Black.copy(alpha = 0.35f) }
    val textShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.85f),
            offset = Offset(0f, 1.5f),
            blurRadius = 6f
        )
    }
    val clamped = fraction.coerceIn(0f, 1f)
    val icon = when {
        isBrightness && percentValue < 35 -> Icons.Rounded.BrightnessLow
        isBrightness -> Icons.Rounded.BrightnessHigh
        percentValue <= 0 -> Icons.AutoMirrored.Rounded.VolumeOff
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    Column(
        modifier = modifier.testTag(if (isBrightness) "brightness_strip" else "volume_strip"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$percentValue%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                shadow = textShadow
            ),
            color = if (isBoosted) SignalCoral else Color.White,
            maxLines = 1,
            softWrap = false
        )

        Canvas(
            modifier = Modifier
                .width(7.dp)
                .height(116.dp)
        ) {
            val stripWidth = 5.dp.toPx()
            val left = (size.width - stripWidth) / 2f
            val corner = CornerRadius(stripWidth / 2f, stripWidth / 2f)

            // Subtle dark outline so the strip reads clearly on pure white frames without a card
            drawRoundRect(
                color = trackEdge,
                topLeft = Offset(left - 0.75.dp.toPx(), -0.75.dp.toPx()),
                size = Size(stripWidth + 1.5.dp.toPx(), size.height + 1.5.dp.toPx()),
                cornerRadius = corner
            )

            // Unfilled vertical track
            drawRoundRect(
                color = trackBg,
                topLeft = Offset(left, 0f),
                size = Size(stripWidth, size.height),
                cornerRadius = corner
            )

            // Filled level growing upward from bottom
            val fillHeight = (size.height * clamped).coerceIn(0f, size.height)
            if (fillHeight > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(left, size.height - fillHeight),
                    size = Size(stripWidth, fillHeight),
                    cornerRadius = corner
                )
            }
        }

        Icon(
            imageVector = icon,
            contentDescription = if (isBrightness) "Brightness" else "Volume",
            tint = if (isBoosted) SignalCoral else activeColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun CenterGestureHud(
    hudType: GestureHudType,
    intValue: Int,
    seekTargetSec: Double,
    seekDeltaSec: Double,
    badgeText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(SurfaceCarbon)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        when (hudType) {
            GestureHudType.SEEK -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatDurationSeconds(seekTargetSec),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = InkPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatSignedDeltaSeconds(seekDeltaSec),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            GestureHudType.DOUBLE_TAP_REW -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
                    Text(
                        text = "-${intValue}s",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = InkPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            GestureHudType.DOUBLE_TAP_FWD -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "+${intValue}s",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = InkPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(Icons.Rounded.FastForward, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
                }
            }
            GestureHudType.ZOOM -> {
                Text(
                    text = "ZOOM $intValue%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            GestureHudType.DECODER -> {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            else -> Unit
        }
    }
}

/**
 * Single-Canvas GPU-drawn unified progress bar:
 * Thin track + accent active fill + circular dot filled with accent and crisp white stroke.
 */
@Composable
internal fun KinoXDotSeekBar(
    progress: Float,
    enabled: Boolean,
    accentColor: Color,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnScrubFinished by rememberUpdatedState(onScrubFinished)
    val displayedProgress = (if (isDragging) dragFraction else progress).coerceIn(0f, 1f)
    val trackBgColor = remember { Color.White.copy(alpha = 0.24f) }

    Canvas(
        modifier = modifier
            .height(34.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    latestOnScrub(frac)
                    latestOnScrubFinished(frac)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFraction = frac
                        latestOnScrub(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        dragFraction = frac
                        latestOnScrub(frac)
                    },
                    onDragEnd = {
                        isDragging = false
                        latestOnScrubFinished(dragFraction)
                    },
                    onDragCancel = {
                        isDragging = false
                        latestOnScrubFinished(dragFraction)
                    }
                )
            }
    ) {
        val trackHeight = 3.dp.toPx()
        val trackTop = (size.height - trackHeight) / 2f
        val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        val dotRadius = (if (isDragging) 8.dp else 6.5.dp).toPx()
        val strokePx = 1.8.dp.toPx()
        val usableWidth = (size.width - dotRadius * 2f - strokePx).coerceAtLeast(0f)
        val cx = dotRadius + strokePx / 2f + usableWidth * displayedProgress
        val cy = size.height / 2f

        // Thin inactive track
        drawRoundRect(
            color = trackBgColor,
            topLeft = Offset(0f, trackTop),
            size = Size(size.width, trackHeight),
            cornerRadius = corner
        )

        // Thin active fill
        if (cx > 0f) {
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(0f, trackTop),
                size = Size(cx.coerceAtMost(size.width), trackHeight),
                cornerRadius = corner
            )
        }

        // Accent-filled circular dot with crisp white stroke border
        val center = Offset(cx, cy)
        drawCircle(color = accentColor, radius = dotRadius, center = center)
        drawCircle(
            color = Color.White,
            radius = dotRadius,
            center = center,
            style = Stroke(width = strokePx)
        )
    }
}

/**
 * Reusable thin slider matching KinoXDotSeekBar for Speed, Audio Boost, and Subtitle sheets.
 */
@Composable
internal fun KinoXThinSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val progress = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    KinoXDotSeekBar(
        progress = progress,
        enabled = true,
        accentColor = accentColor,
        onScrub = { frac ->
            onValueChange(valueRange.start + frac * span)
        },
        onScrubFinished = { frac ->
            onValueChange(valueRange.start + frac * span)
        },
        modifier = modifier
    )
}
