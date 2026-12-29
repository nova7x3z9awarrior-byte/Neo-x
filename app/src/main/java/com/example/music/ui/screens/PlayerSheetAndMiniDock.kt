package com.example.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.music.audio.DspEngineController
import com.example.music.audio.DspQualityMode
import com.example.music.audio.QuickEffectPreset
import com.example.music.audio.ReverbPreset
import com.example.music.data.CustomEffectMixPreset
import com.example.music.data.PlaybackProgress
import com.example.music.data.RepeatModeState
import com.example.music.data.TrackLyrics
import com.example.music.ui.MusicPlayerUiState
import com.example.music.ui.components.ArtworkAmbientPalette
import com.example.music.ui.components.AudioSeekbar
import com.example.music.ui.components.CenterOriginSleekSlider
import com.example.music.ui.components.ReverbSquareSwitch
import com.example.music.ui.components.SharpIconButton
import com.example.music.ui.components.TrackArtworkBox
import com.example.music.ui.components.TrackArtworkLoader
import com.example.music.ui.components.TransportShuffleOffIcon
import com.example.music.ui.components.UnipolarSleekSlider
import com.example.music.ui.components.premiumClickable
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
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    if (state.queue.size > 1) {
                        SharpIconButton(
                            onClick = onSwipeNext,
                            contentDescriptionText = "Next Track",
                            testTagName = "mini_next_button",
                            touchSize = 48.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(24.dp)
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
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp)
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
    onCollapseClick: () -> Unit,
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
    onRewindStep: () -> Unit,
    onForwardStep: () -> Unit,
    onToggleShuffle: () -> Unit,
    isCurrentFavorite: Boolean = false,
    onToggleFavoriteCurrent: () -> Unit = {},
    onAddCurrentToPlaylist: () -> Unit = {},
    speedChangerEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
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

    // Living ambient backdrop tint derived from current track artwork, blended cleanly onto NexaTheme.colors.bgPlain
    var ambientPalette by remember { mutableStateOf<ArtworkAmbientPalette?>(null) }
    LaunchedEffect(state.currentTrack?.uri) {
        ambientPalette = TrackArtworkLoader.extractAmbientPalette(context, state.currentTrack?.uri)
    }

    val targetTop = when {
        ambientPalette != null -> lerp(
            palette.bgPlain,
            ambientPalette!!.topColor,
            if (palette.isDark) 0.42f else 0.14f
        )
        else -> lerp(
            palette.bgPlain,
            accent.primary,
            if (palette.isDark) 0.16f else 0.09f
        )
    }
    val targetBottom = when {
        ambientPalette != null -> lerp(
            palette.bgPlain,
            ambientPalette!!.bottomColor,
            if (palette.isDark) 0.24f else 0.07f
        )
        else -> palette.bgPlain
    }
    val bgTop by animateColorAsState(
        targetValue = targetTop,
        animationSpec = tween(durationMillis = 650),
        label = "playerAmbientTop"
    )
    val bgBottom by animateColorAsState(
        targetValue = targetBottom,
        animationSpec = tween(durationMillis = 650),
        label = "playerAmbientBottom"
    )

    // Subtle living aura drift active only while playing (zero idle GPU work when paused)
    val glowPhase = if (state.isPlaying) {
        val ambientMotion = rememberInfiniteTransition(label = "playerAmbientGlow")
        ambientMotion.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glowDrift"
        ).value
    } else {
        0.5f
    }

    // Spring-bounced Apple Music star favorite animation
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

    // Iconic Apple Music cover scale: fills out while playing, settles softly when paused
    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.87f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessLow),
        label = "heroArtworkScale"
    )

    val pillCircleBg = if (palette.isDark) Color.White.copy(alpha = 0.10f) else palette.pillBg
    val dismissDragPx = with(LocalDensity.current) { 56.dp.toPx() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            bgTop,
                            bgBottom,
                            palette.bgPlain
                        )
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.primary.copy(
                                alpha = if (palette.isDark) {
                                    if (state.isPlaying) 0.13f + glowPhase * 0.05f else 0.07f
                                } else {
                                    if (state.isPlaying) 0.09f + glowPhase * 0.04f else 0.04f
                                }
                            ),
                            Color.Transparent
                        ),
                        center = Offset(
                            size.width * (0.36f + glowPhase * 0.28f),
                            size.height * (0.20f + glowPhase * 0.08f)
                        ),
                        radius = size.width * 0.90f
                    )
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Drag-to-dismiss header with theme-matched grab pill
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
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.inkSecondary.copy(alpha = 0.45f))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SharpIconButton(
                    onClick = onCollapseClick,
                    contentDescriptionText = "Back to Library",
                    testTagName = "collapse_player_button",
                    touchSize = 48.dp,
                    visualCircleSize = 36.dp,
                    visualCircleColor = pillCircleBg
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Centered tappable status pill (Sleep Timer if active, otherwise clean label)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (sleepActive) accent.tint else Color.Transparent)
                        .testTag("player_header_status_pill")
                        .premiumClickable(pressScale = 0.94f) {
                            onOpenSleepTimerDialog()
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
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
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = when {
                                isSleepEndOfTrack -> "Sleep · End of track"
                                state.sleepTimerRemainingSec > 0 ->
                                    "Sleep · ${formatTimeSec(state.sleepTimerRemainingSec)}"
                                showEffectsPanel && speedChangerEnabled -> "Speed & Effects"
                                showLyricsPanel && hasLyrics -> "Lyrics"
                                else -> "Now Playing"
                            },
                            style = TextStyle(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.1.sp,
                                color = if (sleepActive) accent.primary else palette.inkSecondary,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    SharpIconButton(
                        onClick = { topMenuExpanded = true },
                        contentDescriptionText = "Player Options",
                        testTagName = "player_menu_button",
                        touchSize = 48.dp,
                        visualCircleSize = 36.dp,
                        visualCircleColor = pillCircleBg
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = null,
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = topMenuExpanded,
                        onDismissRequest = { topMenuExpanded = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = SurfaceMenu,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        DropdownMenuItem(
                            text = {
                                MenuRowLabel(
                                    label = "Equalizer",
                                    badge = if (state.equalizer.enabled) "ON" else null,
                                    accentColor = accent.primary
                                )
                            },
                            onClick = {
                                topMenuExpanded = false
                                onOpenEqualizerSheet()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                MenuRowLabel(
                                    label = "Sleep Timer",
                                    badge = when {
                                        isSleepEndOfTrack -> "End of track"
                                        state.sleepTimerRemainingSec > 0 -> formatTimeSec(state.sleepTimerRemainingSec)
                                        else -> null
                                    },
                                    accentColor = accent.primary
                                )
                            },
                            onClick = {
                                topMenuExpanded = false
                                onOpenSleepTimerDialog()
                            }
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = BorderSheet)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Load MP3 / WAV",
                                    fontFamily = InterFont,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                )
                            },
                            onClick = {
                                topMenuExpanded = false
                                onLoadAudioClick()
                            }
                        )
                        if (state.currentTrack != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isCurrentFavorite) "Remove from Favorites" else "Add to Favorites",
                                        fontFamily = InterFont,
                                        fontSize = 14.sp,
                                        fontWeight = if (isCurrentFavorite) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isCurrentFavorite) accent.primary else TextPrimary
                                    )
                                },
                                modifier = Modifier.testTag("player_menu_favorite"),
                                onClick = {
                                    topMenuExpanded = false
                                    onToggleFavoriteCurrent()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Add to Playlist",
                                        fontFamily = InterFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary
                                    )
                                },
                                modifier = Modifier.testTag("player_menu_add_playlist"),
                                onClick = {
                                    topMenuExpanded = false
                                    onAddCurrentToPlaylist()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Share Audio",
                                        fontFamily = InterFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary
                                    )
                                },
                                modifier = Modifier.testTag("player_menu_share"),
                                onClick = {
                                    topMenuExpanded = false
                                    onShareCurrentTrack()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Track Info",
                                        fontFamily = InterFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary
                                    )
                                },
                                modifier = Modifier.testTag("player_menu_track_info"),
                                onClick = {
                                    topMenuExpanded = false
                                    onShowCurrentInfo()
                                }
                            )
                            if (speedChangerEnabled) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Export with Effects",
                                            fontFamily = InterFont,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent.primary
                                        )
                                    },
                                    onClick = {
                                        topMenuExpanded = false
                                        onExportCurrentTrack()
                                    }
                                )
                            }
                        }
                        if (speedChangerEnabled) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (state.linkTempoAndPitch) "Unlink Tempo & Pitch" else "Link Tempo & Pitch",
                                        fontFamily = InterFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (state.linkTempoAndPitch) accent.primary else TextPrimary
                                    )
                                },
                                onClick = {
                                    topMenuExpanded = false
                                    onToggleLinkTempoPitch()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Reset All Effects",
                                        fontFamily = InterFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary
                                    )
                                },
                                onClick = {
                                    topMenuExpanded = false
                                    onResetAllEffects()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Settings",
                                    fontFamily = InterFont,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent.primary
                                )
                            },
                            onClick = {
                                topMenuExpanded = false
                                onOpenSettingsSheet()
                            }
                        )
                    }
                }
            }
        }

        // Swappable Upper Stage: Hero Artwork <-> Speed/Pitch/Reverb Studio Deck <-> Synced Lyrics
        val stageMode = when {
            speedChangerEnabled && showEffectsPanel -> 1
            hasLyrics && showLyricsPanel -> 2
            else -> 0
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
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
                    else -> BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val artSide = minOf(maxWidth, maxHeight, 360.dp)
                        Box(
                            modifier = Modifier
                                .size(artSide)
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = artScale
                                    scaleY = artScale
                                }
                                .shadow(
                                    elevation = if (state.isPlaying) {
                                        if (palette.isDark) 24.dp else 18.dp
                                    } else {
                                        if (palette.isDark) 10.dp else 8.dp
                                    },
                                    shape = RoundedCornerShape(22.dp),
                                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.18f),
                                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.60f else 0.22f)
                                )
                                .clip(RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            TrackArtworkBox(
                                trackUri = state.currentTrack?.uri,
                                iconTint = accent.primary,
                                boxSize = artSide,
                                shape = RoundedCornerShape(22.dp),
                                backgroundColor = palette.surfaceElevated,
                                iconSize = artSide * 0.28f,
                                highRes = true
                            )
                        }
                    }
                }
            }
        }

        // Bottom Anchored Apple Music Song Title, Seekbar, Transport & Utility Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 4.dp, bottom = 10.dp)
        ) {
            // Left-aligned Title & Artist + Circular Favorite & Playlist Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    key(state.currentTrack?.id) {
                        Text(
                            text = state.currentTrack?.title ?: "Not Playing",
                            fontFamily = OutfitFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            letterSpacing = (-0.4).sp,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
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
                    Spacer(modifier = Modifier.height(2.dp))
                    val artistLine = state.currentTrack?.artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
                    Text(
                        text = artistLine,
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (speedChangerEnabled) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (effectsActive) accent.tint else pillCircleBg)
                                .premiumClickable(pressScale = 0.95f) {
                                    val next = !showEffectsPanel
                                    showEffectsPanel = next
                                    if (next) showLyricsPanel = false
                                }
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            val badgeText = buildString {
                                append("${state.tempoPercent.roundToInt()}% · ${formatPitch(state.pitchSemitones)} st")
                                if (state.reverbEnabled) append(" · ${state.reverbPreset.label}")
                                if (state.equalizer.enabled) append(" · EQ")
                            }
                            Text(
                                text = badgeText,
                                style = TextStyle(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = if (effectsActive) accent.primary else palette.inkSecondary,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.currentTrack != null) {
                        SharpIconButton(
                            onClick = onToggleFavoriteCurrent,
                            contentDescriptionText = if (isCurrentFavorite) "Remove from Favorites" else "Add to Favorites",
                            testTagName = "player_favorite_button",
                            touchSize = 48.dp,
                            visualCircleSize = 36.dp,
                            visualCircleColor = if (isCurrentFavorite) accent.tint else pillCircleBg
                        ) {
                            Icon(
                                imageVector = if (isCurrentFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isCurrentFavorite) accent.primary else palette.inkPrimary,
                                modifier = Modifier
                                    .size(19.dp)
                                    .graphicsLayer {
                                        scaleX = favScale.value
                                        scaleY = favScale.value
                                    }
                            )
                        }
                        SharpIconButton(
                            onClick = onAddCurrentToPlaylist,
                            contentDescriptionText = "Add to Playlist",
                            testTagName = "player_add_playlist_button",
                            touchSize = 48.dp,
                            visualCircleSize = 36.dp,
                            visualCircleColor = pillCircleBg
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Video-player-matched dot seekbar + elapsed / remaining timestamps
            PlayerSeekbarSection(
                progressFlow = progressFlow,
                onSeekToMs = onSeekToMs,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Hero Transport Row matching video player Icons.Rounded
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SharpIconButton(
                    onClick = onRewindStep,
                    contentDescriptionText = "Rewind ${state.seekStepSeconds} seconds",
                    testTagName = "rewind_button",
                    touchSize = 48.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = palette.inkSilver,
                        modifier = Modifier.size(24.dp)
                    )
                }

                SharpIconButton(
                    onClick = onPreviousTrack,
                    contentDescriptionText = "Previous Track",
                    testTagName = "prev_track_button",
                    touchSize = 54.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Accent circular Play / Pause button matching NexaTheme
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = accent.primary.copy(alpha = 0.35f),
                            spotColor = accent.primary.copy(alpha = 0.35f)
                        )
                        .clip(CircleShape)
                        .background(accent.primary)
                        .testTag("play_pause_button")
                        .semantics {
                            contentDescription = if (state.isPlaying) "Pause" else "Play"
                        }
                        .premiumClickable(
                            pressScale = 0.88f,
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
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = accent.onPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                SharpIconButton(
                    onClick = onNextTrack,
                    contentDescriptionText = "Next Track",
                    testTagName = "next_track_button",
                    touchSize = 54.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                SharpIconButton(
                    onClick = onForwardStep,
                    contentDescriptionText = "Forward ${state.seekStepSeconds} seconds",
                    testTagName = "forward_button",
                    touchSize = 48.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = palette.inkSilver,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Utility Strip: Shuffle (two straight arrows when OFF) · Repeat · Speed/FX · EQ · Queue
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
                            .background(if (state.shuffleEnabled) accent.tint else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.shuffleEnabled) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = accent.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        } else {
                            TransportShuffleOffIcon(
                                color = palette.inkSecondary,
                                size = 19.dp
                            )
                        }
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
                            .background(if (state.repeatMode != RepeatModeState.OFF) accent.tint else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = if (state.repeatMode != RepeatModeState.OFF) accent.primary else palette.inkSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                if (speedChangerEnabled) {
                    // Central Prominent Speed & Effects Switch Pill (weighted slot prevents overlap on any width)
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
                                .background(
                                    when {
                                        showEffectsPanel -> accent.primary
                                        effectsActive -> accent.tint
                                        else -> pillCircleBg
                                    }
                                )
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
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (showEffectsPanel) Icons.Rounded.Album else Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = when {
                                        showEffectsPanel -> accent.onPrimary
                                        effectsActive -> accent.primary
                                        else -> palette.inkPrimary
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (showEffectsPanel) "Artwork" else "Speed & FX",
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = when {
                                        showEffectsPanel -> accent.onPrimary
                                        effectsActive -> accent.primary
                                        else -> palette.inkPrimary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Conditional Lyrics toggle (shown ONLY when lyrics exist for the playing track)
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
                                .background(if (showLyricsPanel) accent.tint else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = null,
                                tint = if (showLyricsPanel) accent.primary else palette.inkSecondary,
                                modifier = Modifier.size(20.dp)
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
                            .background(if (state.equalizer.enabled) accent.tint else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = null,
                            tint = if (state.equalizer.enabled) accent.primary else palette.inkSecondary,
                            modifier = Modifier.size(21.dp)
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
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = palette.inkSilver,
                        modifier = Modifier.size(22.dp)
                    )
                }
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
    val palette = NexaTheme.colors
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
                    fontSize = 11.5.sp,
                    color = palette.inkSecondary,
                    fontFeatureSettings = "tnum"
                )
            )
            Text(
                text = if (progress.durationMs > 0L) "-${formatTimeMs(remainingMs)}" else "00:00",
                style = TextStyle(
                    fontFamily = OutfitFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    color = palette.inkSecondary,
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
