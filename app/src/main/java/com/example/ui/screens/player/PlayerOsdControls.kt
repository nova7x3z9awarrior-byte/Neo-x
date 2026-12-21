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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotationAlt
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VideoEntity
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import com.example.player.HudControlTransform
import com.example.player.PlaybackUiState
import com.example.player.PlayerHudLayout
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationSeconds
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive Video Player HUD Overlay:
 * - Scrims: top 36%, radial center, bottom 44%
 * - Top single header-row: Back chevron + theme-tinted HW pill + right-fading Title + Screenshot / Mute / Rotate
 * - Bottom Row 1 (above-bar-row): Right-aligned 6 tools (Audio, CC, Background Play, PiP, Speed, Playback Tools)
 * - Bottom Row 2 (bottom-progress-area): Full-width pure white SeekBar (no inline timestamps)
 * - Bottom Row 3 (below-bar-row): Elapsed time above Lock (left, stays anchored when locked) + white Prev / Play-Pause / Next (center) + Remaining time above Aspect Ratio (right)
 * - Respects display cutout & ignoring-visibility status/navigation bars on all edges.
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
    audioOnly: Boolean,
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
    onToggleAudioOnly: () -> Unit,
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
    onCycleAspect: () -> Unit,
    hudLayout: PlayerHudLayout = PlayerHudLayout.DEFAULT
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
        val isCompactWidth = maxWidth < 360.dp
        val hPadding = if (isLandscape) 18.dp else 12.dp
        val bottomPadding = if (isLandscape) 10.dp else 14.dp
        val topPadding = if (isLandscape) 10.dp else 8.dp
        val transportGap = if (isLandscape) 34.dp else 18.dp
        val iconClusterGap = if (isLandscape) 6.dp else 2.dp
        val edgeInsetHorizontal = if (isLandscape) 20.dp else 4.dp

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

            val density = LocalDensity.current
            fun Modifier.applyHudTransform(
                t: HudControlTransform,
                origin: TransformOrigin = TransformOrigin.Center
            ): Modifier = this.graphicsLayer {
                scaleX = t.scale
                scaleY = t.scale
                translationX = with(density) { t.offsetXDp.dp.toPx() }
                translationY = with(density) { t.offsetYDp.dp.toPx() }
                transformOrigin = origin
            }

            // --- TOP BAR (Single Header Row matching screenshot proportions) ---
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(topBarInsets)
                    .padding(start = hPadding - 4.dp, end = hPadding, top = topPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .applyHudTransform(hudLayout.topTitle, TransformOrigin(0f, 0.5f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = InkPrimary,
                        modifier = Modifier.size(23.dp)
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

                }

                // Right Action Cluster: Screenshot, Mute/Unmute, Rotate (independently customizable)
                Row(
                    modifier = Modifier.applyHudTransform(hudLayout.topActions, TransformOrigin(1f, 0.5f)),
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
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotationAlt,
                            contentDescription = "Rotate screen",
                            tint = InkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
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
        }

        // --- BOTTOM REGION ---
        // Row 1 (above-bar-row): 6 Playback tools (right)
        // Row 2 (bottom-progress-area): Full-width pure white seekbar (no inline timestamps)
        // Row 3 (below-bar-row): Elapsed above Lock (left) + Prev/Play-Pause/Next (center) + Remaining above Aspect Ratio (right)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { if (showMainControls) onBottomHeightChanged(it.height) }
                .windowInsetsPadding(bottomBarInsets)
                .padding(start = hPadding, end = hPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 4.dp)
        ) {
            if (showMainControls) {
                // Row 1: Tools right-aligned
                val toolsRowModifier = if (!isCompactWidth) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                }
                val toolDensity = LocalDensity.current
                val toolsTransform = hudLayout.toolRow
                Row(
                    modifier = toolsRowModifier
                        .padding(horizontal = edgeInsetHorizontal)
                        .graphicsLayer {
                            scaleX = toolsTransform.scale
                            scaleY = toolsTransform.scale
                            translationX = with(toolDensity) { toolsTransform.offsetXDp.dp.toPx() }
                            translationY = with(toolDensity) { toolsTransform.offsetYDp.dp.toPx() }
                            transformOrigin = TransformOrigin(1f, 0.5f)
                        },
                    horizontalArrangement = Arrangement.spacedBy(
                        space = if (isLandscape) 6.dp else 0.dp,
                        alignment = Alignment.End
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onOpenSheet(ActivePlayerSheet.AUDIO) },
                        modifier = Modifier.testTag("audio_track_button")
                    ) {
                        ModernAudioTrackIcon(tint = InkPrimary)
                    }
                    IconButton(
                        onClick = { onOpenSheet(ActivePlayerSheet.SUBTITLES) },
                        modifier = Modifier.testTag("subtitle_track_button")
                    ) {
                        ModernCcBadgeIcon(
                            active = hasActiveSubtitle,
                            tint = if (hasActiveSubtitle) accentColor else InkPrimary
                        )
                    }
                    IconButton(
                        onClick = onToggleAudioOnly,
                        modifier = Modifier.testTag("background_play_button")
                    ) {
                        Icon(
                            imageVector = if (audioOnly) {
                                Icons.Rounded.Headphones
                            } else {
                                Icons.Outlined.Headphones
                            },
                            contentDescription = if (audioOnly) "Background play on" else "Background play",
                            tint = if (audioOnly) accentColor else InkPrimary,
                            modifier = Modifier.size(22.dp)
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
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    // Playback Speed with compact accent pill chip when != 1.0x
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = { onOpenSheet(ActivePlayerSheet.SPEED) },
                            modifier = Modifier
                                .semantics { contentDescription = "Playback speed" }
                                .testTag("speed_pill_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = "Playback speed",
                                tint = if (speedChanged) accentColor else InkPrimary,
                                modifier = Modifier.size(23.dp)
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
                    // Playback Tools (play-circle with small gear badge matching screenshot)
                    IconButton(
                        onClick = { onOpenSheet(ActivePlayerSheet.TOOLS) },
                        modifier = Modifier
                            .semantics { contentDescription = "Playback tools" }
                            .testTag("more_tools_button")
                    ) {
                        ModernPlaybackToolsIcon(tint = InkPrimary)
                    }
                }
            } else {
                // Reserve height of Row 1 + Row 2 so Lock button stays anchored vertically when locked
                Spacer(modifier = Modifier.height(if (isLandscape) 86.dp else 82.dp))
            }

            // Row 2 + Row 3 isolated so playback ticks never recompose the top bar or sheets
            PlayerSeekAndTransportSection(
                showMainControls = showMainControls,
                isLocked = isLocked,
                isKidsLock = isKidsLock,
                playbackState = playbackState,
                positionSecFlow = positionSecFlow,
                accentColor = accentColor,
                showRemainingTime = showRemainingTime,
                hasPrevious = hasPrevious,
                hasNext = hasNext,
                edgeInsetHorizontal = edgeInsetHorizontal,
                transportGap = transportGap,
                isLandscape = isLandscape,
                hudLayout = hudLayout,
                onToggleRemainingTime = onToggleRemainingTime,
                onSeekPreview = onSeekPreview,
                onSeekCommit = onSeekCommit,
                onLockScreen = onLockScreen,
                onUnlockScreen = onUnlockScreen,
                onKidsLockHint = onKidsLockHint,
                onPrevious = onPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onNext = onNext,
                onCycleAspect = onCycleAspect,
                onOpenAspectSheet = { onOpenSheet(ActivePlayerSheet.ASPECT_ZOOM) }
            )
        }
    }
}

