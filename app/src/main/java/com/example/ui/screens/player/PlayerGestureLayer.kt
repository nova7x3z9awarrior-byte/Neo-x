package com.example.ui.screens.player

import android.media.AudioManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.data.preferences.PlayerSettings
import com.example.player.KinoXMpvView
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * MX-Player-grade fullscreen gesture layer:
 * - Writes straight into GestureHudState so drags never recompose PlayerScreen/AndroidView.
 * - Normal, consistent vertical sensitivity in both portrait & landscape.
 * - Deduplicated Binder/JNI calls for stutter-free brightness, volume & live keyframe seek.
 */
@Composable
internal fun PlayerGestureLayer(
    mpvView: KinoXMpvView,
    audioManager: AudioManager,
    maxSystemVolume: Int,
    settings: PlayerSettings,
    isLocked: Boolean,
    isLongPress2xActive: Boolean,
    currentBrightness: Float,
    videoScale: Float,
    videoOffset: Offset,
    hudState: GestureHudState,
    onToggleTap: () -> Unit,
    onBumpInteraction: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onSaveBrightness: (Float) -> Unit,
    onScaleOffsetChange: (Float, Offset) -> Unit,
    onLongPress2xStart: () -> Unit,
    onLongPress2xEnd: () -> Unit
) {
    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestLongPress2x by rememberUpdatedState(isLongPress2xActive)
    val latestBrightness by rememberUpdatedState(currentBrightness)
    val latestScale by rememberUpdatedState(videoScale)
    val latestOffset by rememberUpdatedState(videoOffset)
    val latestSettings by rememberUpdatedState(settings)

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Tap / Double-Tap / Long-Press 2x speed
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onToggleTap() },
                    onDoubleTap = { offset ->
                        val s = latestSettings
                        if (latestIsLocked || !s.gestureDoubleTapEnabled) return@detectTapGestures
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val delta = s.doubleTapSeekSeconds.toDouble()
                        when {
                            offset.x < w * 0.35f -> {
                                mpvView.seekBy(-delta)
                                hudState.update(
                                    type = GestureHudType.DOUBLE_TAP_REW,
                                    intVal = s.doubleTapSeekSeconds,
                                    timedAutoHide = true
                                )
                            }
                            offset.x > w * 0.65f -> {
                                mpvView.seekBy(delta)
                                hudState.update(
                                    type = GestureHudType.DOUBLE_TAP_FWD,
                                    intVal = s.doubleTapSeekSeconds,
                                    timedAutoHide = true
                                )
                            }
                            else -> {
                                mpvView.togglePlayPause()
                                onBumpInteraction()
                            }
                        }
                    },
                    onLongPress = {
                        if (latestIsLocked || !latestSettings.gestureLongPress2xEnabled) return@detectTapGestures
                        onLongPress2xStart()
                    }
                )
            }
            // Dedicated Final-pass release watcher so Long-Press 2x ALWAYS restores speed on lift/cancel
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        if (event.changes.none { it.pressed }) {
                            if (latestLongPress2x) onLongPress2xEnd()
                            break
                        }
                    }
                }
            }
            // Vertical Brightness (left drag -> right strip) / Volume (right drag -> left strip),
            // Horizontal live keyframe Seek, and 2-finger Pinch Zoom
            .pointerInput(isLocked) {
                if (isLocked) return@pointerInput
                val minRangePx = 220.dp.toPx()
                val maxRangePx = 360.dp.toPx()
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val startPos = firstDown.position
                    val startBrightness = latestBrightness
                    var lastAppliedBrightness = startBrightness
                    val startSysVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    var lastAppliedSysVol = startSysVol
                    val startMpvVol = mpvView.playbackState.value.mpvVolume
                    var lastAppliedMpvVol = startMpvVol
                    val boostAllowed = latestSettings.volumeBoostEnabled
                    val startCombinedVol = if (startSysVol < maxSystemVolume || !boostAllowed) {
                        (startSysVol.toFloat() / maxSystemVolume) * 100f
                    } else {
                        startMpvVol.toFloat().coerceIn(100f, 200f)
                    }
                    val startPosSec = mpvView.positionSec.value
                    val totalDurationSec = mpvView.playbackState.value.durationSec
                    var pendingSeekTarget = startPosSec
                    var dragMode: GestureHudType? = null
                    var totalDragX = 0f
                    var totalDragY = 0f
                    var didPinch = false
                    val dragRangePx = (size.height * 0.72f).coerceIn(minRangePx, maxRangePx)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (dragMode == GestureHudType.SEEK && totalDurationSec > 0.0) {
                                mpvView.seekTo(pendingSeekTarget)
                            }
                            if (dragMode == GestureHudType.BRIGHTNESS && latestSettings.rememberBrightness) {
                                onSaveBrightness(latestBrightness)
                            }
                            if (dragMode == GestureHudType.BRIGHTNESS ||
                                dragMode == GestureHudType.VOLUME ||
                                dragMode == GestureHudType.SEEK
                            ) {
                                hudState.clear()
                            }
                            break
                        }

                        if (latestLongPress2x) continue

                        val s = latestSettings
                        if (pressed.size >= 2 && s.gesturePinchZoomEnabled) {
                            didPinch = true
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                val nextScale = (latestScale * zoom).coerceIn(0.5f, 4.0f)
                                val nextOffset = if (nextScale <= 1.02f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (latestOffset.x + pan.x).coerceIn(-size.width * 0.7f, size.width * 0.7f),
                                        y = (latestOffset.y + pan.y).coerceIn(-size.height * 0.7f, size.height * 0.7f)
                                    )
                                }
                                onScaleOffsetChange(nextScale, nextOffset)
                                hudState.update(
                                    type = GestureHudType.ZOOM,
                                    intVal = (nextScale * 100f).roundToInt(),
                                    timedAutoHide = true
                                )
                                event.changes.forEach { it.consume() }
                            }
                        } else if (!didPinch && pressed.size == 1) {
                            val change = pressed.first()
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            totalDragX += dx
                            totalDragY += dy

                            if (dragMode == null) {
                                val touchSlop = viewConfiguration.touchSlop * 1.4f
                                if (abs(totalDragX) > touchSlop || abs(totalDragY) > touchSlop) {
                                    dragMode = when {
                                        abs(totalDragX) > abs(totalDragY) && s.gestureSeekEnabled ->
                                            GestureHudType.SEEK
                                        startPos.x < size.width * 0.5f && s.gestureBrightnessEnabled ->
                                            GestureHudType.BRIGHTNESS
                                        startPos.x >= size.width * 0.5f && s.gestureVolumeEnabled ->
                                            GestureHudType.VOLUME
                                        else -> null
                                    }
                                }
                            }

                            when (dragMode) {
                                GestureHudType.BRIGHTNESS -> {
                                    val delta = -totalDragY / dragRangePx
                                    val next = (startBrightness + delta).coerceIn(0.01f, 1.0f)
                                    if (abs(next - lastAppliedBrightness) >= 0.004f) {
                                        lastAppliedBrightness = next
                                        onBrightnessChange(next)
                                    }
                                    hudState.update(
                                        type = GestureHudType.BRIGHTNESS,
                                        floatVal = next,
                                        intVal = (next * 100f).roundToInt()
                                    )
                                    change.consume()
                                }
                                GestureHudType.VOLUME -> {
                                    // Always 100% per full drag range so sensitivity stays normal whether boost is on or off
                                    val maxVolPercent = if (s.volumeBoostEnabled) 200f else 100f
                                    val delta = (-totalDragY / dragRangePx) * 100f
                                    val targetPercent = (startCombinedVol + delta).coerceIn(0f, maxVolPercent)
                                    if (targetPercent <= 100f) {
                                        val sysVol = ((targetPercent / 100f) * maxSystemVolume).roundToInt()
                                            .coerceIn(0, maxSystemVolume)
                                        if (sysVol != lastAppliedSysVol) {
                                            lastAppliedSysVol = sysVol
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, sysVol, 0)
                                        }
                                        if (lastAppliedMpvVol != 100) {
                                            lastAppliedMpvVol = 100
                                            mpvView.setMpvVolume(100)
                                        }
                                    } else {
                                        if (lastAppliedSysVol != maxSystemVolume) {
                                            lastAppliedSysVol = maxSystemVolume
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxSystemVolume, 0)
                                        }
                                        val boostVol = targetPercent.roundToInt()
                                        if (boostVol != lastAppliedMpvVol) {
                                            lastAppliedMpvVol = boostVol
                                            mpvView.setMpvVolume(boostVol)
                                        }
                                    }
                                    hudState.update(
                                        type = GestureHudType.VOLUME,
                                        floatVal = (targetPercent / maxVolPercent).coerceIn(0f, 1f),
                                        intVal = targetPercent.roundToInt()
                                    )
                                    change.consume()
                                }
                                GestureHudType.SEEK -> {
                                    if (totalDurationSec > 0.0) {
                                        val seekSpanSec = minOf(totalDurationSec, 150.0)
                                        val deltaSec = (totalDragX / size.width.coerceAtLeast(1)) * seekSpanSec
                                        pendingSeekTarget = (startPosSec + deltaSec).coerceIn(0.0, totalDurationSec)
                                        mpvView.seekPreview(pendingSeekTarget)
                                        hudState.update(
                                            type = GestureHudType.SEEK,
                                            seekTarget = pendingSeekTarget,
                                            seekDelta = pendingSeekTarget - startPosSec
                                        )
                                    }
                                    change.consume()
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }
    )
}
