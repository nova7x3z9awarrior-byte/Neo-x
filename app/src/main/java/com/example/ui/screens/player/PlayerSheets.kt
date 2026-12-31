package com.example.ui.screens.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmarkEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.PlaybackUiState
import com.example.player.ResumeMode
import com.example.player.SleepTimerAction
import com.example.player.SubtitleFont
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated

internal enum class ActivePlayerSheet {
    NONE,
    DECODER,
    AUDIO,
    EQUALIZER,
    SUBTITLES,
    SUBTITLE_STYLE,
    SPEED,
    TOOLS,
    ASPECT_ZOOM,
    PICTURE_ROTATE,
    SLEEP_TIMER,
    AB_REPEAT,
    BOOKMARKS,
    RESUME_MODE,
    PLAYLIST_PICKER,
    MEDIA_INFO,
    CONTROLS_LAYOUT
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayerSheetHost(
    activeSheet: ActivePlayerSheet,
    video: VideoEntity,
    playbackState: PlaybackUiState,
    positionSecFlow: StateFlow<Double>,
    currentPosMs: Long,
    settings: PlayerSettings,
    accentColor: Color,
    isVaultItem: Boolean,
    nightMode: Boolean,
    mirrorFlip: Boolean,
    videoRotationDeg: Int,
    audioOnly: Boolean,
    videoScale: Float,
    softwareFallback: Boolean,
    fastLavcDecode: Boolean,
    eqEnabled: Boolean,
    eqPreampDb: Float,
    eqBandsDb: List<Float>,
    loudnessNorm: Boolean = false,
    picBrightness: Int,
    picContrast: Int,
    picSaturation: Int,
    picGamma: Int,
    picSharpness: Int,
    deinterlaceMode: String,
    sleepTimerMinutesRemaining: Int?,
    sleepAtEndOfVideo: Boolean,
    sleepAction: SleepTimerAction,
    bookmarks: List<BookmarkEntity>,
    playlists: List<PlaylistWithCount>,
    onDismiss: () -> Unit,
    onOpenSheet: (ActivePlayerSheet) -> Unit,
    onDecoderChange: (DecoderMode) -> Unit,
    onSoftwareFallbackChange: (Boolean) -> Unit,
    onFastLavcChange: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchCorrectionToggle: (Boolean) -> Unit,
    onSelectAudioTrack: (Int) -> Unit,
    onAddExternalAudio: () -> Unit,
    onAudioDelayChange: (Double) -> Unit,
    onMpvVolumeChange: (Int) -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onLoudnessNormChange: (Boolean) -> Unit = {},
    onEqPreampChange: (Float) -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onEqPresetApply: (Float, List<Float>, Boolean) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onAddExternalSubtitle: () -> Unit,
    onSubDelayChange: (Double) -> Unit,
    onSubSpeedChange: (Int) -> Unit,
    onSubFontChange: (SubtitleFont) -> Unit,
    onSubSizeChange: (Int) -> Unit,
    onSubColorChange: (String) -> Unit,
    onSubBoxOpacityChange: (Float) -> Unit,
    onSubOutlineChange: (Float) -> Unit,
    onSubMarginChange: (Int) -> Unit,
    onSubLiftGapChange: (Int) -> Unit,
    onSubBoldChange: (Boolean) -> Unit,
    onSubShadowChange: (Boolean) -> Unit,
    onResetSubPosition: () -> Unit,
    onAspectChange: (AspectMode) -> Unit,
    onZoomChange: (Float) -> Unit,
    onResetAspectZoom: () -> Unit,
    onSelectRotation: (Int) -> Unit,
    onToggleMirror: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onPicValuesChange: (brightness: Int, contrast: Int, saturation: Int, gamma: Int, sharpness: Int) -> Unit,
    onCycleDeinterlace: () -> Unit,
    onApplyPictureFilters: () -> Unit,
    onResetPicture: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onSelectSleepAction: (SleepTimerAction) -> Unit,
    onSelectSleepMinutes: (Int?) -> Unit,
    onSelectSleepEndOfVideo: () -> Unit,
    onSetAbA: () -> Unit,
    onSetAbB: () -> Unit,
    onClearABRepeat: () -> Unit,
    onAddBookmark: () -> Unit,
    onSeekToBookmark: (Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onResumeModeChange: (ResumeMode) -> Unit,
    onToggleFavorite: () -> Unit,
    onAddVideoToPlaylist: (Long, String) -> Unit,
    onCreatePlaylistWithVideo: (String, String) -> Unit,
    onShareVideo: () -> Unit,
    onOpenSettings: () -> Unit
) {
    if (activeSheet == ActivePlayerSheet.NONE || activeSheet == ActivePlayerSheet.CONTROLS_LAYOUT) return
    val dismissInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val isCompactLayout = activeSheet in setOf(
        ActivePlayerSheet.ASPECT_ZOOM,
        ActivePlayerSheet.EQUALIZER,
        ActivePlayerSheet.PICTURE_ROTATE,
        ActivePlayerSheet.SUBTITLE_STYLE,
        ActivePlayerSheet.SLEEP_TIMER
    )
    val omitDragHandle = activeSheet == ActivePlayerSheet.AB_REPEAT ||
        activeSheet == ActivePlayerSheet.BOOKMARKS

    // Synchronous offset state avoids queued snapTo coroutines cancelling animateTo on swipe-down
    var offsetPx by remember(activeSheet) { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember(activeSheet) { mutableFloatStateOf(with(density) { 360.dp.toPx() }) }
    var isDismissing by remember(activeSheet) { mutableStateOf(false) }
    var settleJob by remember(activeSheet) { mutableStateOf<Job?>(null) }
    val dismissThresholdPx = with(density) { 64.dp.toPx() }
    val dismissVelocityThreshold = with(density) { 480.dp.toPx() }
    val minDismissDistPx = with(density) { 340.dp.toPx() }
    val scrollState = rememberScrollState()

    fun animateDismiss() {
        if (isDismissing) return
        isDismissing = true
        settleJob?.cancel()
        val start = offsetPx
        val target = max(sheetHeightPx + with(density) { 40.dp.toPx() }, minDismissDistPx)
        settleJob = scope.launch {
            try {
                animate(
                    initialValue = start,
                    targetValue = target,
                    animationSpec = tween(durationMillis = 160)
                ) { value, _ ->
                    offsetPx = value
                }
            } finally {
                onDismiss()
            }
        }
    }

    fun settleAfterDrag(velocityY: Float) {
        if (isDismissing) return
        if (offsetPx > dismissThresholdPx || velocityY > dismissVelocityThreshold) {
            animateDismiss()
        } else {
            settleJob?.cancel()
            val start = offsetPx
            if (start <= 0.5f) {
                offsetPx = 0f
                return
            }
            settleJob = scope.launch {
                animate(
                    initialValue = start,
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { value, _ ->
                    offsetPx = value
                }
            }
        }
    }

    val nestedScrollConnection = remember(activeSheet, dismissThresholdPx, dismissVelocityThreshold) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isDismissing) return available
                if (available.y < 0f && offsetPx > 0f) {
                    settleJob?.cancel()
                    val consumedY = available.y.coerceAtLeast(-offsetPx)
                    offsetPx = (offsetPx + consumedY).coerceAtLeast(0f)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isDismissing) return available
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    settleJob?.cancel()
                    offsetPx = (offsetPx + available.y).coerceAtLeast(0f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (isDismissing) return available
                if (offsetPx > 0f) {
                    settleAfterDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (isDismissing) return available
                if (offsetPx > 0f) {
                    settleAfterDrag(available.y)
                }
                return Velocity.Zero
            }
        }
    }

    val baseBackdropAlpha = if (activeSheet == ActivePlayerSheet.SUBTITLE_STYLE) 0.24f else 0.48f
    val backdropProgress = (1f - (offsetPx / max(sheetHeightPx, 1f))).coerceIn(0f, 1f)
    val outerHorizontalInsets = WindowInsets.navigationBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val topSafeInsets = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = baseBackdropAlpha * backdropProgress))
            .clickable(
                interactionSource = dismissInteraction,
                indication = null,
                onClick = { animateDismiss() }
            )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(outerHorizontalInsets)
                .windowInsetsPadding(topSafeInsets)
                .padding(top = 12.dp)
        ) {
            val isLandscape = maxWidth >= maxHeight
            val sheetWidthModifier = if (isLandscape) {
                Modifier.width(minOf(maxWidth * 0.85f, 410.dp))
            } else {
                Modifier.fillMaxWidth()
            }

            val maxBodyHeight: Dp = when (activeSheet) {
                ActivePlayerSheet.TOOLS -> minOf(maxHeight * 0.85f, 270.dp)
                ActivePlayerSheet.DECODER, ActivePlayerSheet.SPEED -> maxHeight * 0.88f
                ActivePlayerSheet.ASPECT_ZOOM,
                ActivePlayerSheet.PICTURE_ROTATE,
                ActivePlayerSheet.SUBTITLE_STYLE,
                ActivePlayerSheet.SLEEP_TIMER,
                ActivePlayerSheet.BOOKMARKS -> maxHeight * 0.85f
                ActivePlayerSheet.AUDIO,
                ActivePlayerSheet.SUBTITLES,
                ActivePlayerSheet.EQUALIZER,
                ActivePlayerSheet.PLAYLIST_PICKER,
                ActivePlayerSheet.MEDIA_INFO -> maxHeight * 0.90f
                else -> maxHeight * 0.85f
            }
            val isSelfScrollingSheet = activeSheet == ActivePlayerSheet.AUDIO ||
                activeSheet == ActivePlayerSheet.SUBTITLES

            val hPad = if (isCompactLayout) 16.dp else 24.dp
            val topPad = when {
                isCompactLayout -> 10.dp
                omitDragHandle -> 18.dp
                else -> 14.dp
            }
            val bottomPad = if (isCompactLayout) 12.dp else 22.dp

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(sheetWidthModifier)
                    .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                    .offset { IntOffset(0, offsetPx.roundToInt()) }
                    .nestedScroll(nestedScrollConnection)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(Color(0xFF141416))
                    .clickable(
                        interactionSource = panelInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .pointerInput(activeSheet, dismissThresholdPx, dismissVelocityThreshold) {
                        val velocityTracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = {
                                if (!isDismissing) settleJob?.cancel()
                                velocityTracker.resetTracking()
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (isDismissing) return@detectVerticalDragGestures
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                offsetPx = (offsetPx + dragAmount).coerceAtLeast(0f)
                            },
                            onDragCancel = { settleAfterDrag(0f) },
                            onDragEnd = {
                                val vy = velocityTracker.calculateVelocity().y
                                settleAfterDrag(vy)
                            }
                        )
                    }
                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility.only(WindowInsetsSides.Bottom))
                    .padding(start = hPad, end = hPad, top = topPad, bottom = bottomPad)
            ) {
            if (!omitDragHandle) {
                val handleW = if (isCompactLayout) 34.dp else 36.dp
                val handleH = if (isCompactLayout) 3.5.dp else 4.dp
                val handleBottom = if (isCompactLayout) 8.dp else 14.dp
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = handleBottom)
                        .width(handleW)
                        .height(handleH)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f))
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxBodyHeight)
                    .then(if (isSelfScrollingSheet) Modifier else Modifier.verticalScroll(scrollState))
            ) {
                when (activeSheet) {
                    ActivePlayerSheet.DECODER -> DecoderSheetContent(
                        currentMode = playbackState.decoderMode,
                        softwareFallback = softwareFallback,
                        fastLavcDecode = fastLavcDecode,
                        accentColor = accentColor,
                        onSelectMode = {
                            onDecoderChange(it)
                            onDismiss()
                        },
                        onSoftwareFallbackChange = onSoftwareFallbackChange,
                        onFastLavcChange = onFastLavcChange
                    )
                    ActivePlayerSheet.AUDIO -> AudioSheetContent(
                        tracks = playbackState.tracks.filter { it.type == "audio" },
                        audioDelaySec = playbackState.audioDelaySec,
                        accentColor = accentColor,
                        onSelectTrack = onSelectAudioTrack,
                        onAudioDelayChange = onAudioDelayChange,
                        onAddExternalAudio = onAddExternalAudio,
                        onOpenEqualizer = { onOpenSheet(ActivePlayerSheet.EQUALIZER) }
                    )
                    ActivePlayerSheet.EQUALIZER -> EqualizerSheetContent(
                        enabled = eqEnabled,
                        preampDb = eqPreampDb,
                        bandsDb = eqBandsDb,
                        mpvVolume = playbackState.mpvVolume,
                        volumeBoostEnabled = settings.volumeBoostEnabled,
                        maxVolumeLimit = settings.maxVolumeLimit,
                        loudnessNormalization = loudnessNorm,
                        accentColor = accentColor,
                        onEnabledChange = onEqEnabledChange,
                        onLoudnessNormChange = onLoudnessNormChange,
                        onPreampChange = onEqPreampChange,
                        onBandChange = onEqBandChange,
                        onMpvVolumeChange = onMpvVolumeChange,
                        onPresetApply = onEqPresetApply
                    )
                    ActivePlayerSheet.SUBTITLES -> SubtitleSheetContent(
                        tracks = playbackState.tracks.filter { it.type == "sub" },
                        subDelaySec = playbackState.subDelaySec,
                        subSpeedPercent = playbackState.subSpeedPercent,
                        accentColor = accentColor,
                        onSelectTrack = onSelectSubtitleTrack,
                        onAddExternalSubtitle = onAddExternalSubtitle,
                        onSubDelayChange = onSubDelayChange,
                        onSubSpeedChange = onSubSpeedChange,
                        onOpenStyleSheet = { onOpenSheet(ActivePlayerSheet.SUBTITLE_STYLE) }
                    )
                    ActivePlayerSheet.SUBTITLE_STYLE -> SubtitleStyleSheetContent(
                        settings = settings,
                        accentColor = accentColor,
                        onFontChange = onSubFontChange,
                        onSizeChange = onSubSizeChange,
                        onColorChange = onSubColorChange,
                        onBoxOpacityChange = onSubBoxOpacityChange,
                        onOutlineChange = onSubOutlineChange,
                        onMarginChange = onSubMarginChange,
                        onLiftGapChange = onSubLiftGapChange,
                        onBoldChange = onSubBoldChange,
                        onShadowChange = onSubShadowChange,
                        onResetPosition = onResetSubPosition,
                        onDone = onDismiss
                    )
                    ActivePlayerSheet.SPEED -> SpeedSheetContent(
                        speed = playbackState.speed,
                        pitchCorrection = playbackState.audioPitchCorrection,
                        accentColor = accentColor,
                        onSpeedChange = onSpeedChange,
                        onPitchCorrectionToggle = onPitchCorrectionToggle
                    )
                    ActivePlayerSheet.TOOLS -> ToolsGridSheetContent(
                        playbackState = playbackState,
                        accentColor = accentColor,
                        isVaultItem = isVaultItem,
                        nightMode = nightMode,
                        mirrorFlip = mirrorFlip,
                        audioOnly = audioOnly,
                        eqEnabled = eqEnabled,
                        isFavorite = video.isFavorite,
                        sleepTimerMinutesRemaining = sleepTimerMinutesRemaining,
                        sleepAtEndOfVideo = sleepAtEndOfVideo,
                        onOpenSheet = onOpenSheet,
                        onToggleNightMode = { onToggleNightMode(!nightMode) },
                        onToggleMirrorFlip = { onToggleMirror(!mirrorFlip) },
                        onToggleAudioOnly = onToggleAudioOnly,
                        onToggleFavorite = onToggleFavorite,
                        onShareVideo = onShareVideo,
                        onOpenSettings = onOpenSettings
                    )
                    ActivePlayerSheet.ASPECT_ZOOM -> AspectZoomSheetContent(
                        currentAspect = playbackState.aspectMode,
                        videoScale = videoScale,
                        accentColor = accentColor,
                        onSelectAspect = onAspectChange,
                        onZoomChange = onZoomChange,
                        onReset = onResetAspectZoom
                    )
                    ActivePlayerSheet.PICTURE_ROTATE -> PictureRotateSheetContent(
                        rotationDegrees = videoRotationDeg,
                        mirrorFlip = mirrorFlip,
                        nightMode = nightMode,
                        picBrightness = picBrightness,
                        picContrast = picContrast,
                        picSaturation = picSaturation,
                        picGamma = picGamma,
                        picSharpness = picSharpness,
                        deinterlaceMode = deinterlaceMode,
                        accentColor = accentColor,
                        onSelectRotation = onSelectRotation,
                        onToggleMirror = onToggleMirror,
                        onToggleNightMode = onToggleNightMode,
                        onPicValuesChange = onPicValuesChange,
                        onCycleDeinterlace = onCycleDeinterlace,
                        onApplyFilters = onApplyPictureFilters,
                        onReset = onResetPicture
                    )
                    ActivePlayerSheet.SLEEP_TIMER -> SleepTimerSheetContent(
                        sleepTimerMinutesRemaining = sleepTimerMinutesRemaining,
                        sleepAtEndOfVideo = sleepAtEndOfVideo,
                        sleepAction = sleepAction,
                        accentColor = accentColor,
                        onSelectAction = onSelectSleepAction,
                        onSelectMinutes = onSelectSleepMinutes,
                        onSelectEndOfVideo = onSelectSleepEndOfVideo
                    )
                    ActivePlayerSheet.AB_REPEAT -> AbRepeatSheetContent(
                        abA = playbackState.abRepeatA,
                        abB = playbackState.abRepeatB,
                        accentColor = accentColor,
                        onSetA = onSetAbA,
                        onSetB = onSetAbB,
                        onReset = onClearABRepeat
                    )
                    ActivePlayerSheet.BOOKMARKS -> {
                        val livePosSec by positionSecFlow.collectAsStateWithLifecycle()
                        val livePosMs = (livePosSec * 1000.0).toLong().coerceAtLeast(0L)
                        BookmarksSheetContent(
                            isVaultItem = isVaultItem,
                            bookmarks = bookmarks,
                            currentPosMs = if (livePosMs > 0L) livePosMs else currentPosMs,
                            accentColor = accentColor,
                            onAddBookmark = onAddBookmark,
                            onSeekTo = {
                                onSeekToBookmark(it)
                                onDismiss()
                            },
                            onDelete = onDeleteBookmark
                        )
                    }
                    ActivePlayerSheet.RESUME_MODE -> ResumeModeSheetContent(
                        currentMode = settings.resumeMode,
                        accentColor = accentColor,
                        onSelectMode = {
                            onResumeModeChange(it)
                            onDismiss()
                        }
                    )
                    ActivePlayerSheet.PLAYLIST_PICKER -> PlayerPlaylistPickerContent(
                        video = video,
                        playlists = playlists,
                        accentColor = accentColor,
                        onAddExisting = { plId, uri ->
                            onAddVideoToPlaylist(plId, uri)
                            onDismiss()
                        },
                        onCreateAndAdd = { name, uri ->
                            onCreatePlaylistWithVideo(name, uri)
                            onDismiss()
                        }
                    )
                    ActivePlayerSheet.MEDIA_INFO -> MediaInfoSheetContent(
                        playbackState = playbackState,
                        accentColor = accentColor
                    )
                    ActivePlayerSheet.NONE, ActivePlayerSheet.CONTROLS_LAYOUT -> Unit
                }
            }
        }
    }
    }
}