@Composable
private fun ModernRotateIcon(tint: Color) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val strokePx = 1.9f * sx
        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Top-right rotation arc (12, 3.4) -> (20.6, 12)
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(3.4f * sx, 3.4f * sy),
            size = Size(17.2f * sx, 17.2f * sy),
            style = strokeStyle
        )
        val topArrow = Path().apply {
            moveTo(18.2f * sx, 9.6f * sy)
            lineTo(20.6f * sx, 12.0f * sy)
            lineTo(22.6f * sx, 9.6f * sy)
        }
        drawPath(topArrow, color = tint, style = strokeStyle)

        // Bottom-left rotation arc (12, 20.6) -> (3.4, 12)
        drawArc(
            color = tint,
            startAngle = 90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(3.4f * sx, 3.4f * sy),
            size = Size(17.2f * sx, 17.2f * sy),
            style = strokeStyle
        )
        val bottomArrow = Path().apply {
            moveTo(1.4f * sx, 14.4f * sy)
            lineTo(3.4f * sx, 12.0f * sy)
            lineTo(5.8f * sx, 14.4f * sy)
        }
        drawPath(bottomArrow, color = tint, style = strokeStyle)

        // Tilted rounded screen silhouette (-45 deg)
        rotate(degrees = -45f, pivot = Offset(12f * sx, 12f * sy)) {
            drawRoundRect(
                color = tint.copy(alpha = 0.22f),
                topLeft = Offset(9f * sx, 6.5f * sy),
                size = Size(6f * sx, 11f * sy),
                cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy)
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(9f * sx, 6.5f * sy),
                size = Size(6f * sx, 11f * sy),
                cornerRadius = CornerRadius(1.5f * sx, 1.5f * sy),
                style = strokeStyle
            )
        }
    }
}

