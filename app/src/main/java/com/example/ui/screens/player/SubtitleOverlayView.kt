package com.example.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.PlayerSettings
import com.example.player.SubtitleFont
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

private val RobotoSubtitleFont = FontFamily(Font(R.font.roboto))
private val OutfitSubtitleFont = FontFamily(Font(R.font.outfit))
private val PlusJakartaSubtitleFont = FontFamily(Font(R.font.plus_jakarta_sans))

internal fun SubtitleFont.toFontFamily(): FontFamily = when (this) {
    SubtitleFont.ROBOTO -> RobotoSubtitleFont
    SubtitleFont.OUTFIT -> OutfitSubtitleFont
    SubtitleFont.PLUS_JAKARTA -> PlusJakartaSubtitleFont
    SubtitleFont.SYSTEM -> FontFamily.Default
}

/**
 * Custom zero-animation Subtitle Overlay rendered above video & below/above HUD controls:
 * - Supports embedded + auto-matched/manual external .srt/.ass/.vtt cues via mpv `sub-text`.
 * - Roboto font & ZERO stroke/outline by default.
 * - Direct gestures: long-press caption to drag anywhere on screen (persisted);
 *   two-finger pinch on caption to live-resize between 12sp–56sp.
 * - Smart HUD lift clearance: lifts instantaneously above the bottom bar when HUD is visible
 *   if the resting position would collide with controls, and returns exactly to its saved
 *   resting position when HUD hides.
 */
