package com.example.music.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.music.audio.DspEngineController
import com.example.music.audio.DspQualityMode
import com.example.music.audio.QuickEffectPreset
import com.example.music.audio.ReverbPreset
import com.example.music.data.CustomEffectMixPreset
import com.example.music.data.PlaybackProgress
import com.example.music.data.RepeatModeState
import com.example.music.data.TrackLyrics
import com.example.music.ui.MusicPlayerUiState
import com.example.music.ui.components.AudioOutputKind
import com.example.music.ui.components.AudioSeekbar
import com.example.music.ui.components.CenterOriginSleekSlider
import com.example.music.ui.components.PlayerGlassBackdrops
import com.example.music.ui.components.ReverbSquareSwitch
import com.example.music.ui.components.SharpIconButton
import com.example.music.ui.components.TrackArtworkBox
import com.example.music.ui.components.TrackArtworkLoader
import com.example.music.ui.components.UnipolarSleekSlider
import com.example.music.ui.components.openMediaOutputSwitcher
import com.example.music.ui.components.premiumClickable
import com.example.music.ui.components.rememberAudioOutputRoute
import com.example.music.ui.theme.BorderSheet
import com.example.music.ui.theme.InterFont
import com.example.music.ui.theme.LocalAppAccent
import com.example.music.ui.theme.MiniPlayerSurface
import com.example.music.ui.theme.OutfitFont
import com.example.music.ui.theme.SurfaceArtInactive
import com.example.music.ui.theme.SurfaceMenu
import com.example.music.ui.theme.TextMuted
import com.example.music.ui.theme.TextPrimary
import com.example.ui.theme.NexaTheme
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating Apple Music-style rounded capsule mini player with soft shadow, clean glyph controls,
 * hairline bottom progress indicator, drag-up-to-expand, and swipe-to-skip.
 */
@Composable
fun MiniPlayerDock(
    state: MusicPlayerUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    onTapExpand: () -> Unit,
    onDragUpDelta: (Float) -> Unit,
    onDragUpEnd: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit,
    onClose: (() -> Unit)? = null,
    speedChangerEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = LocalAppAccent.current
    val title = state.currentTrack?.title ?: "Not Playing"
    val effectsActive = remember(
        speedChangerEnabled,
        state.tempoPercent,
        state.pitchSemitones,
        state.reverbEnabled,
        state.equalizer.enabled
    ) {
        speedChangerEnabled && (
            abs(state.tempoPercent - 100f) >= 0.5f ||
                abs(state.pitchSemitones) >= 0.004f ||
                state.reverbEnabled ||
                state.equalizer.enabled
            )
    }
    val metaText = remember(
        state.currentTrack?.artist,
        effectsActive,
        state.tempoPercent,
        state.pitchSemitones,
        state.reverbEnabled,
        state.reverbPreset,
        state.equalizer.enabled
    ) {
        if (effectsActive) {
            buildString {
                append("${state.tempoPercent.roundToInt()}% · ${formatPitch(state.pitchSemitones)}")
                if (state.reverbEnabled) append(" · ${state.reverbPreset.label}")
                if (state.equalizer.enabled) append(" · EQ")
            }
        } else {
            state.currentTrack?.artist?.takeIf { it.isNotBlank() } ?: "Tap to browse songs"
        }
    }

    val density = LocalDensity.current
    val axisLockXPx = with(density) { 20.dp.toPx() }
    val axisLockYPx = with(density) { 12.dp.toPx() }
    val swipeTrackPx = with(density) { 56.dp.toPx() }
    val openDragPx = with(density) { 56.dp.toPx() }

    var dragAxisDecided by remember { mutableStateOf<String?>(null) }
    var totalDx by remember { mutableFloatStateOf(0f) }
    var totalDy by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (NexaTheme.colors.isDark) 12.dp else 8.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = Color.Black.copy(alpha = if (NexaTheme.colors.isDark) 0.55f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (NexaTheme.colors.isDark) 0.55f else 0.14f)
                )
                .clip(RoundedCornerShape(16.dp))
                .background(MiniPlayerSurface)
                .testTag("mini_player_dock")
                .semantics {
                    role = Role.Button
                    contentDescription = "Open full player for $title"
                }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onTapExpand() })
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            dragAxisDecided = null
                            totalDx = 0f
                            totalDy = 0f
                        },
                        onDrag = { change, dragAmount ->
                            totalDx += dragAmount.x
                            totalDy += dragAmount.y
                            if (dragAxisDecided == null) {
                                if (abs(totalDy) > axisLockYPx && abs(totalDy) >= abs(totalDx)) {
                                    dragAxisDecided = "vertical"
                                } else if (abs(totalDx) > axisLockXPx && abs(totalDx) > abs(totalDy)) {
                                    dragAxisDecided = "horizontal"
                                }
                            }
                            if (dragAxisDecided == "vertical") {
                                change.consume()
                                onDragUpDelta((-totalDy).coerceAtLeast(0f))
                            } else if (dragAxisDecided == "horizontal") {
                                change.consume()
                            }
                        },
                        onDragEnd = {
                            when (dragAxisDecided) {
                                "vertical" -> onDragUpEnd(-totalDy > openDragPx)
                                "horizontal" -> {
                                    if (totalDx < -swipeTrackPx) onSwipeNext()
                                    else if (totalDx > swipeTrackPx) onSwipePrev()
                                }
                            }
                            dragAxisDecided = null
                        },
                        onDragCancel = {
                            if (dragAxisDecided == "vertical") onDragUpEnd(false)
                            dragAxisDecided = null
                        }
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = if (onClose != null) 0.dp else 4.dp, top = 8.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtworkBox(
                        trackUri = state.currentTrack?.uri,
                        iconTint = accent.primary,
                        boxSize = 44.dp,
                        shape = RoundedCornerShape(9.dp),
                        backgroundColor = SurfaceArtInactive,
                        iconSize = 19.dp
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        key(state.currentTrack?.id) {
                            Text(
                                text = title,
                                fontFamily = OutfitFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp,
                                letterSpacing = (-0.2).sp,
                                color = TextPrimary,
                                maxLines = 1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .basicMarquee(
                                        iterations = if (state.isPlaying) Int.MAX_VALUE else 0,
                                        animationMode = MarqueeAnimationMode.Immediately,
                                        repeatDelayMillis = 1500,
                                        initialDelayMillis = 1100,
                                        spacing = MarqueeSpacing(36.dp),
                                        velocity = 28.dp
                                    )
                            )
                        }
                        Text(
                            text = metaText,
                            style = TextStyle(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (effectsActive) accent.primary else TextMuted,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    SharpIconButton(
                        onClick = onTogglePlayPause,
                        contentDescriptionText = if (state.isPlaying) "Pause" else "Play",
                        testTagName = "mini_play_button",
                        touchSize = 48.dp
                    ) {
                        AnimatedContent(
                            targetState = state.isPlaying,
                            transitionSpec = {
                                (fadeIn(tween(100)) + scaleIn(initialScale = 0.78f)) togetherWith
                                    (fadeOut(tween(80)) + scaleOut(targetScale = 0.80f))
                            },
                            label = "miniPlayPauseMorph"
                        ) { playing ->
                            if (playing) {
                                ScreenshotPauseIcon(color = TextPrimary, size = 24.dp)
                            } else {
                                ScreenshotPlayIcon(color = TextPrimary, size = 24.dp)
                            }
                        }
                    }

                    if (state.queue.size > 1) {
                        SharpIconButton(
                            onClick = onSwipeNext,
                            contentDescriptionText = "Next Track",
                            testTagName = "mini_next_button",
                            touchSize = 48.dp
                        ) {
                            ScreenshotDoubleNextIcon(
                                color = TextPrimary,
                                size = 22.dp
                            )
                        }
                    }

                    if (onClose != null) {
                        SharpIconButton(
                            onClick = onClose,
                            contentDescriptionText = "Close and stop music",
                            testTagName = "mini_close_button",
                            touchSize = 48.dp
                        ) {
                            ScreenshotCloseIcon(
                                color = TextMuted,
                                size = 18.dp
                            )
                        }
                    }
                }
            }

            MiniProgressStrip(progressFlow = progressFlow)
        }
    }
}