@Composable
private fun ModernAudioTrackIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val strokePx = 1.9f * sx
        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Subtle stacked equalizer/bars accent behind music note (matching screenshot)
        drawLine(tint, Offset(4.5f * sx, 8.5f * sy), Offset(9.5f * sx, 8.5f * sy), strokeWidth = 1.6f * sx, cap = StrokeCap.Round)
        drawLine(tint, Offset(4.5f * sx, 12.2f * sy), Offset(8.5f * sx, 12.2f * sy), strokeWidth = 1.6f * sx, cap = StrokeCap.Round)
        drawLine(tint, Offset(4.5f * sx, 15.9f * sy), Offset(7.5f * sx, 15.9f * sy), strokeWidth = 1.6f * sx, cap = StrokeCap.Round)

        // Music note stem & flag
        val notePath = Path().apply {
            moveTo(14.0f * sx, 16.8f * sy)
            lineTo(14.0f * sx, 5.2f * sy)
            lineTo(19.6f * sx, 6.8f * sy)
            lineTo(19.6f * sx, 9.6f * sy)
            lineTo(14.0f * sx, 8.2f * sy)
        }
        drawPath(notePath, color = tint, style = strokeStyle)
        // Note head
        drawCircle(color = tint, radius = 2.6f * sx, center = Offset(11.8f * sx, 17.2f * sy))
    }
}

@Composable
private fun ModernCcBadgeIcon(active: Boolean, tint: Color) {
    Box(
        modifier = Modifier
            .size(width = 23.dp, height = 18.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) tint.copy(alpha = 0.22f) else Color.Transparent)
            .border(1.75.dp, tint, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "CC",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
                lineHeight = 9.sp
            ),
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ModernSpeedIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val strokePx = 1.95f * sx
        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Speedometer gauge arch matching screenshot (210-degree wide arc)
        drawArc(
            color = tint,
            startAngle = 155f,
            sweepAngle = 230f,
            useCenter = false,
            topLeft = Offset(2.6f * sx, 4.0f * sy),
            size = Size(18.8f * sx, 18.8f * sy),
            style = strokeStyle
        )
        // Center pivot dot
        drawCircle(
            color = tint,
            radius = 2.0f * sx,
            center = Offset(12f * sx, 14.5f * sy)
        )
        // Needle pointing upper-right
        drawLine(
            color = tint,
            start = Offset(12f * sx, 14.5f * sy),
            end = Offset(16.6f * sx, 9.6f * sy),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        // Subtle inner dial ticks
        drawLine(tint.copy(alpha = 0.65f), Offset(6.8f * sx, 13.8f * sy), Offset(5.4f * sx, 13.8f * sy), strokeWidth = 1.4f * sx, cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.65f), Offset(12f * sx, 8.2f * sy), Offset(12f * sx, 6.8f * sy), strokeWidth = 1.4f * sx, cap = StrokeCap.Round)
    }
}