@Composable
internal fun SubtitleOverlay(
    subtitleTextFlow: StateFlow<String>,
    settings: PlayerSettings,
    hudVisible: Boolean,
    bottomControlsHeightPx: Int,
    isLocked: Boolean,
    isInPipMode: Boolean = false,
    previewText: String? = null,
    onSaveOffset: (xFrac: Float, yFrac: Float) -> Unit,
    onSaveFontSize: (Int) -> Unit,
    nativeRenderingActive: Boolean = false,
    subtitlesEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val liveCue by subtitleTextFlow.collectAsStateWithLifecycle()
    val rawText = when {
        !previewText.isNullOrBlank() -> previewText
        nativeRenderingActive -> return
        !subtitlesEnabled -> ""
        else -> liveCue
    }
    val cleanText = remember(rawText) { stripAssFormatting(rawText) }

    var isDragging by remember { mutableStateOf(false) }
    var isPinching by remember { mutableStateOf(false) }
    var lastNonBlankText by remember { mutableStateOf("") }
    if (!subtitlesEnabled && previewText.isNullOrBlank()) {
        lastNonBlankText = ""
    } else if (cleanText.isNotBlank()) {
        lastNonBlankText = cleanText
    }
    val renderText = when {
        cleanText.isNotBlank() -> cleanText
        isDragging || isPinching -> lastNonBlankText.ifBlank { "Subtitle" }
        else -> return
    }

    val density = LocalDensity.current
    val fontFamily = remember(settings.subtitleFont) { settings.subtitleFont.toFontFamily() }
    val fillColor = remember(settings.subtitleColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(settings.subtitleColorHex)) }
            .getOrDefault(Color.White)
    }
    val boxColor = remember(settings.subtitleBoxOpacity) {
        if (settings.subtitleBoxOpacity <= 0.01f) Color.Transparent
        else Color.Black.copy(alpha = settings.subtitleBoxOpacity.coerceIn(0f, 1f))
    }
    val dropShadow = remember(settings.subtitleDropShadow) {
        if (settings.subtitleDropShadow) {
            Shadow(
                color = Color.Black.copy(alpha = 0.9f),
                offset = Offset(1.5f, 2f),
                blurRadius = 4f
            )
        } else null
    }
    val rawStrokePx = with(density) { settings.subtitleOutlineDp.dp.toPx() }
    val strokePx = if (isInPipMode) rawStrokePx * 0.45f else rawStrokePx
    val bottomMarginPx = with(density) {
        (if (isInPipMode) 6.dp else settings.subtitleBottomMarginDp.dp).toPx()
    }
    val liftGapPx = with(density) { settings.subtitleHudLiftGapDp.dp.toPx() }
    val sideMarginPx = with(density) { (if (isInPipMode) 6.dp else 20.dp).toPx() }

    var captionWidthPx by remember { mutableIntStateOf(0) }
    var captionHeightPx by remember { mutableIntStateOf(0) }

    var liveXFrac by remember { mutableFloatStateOf(settings.subtitleOffsetXFrac) }
    var liveYFrac by remember { mutableFloatStateOf(settings.subtitleOffsetYFrac) }
    var pendingDropX by remember { mutableStateOf<Float?>(null) }
    var pendingDropY by remember { mutableStateOf<Float?>(null) }
    var liveFontSizeSp by remember { mutableFloatStateOf(settings.subtitleFontSize.toFloat()) }

    val currentPendingX = pendingDropX
    if (currentPendingX != null && kotlin.math.abs(settings.subtitleOffsetXFrac - currentPendingX) < 0.005f) {
        pendingDropX = null
    }
    val currentPendingY = pendingDropY
    if (currentPendingY != null && kotlin.math.abs(settings.subtitleOffsetYFrac - currentPendingY) < 0.005f) {
        pendingDropY = null
    }

    val latestLocked by rememberUpdatedState(isLocked)
    val latestOnSaveOffset by rememberUpdatedState(onSaveOffset)
    val latestOnSaveFontSize by rememberUpdatedState(onSaveFontSize)
    val latestSettings by rememberUpdatedState(settings)

    val displayedXFrac = when {
        isInPipMode -> 0.5f
        isDragging -> liveXFrac
        pendingDropX != null -> pendingDropX ?: settings.subtitleOffsetXFrac
        else -> settings.subtitleOffsetXFrac
    }
    val displayedYFrac = when {
        isInPipMode -> -1f
        isDragging -> liveYFrac
        pendingDropY != null -> pendingDropY ?: settings.subtitleOffsetYFrac
        else -> settings.subtitleOffsetYFrac
    }
    val displayedSizeSp = when {
        isInPipMode -> (settings.subtitleFontSize * 0.44f).coerceIn(8.5f, 12.5f)
        isPinching -> liveFontSizeSp
        else -> settings.subtitleFontSize.toFloat()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val capW = captionWidthPx.toFloat()
        val capH = captionHeightPx.toFloat()

        val maxLeft = (containerW - capW - sideMarginPx).coerceAtLeast(sideMarginPx)
        val targetLeftPx = (containerW * displayedXFrac - capW / 2f)
            .coerceIn(sideMarginPx.coerceAtMost(maxLeft), maxLeft)

        val minBottomPx = minOf(capH + if (isInPipMode) 4f else 12f, containerH)
        val restingBottomY = if (displayedYFrac < 0f) {
            (containerH - bottomMarginPx).coerceIn(minBottomPx, containerH)
        } else {
            (containerH * displayedYFrac).coerceIn(minBottomPx, containerH)
        }

        // Lift ONLY when controls are visible AND resting bottom edge would overlap the real top of the 6 tool icons.
        // Because capH is measured dynamically, multi-line cues (1, 2, 3+ lines) automatically rise just enough to stay clear.
        val effectiveBottomY = if (!isInPipMode && !isDragging && hudVisible && bottomControlsHeightPx > 0) {
            val safeBottomLimit = containerH - bottomControlsHeightPx - liftGapPx
            minOf(restingBottomY, safeBottomLimit).coerceAtLeast(minBottomPx)
        } else {
            restingBottomY
        }
        val latestEffectiveBottomY by rememberUpdatedState(effectiveBottomY)
        val latestDisplayedXFrac by rememberUpdatedState(displayedXFrac)
        val targetTopPx = (effectiveBottomY - capH).coerceAtLeast(if (isInPipMode) 2f else 8f)

        val textStyle = TextStyle(
            fontFamily = fontFamily,
            fontSize = displayedSizeSp.sp,
            fontWeight = if (settings.subtitleBold) FontWeight.Bold else FontWeight.Normal,
            lineHeight = (displayedSizeSp * 1.24f).sp,
            textAlign = TextAlign.Center,
            shadow = dropShadow
        )

        val strokeStyle = remember(textStyle, strokePx) {
            textStyle.copy(
                shadow = null,
                drawStyle = Stroke(width = strokePx.coerceAtLeast(0.5f), join = StrokeJoin.Round)
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(targetLeftPx.roundToInt(), targetTopPx.roundToInt()) }
                .widthIn(
                    max = if (isInPipMode) {
                        (maxWidth - 12.dp).coerceAtLeast(60.dp)
                    } else {
                        (maxWidth - 40.dp).coerceAtLeast(120.dp)
                    }
                )
                .onSizeChanged {
                    captionWidthPx = it.width
                    captionHeightPx = it.height
                }
                .pointerInput(isLocked) {
                    if (isLocked) return@pointerInput
                    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val downTime = firstDown.uptimeMillis
                        var dragStarted = false
                        var pinchStarted = false
                        var startOffsetX = latestDisplayedXFrac
                        var startOffsetY = (latestEffectiveBottomY / containerH).coerceIn(0.08f, 0.96f)
                        var accumDx = 0f
                        var accumDy = 0f
                        var currentFontSp = latestSettings.subtitleFontSize.toFloat()

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                if (dragStarted) {
                                    pendingDropX = liveXFrac
                                    pendingDropY = liveYFrac
                                    isDragging = false
                                    latestOnSaveOffset(liveXFrac, liveYFrac)
                                }
                                if (pinchStarted) {
                                    isPinching = false
                                    latestOnSaveFontSize(liveFontSizeSp.roundToInt().coerceIn(12, 56))
                                }
                                break
                            }
                            if (latestLocked) break

                            if (pressed.size >= 2) {
                                val zoom = event.calculateZoom()
                                if (!pinchStarted) {
                                    pinchStarted = true
                                    isPinching = true
                                    currentFontSp = latestSettings.subtitleFontSize.toFloat()
                                    liveFontSizeSp = currentFontSp
                                }
                                if (zoom != 1f) {
                                    currentFontSp = (currentFontSp * zoom).coerceIn(12f, 56f)
                                    liveFontSizeSp = currentFontSp
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (!pinchStarted && pressed.size == 1) {
                                val ch = pressed.first()
                                if (!dragStarted && (ch.uptimeMillis - downTime) >= longPressTimeoutMs) {
                                    dragStarted = true
                                    startOffsetX = latestDisplayedXFrac
                                    startOffsetY = (latestEffectiveBottomY / containerH).coerceIn(0.08f, 0.96f)
                                    liveXFrac = startOffsetX
                                    liveYFrac = startOffsetY
                                    isDragging = true
                                }
                                if (dragStarted) {
                                    val dx = ch.position.x - ch.previousPosition.x
                                    val dy = ch.position.y - ch.previousPosition.y
                                    accumDx += dx
                                    accumDy += dy
                                    liveXFrac = (startOffsetX + accumDx / containerW).coerceIn(0.08f, 0.92f)
                                    liveYFrac = (startOffsetY + accumDy / containerH).coerceIn(0.08f, 0.96f)
                                    ch.consume()
                                }
                            }
                        }
                    }
                }
                .clip(RoundedCornerShape(if (isInPipMode) 3.dp else 6.dp))
                .background(boxColor)
                .padding(
                    horizontal = if (isInPipMode) 4.dp else if (settings.subtitleBoxOpacity > 0.01f) 10.dp else 4.dp,
                    vertical = if (isInPipMode) 1.dp else if (settings.subtitleBoxOpacity > 0.01f) 4.dp else 2.dp
                )
                .testTag("subtitle_overlay_caption")
        ) {
            if (settings.subtitleOutlineDp > 0.1f) {
                Text(
                    text = renderText,
                    style = strokeStyle,
                    color = Color.Black
                )
            }
            Text(
                text = renderText,
                style = textStyle,
                color = fillColor
            )
        }
    }
}

private val ASS_TAG_REGEX = Regex("\\{[^}]*\\}")
private val HTML_TAG_REGEX = Regex("<[^>]+>")

private fun stripAssFormatting(input: String): String {
    if (input.isBlank()) return ""
    return input
        .replace("\\N", "\n")
        .replace("\\n", "\n")
        .replace(ASS_TAG_REGEX, "")
        .replace(HTML_TAG_REGEX, "")
        .trim()
}
