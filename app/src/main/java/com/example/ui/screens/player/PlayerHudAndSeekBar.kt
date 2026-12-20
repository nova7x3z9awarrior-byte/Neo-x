package com.example.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.unit.sp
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
    private var lastDoubleTapTimeMs: Long = 0L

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

    fun accumulateDoubleTap(isForward: Boolean, stepSeconds: Int) {
        val now = SystemClock.elapsedRealtime()
        val targetType = if (isForward) GestureHudType.DOUBLE_TAP_FWD else GestureHudType.DOUBLE_TAP_REW
        val isContinuing = (this.type == targetType) && (now - lastDoubleTapTimeMs) < 950L
        this.type = targetType
        this.intValue = if (isContinuing) this.intValue + stepSeconds else stepSeconds
        this.lastDoubleTapTimeMs = now
        this.eventTick = now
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
    speed: Float = 2.0f,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val speedStr = remember(speed) { String.format(java.util.Locale.US, "%.2gx", speed) }
    Row(
        modifier = modifier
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
            text = "$speedStr  SPEED BOOST",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = accentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UnlockScreenPill(
    visible: Boolean,
    isKidsLock: Boolean,
    accentColor: Color,
    onUnlock: () -> Unit,
    onKidsLockHint: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(SurfaceCarbon)
            .border(1.2.dp, if (isKidsLock) SignalCoral else accentColor, CircleShape)
            .combinedClickable(
                onClick = {
                    if (isKidsLock) onKidsLockHint() else onUnlock()
                },
                onLongClick = onUnlock
            )
            .testTag("unlock_screen_button"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.LockOpen,
            contentDescription = if (isKidsLock) "Long-press to unlock Kids Lock" else "Unlock screen",
            tint = if (isKidsLock) SignalCoral else accentColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Compact top-center pill shown just below the Title row for Brightness & Volume adjustments.
 * Replaces the old side vertical bars per user request.
 */
@Composable
internal fun TopVolumeBrightnessPill(
    isBrightness: Boolean,
    percentValue: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isBoosted = !isBrightness && percentValue > 100
    val activeColor = if (isBoosted) SignalCoral else accentColor
    val icon = when {
        isBrightness && percentValue < 35 -> Icons.Rounded.BrightnessLow
        isBrightness -> Icons.Rounded.BrightnessHigh
        percentValue <= 0 -> Icons.AutoMirrored.Rounded.VolumeOff
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SurfaceCarbon.copy(alpha = 0.92f))
            .border(1.dp, SurfaceBorder, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .testTag(if (isBrightness) "top_brightness_pill" else "top_volume_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (isBrightness) "Brightness" else "Volume",
            tint = activeColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "$percentValue%",
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (isBoosted) SignalCoral else InkPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun AbLoopTopBadge(
    abA: Double?,
    abB: Double?,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (abA == null) return
    val text = if (abB == null) {
        "A ${formatDurationSeconds(abA)} → …"
    } else {
        "A–B ${formatDurationSeconds(abA)}–${formatDurationSeconds(abB)}"
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SurfaceCarbon.copy(alpha = 0.9f))
            .border(1.dp, accentColor, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun DoubleTapSidePill(
    isForward: Boolean,
    seconds: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SurfaceCarbon.copy(alpha = 0.9f))
            .border(1.dp, SurfaceBorder, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (!isForward) {
            Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
            Text(
                text = "-${seconds}s",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = InkPrimary,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Text(
                text = "+${seconds}s",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = InkPrimary,
                maxLines = 1,
                softWrap = false
            )
            Icon(Icons.Rounded.FastForward, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Floating 3-part "Start Over" pill:
 * 1) Start over from MM:SS  |  2) Gear icon (Resume Mode Sheet)  |  3) Close X
 */
@Composable
internal fun StartOverFloatingPill(
    visible: Boolean,
    savedTimeLabel: String,
    accentColor: Color,
    onStartOver: () -> Unit,
    onOpenResumeSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(SurfaceCarbon.copy(alpha = 0.95f))
            .border(1.dp, SurfaceBorder, RoundedCornerShape(50)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onStartOver)
                .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
                .testTag("start_over_main_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Start over",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = savedTimeLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(20.dp)
                .background(SurfaceBorder)
        )
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 40.dp)
                .clickable(onClick = onOpenResumeSettings)
                .testTag("start_over_settings_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Resume mode settings",
                tint = InkPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(20.dp)
                .background(SurfaceBorder)
        )
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 40.dp)
                .clickable(onClick = onDismiss)
                .testTag("start_over_dismiss_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = InkPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun CenterGestureHud(
    hudType: GestureHudType,
    intValue: Int,
    seekTargetSec: Double,
    seekDeltaSec: Double,
    durationSec: Double = 0.0,
    badgeText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (hudType == GestureHudType.SEEK) {
        val textShadow = remember {
            Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(0f, 2f),
                blurRadius = 10f
            )
        }
        val targetText = formatDurationSeconds(seekTargetSec)
        val timeLine = if (durationSec > 0.0) {
            "$targetText / ${formatDurationSeconds(durationSec)}"
        } else {
            targetText
        }
        Column(
            modifier = modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "[${formatSignedDeltaSeconds(seekDeltaSec)}]",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    shadow = textShadow
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = timeLine,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    shadow = textShadow
                ),
                color = Color.White.copy(alpha = 0.84f),
                maxLines = 1,
                softWrap = false
            )
        }
        return
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(SurfaceCarbon)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        when (hudType) {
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
    val trackBgColor = remember { Color.White.copy(alpha = 0.28f) }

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
        val trackHeight = (if (isDragging) 5.5.dp else 4.dp).toPx()
        val trackTop = (size.height - trackHeight) / 2f
        val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        val borderPx = 3.dp.toPx()
        val outerRadius = (if (isDragging) 9.dp else 8.dp).toPx()
        val innerRadius = (outerRadius - borderPx / 2f).coerceAtLeast(2f)
        val usableWidth = (size.width - outerRadius * 2f).coerceAtLeast(0f)
        val cx = outerRadius + usableWidth * displayedProgress
        val cy = size.height / 2f

        // Inactive track: rgba(255, 255, 255, 0.28)
        drawRoundRect(
            color = trackBgColor,
            topLeft = Offset(0f, trackTop),
            size = Size(size.width, trackHeight),
            cornerRadius = corner
        )

        // Active fill
        if (cx > 0f) {
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(0f, trackTop),
                size = Size(cx.coerceAtMost(size.width), trackHeight),
                cornerRadius = corner
            )
        }

        // Thumb with soft contrast halo + ring
        val center = Offset(cx, cy)
        drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = outerRadius + 1.5.dp.toPx(), center = center)
        drawCircle(color = Color.White, radius = innerRadius, center = center)
        drawCircle(
            color = accentColor,
            radius = innerRadius,
            center = center,
            style = Stroke(width = borderPx)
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