@Composable
private fun ModernPlaybackToolsIcon(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val strokePx = 1.85f * sx
        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Outer play circle with gap at bottom-right for mini gear badge (matching screenshot)
        drawArc(
            color = tint,
            startAngle = 108f,
            sweepAngle = 248f,
            useCenter = false,
            topLeft = Offset(2.6f * sx, 2.6f * sy),
            size = Size(17.6f * sx, 17.6f * sy),
            style = strokeStyle
        )
        // Play triangle inside circle
        val playPath = Path().apply {
            moveTo(9.4f * sx, 7.8f * sy)
            lineTo(15.2f * sx, 11.4f * sy)
            lineTo(9.4f * sx, 15.0f * sy)
            close()
        }
        drawPath(playPath, color = tint, style = androidx.compose.ui.graphics.drawscope.Fill)

        // Mini gear badge at bottom-right (17.5, 17.5)
        val gx = 17.6f * sx
        val gy = 17.6f * sy
        drawCircle(color = tint, radius = 2.8f * sx, center = Offset(gx, gy), style = Stroke(width = 1.55f * sx))
        drawCircle(color = tint, radius = 1.0f * sx, center = Offset(gx, gy))
        for (i in 0 until 6) {
            val angle = Math.toRadians(i * 60.0)
            val cos = kotlin.math.cos(angle).toFloat()
            val sin = kotlin.math.sin(angle).toFloat()
            drawLine(
                color = tint,
                start = Offset(gx + 2.8f * cos * sx, gy + 2.8f * sin * sy),
                end = Offset(gx + 4.3f * cos * sx, gy + 4.3f * sin * sy),
                strokeWidth = 1.45f * sx,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun ModernAspectRatioIcon(tint: Color) {
    Canvas(modifier = Modifier.size(21.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val strokePx = 2.05f * sx
        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Top-left corner bracket
        val tl = Path().apply {
            moveTo(4f * sx, 9f * sy)
            lineTo(4f * sx, 5f * sy)
            quadraticTo(4f * sx, 4f * sy, 5f * sx, 4f * sy)
            lineTo(9f * sx, 4f * sy)
        }
        drawPath(tl, color = tint, style = strokeStyle)

        // Top-right corner bracket
        val tr = Path().apply {
            moveTo(20f * sx, 9f * sy)
            lineTo(20f * sx, 5f * sy)
            quadraticTo(20f * sx, 4f * sy, 19f * sx, 4f * sy)
            lineTo(15f * sx, 4f * sy)
        }
        drawPath(tr, color = tint, style = strokeStyle)

        // Bottom-left corner bracket
        val bl = Path().apply {
            moveTo(4f * sx, 15f * sy)
            lineTo(4f * sx, 19f * sy)
            quadraticTo(4f * sx, 20f * sy, 5f * sx, 20f * sy)
            lineTo(9f * sx, 20f * sy)
        }
        drawPath(bl, color = tint, style = strokeStyle)

        // Bottom-right corner bracket
        val br = Path().apply {
            moveTo(20f * sx, 15f * sy)
            lineTo(20f * sx, 19f * sy)
            quadraticTo(20f * sx, 20f * sy, 19f * sx, 20f * sy)
            lineTo(15f * sx, 20f * sy)
        }
        drawPath(br, color = tint, style = strokeStyle)

        // Inner screen fill rectangle
        drawRoundRect(
            color = tint.copy(alpha = 0.28f),
            topLeft = Offset(8.5f * sx, 9f * sy),
            size = Size(7f * sx, 6f * sy),
            cornerRadius = CornerRadius(1.1f * sx, 1.1f * sy)
        )
    }
}

/**
 * Isolated leaf composable collecting positionSecFlow and owning drag state so seeking &
 * playback ticks NEVER recompose the top bar, scrims, gestures, or bottom sheets.
 * Layout matches Interactive Landscape Video Player UI (2) HTML exactly:
 * - Row 2: Full-width pure white seekbar (NO inline timestamps)
 * - Row 3: Elapsed time above Lock (left) + Prev / Play-Pause / Next (center) + Remaining time above Aspect Ratio (right)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerSeekAndTransportSection(
    showMainControls: Boolean,
    isLocked: Boolean,
    isKidsLock: Boolean,
    playbackState: PlaybackUiState,
    positionSecFlow: StateFlow<Double>,
    accentColor: Color,
    showRemainingTime: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    edgeInsetHorizontal: androidx.compose.ui.unit.Dp,
    transportGap: androidx.compose.ui.unit.Dp,
    isLandscape: Boolean,
    hudLayout: PlayerHudLayout = PlayerHudLayout.DEFAULT,
    onToggleRemainingTime: () -> Unit,
    onSeekPreview: (Double) -> Unit,
    onSeekCommit: (Double) -> Unit,
    onLockScreen: (kidsLock: Boolean) -> Unit,
    onUnlockScreen: () -> Unit,
    onKidsLockHint: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleAspect: () -> Unit,
    onOpenAspectSheet: () -> Unit
) {
    val livePosSec by positionSecFlow.collectAsStateWithLifecycle()
    val durationSec = playbackState.durationSec.coerceAtLeast(0.0)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubTargetSec by remember { mutableDoubleStateOf(0.0) }

    val shownPosSec = if (isScrubbing) {
        scrubTargetSec
    } else {
        livePosSec.coerceIn(0.0, maxOf(durationSec, 0.0))
    }

    val density = LocalDensity.current
    val progressT = hudLayout.progressBar
    val lockT = hudLayout.lock
    val transportT = hudLayout.transport
    val aspectT = hudLayout.aspect

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 2.dp else 2.dp)
    ) {
        // Row 2: Full-width pure white seekbar (width/scale/offset customizable)
        if (showMainControls) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = edgeInsetHorizontal),
                contentAlignment = Alignment.Center
            ) {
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
                        .fillMaxWidth(progressT.widthFactor.coerceIn(0.50f, 1.00f))
                        .graphicsLayer {
                            scaleY = progressT.scale
                            translationX = with(density) { progressT.offsetXDp.dp.toPx() }
                            translationY = with(density) { progressT.offsetYDp.dp.toPx() }
                        }
                        .testTag("player_seek_bar")
                )
            }
        }

        // Row 3 (below-bar-row): Elapsed above Lock (left) + Prev/Play-Pause/Next (center) + Remaining above Aspect Ratio (right)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = edgeInsetHorizontal)
        ) {
            // Left column: Elapsed time above Lock button
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .widthIn(min = 48.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showMainControls) {
                    Text(
                        text = formatDurationSeconds(shownPosSec),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.height(18.dp))
                }

                val lockBg = if (isLocked) Color.Black.copy(alpha = 0.55f) else Color.Transparent
                val lockBorder = when {
                    isLocked && isKidsLock -> accentColor
                    isLocked -> Color.White.copy(alpha = 0.25f)
                    else -> Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = lockT.scale
                            scaleY = lockT.scale
                            translationX = with(density) { lockT.offsetXDp.dp.toPx() }
                            translationY = with(density) { lockT.offsetYDp.dp.toPx() }
                            transformOrigin = TransformOrigin(0f, 1f)
                        }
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
            }

            if (showMainControls) {
                // Center: Pure white Prev / Play-Pause / Next (independently customizable)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 0.dp)
                        .graphicsLayer {
                            scaleX = transportT.scale
                            scaleY = transportT.scale
                            translationX = with(density) { transportT.offsetXDp.dp.toPx() }
                            translationY = with(density) { transportT.offsetYDp.dp.toPx() }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(transportGap)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = hasPrevious, onClick = onPrevious)
                            .testTag("previous_video_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous video",
                            tint = if (hasPrevious) InkPrimary else InkPrimary.copy(alpha = 0.35f),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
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
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = hasNext, onClick = onNext)
                            .testTag("next_video_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next video",
                            tint = if (hasNext) InkPrimary else InkPrimary.copy(alpha = 0.35f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Right column: Remaining / total time above Aspect Ratio button
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .widthIn(min = 48.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (showRemainingTime && durationSec > 0.0) {
                            "-${formatDurationSeconds((durationSec - shownPosSec).coerceAtLeast(0.0))}"
                        } else {
                            formatDurationSeconds(durationSec)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clickable(onClick = onToggleRemainingTime)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = aspectT.scale
                                scaleY = aspectT.scale
                                translationX = with(density) { aspectT.offsetXDp.dp.toPx() }
                                translationY = with(density) { aspectT.offsetYDp.dp.toPx() }
                                transformOrigin = TransformOrigin(1f, 1f)
                            }
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = onCycleAspect,
                                onLongClick = onOpenAspectSheet
                            )
                            .semantics { contentDescription = "Aspect ratio" }
                            .testTag("aspect_ratio_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        ModernAspectRatioIcon(tint = InkPrimary)
                    }
                }
            }
        }
    }
}