@Composable
internal fun OverlaySheetTitle(
    title: String,
    bottomSpacing: Dp = 14.dp
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = Color(0xFF9C9CA2),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomSpacing)
    )
}

@Composable
internal fun CompactSheetTitle(
    title: String,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

/**
 * Spec radio row: minHeight 42.dp (6.dp V pad), 20.dp circle (2.dp stroke) + 10.dp accent dot,
 * 14.dp end gap, 14.5.sp label (600 selected / 400 unselected, max 2 lines).
 */
@Composable
internal fun OverlayRadioRow(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .border(
                    width = 2.dp,
                    color = if (selected) accentColor else InkSecondary.copy(alpha = 0.72f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.88f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Spec stepper row: minHeight 40.dp, left label 14.sp Medium (weight=1),
 * right 24.dp white circles (- / +) with center tabular readout (minWidth 68.dp, tap resets!).
 */
@Composable
internal fun OverlayStepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onReset: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            ),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(onClick = onMinus),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "−",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    lineHeight = 15.5.sp
                )
            }
        }
        Box(
            modifier = Modifier
                .widthIn(min = 68.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onReset)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(onClick = onPlus),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    lineHeight = 15.5.sp
                )
            }
        }
    }
}

@Composable
internal fun OverlayFooterLinks(
    leftLabel: String,
    rightLabel: String,
    accentColor: Color,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit
) {
    Spacer(modifier = Modifier.height(14.dp))
    HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 1.dp)
    Spacer(modifier = Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = leftLabel,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = accentColor,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onLeftClick)
                .padding(top = 6.dp, bottom = 4.dp)
        )
        Text(
            text = rightLabel,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = accentColor,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onRightClick)
                .padding(top = 6.dp, bottom = 4.dp)
        )
    }
}

@Composable
internal fun SheetChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    cornerRadius: Dp = 12.dp
) {
    Box(
        modifier = modifier
            .heightIn(min = maxOf(height, 48.dp))
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (selected) accentColor else SurfaceElevated)
            .border(1.dp, if (selected) accentColor else SurfaceBorder, RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (selected) InkOnAccent else InkPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