@Composable
private fun MiniProgressStrip(progressFlow: StateFlow<PlaybackProgress>) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val palette = NexaTheme.colors
    val accent = LocalAppAccent.current
    val frac = if (progress.durationMs > 0L) {
        (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 2.dp)
            .height(2.5.dp)
            .clip(CircleShape)
            .background(
                if (palette.isDark) Color.White.copy(alpha = 0.14f)
                else palette.inkPrimary.copy(alpha = 0.12f)
            )
    ) {
        if (frac > 0.002f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(accent.primary)
            )
        }
    }
}

/**
 * Apple Music-inspired Full-Screen Player:
 * Living ambient gradient derived strictly from the active track's embedded artwork,
 * oversized spring-scaled hero cover art, effortless 1-tap studio Speed/Pitch/Reverb deck,
 * capsule seekbar, bold transport controls, and frosted pill utility dock.
 */
@Composable
fun FullPlayerScreen(
    state: MusicPlayerUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    onHeaderDragDownDelta: (Float) -> Unit,
    onHeaderDragDownEnd: (Boolean) -> Unit,
    onLoadAudioClick: () -> Unit,
    onExportCurrentTrack: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenEqualizerSheet: () -> Unit,
    onOpenSleepTimerDialog: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onToggleLinkTempoPitch: () -> Unit,
    onTempoFractionChange: (Float) -> Unit,
    onTempoStep: (Float) -> Unit,
    onTempoReset: () -> Unit,
    onOpenTempoInput: () -> Unit,
    onPitchFractionChange: (Float) -> Unit,
    onPitchStep: (Int) -> Unit,
    onPitchReset: () -> Unit,
    onOpenPitchInput: () -> Unit,
    onToggleReverb: () -> Unit,
    onSelectReverbPreset: (ReverbPreset) -> Unit,
    onReverbWetMixChange: (Float) -> Unit,
    onReverbDryMixChange: (Float) -> Unit,
    onReverbRoomSizeChange: (Float) -> Unit,
    onApplyQuickPreset: (QuickEffectPreset) -> Unit,
    onResetReverb: () -> Unit,
    onResetAllEffects: () -> Unit,
    onSaveCustomMixClick: () -> Unit = {},
    onApplyCustomMixPreset: (CustomEffectMixPreset) -> Unit = {},
    onDeleteCustomMixPreset: (String) -> Unit = {},
    onShareCurrentTrack: () -> Unit = {},
    onShowCurrentInfo: () -> Unit = {},
    onSeekToMs: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleShuffle: () -> Unit,
    isCurrentFavorite: Boolean = false,
    onToggleFavoriteCurrent: () -> Unit = {},
    onAddCurrentToPlaylist: () -> Unit = {},
    speedChangerEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = LocalAppAccent.current
    val context = LocalContext.current
    var topMenuExpanded by remember { mutableStateOf(false) }
    var showEffectsPanel by remember { mutableStateOf(false) }
    var showLyricsPanel by remember { mutableStateOf(false) }
    val hasLyrics = state.currentTrackLyrics != null && state.currentTrackLyrics.lines.isNotEmpty()
    LaunchedEffect(speedChangerEnabled) {
        if (!speedChangerEnabled) showEffectsPanel = false
    }
    LaunchedEffect(state.currentTrack?.id, hasLyrics) {
        if (!hasLyrics) showLyricsPanel = false
    }
    var reverbDrawerExpanded by remember { mutableStateOf(false) }
    var headerDragDy by remember { mutableFloatStateOf(0f) }

    // Synchronous cache hit on frame 0 so opening from Mini Player or skipping feels instant
    val currentTrackUriKey = state.currentTrack?.uri
    var glassBackdrops by remember(currentTrackUriKey) {
        mutableStateOf(TrackArtworkLoader.getCachedPlayerGlassBackdrops(currentTrackUriKey))
    }
    var resolvedArtUri by remember(currentTrackUriKey) {
        mutableStateOf(if (glassBackdrops != null) currentTrackUriKey else null)
    }
    var lastKnownAspectRatio by remember {
        mutableFloatStateOf(
            glassBackdrops?.aspectRatio
                ?: TrackArtworkLoader.getCachedAspectRatio(currentTrackUriKey)
                ?: 1f
        )
    }
    LaunchedEffect(currentTrackUriKey) {
        if (glassBackdrops == null && !currentTrackUriKey.isNullOrBlank()) {
            glassBackdrops = TrackArtworkLoader.extractPlayerGlassBackdrops(context, currentTrackUriKey)
        }
        val knownRatio = glassBackdrops?.aspectRatio
            ?: TrackArtworkLoader.getCachedAspectRatio(currentTrackUriKey)
        if (knownRatio != null && knownRatio > 0f) {
            lastKnownAspectRatio = knownRatio
        }
        resolvedArtUri = currentTrackUriKey
    }

    val sheetDark = Color(0xFF151618)
    val midDark = Color(0xFF101113)
    val obsidianDark = Color(0xFF0A0A0A)

    // Spring-bounced favorite animation
    val favScale = remember { Animatable(1f) }
    var favMounted by remember { mutableStateOf(false) }
    LaunchedEffect(isCurrentFavorite) {
        if (!favMounted) {
            favMounted = true
            return@LaunchedEffect
        }
        favScale.snapTo(0.72f)
        favScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.42f,
                stiffness = 520f
            )
        )
    }

    val effectsActive = remember(
        state.tempoPercent,
        state.pitchSemitones,
        state.reverbEnabled,
        state.equalizer.enabled
    ) {
        abs(state.tempoPercent - 100f) >= 0.5f ||
            abs(state.pitchSemitones) >= 0.004f ||
            state.reverbEnabled ||
            state.equalizer.enabled
    }

    val isSleepEndOfTrack = state.sleepTimerSelectedMinutes == DspEngineController.SLEEP_TIMER_END_OF_TRACK
    val sleepActive = isSleepEndOfTrack || state.sleepTimerRemainingSec > 0
    val dismissDragPx = with(LocalDensity.current) { 56.dp.toPx() }
    val presetControlBg = Color.White.copy(alpha = 0.14f)
    val softWhitePillBg = Color.White.copy(alpha = 0.88f)
    val darkOnWhitePill = Color(0xFF141518)
    val whitePrimary = Color.White
    val whiteSecondary = Color.White.copy(alpha = 0.72f)

    val stageMode = when {
        speedChangerEnabled && showEffectsPanel -> 1
        hasLyrics && showLyricsPanel -> 2
        else -> 0
    }
    val currentUri = state.currentTrack?.uri
    val showNoArtworkNote = currentUri.isNullOrBlank() || (resolvedArtUri == currentUri && glassBackdrops == null)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to sheetDark,
                        0.52f to midDark,
                        1.0f to obsidianDark
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        val aspectRatio = glassBackdrops?.aspectRatio
            ?: TrackArtworkLoader.getCachedAspectRatio(currentTrackUriKey)
            ?: lastKnownAspectRatio
        val isWideLayout = maxWidth > maxHeight && maxWidth >= 560.dp
        val heroBottomLimit = (maxHeight * 0.58f).coerceIn(260.dp, 540.dp)
        val isWideLandscape = aspectRatio > 1.18f
        val isSquareCover = aspectRatio in 0.88f..1.18f
        val outputRoute = rememberAudioOutputRoute()
        val outputDisplayLabel = when (outputRoute.kind) {
            AudioOutputKind.SPEAKER -> stringResource(R.string.output_this_phone)
            AudioOutputKind.WIRED -> stringResource(R.string.output_wired_audio)
            AudioOutputKind.BLUETOOTH -> outputRoute.label.ifBlank { stringResource(R.string.output_bluetooth) }
        }
        val outputContentDesc = stringResource(R.string.output_switcher_desc, outputDisplayLabel)
        val nowPlayingStr = stringResource(R.string.now_playing)
        val speedAndEffectsStr = stringResource(R.string.speed_and_effects)
        val speedAndFxShortStr = stringResource(R.string.speed_and_fx_short)
        val artworkStr = stringResource(R.string.artwork)
        val lyricsStr = stringResource(R.string.lyrics)
        val unknownArtistStr = stringResource(R.string.unknown_artist)
        val notPlayingStr = stringResource(R.string.not_playing)
        val sleepEndOfTrackStr = stringResource(R.string.sleep_end_of_track)

        // Per-resolution full-width hero framing (all anchored flush from the top edge):
        // - Wide/landscape (16:9): Option B (~45% height) preserving more left/right edges, paired with a richer dark glassy gradient behind title & controls
        // - Square (1:1) & Portrait (like JHOL): preserved full-bleed (~57% height) ending cleanly right above the song title
        val targetArtworkHeight = when {
            isWideLandscape -> (maxHeight * 0.45f).coerceIn(280.dp, maxHeight * 0.46f)
            isSquareCover -> (maxHeight * 0.57f).coerceAtLeast(maxWidth * 1.16f).coerceAtMost(maxHeight * 0.60f)
            else -> heroBottomLimit
        }
        val artworkHeight by animateDpAsState(
            targetValue = targetArtworkHeight,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            label = "heroArtworkHeight"
        )
        val artworkContentScale = ContentScale.Crop
        val artworkAlignment = if (isWideLandscape) Alignment.Center else Alignment.TopCenter
        val lowerMirrorTop = (artworkHeight * 0.64f).coerceAtLeast(0.dp)
        val lowerMirrorHeight = (maxHeight - lowerMirrorTop).coerceAtLeast(140.dp)
        val extraScrim = glassBackdrops?.extraScrimAlpha ?: 0f

        // Stage 0 only: BitChord-style vertically mirrored luminous liquid glass + shape-aware hero artwork.
        // Hidden cleanly when Speed & FX or Lyrics stage is open so no artwork or note icon shows behind toggles.
        AnimatedVisibility(
            visible = stageMode == 0 || isWideLayout,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                val activeGlass = glassBackdrops
                if (activeGlass != null) {
                    // 1. Deep full-screen ambient base so zero dark gap ever appears during transitions
                    val ambientModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.18f
                                scaleY = 1.18f
                            }
                            .blur(36.dp, BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.18f
                                scaleY = 1.18f
                            }
                    }
                    Image(
                        bitmap = activeGlass.heavy,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = ambientModifier
                    )

                    // 2. Lower vertically mirrored liquid glass reflection continuing seamlessly down to the bottom edge
                    // Bottom edge of the cover continues behind the title, center behind seekbar/controls, top sky glows at bottom dock
                    val baseLowerMirror = Modifier
                        .fillMaxWidth()
                        .height(lowerMirrorHeight)
                        .offset(y = lowerMirrorTop)
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            scaleX = 1.08f
                            scaleY = -1.08f
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            // Remember scaleY is flipped: bottom of unflipped canvas maps to the top edge under the artwork
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Black,
                                        0.84f to Color.Black,
                                        1.00f to Color.Transparent
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    val lowerMirrorModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        baseLowerMirror.blur(26.dp, BlurredEdgeTreatment.Unbounded)
                    } else {
                        baseLowerMirror
                    }
                    Image(
                        bitmap = activeGlass.heavy,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        modifier = lowerMirrorModifier
                    )

                    // 3. Adaptive dark glassy veil:
                    // - Wide 16:9 uses a richer dark smoky gradient behind the title, seekbar & timestamps (no flat slab)
                    // - Square/portrait keeps JHOL's vibrant luminous glow with crisp control readability
                    val scrimStops = if (isWideLandscape) {
                        arrayOf(
                            0.00f to Color(0xFF0A0B0E).copy(alpha = 0.08f),
                            0.30f to Color(0xFF0A0B0E).copy(alpha = 0.06f + extraScrim * 0.4f),
                            0.42f to Color(0xFF0C0D11).copy(alpha = 0.34f + extraScrim * 0.7f),
                            0.58f to Color(0xFF0B0C10).copy(alpha = 0.56f + extraScrim * 0.7f),
                            0.78f to Color(0xFF090A0D).copy(alpha = 0.68f + extraScrim * 0.6f),
                            1.00f to Color(0xFF08090C).copy(alpha = 0.74f + extraScrim * 0.5f)
                        )
                    } else {
                        arrayOf(
                            0.00f to Color(0xFF0A0B0E).copy(alpha = 0.06f),
                            0.38f to Color(0xFF0A0B0E).copy(alpha = 0.03f + extraScrim * 0.45f),
                            0.56f to Color(0xFF0A0B0E).copy(alpha = 0.14f + extraScrim * 0.85f),
                            0.78f to Color(0xFF090A0D).copy(alpha = 0.24f + extraScrim),
                            1.00f to Color(0xFF08090C).copy(alpha = 0.32f + extraScrim)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(colorStops = scrimStops))
                    )
                }

                if (!isWideLayout) {
                    FullBleedPlayerArtwork(
                        trackUri = currentUri,
                        mediumBlurredArtwork = activeGlass?.medium,
                        fadeBottomColor = midDark,
                        hasArtworkFallbackTint = if (activeGlass != null) Color.Transparent else sheetDark,
                        showNoArtworkNote = showNoArtworkNote,
                        contentScale = artworkContentScale,
                        contentAlignment = artworkAlignment,
                        fadeTopEdge = false,
                        fadeSideEdges = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(artworkHeight)
                            .align(Alignment.TopCenter)
                    )
                }
            }
        }

        val headerContent: @Composable () -> Unit = {
            // Minimal centered drag-handle header (no collapse arrow, no top-right 3-dots)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_header_drag_area")
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { headerDragDy = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                headerDragDy += dragAmount
                                onHeaderDragDownDelta(headerDragDy.coerceAtLeast(0f))
                            },
                            onDragEnd = {
                                onHeaderDragDownEnd(headerDragDy > dismissDragPx)
                                headerDragDy = 0f
                            },
                            onDragCancel = {
                                onHeaderDragDownEnd(false)
                                headerDragDy = 0f
                            }
                        )
                    }
                    .padding(top = 10.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.62f))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sleepActive) accent.primary.copy(alpha = 0.24f) else Color.Transparent)
                        .testTag("player_header_status_pill")
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (sleepActive) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = accent.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = when {
                                isSleepEndOfTrack -> sleepEndOfTrackStr
                                state.sleepTimerRemainingSec > 0 ->
                                    "Sleep · ${formatTimeSec(state.sleepTimerRemainingSec)}"
                                showEffectsPanel && speedChangerEnabled -> speedAndEffectsStr
                                showLyricsPanel && hasLyrics -> lyricsStr
                                else -> nowPlayingStr
                            },
                            style = TextStyle(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.1.sp,
                                color = if (sleepActive) accent.primary else Color.White.copy(alpha = 0.88f),
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        val stageContent: @Composable (Modifier) -> Unit = { stageMod ->
            // Upper Stage: Open Hero Artwork View (draggable down to minimize) <-> Speed/FX Deck <-> Synced Lyrics
            Box(modifier = stageMod) {
                AnimatedContent(
                    targetState = stageMode,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240))) togetherWith
                            (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)))
                    },
                    label = "playerUpperStage"
                ) { mode ->
                    when (mode) {
                        1 -> StudioEffectsPanel(
                            state = state,
                            reverbExpanded = reverbDrawerExpanded,
                            onToggleReverbExpanded = { reverbDrawerExpanded = !reverbDrawerExpanded },
                            onOpenSettingsSheet = onOpenSettingsSheet,
                            onTempoFractionChange = onTempoFractionChange,
                            onTempoStep = onTempoStep,
                            onTempoReset = onTempoReset,
                            onOpenTempoInput = onOpenTempoInput,
                            onPitchFractionChange = onPitchFractionChange,
                            onPitchStep = onPitchStep,
                            onPitchReset = onPitchReset,
                            onOpenPitchInput = onOpenPitchInput,
                            onToggleReverb = onToggleReverb,
                            onSelectReverbPreset = onSelectReverbPreset,
                            onReverbWetMixChange = onReverbWetMixChange,
                            onReverbDryMixChange = onReverbDryMixChange,
                            onReverbRoomSizeChange = onReverbRoomSizeChange,
                            onApplyQuickPreset = onApplyQuickPreset,
                            onResetReverb = onResetReverb,
                            onResetAllEffects = onResetAllEffects,
                            onSaveCustomMixClick = onSaveCustomMixClick,
                            onApplyCustomMixPreset = onApplyCustomMixPreset,
                            onDeleteCustomMixPreset = onDeleteCustomMixPreset
                        )
                        2 -> {
                            val lyrics = state.currentTrackLyrics
                            if (lyrics != null) {
                                LyricsStagePanel(
                                    lyrics = lyrics,
                                    progressFlow = progressFlow,
                                    onSeekToMs = onSeekToMs
                                )
                            }
                        }
                        else -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = { headerDragDy = 0f },
                                        onVerticalDrag = { change, dragAmount ->
                                            if (dragAmount > 0f || headerDragDy > 0f) {
                                                change.consume()
                                                headerDragDy += dragAmount
                                                onHeaderDragDownDelta(headerDragDy.coerceAtLeast(0f))
                                            }
                                        },
                                        onDragEnd = {
                                            onHeaderDragDownEnd(headerDragDy > dismissDragPx)
                                            headerDragDy = 0f
                                        },
                                        onDragCancel = {
                                            onHeaderDragDownEnd(false)
                                            headerDragDy = 0f
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isWideLayout) {
                                val cardModifier = Modifier
                                    .fillMaxSize(0.92f)
                                    .clip(RoundedCornerShape(22.dp))
                                FullBleedPlayerArtwork(
                                    trackUri = currentUri,
                                    mediumBlurredArtwork = glassBackdrops?.medium,
                                    fadeBottomColor = Color.Transparent,
                                    hasArtworkFallbackTint = if (glassBackdrops != null) Color.Transparent else sheetDark,
                                    showNoArtworkNote = showNoArtworkNote,
                                    contentScale = if (isWideLandscape) ContentScale.Crop else ContentScale.Crop,
                                    contentAlignment = artworkAlignment,
                                    fadeTopEdge = false,
                                    fadeSideEdges = false,
                                    modifier = cardModifier
                                )
                            }
                        }
                    }
                }
            }
        }

        val controlsContent: @Composable () -> Unit = {
            // Bottom Anchored Title, Actions (Fav + Playlist + 3-Dots), Seekbar, Transport & Utility Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = if (isWideLayout) 12.dp else 8.dp)
            ) {
                // Title & Artist on Left + Favorite, Add-to-Playlist & 3-Dots grouped on Right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val titleText = state.currentTrack?.title ?: notPlayingStr
                        val titleStyle = TextStyle(
                            fontFamily = OutfitFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp,
                            letterSpacing = (-0.5).sp,
                            color = whitePrimary
                        )
                        val titleMeasurer = rememberTextMeasurer()
                        key(state.currentTrack?.id) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val titleOverflows = remember(titleText, constraints.maxWidth) {
                                    titleMeasurer.measure(text = titleText, style = titleStyle).size.width > constraints.maxWidth
                                }
                                val edgeFadeModifier = if (titleOverflows) {
                                    Modifier
                                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                        .drawWithContent {
                                            drawContent()
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    colorStops = arrayOf(
                                                        0.00f to Color.Transparent,
                                                        0.09f to Color.Black,
                                                        0.88f to Color.Black,
                                                        1.00f to Color.Transparent
                                                    )
                                                ),
                                                blendMode = BlendMode.DstIn
                                            )
                                        }
                                } else {
                                    Modifier
                                }
                                Text(
                                    text = titleText,
                                    style = titleStyle,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(edgeFadeModifier)
                                        .basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            animationMode = MarqueeAnimationMode.Immediately,
                                            repeatDelayMillis = 1400,
                                            initialDelayMillis = 900,
                                            spacing = MarqueeSpacing(44.dp),
                                            velocity = 34.dp
                                        )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        val artistLine = state.currentTrack?.artist?.takeIf { it.isNotBlank() } ?: unknownArtistStr
                        Text(
                            text = artistLine,
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.5.sp,
                            color = whiteSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.currentTrack != null) {
                            SharpIconButton(
                                onClick = onToggleFavoriteCurrent,
                                contentDescriptionText = if (isCurrentFavorite) "Remove from Favorites" else "Add to Favorites",
                                testTagName = "player_favorite_button",
                                touchSize = 48.dp
                            ) {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = favScale.value
                                        scaleY = favScale.value
                                    }
                                ) {
                                    PlayerFavoriteIcon(
                                        filled = isCurrentFavorite,
                                        color = if (isCurrentFavorite) accent.primary else whitePrimary,
                                        size = 23.dp
                                    )
                                }
                            }
                            SharpIconButton(
                                onClick = onAddCurrentToPlaylist,
                                contentDescriptionText = "Add to Playlist",
                                testTagName = "player_add_playlist_button",
                                touchSize = 48.dp
                            ) {
                                PlayerPlaylistAddIcon(
                                    color = whitePrimary,
                                    size = 24.dp
                                )
                            }
                        }

                        Box {
                            SharpIconButton(
                                onClick = { topMenuExpanded = true },
                                contentDescriptionText = "Player Options",
                                testTagName = "player_menu_button",
                                touchSize = 48.dp
                            ) {
                                PlayerMoreDotsIcon(
                                    color = whitePrimary,
                                    size = 24.dp
                                )
                            }

                            val sleepBadge = when {
                                isSleepEndOfTrack -> "End of track"
                                state.sleepTimerRemainingSec > 0 -> formatTimeSec(state.sleepTimerRemainingSec)
                                else -> null
                            }

                            DropdownMenu(
                                expanded = topMenuExpanded,
                                onDismissRequest = { topMenuExpanded = false },
                                containerColor = SurfaceMenu,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        MenuRowLabel(
                                            label = "Sleep Timer",
                                            badge = sleepBadge,
                                            accentColor = accent.primary
                                        )
                                    },
                                    onClick = {
                                        topMenuExpanded = false
                                        onOpenSleepTimerDialog()
                                    }
                                )
                                if (state.currentTrack != null) {
                                    DropdownMenuItem(
                                        text = { MenuRowLabel("Share Track", null, accent.primary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            onShareCurrentTrack()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { MenuRowLabel("Track Info", null, accent.primary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            onShowCurrentInfo()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { MenuRowLabel("Load MP3 / WAV", null, accent.primary) },
                                    onClick = {
                                        topMenuExpanded = false
                                        onLoadAudioClick()
                                    }
                                )
                                if (speedChangerEnabled) {
                                    HorizontalDivider(color = BorderSheet, thickness = 0.75.dp)
                                    if (state.currentTrack != null) {
                                        DropdownMenuItem(
                                            text = { MenuRowLabel("Export with Effects", null, accent.primary) },
                                            onClick = {
                                                topMenuExpanded = false
                                                onExportCurrentTrack()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            MenuRowLabel(
                                                label = if (state.linkTempoAndPitch) "Unlink Tempo & Pitch" else "Link Tempo & Pitch",
                                                badge = if (state.linkTempoAndPitch) "ON" else null,
                                                accentColor = accent.primary
                                            )
                                        },
                                        onClick = {
                                            topMenuExpanded = false
                                            onToggleLinkTempoPitch()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { MenuRowLabel("Reset All Effects", null, accent.primary) },
                                        onClick = {
                                            topMenuExpanded = false
                                            onResetAllEffects()
                                        }
                                    )
                                }
                                HorizontalDivider(color = BorderSheet, thickness = 0.75.dp)
                                DropdownMenuItem(
                                    text = { MenuRowLabel("Settings", null, accent.primary) },
                                    onClick = {
                                        topMenuExpanded = false
                                        onOpenSettingsSheet()
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (speedChangerEnabled) 6.dp else 14.dp))

                // Sleek capsule progress bar matching reference, filled with active app theme accent
                PlayerSeekbarSection(
                    progressFlow = progressFlow,
                    onSeekToMs = onSeekToMs,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Hero 3-button transport row matching reference screenshot:
                // << (Previous Track), Play/Pause, >> (Next Track)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SharpIconButton(
                        onClick = onPreviousTrack,
                        contentDescriptionText = "Previous Track",
                        testTagName = "prev_track_button",
                        touchSize = 64.dp
                    ) {
                        ScreenshotDoublePrevIcon(
                            color = whitePrimary,
                            size = 44.dp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .testTag("play_pause_button")
                            .semantics {
                                contentDescription = if (state.isPlaying) "Pause" else "Play"
                            }
                            .premiumClickable(
                                pressScale = 0.86f,
                                role = Role.Button,
                                onClick = onTogglePlayPause
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = state.isPlaying,
                            transitionSpec = {
                                (fadeIn(tween(110)) + scaleIn(
                                    initialScale = 0.72f,
                                    animationSpec = spring(
                                        dampingRatio = 0.55f,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )) togetherWith (fadeOut(tween(80)) + scaleOut(targetScale = 0.76f))
                            },
                            label = "playPauseMorph"
                        ) { playing ->
                            if (playing) {
                                ScreenshotPauseIcon(color = whitePrimary, size = 50.dp)
                            } else {
                                ScreenshotPlayIcon(color = whitePrimary, size = 50.dp)
                            }
                        }
                    }

                    SharpIconButton(
                        onClick = onNextTrack,
                        contentDescriptionText = "Next Track",
                        testTagName = "next_track_button",
                        touchSize = 64.dp
                    ) {
                        ScreenshotDoubleNextIcon(
                            color = whitePrimary,
                            size = 44.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Airy bottom utility dock with cohesive bold rounded glyphs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (speedChangerEnabled) {
                        Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)
                    } else {
                        Arrangement.SpaceBetween
                    }
                ) {
                    // Shuffle
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("shuffle_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = if (state.shuffleEnabled) "Shuffle: On" else "Shuffle: Off"
                            }
                            .premiumClickable(pressScale = 0.90f, onClick = onToggleShuffle),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (state.shuffleEnabled) presetControlBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayerShuffleIcon(
                                isShuffleOn = state.shuffleEnabled,
                                color = if (state.shuffleEnabled) whitePrimary else whiteSecondary,
                                size = 21.dp
                            )
                        }
                    }

                    // Repeat
                    val repeatDesc = when (state.repeatMode) {
                        RepeatModeState.OFF -> "Repeat: Off"
                        RepeatModeState.ALL -> "Repeat: All"
                        RepeatModeState.ONE -> "Repeat: One"
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("repeat_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = repeatDesc
                            }
                            .premiumClickable(pressScale = 0.90f, onClick = onCycleRepeat),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (state.repeatMode != RepeatModeState.OFF) presetControlBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayerRepeatIcon(
                                mode = state.repeatMode,
                                color = if (state.repeatMode != RepeatModeState.OFF) whitePrimary else whiteSecondary,
                                size = 21.dp
                            )
                        }
                    }

                    if (speedChangerEnabled) {
                        val effectsPillBg = when {
                            showEffectsPanel -> softWhitePillBg
                            effectsActive -> Color.White.copy(alpha = 0.24f)
                            else -> presetControlBg
                        }
                        val effectsPillContent = if (showEffectsPanel) darkOnWhitePill else whitePrimary
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(effectsPillBg)
                                    .testTag("effects_toggle_button")
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = if (showEffectsPanel) "Show Album Artwork" else "Show Speed and Effects"
                                    }
                                    .premiumClickable(pressScale = 0.93f) {
                                        val next = !showEffectsPanel
                                        showEffectsPanel = next
                                        if (next) showLyricsPanel = false
                                    }
                                    .padding(horizontal = 13.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showEffectsPanel) Icons.Rounded.Album else Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = effectsPillContent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (showEffectsPanel) artworkStr else speedAndFxShortStr,
                                        fontFamily = InterFont,
                                        fontWeight = if (showEffectsPanel || effectsActive) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = effectsPillContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (hasLyrics) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .testTag("lyrics_toggle_button")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = if (showLyricsPanel) "Hide Lyrics" else "Show Lyrics"
                                }
                                .premiumClickable(pressScale = 0.90f) {
                                    val next = !showLyricsPanel
                                    showLyricsPanel = next
                                    if (next) showEffectsPanel = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (showLyricsPanel) presetControlBg else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lyrics,
                                    contentDescription = null,
                                    tint = if (showLyricsPanel) whitePrimary else whiteSecondary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }

                    // Equalizer Sheet
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("eq_quick_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = if (state.equalizer.enabled) "Equalizer: On" else "Equalizer"
                            }
                            .premiumClickable(pressScale = 0.90f, onClick = onOpenEqualizerSheet),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (state.equalizer.enabled) presetControlBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayerEqualizerIcon(
                                color = if (state.equalizer.enabled) whitePrimary else whiteSecondary,
                                size = 21.dp
                            )
                        }
                    }

                    // Up Next Queue
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("playing_next_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = "Up Next Queue"
                            }
                            .premiumClickable(pressScale = 0.90f, onClick = onOpenQueueSheet),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayerQueueIcon(
                            color = whitePrimary,
                            size = 22.dp
                        )
                    }
                }

                // Live audio output switcher matching reference placement below bottom utility dock
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .testTag("audio_output_switcher_button")
                            .semantics {
                                role = Role.Button
                                contentDescription = outputContentDesc
                            }
                            .premiumClickable(pressScale = 0.93f) {
                                openMediaOutputSwitcher(context)
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when (outputRoute.kind) {
                                AudioOutputKind.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                AudioOutputKind.WIRED -> Icons.Rounded.Headphones
                                AudioOutputKind.SPEAKER -> Icons.Rounded.Speaker
                            },
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = outputDisplayLabel,
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isWideLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stageContent(
                    Modifier
                        .weight(0.46f)
                        .fillMaxSize()
                        .padding(end = 12.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.Center
                ) {
                    headerContent()
                    Spacer(modifier = Modifier.height(6.dp))
                    controlsContent()
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                headerContent()
                stageContent(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                controlsContent()
            }
        }
    }
}

@Composable
private fun MenuRowLabel(
    label: String,
    badge: String?,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterFont,
            fontSize = 14.sp,
            fontWeight = if (badge != null) FontWeight.Bold else FontWeight.Medium,
            color = if (badge != null) accentColor else TextPrimary
        )
        if (badge != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = badge,
                style = TextStyle(
                    fontFamily = OutfitFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

@Composable
private fun StudioEffectsPanel(
    state: MusicPlayerUiState,
    reverbExpanded: Boolean,
    onToggleReverbExpanded: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onTempoFractionChange: (Float) -> Unit,
    onTempoStep: (Float) -> Unit,
    onTempoReset: () -> Unit,
    onOpenTempoInput: () -> Unit,
    onPitchFractionChange: (Float) -> Unit,
    onPitchStep: (Int) -> Unit,
    onPitchReset: () -> Unit,
    onOpenPitchInput: () -> Unit,
    onToggleReverb: () -> Unit,
    onSelectReverbPreset: (ReverbPreset) -> Unit,
    onReverbWetMixChange: (Float) -> Unit,
    onReverbDryMixChange: (Float) -> Unit,
    onReverbRoomSizeChange: (Float) -> Unit,
    onApplyQuickPreset: (QuickEffectPreset) -> Unit,
    onResetReverb: () -> Unit,
    onResetAllEffects: () -> Unit,
    onSaveCustomMixClick: () -> Unit,
    onApplyCustomMixPreset: (CustomEffectMixPreset) -> Unit,
    onDeleteCustomMixPreset: (String) -> Unit
) {
    val palette = NexaTheme.colors
    val accent = LocalAppAccent.current
    val cardBg = if (palette.isDark) palette.surfaceElevated.copy(alpha = 0.92f) else palette.cardBg.copy(alpha = 0.94f)
    val controlBg = if (palette.isDark) Color.White.copy(alpha = 0.08f) else palette.pillBg
    val arrowRotation by animateFloatAsState(
        targetValue = if (reverbExpanded) 90f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "reverbArrowRotation"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Tempo & Pitch Theme-Matched Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .padding(vertical = 12.dp)
        ) {
            // Tempo Block
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp)
            ) {
                Text(
                    text = "Tempo",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.inkPrimary,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(controlBg)
                        .testTag("tempo_value_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Edit tempo percentage"
                        }
                        .premiumClickable(pressScale = 0.93f, onClick = onOpenTempoInput)
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${state.tempoPercent.roundToInt()}%",
                        style = TextStyle(
                            fontFamily = OutfitFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = if (abs(state.tempoPercent - 100f) >= 0.5f) accent.primary else palette.inkPrimary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }

                SharpIconButton(
                    onClick = onTempoReset,
                    contentDescriptionText = "Reset Tempo to 100%",
                    testTagName = "tempo_reset_button",
                    touchSize = 48.dp,
                    visualCircleSize = 32.dp,
                    visualCircleColor = controlBg,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = palette.inkSilver,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SharpIconButton(
                    onClick = { onTempoStep(-1f) },
                    contentDescriptionText = "Decrease Tempo",
                    testTagName = "tempo_minus_button",
                    touchSize = 48.dp,
                    visualCircleSize = 30.dp,
                    visualCircleColor = controlBg,
                    repeatOnHold = true
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                CenterOriginSleekSlider(
                    fraction = tempoToFraction(state.tempoPercent),
                    onFractionChange = onTempoFractionChange,
                    trackHeightDp = state.sliderThicknessDp,
                    contentDescriptionText = "Tempo Slider",
                    testTagName = "tempo_slider",
                    modifier = Modifier.weight(1f)
                )

                SharpIconButton(
                    onClick = { onTempoStep(1f) },
                    contentDescriptionText = "Increase Tempo",
                    testTagName = "tempo_plus_button",
                    touchSize = 48.dp,
                    visualCircleSize = 30.dp,
                    visualCircleColor = controlBg,
                    repeatOnHold = true
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.75.dp,
                color = palette.lineSubtle,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // Pitch Block
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp)
            ) {
                Text(
                    text = "Pitch",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.inkPrimary,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(controlBg)
                        .testTag("pitch_value_button")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Edit pitch semitones"
                        }
                        .premiumClickable(pressScale = 0.93f, onClick = onOpenPitchInput)
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatPitch(state.pitchSemitones),
                        style = TextStyle(
                            fontFamily = OutfitFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = if (abs(state.pitchSemitones) >= 0.004f) accent.primary else palette.inkPrimary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }

                SharpIconButton(
                    onClick = onPitchReset,
                    contentDescriptionText = "Reset Pitch to 0.00",
                    testTagName = "pitch_reset_button",
                    touchSize = 48.dp,
                    visualCircleSize = 32.dp,
                    visualCircleColor = controlBg,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = palette.inkSilver,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SharpIconButton(
                    onClick = { onPitchStep(-1) },
                    contentDescriptionText = "Decrease Pitch",
                    testTagName = "pitch_minus_button",
                    touchSize = 48.dp,
                    visualCircleSize = 30.dp,
                    visualCircleColor = controlBg,
                    repeatOnHold = true
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                CenterOriginSleekSlider(
                    fraction = pitchToFraction(state.pitchSemitones),
                    onFractionChange = onPitchFractionChange,
                    trackHeightDp = state.sliderThicknessDp,
                    contentDescriptionText = "Pitch Slider",
                    testTagName = "pitch_slider",
                    modifier = Modifier.weight(1f)
                )

                SharpIconButton(
                    onClick = { onPitchStep(1) },
                    contentDescriptionText = "Increase Pitch",
                    testTagName = "pitch_plus_button",
                    touchSize = 48.dp,
                    visualCircleSize = 30.dp,
                    visualCircleColor = controlBg,
                    repeatOnHold = true
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = state.pitchSemitones <= -6f && state.dspQualityMode == DspQualityMode.SMOOTH_LOW_END,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("pitch_quality_hint")
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open Settings to switch to High Precision audio mode for clearer deep pitch"
                        }
                        .premiumClickable(pressScale = 0.98f, onClick = onOpenSettingsSheet)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tip: High Precision mode gives clearer deep pitch",
                        fontFamily = InterFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.inkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Settings",
                        fontFamily = InterFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent.primary
                    )
                }
            }
        }

        // Quick Effect Presets Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickEffectPreset.entries.forEach { preset ->
                val selected = preset == state.activeQuickPreset
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (selected) accent.primary else controlBg)
                        .testTag("quick_preset_${preset.name.lowercase()}")
                        .premiumClickable(pressScale = 0.94f) { onApplyQuickPreset(preset) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        fontFamily = InterFont,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        color = if (selected) accent.onPrimary else palette.inkPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        // User Saved Speed & Sound Mixes Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(accent.tint)
                    .testTag("save_custom_mix_button")
                    .premiumClickable(pressScale = 0.94f, onClick = onSaveCustomMixClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Save Mix",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = accent.primary,
                    maxLines = 1
                )
            }
            state.customMixPresets.forEach { mix ->
                val matchesMix = abs(state.tempoPercent - mix.tempoPercent) < 0.5f &&
                    abs(state.pitchSemitones - mix.pitchSemitones) < 0.01f &&
                    state.reverbEnabled == mix.reverbEnabled &&
                    (!state.reverbEnabled || state.reverbPreset == mix.reverbPreset)
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (matchesMix) accent.primary else controlBg)
                        .testTag("custom_mix_preset_${mix.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .premiumClickable(pressScale = 0.94f) {
                                onApplyCustomMixPreset(mix)
                            }
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mix.name,
                            fontFamily = InterFont,
                            fontWeight = if (matchesMix) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (matchesMix) accent.onPrimary else palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Delete mix ${mix.name}"
                            }
                            .premiumClickable(pressScale = 0.88f) {
                                onDeleteCustomMixPreset(mix.id)
                            }
                            .padding(start = 2.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = if (matchesMix) accent.onPrimary.copy(alpha = 0.85f) else palette.inkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Reverb Theme-Matched Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("reverb_expand_button")
                        .premiumClickable(pressScale = 0.96f, onClick = onToggleReverbExpanded)
                        .padding(top = 6.dp, bottom = 6.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Reverb",
                        fontFamily = InterFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = palette.inkPrimary
                    )
                    if (state.reverbEnabled) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent.tint)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = state.reverbPreset.label,
                                fontFamily = InterFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = accent.primary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.graphicsLayer { rotationZ = arrowRotation },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReverbSquareSwitch(
                        checked = state.reverbEnabled,
                        onCheckedChange = onToggleReverb
                    )
                    SharpIconButton(
                        onClick = onResetReverb,
                        contentDescriptionText = "Reset Reverb",
                        testTagName = "reverb_reset_button",
                        touchSize = 48.dp,
                        visualCircleSize = 32.dp,
                        visualCircleColor = controlBg
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = palette.inkSilver,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = reverbExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(thickness = 0.75.dp, color = palette.lineSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReverbPreset.entries.forEach { preset ->
                            val selected = preset == state.reverbPreset && state.reverbEnabled
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(if (selected) accent.primary else controlBg)
                                    .testTag("reverb_space_${preset.name.lowercase()}")
                                    .premiumClickable(pressScale = 0.94f) {
                                        onSelectReverbPreset(preset)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.label,
                                    fontFamily = InterFont,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    color = if (selected) accent.onPrimary else palette.inkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    ReverbMixSliderRow(
                        label = "Wet Mix",
                        valueText = "${(state.reverbWetMix * 100f).roundToInt()}%",
                        fraction = state.reverbWetMix.coerceIn(0f, 1f),
                        trackThicknessDp = state.sliderThicknessDp,
                        testTagName = "reverb_wet_slider",
                        onFractionChange = onReverbWetMixChange
                    )
                    ReverbMixSliderRow(
                        label = "Dry Mix",
                        valueText = "${(state.reverbDryMix * 100f).roundToInt()}%",
                        fraction = state.reverbDryMix.coerceIn(0f, 1f),
                        trackThicknessDp = state.sliderThicknessDp,
                        testTagName = "reverb_dry_slider",
                        onFractionChange = onReverbDryMixChange
                    )
                    ReverbMixSliderRow(
                        label = "Room Size",
                        valueText = "${(state.reverbRoomSize * 100f).roundToInt()}%",
                        fraction = ((state.reverbRoomSize - 0.05f) / 0.93f).coerceIn(0f, 1f),
                        trackThicknessDp = state.sliderThicknessDp,
                        testTagName = "reverb_room_slider",
                        onFractionChange = { frac ->
                            onReverbRoomSizeChange(0.05f + frac * 0.93f)
                        }
                    )
                }
            }
        }

        // Subtle Reset All action at bottom of studio deck
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(controlBg)
                .premiumClickable(pressScale = 0.95f, onClick = onResetAllEffects)
                .padding(horizontal = 18.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Reset All Effects",
                fontFamily = InterFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = palette.inkSilver
            )
        }
    }
}

@Composable
private fun LyricsStagePanel(
    lyrics: TrackLyrics,
    progressFlow: StateFlow<PlaybackProgress>,
    onSeekToMs: (Long) -> Unit
) {
    val palette = NexaTheme.colors
    val accent = LocalAppAccent.current
    val progress by progressFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    val activeLineIndex = remember(lyrics, progress.positionMs) {
        if (!lyrics.isSynced) {
            -1
        } else {
            val pos = progress.positionMs + 150L
            var found = -1
            for (i in lyrics.lines.indices) {
                val t = lyrics.lines[i].timeMs
                if (t != null && t <= pos) {
                    found = i
                }
            }
            found
        }
    }

    LaunchedEffect(activeLineIndex) {
        if (lyrics.isSynced && activeLineIndex >= 0) {
            runCatching {
                listState.animateScrollToItem((activeLineIndex - 1).coerceAtLeast(0))
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("lyrics_viewer_list"),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(lyrics.lines) { idx, line ->
            val isActive = lyrics.isSynced && idx == activeLineIndex
            val isPast = lyrics.isSynced && activeLineIndex >= 0 && idx < activeLineIndex
            val seekMs = line.timeMs
            val lineColor by animateColorAsState(
                targetValue = when {
                    !lyrics.isSynced -> palette.inkPrimary
                    isActive -> accent.primary
                    isPast -> palette.inkSecondary.copy(alpha = 0.45f)
                    else -> palette.inkPrimary.copy(alpha = 0.72f)
                },
                animationSpec = tween(durationMillis = 200),
                label = "lyricLineColor"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (seekMs != null) {
                            Modifier.premiumClickable(pressScale = 0.98f) {
                                onSeekToMs(seekMs)
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = line.text,
                    fontFamily = OutfitFont,
                    fontWeight = when {
                        isActive -> FontWeight.Bold
                        !lyrics.isSynced -> FontWeight.Medium
                        else -> FontWeight.SemiBold
                    },
                    fontSize = if (isActive) 21.sp else 17.sp,
                    lineHeight = if (isActive) 28.sp else 24.sp,
                    color = lineColor
                )
            }
        }
    }
}

@Composable
private fun ReverbMixSliderRow(
    label: String,
    valueText: String,
    fraction: Float,
    trackThicknessDp: Float,
    testTagName: String,
    onFractionChange: (Float) -> Unit
) {
    val palette = NexaTheme.colors
    val controlBg = if (palette.isDark) Color.White.copy(alpha = 0.08f) else palette.pillBg
    val step = 0.05f
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = InterFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = palette.inkSecondary
            )
            Text(
                text = valueText,
                style = TextStyle(
                    fontFamily = OutfitFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    color = palette.inkPrimary,
                    fontFeatureSettings = "tnum"
                )
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SharpIconButton(
                onClick = { onFractionChange((fraction - step).coerceIn(0f, 1f)) },
                contentDescriptionText = "Decrease $label",
                testTagName = "${testTagName}_minus_button",
                touchSize = 48.dp,
                visualCircleSize = 28.dp,
                visualCircleColor = controlBg,
                repeatOnHold = true
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = null,
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }

            UnipolarSleekSlider(
                fraction = fraction,
                onFractionChange = onFractionChange,
                trackHeightDp = trackThicknessDp.coerceAtMost(6f),
                contentDescriptionText = "$label Slider",
                testTagName = testTagName,
                modifier = Modifier.weight(1f)
            )

            SharpIconButton(
                onClick = { onFractionChange((fraction + step).coerceIn(0f, 1f)) },
                contentDescriptionText = "Increase $label",
                testTagName = "${testTagName}_plus_button",
                touchSize = 48.dp,
                visualCircleSize = 28.dp,
                visualCircleColor = controlBg,
                repeatOnHold = true
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun PlayerSeekbarSection(
    progressFlow: StateFlow<PlaybackProgress>,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    var previewSeekMs by remember { mutableStateOf<Long?>(null) }

    val displayedPositionMs = previewSeekMs ?: progress.positionMs
    val remainingMs = (progress.durationMs - displayedPositionMs).coerceAtLeast(0L)
    val seekProgress = if (progress.durationMs > 0L) {
        (displayedPositionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(modifier = modifier.fillMaxWidth()) {
        AudioSeekbar(
            progress = seekProgress,
            onSeekPreview = { frac ->
                previewSeekMs = (frac * progress.durationMs).toLong()
            },
            onSeekCommit = { frac ->
                val targetMs = (frac * progress.durationMs).toLong()
                previewSeekMs = null
                onSeekToMs(targetMs)
            },
            onSeekCancel = {
                previewSeekMs = null
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTimeMs(displayedPositionMs),
                style = TextStyle(
                    fontFamily = OutfitFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    fontFeatureSettings = "tnum"
                )
            )
            Text(
                text = if (progress.durationMs > 0L) "-${formatTimeMs(remainingMs)}" else "0:00",
                style = TextStyle(
                    fontFamily = OutfitFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

fun tempoToFraction(tempoPercent: Float): Float {
    return if (tempoPercent <= 100f) {
        ((tempoPercent - 25f) / 75f) * 0.5f
    } else {
        0.5f + ((tempoPercent - 100f) / 100f) * 0.5f
    }.coerceIn(0f, 1f)
}

fun fractionToTempo(fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    return if (f <= 0.5f) {
        25f + (f / 0.5f) * 75f
    } else {
        100f + ((f - 0.5f) / 0.5f) * 100f
    }
}

fun pitchToFraction(pitchSemitones: Float): Float {
    return ((pitchSemitones + 12f) / 24f).coerceIn(0f, 1f)
}

fun fractionToPitch(fraction: Float): Float {
    return -12f + fraction.coerceIn(0f, 1f) * 24f
}

fun formatPitch(pitchSemitones: Float): String {
    val clean = if (abs(pitchSemitones) < 0.004f) 0f else pitchSemitones
    val prefix = if (clean > 0.004f) "+" else ""
    return prefix + String.format(Locale.US, "%.2f", clean)
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}

fun formatTimeSec(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}
