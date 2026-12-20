package com.example.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VideoEntity
import com.example.player.PlaybackUiState
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationSeconds
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Exact HTML Reference Video Player UI (ZERO animations, Queue removed):
 * - Scrims: top 36%, radial center, bottom 44%
 * - Top single header-row: Back chevron + HW pill + right-fading Title + Screenshot / Mute / Rotate
 * - Center controls: pure white Prev / Play-Pause (NO orange circle box) / Next
 * - Bottom Row 1 (above-bar-row): Lock (left, stays anchored when locked) + 7 tool icons (right)
 * - Bottom Row 2 (bottom-progress-area): inline current time + 4dp/#FF4518/16dp-white-thumb SeekBar + remaining time
 * - Respects display cutout & ignoring-visibility status/navigation bars on all edges (safe in landscape 3-button nav).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun PlayerOsdOverlay(
    visible: Boolean,
    isLocked: Boolean,
    isKidsLock: Boolean,
    showUnlockButton: Boolean,
    video: VideoEntity,
    playbackState: PlaybackUiState,
    positionSecFlow: StateFlow<Double>,
    accentColor: Color,
    nightMode: Boolean,
    sleepTimerMinutes: Int?,
    videoScale: Float,
    showRemainingTime: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onBottomHeightChanged: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenSheet: (ActivePlayerSheet) -> Unit,
    onScreenshot: () -> Unit,
    onToggleMute: () -> Unit,
    onRotate: () -> Unit,
    onToggleNightMode: () -> Unit,
    onEnterPip: () -> Unit,
    onResetZoom: () -> Unit,
    onToggleRemainingTime: () -> Unit,
    onSeekPreview: (Double) -> Unit,
    onSeekCommit: (Double) -> Unit,
    onLockScreen: (kidsLock: Boolean) -> Unit,
    onUnlockScreen: () -> Unit,
    onKidsLockHint: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleAspect: () -> Unit
) {
    val showMainControls = visible && !isLocked
    val showLockButton = showMainControls || (isLocked && showUnlockButton)
    if (!showMainControls && !showLockButton) return

    val topScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.78f),
            0.55f to Color.Black.copy(alpha = 0.34f),
            1.0f to Color.Transparent
        )
    }
    val bottomScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.44f to Color.Black.copy(alpha = 0.42f),
            1.0f to Color.Black.copy(alpha = 0.88f)
        )
    }
    val centerRadialScrim = remember {
        Brush.radialGradient(
            0.0f to Color.Black.copy(alpha = 0.32f),
            1.0f to Color.Transparent
        )
    }
    val titleFadeMask = remember {
        Brush.horizontalGradient(
            0.0f to Color.Black,
            0.80f to Color.Black,
            1.0f to Color.Transparent
        )
    }

    val statusBars = WindowInsets.statusBarsIgnoringVisibility
    val navBars = WindowInsets.navigationBarsIgnoringVisibility
    val cutout = WindowInsets.displayCutout
    // Union navBars Horizontal so landscape 3-button Android nav bar never overlaps buttons
    val topBarInsets = remember(statusBars, navBars, cutout) {
        statusBars.union(navBars).union(cutout)
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    }
    val bottomBarInsets = remember(navBars, cutout) {
        navBars.union(cutout)
            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    }

    val hasActiveSubtitle = remember(playbackState.tracks) {
        playbackState.tracks.any { it.type == "sub" && it.isSelected }
    }
    val speedChanged = abs(playbackState.speed - 1.0f) > 0.02f
    val speedChipText = remember(playbackState.speed) {
        val formatted = if (playbackState.speed % 1f == 0f) {
            playbackState.speed.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", playbackState.speed).trimEnd('0').trimEnd('.')
        }
        "${formatted}x"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth >= maxHeight
        val hPadding = if (isLandscape) 22.dp else 14.dp
        val bottomPadding = if (isLandscape) 14.dp else 16.dp
        val topPadding = if (isLandscape) 12.dp else 10.dp
        val centerGap = if (isLandscape) 56.dp else 32.dp
        val iconClusterGap = if (isLandscape) 8.dp else 2.dp

        if (showMainControls) {
            // Contrast Scrims matching HTML reference
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.36f)
                    .background(topScrim)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(centerRadialScrim)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.44f)
                    .background(bottomScrim)
            )

            // --- TOP BAR (Single Header Row) ---
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(topBarInsets)
                    .padding(start = hPadding - 6.dp, end = hPadding, top = topPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("player_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = InkPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // HW Badge Pill synced to active theme accentColor
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { onOpenSheet(ActivePlayerSheet.DECODER) }
                        .padding(vertical = 4.dp)
                        .testTag("decoder_pill_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(accentColor.copy(alpha = 0.22f))
                            .border(1.dp, accentColor.copy(alpha = 0.50f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = playbackState.decoderMode.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 0.4.sp
                            ),
                            color = accentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Single-line Video Title with smooth right fade mask
                val fullTitle = if (sleepTimerMinutes != null) {
                    "${video.title} · ${sleepTimerMinutes}m"
                } else {
                    video.title
                }
                Text(
                    text = fullTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = if (isLandscape) 15.sp else 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = InkPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(brush = titleFadeMask, blendMode = BlendMode.DstIn)
                        }
                )

                // Right Action Cluster: Screenshot, Mute/Unmute, Rotate
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(iconClusterGap)
                ) {
                    IconButton(
                        onClick = onScreenshot,
                        modifier = Modifier.testTag("player_screenshot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = "Take screenshot",
                            tint = InkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("player_mute_button")
                    ) {
                        Icon(
                            imageVector = if (playbackState.isMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = if (playbackState.isMuted) "Unmute" else "Mute",
                            tint = if (playbackState.isMuted) accentColor else InkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onRotate,
                        modifier = Modifier.testTag("rotate_screen_button")
                    ) {
                        ModernRotateIcon(tint = InkPrimary)
                    }
                }
            }

            // Reset Zoom Pill
            if (abs(videoScale - 1f) > 0.05f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(topBarInsets)
                        .padding(top = 62.dp, end = hPadding)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor)
                        .clickable(onClick = onResetZoom)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${(videoScale * 100f).roundToInt()}% · Reset",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = onAccentColor(accentColor),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // --- CENTER PLAYBACK CONTROLS (Pure white, NO orange circle box!) ---
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(centerGap)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .clickable(enabled = hasPrevious, onClick = onPrevious)
                        .testTag("previous_video_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous video",
                        tint = if (hasPrevious) InkPrimary else InkPrimary.copy(alpha = 0.35f),
                        modifier = Modifier.size(34.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playbackState.isPaused) {
                            Icons.Rounded.PlayArrow
                        } else {
                            Icons.Rounded.Pause
                        },
                        contentDescription = if (playbackState.isPaused) "Play" else "Pause",
                        tint = InkPrimary,
                        modifier = Modifier.size(58.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .clickable(enabled = hasNext, onClick = onNext)
                        .testTag("next_video_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next video",
                        tint = if (hasNext) InkPrimary else InkPrimary.copy(alpha = 0.35f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        // --- BOTTOM REGION ---
        // Row 1: Lock (left — stays anchored in place when locked!) + 7 Tool Icons (right)
        // Row 2: Progress bar strictly at bottom with inline edge timestamps
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { if (showMainControls) onBottomHeightChanged(it.height) }
                .windowInsetsPadding(bottomBarInsets)
                .padding(start = hPadding, end = hPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Lock / Unlock button stays anchored in exact same position when locked
                val lockBg = if (isLocked) Color.Black.copy(alpha = 0.55f) else Color.Transparent
                val lockBorder = when {
                    isLocked && isKidsLock -> accentColor
                    isLocked -> Color.White.copy(alpha = 0.25f)
                    else -> Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(lockBg)
                        .border(width = if (isLocked) 1.dp else 0.dp, color = lockBorder, shape = CircleShape)
                        .combinedClickable(
                            onClick = {
                                if (isLocked) {
                                    if (isKidsLock) onKidsLockHint() else onUnlockScreen()
                                } else {
                                    onLockScreen(false)
                                }
                            },
                            onLongClick = {
                                if (isLocked) onUnlockScreen() else onLockScreen(true)
                            }
                        )
                        .testTag(if (isLocked) "unlock_screen_button" else "lock_screen_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Outlined.Lock,
                        contentDescription = if (isLocked) {
                            if (isKidsLock) "Long-press to unlock Kids Lock" else "Unlock screen"
                        } else {
                            "Lock screen (long-press for Kids Lock)"
                        },
                        tint = if (isLocked && isKidsLock) accentColor else InkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (showMainControls) {
                    // 7 tool icons matching HTML reference order with tighter spacing & >=48dp touch targets
                    val toolsRowModifier = if (isLandscape) {
                        Modifier
                    } else {
                        Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                    }
                    Row(
                        modifier = toolsRowModifier,
                        horizontalArrangement = Arrangement.spacedBy(
                            space = if (isLandscape) (-4).dp else (-8).dp,
                            alignment = Alignment.End
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onOpenSheet(ActivePlayerSheet.AUDIO) },
                            modifier = Modifier.testTag("audio_track_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Audio track",
                                tint = InkPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { onOpenSheet(ActivePlayerSheet.SUBTITLES) },
                            modifier = Modifier.testTag("subtitle_track_button")
                        ) {
                            Icon(
                                imageVector = if (hasActiveSubtitle) {
                                    Icons.Rounded.ClosedCaption
                                } else {
                                    Icons.Outlined.ClosedCaption
                                },
                                contentDescription = "Subtitles (CC)",
                                tint = if (hasActiveSubtitle) accentColor else InkPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleNightMode,
                            modifier = Modifier.testTag("night_mode_button")
                        ) {
                            Icon(
                                imageVector = if (nightMode) {
                                    Icons.Rounded.Headphones
                                } else {
                                    Icons.Outlined.Headphones
                                },
                                contentDescription = "Night mode",
                                tint = if (nightMode) accentColor else InkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onEnterPip,
                            modifier = Modifier.testTag("pip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Picture-in-Picture",
                                tint = InkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        // Playback Speed with compact accent pill chip when != 1.0x
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = { onOpenSheet(ActivePlayerSheet.SPEED) },
                                modifier = Modifier.testTag("speed_pill_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = "Playback speed",
                                    tint = if (speedChanged) accentColor else InkPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            if (speedChanged) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-2).dp, y = 4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accentColor)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = speedChipText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 9.sp
                                        ),
                                        color = onAccentColor(accentColor),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        // Playback Tools
                        IconButton(
                            onClick = { onOpenSheet(ActivePlayerSheet.TOOLS) },
                            modifier = Modifier.testTag("more_tools_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayCircleOutline,
                                contentDescription = "Playback tools",
                                tint = InkPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        // Aspect Ratio (tap cycles, long-press opens Aspect & Zoom sheet)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = onCycleAspect,
                                    onLongClick = { onOpenSheet(ActivePlayerSheet.ASPECT_ZOOM) }
                                )
                                .testTag("aspect_ratio_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            ModernAspectRatioIcon(tint = InkPrimary)
                        }
                    }
                }
            }

            if (showMainControls) {
                PlayerSeekbarWithTimestamps(
                    positionSecFlow = positionSecFlow,
                    durationSec = playbackState.durationSec.coerceAtLeast(0.0),
                    showRemainingTime = showRemainingTime,
                    onToggleRemainingTime = onToggleRemainingTime,
                    onSeekPreview = onSeekPreview,
                    onSeekCommit = onSeekCommit
                )
            } else {
                // Keep exact height placeholder so locked icon does not jump vertically
                Spacer(modifier = Modifier.height(34.dp))
            }
        }
    }
}

@Composable
private fun ModernRotateIcon(tint: Color) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 1.85.dp.toPx()

        // Inner rounded screen frame
        drawRoundRect(
            color = tint,
            topLeft = Offset(7.2f * sx, 6.2f * sy),
            size = Size(9.6f * sx, 11.6f * sy),
            cornerRadius = CornerRadius(2.2f * sx, 2.2f * sy),
            style = Stroke(width = stroke)
        )
        // Curved rotation arc at top-right
        drawArc(
            color = tint,
            startAngle = -75f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(2.5f * sx, 2.5f * sy),
            size = Size(19f * sx, 19f * sy),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        // Arrowhead
        val arrowTop = Path().apply {
            moveTo(18.5f * sx, 6.2f * sy)
            lineTo(20.6f * sx, 8.6f * sy)
            lineTo(21.5f * sx, 5.4f * sy)
        }
        drawPath(
            arrowTop,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Curved rotation arc at bottom-left
        drawArc(
            color = tint,
            startAngle = 105f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(2.5f * sx, 2.5f * sy),
            size = Size(19f * sx, 19f * sy),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        val arrowBottom = Path().apply {
            moveTo(5.5f * sx, 17.8f * sy)
            lineTo(3.4f * sx, 15.4f * sy)
            lineTo(2.5f * sx, 18.6f * sy)
        }
        drawPath(
            arrowBottom,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun ModernAspectRatioIcon(tint: Color) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 1.85.dp.toPx()

        // Rounded outer frame
        drawRoundRect(
            color = tint,
            topLeft = Offset(2.5f * sx, 4.5f * sy),
            size = Size(19f * sx, 15f * sy),
            cornerRadius = CornerRadius(3.2f * sx, 3.2f * sy),
            style = Stroke(width = stroke)
        )
        // Top-left inner expand L-bracket
        val tl = Path().apply {
            moveTo(6.2f * sx, 10.2f * sy)
            lineTo(6.2f * sx, 8.0f * sy)
            lineTo(8.8f * sx, 8.0f * sy)
        }
        drawPath(
            tl,
            color = tint,
            style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Bottom-right inner expand L-bracket
        val br = Path().apply {
            moveTo(17.8f * sx, 13.8f * sy)
            lineTo(17.8f * sx, 16.0f * sy)
            lineTo(15.2f * sx, 16.0f * sy)
        }
        drawPath(
            br,
            color = tint,
            style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Isolated leaf composable collecting positionSecFlow and owning drag state so seeking &
 * playback ticks NEVER recompose the top bar, center transport, gestures, or bottom sheets.
 */
@Composable
private fun PlayerSeekbarWithTimestamps(
    positionSecFlow: StateFlow<Double>,
    durationSec: Double,
    showRemainingTime: Boolean,
    onToggleRemainingTime: () -> Unit,
    onSeekPreview: (Double) -> Unit,
    onSeekCommit: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val livePosSec by positionSecFlow.collectAsStateWithLifecycle()
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubTargetSec by remember { mutableDoubleStateOf(0.0) }

    val shownPosSec = if (isScrubbing) {
        scrubTargetSec
    } else {
        livePosSec.coerceIn(0.0, maxOf(durationSec, 0.0))
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = formatDurationSeconds(shownPosSec),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color.White.copy(alpha = 0.94f),
            textAlign = TextAlign.Start,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .widthIn(min = 42.dp)
                .clickable(onClick = onToggleRemainingTime)
                .padding(vertical = 4.dp)
        )

        KinoXDotSeekBar(
            progress = if (durationSec > 0.0) (shownPosSec / durationSec).toFloat().coerceIn(0f, 1f) else 0f,
            enabled = durationSec > 0.0,
            accentColor = Color.White,
            onScrub = { frac ->
                val target = frac * durationSec
                isScrubbing = true
                scrubTargetSec = target
                onSeekPreview(target)
            },
            onScrubFinished = { frac ->
                val target = frac * durationSec
                isScrubbing = false
                onSeekCommit(target)
            },
            modifier = Modifier
                .weight(1f)
                .testTag("player_seek_bar")
        )

        Text(
            text = if (showRemainingTime && durationSec > 0.0) {
                "-${formatDurationSeconds((durationSec - shownPosSec).coerceAtLeast(0.0))}"
            } else {
                formatDurationSeconds(durationSec)
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color.White.copy(alpha = 0.94f),
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .widthIn(min = 48.dp)
                .clickable(onClick = onToggleRemainingTime)
                .padding(vertical = 4.dp)
        )
    }
}
