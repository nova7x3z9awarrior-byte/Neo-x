package com.example.ui.screens.player

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.PlayerSettings
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.LoopMode
import com.example.player.PlaybackUiState
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import java.util.Locale

internal enum class ActivePlayerSheet {
    NONE,
    SPEED,
    AUDIO,
    SUBTITLES,
    DECODER_TOOLS,
    MEDIA_INFO
}

@Composable
internal fun PlayerSheetHost(
    activeSheet: ActivePlayerSheet,
    playbackState: PlaybackUiState,
    settings: PlayerSettings,
    accentColor: Color,
    sleepTimerMinutesRemaining: Int?,
    lastScreenshot: Bitmap?,
    onDismiss: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchCorrectionToggle: (Boolean) -> Unit,
    onSelectAudioTrack: (Int) -> Unit,
    onAudioDelayChange: (Double) -> Unit,
    onMpvVolumeChange: (Int) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onAddExternalSubtitle: () -> Unit,
    onSubDelayChange: (Double) -> Unit,
    onSubStyleChange: (Int, Int, String, Boolean) -> Unit,
    onDecoderChange: (DecoderMode) -> Unit,
    onAspectChange: (AspectMode) -> Unit,
    onLoopModeChange: (LoopMode) -> Unit,
    onToggleABRepeat: () -> Unit,
    onClearABRepeat: () -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onEnterPip: () -> Unit,
    onCaptureFrame: () -> Unit,
    onOpenMediaInfo: () -> Unit
) {
    if (activeSheet == ActivePlayerSheet.NONE) return
    val dismissInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = dismissInteraction,
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(SurfaceCarbon)
                .clickable(
                    interactionSource = panelInteraction,
                    indication = null,
                    onClick = {}
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 8.dp)
                    .width(34.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceBorder)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 14.dp)
                    .navigationBarsPadding()
            ) {
            when (activeSheet) {
                ActivePlayerSheet.SPEED -> SpeedSheetContent(
                    speed = playbackState.speed,
                    pitchCorrection = playbackState.audioPitchCorrection,
                    accentColor = accentColor,
                    onSpeedChange = onSpeedChange,
                    onPitchCorrectionToggle = onPitchCorrectionToggle
                )
                ActivePlayerSheet.AUDIO -> AudioSheetContent(
                    tracks = playbackState.tracks.filter { it.type == "audio" },
                    audioDelaySec = playbackState.audioDelaySec,
                    mpvVolume = playbackState.mpvVolume,
                    volumeBoostEnabled = settings.volumeBoostEnabled,
                    accentColor = accentColor,
                    onSelectTrack = onSelectAudioTrack,
                    onAudioDelayChange = onAudioDelayChange,
                    onMpvVolumeChange = onMpvVolumeChange
                )
                ActivePlayerSheet.SUBTITLES -> SubtitleSheetContent(
                    tracks = playbackState.tracks.filter { it.type == "sub" },
                    subDelaySec = playbackState.subDelaySec,
                    subSize = settings.subtitleFontSize,
                    subPos = settings.subtitlePosition,
                    subColorHex = settings.subtitleColorHex,
                    subBold = settings.subtitleBold,
                    accentColor = accentColor,
                    onSelectTrack = onSelectSubtitleTrack,
                    onAddExternalSubtitle = onAddExternalSubtitle,
                    onSubDelayChange = onSubDelayChange,
                    onSubStyleChange = onSubStyleChange
                )
                ActivePlayerSheet.DECODER_TOOLS -> DecoderAndToolsSheetContent(
                    playbackState = playbackState,
                    accentColor = accentColor,
                    sleepTimerMinutesRemaining = sleepTimerMinutesRemaining,
                    lastScreenshot = lastScreenshot,
                    onDecoderChange = onDecoderChange,
                    onAspectChange = onAspectChange,
                    onLoopModeChange = onLoopModeChange,
                    onToggleABRepeat = onToggleABRepeat,
                    onClearABRepeat = onClearABRepeat,
                    onSelectSleepTimer = onSelectSleepTimer,
                    onEnterPip = onEnterPip,
                    onCaptureFrame = onCaptureFrame,
                    onOpenMediaInfo = onOpenMediaInfo
                )
                ActivePlayerSheet.MEDIA_INFO -> MediaInfoSheetContent(
                    playbackState = playbackState,
                    accentColor = accentColor
                )
                ActivePlayerSheet.NONE -> Unit
            }
            }
        }
    }
}

@Composable
internal fun SheetTitleRow(
    icon: ImageVector,
    title: String,
    accentColor: Color,
    trailingAction: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(16.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailingAction?.invoke()
    }
}

@Composable
internal fun SheetChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) accentColor else SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) InkOnAccent else InkPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun TrackOptionRow(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) SurfaceElevated else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) accentColor else SurfaceBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) accentColor else InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = accentColor, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun DelayStepperRow(
    title: String,
    delaySec: Double,
    accentColor: Color,
    onStep: (Double) -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = InkPrimary, maxLines = 1)
            Text(
                text = String.format(Locale.US, "%+.2f s", delaySec),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = accentColor,
                maxLines = 1
            )
        }
        IconButton(onClick = { onStep(-0.1) }) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease delay", tint = InkPrimary, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onReset) {
            Icon(Icons.Rounded.Close, contentDescription = "Reset delay", tint = InkSecondary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = { onStep(0.1) }) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase delay", tint = InkPrimary, modifier = Modifier.size(18.dp))
        }
    }
}
