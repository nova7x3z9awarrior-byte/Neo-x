package com.example.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VideoEntity
import com.example.player.PlaybackUiState
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationMs
import com.example.utils.formatDurationSeconds
import com.example.utils.formatResolutionTag
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Cardless MX-style Top & Bottom OSD Controls:
 * - Respects statusBars, navigationBars & displayCutout so controls NEVER collide with system navigation buttons.
 * - Scrubbing state lives strictly inside PlayerSeekbarRow for zero-recomposition live seeking.
 */
@Composable
internal fun PlayerOsdOverlay(
    visible: Boolean,
    video: VideoEntity,
    playbackState: PlaybackUiState,
    positionSecFlow: StateFlow<Double>,
    accentColor: Color,
    sleepTimerMinutes: Int?,
    videoScale: Float,
    showResumePrompt: Boolean,
    showRemainingTime: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onBack: () -> Unit,
    onCycleDecoder: () -> Unit,
    onOpenSheet: (ActivePlayerSheet) -> Unit,
    onResetZoom: () -> Unit,
    onResumeFromSaved: () -> Unit,
    onDismissResume: () -> Unit,
    onToggleRemainingTime: () -> Unit,
    onSeekPreview: (Double) -> Unit,
    onSeekCommit: (Double) -> Unit,
    onLockScreen: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleAspect: () -> Unit,
    onRotate: () -> Unit
) {
    val topScrim = remember {
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent))
    }
    val bottomScrim = remember {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)))
    }
    val statusBars = WindowInsets.statusBars
    val navBars = WindowInsets.navigationBars
    val cutout = WindowInsets.displayCutout
    val topBarInsets = remember(statusBars, cutout) {
        statusBars.union(cutout).only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    }
    val bottomBarInsets = remember(navBars, cutout) {
        navBars.union(cutout).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    }

    if (!visible) return

    Box(modifier = Modifier.fillMaxSize()) {
            // Top Edge Scrim + Cardless Top Controls
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(topScrim)
                    .windowInsetsPadding(topBarInsets)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                }

                Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subInfo = remember(
                        playbackState.stats.width,
                        playbackState.stats.height,
                        playbackState.stats.videoCodec,
                        sleepTimerMinutes
                    ) {
                        val resTag = formatResolutionTag(playbackState.stats.width, playbackState.stats.height)
                        buildString {
                            if (resTag.isNotBlank()) append("$resTag · ")
                            if (playbackState.stats.videoCodec != "—") append(playbackState.stats.videoCodec.uppercase())
                            if (sleepTimerMinutes != null) append(" · ${sleepTimerMinutes}m")
                        }
                    }
                    if (subInfo.isNotBlank()) {
                        Text(
                            text = subInfo,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = playbackState.decoderMode.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCycleDecoder)
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                        .testTag("decoder_pill_button")
                )

                Text(
                    text = String.format(Locale.US, "%.2gx", playbackState.speed),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (abs(playbackState.speed - 1.0f) > 0.05f) accentColor else InkPrimary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenSheet(ActivePlayerSheet.SPEED) }
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                        .testTag("speed_pill_button")
                )

                IconButton(
                    onClick = { onOpenSheet(ActivePlayerSheet.AUDIO) },
                    modifier = Modifier.testTag("audio_track_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Audio tracks", tint = InkPrimary)
                }

                IconButton(
                    onClick = { onOpenSheet(ActivePlayerSheet.SUBTITLES) },
                    modifier = Modifier.testTag("subtitle_track_button")
                ) {
                    Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles", tint = InkPrimary)
                }

                IconButton(
                    onClick = { onOpenSheet(ActivePlayerSheet.DECODER_TOOLS) },
                    modifier = Modifier.testTag("more_tools_button")
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More tools", tint = InkPrimary)
                }
            }

            // Reset Zoom Pill
            if (abs(videoScale - 1f) > 0.05f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(topBarInsets)
                        .padding(top = 60.dp, end = 16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SignalCoral)
                        .clickable(onClick = onResetZoom)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${(videoScale * 100f).roundToInt()}% · Reset",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Optional Resume Prompt Banner (ASK mode)
            if (showResumePrompt) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(bottomBarInsets)
                        .padding(bottom = 114.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SurfaceCarbon)
                        .border(1.dp, accentColor, RoundedCornerShape(50))
                        .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Resume ${formatDurationMs(video.lastPositionMs)}?",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accentColor)
                            .clickable(onClick = onResumeFromSaved)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("Resume", style = MaterialTheme.typography.labelSmall, color = InkOnAccent, maxLines = 1, softWrap = false)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SurfaceElevated)
                            .clickable(onClick = onDismissResume)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("Dismiss", style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1, softWrap = false)
                    }
                }
            }

            // Bottom Edge Scrim + Cardless Controls + Unified Thin DOT Seekbar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(bottomScrim)
                    .windowInsetsPadding(bottomBarInsets)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                PlayerSeekbarRow(
                    positionSecFlow = positionSecFlow,
                    durationSec = playbackState.durationSec.coerceAtLeast(0.0),
                    accentColor = accentColor,
                    showRemainingTime = showRemainingTime,
                    onToggleRemainingTime = onToggleRemainingTime,
                    onSeekPreview = onSeekPreview,
                    onSeekCommit = onSeekCommit,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Balanced 3-zone transport bar: Lock flush-left | Prev · Play/Pause · Next dead-center | Aspect & Rotate flush-right
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    IconButton(
                        onClick = onLockScreen,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("lock_screen_button")
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Lock screen",
                            tint = InkSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrevious,
                            enabled = hasPrevious,
                            modifier = Modifier.testTag("previous_video_button")
                        ) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous video",
                                tint = if (hasPrevious) InkPrimary else InkSecondary.copy(alpha = 0.35f),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (playbackState.isPaused) "Play" else "Pause",
                                tint = InkOnAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        IconButton(
                            onClick = onNext,
                            enabled = hasNext,
                            modifier = Modifier.testTag("next_video_button")
                        ) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Next video",
                                tint = if (hasNext) InkPrimary else InkSecondary.copy(alpha = 0.35f),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCycleAspect,
                            modifier = Modifier.testTag("aspect_ratio_button")
                        ) {
                            Icon(
                                Icons.Rounded.AspectRatio,
                                contentDescription = "Aspect ratio",
                                tint = InkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onRotate,
                            modifier = Modifier.testTag("rotate_screen_button")
                        ) {
                            Icon(
                                Icons.Rounded.ScreenRotation,
                                contentDescription = "Rotate screen",
                                tint = InkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
}

/**
 * Isolated leaf composable collecting positionSecFlow and owning drag state so seeking &
 * playback ticks NEVER recompose the top bar, transport row, gestures, or bottom sheets.
 */
@Composable
private fun PlayerSeekbarRow(
    positionSecFlow: StateFlow<Double>,
    durationSec: Double,
    accentColor: Color,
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
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatDurationSeconds(shownPosSec),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = InkPrimary,
            maxLines = 1,
            softWrap = false
        )

        KinoXDotSeekBar(
            progress = if (durationSec > 0.0) (shownPosSec / durationSec).toFloat().coerceIn(0f, 1f) else 0f,
            enabled = durationSec > 0.0,
            accentColor = accentColor,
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
                .padding(horizontal = 10.dp)
                .testTag("player_seek_bar")
        )

        Text(
            text = if (showRemainingTime && durationSec > 0.0) {
                "-${formatDurationSeconds((durationSec - shownPosSec).coerceAtLeast(0.0))}"
            } else {
                formatDurationSeconds(durationSec)
            },
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = InkPrimary.copy(alpha = 0.8f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleRemainingTime)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}
