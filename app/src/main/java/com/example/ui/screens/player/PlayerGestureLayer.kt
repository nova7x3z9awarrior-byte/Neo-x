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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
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
    onBrightnessChange: (Float) -> Unit,
    onSaveBrightness: (Float) -> Unit,
    onScaleOffsetChange: (Float, Offset) -> Unit,
    onHideControlsForDrag: () -> Unit,
    onLongPress2xStart: () -> Unit,
    onLongPressSpeedChange: (Float) -> Unit,
    onLongPress2xEnd: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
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
                                hudState.accumulateDoubleTap(isForward = false, stepSeconds = s.doubleTapSeekSeconds)
                            }
                            offset.x > w * 0.65f -> {
                                mpvView.seekBy(delta)
                                hudState.accumulateDoubleTap(isForward = true, stepSeconds = s.doubleTapSeekSeconds)
                            }
                            else -> {
                                mpvView.togglePlayPause()
                            }
                        }
                    },
                    onLongPress = {
                        if (latestIsLocked || !latestSettings.gestureLongPress2xEnabled) return@detectTapGestures
                        val state = mpvView.playbackState.value
                        if (state.isPaused || state.isCompleted) return@detectTapGestures
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress2xStart()
                    }
                )
            }
            // Dedicated Final-pass watcher: tracks horizontal swipe speed steps during hold & always restores speed on lift/cancel
            .pointerInput(Unit) {
                val speedStepPx = 68.dp.toPx()
                awaitEachGesture {
                    var wasLongPressActive = false
                    var anchorX = 0f
                    var lastEmittedSpeed = 0f
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (latestLongPress2x) onLongPress2xEnd()
                            break
                        }
                        if (latestLongPress2x) {
                            val primaryX = pressed.first().position.x
                            val baseSpeed = latestSettings.longPressFastSpeed.coerceIn(1.25f, 4.0f)
                            if (!wasLongPressActive) {
                                wasLongPressActive = true
                                anchorX = primaryX
                                lastEmittedSpeed = baseSpeed
                            } else {
                                val dx = primaryX - anchorX
                                val extraSteps = (dx / speedStepPx).toInt().coerceAtLeast(0)
                                val targetSpeed = (baseSpeed + extraSteps * 1.0f).coerceIn(baseSpeed, 4.0f)
                                if (abs(targetSpeed - lastEmittedSpeed) >= 0.05f) {
                                    lastEmittedSpeed = targetSpeed
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onLongPressSpeedChange(targetSpeed)
                                }
                            }
                        } else if (wasLongPressActive) {
                            wasLongPressActive = false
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
                val verticalEdgeExclusionPx = 32.dp.toPx()
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val startPos = firstDown.position
                    val startBrightness = latestBrightness
                    var lastAppliedBrightness = startBrightness
                    val startSysVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    var lastAppliedSysVol = startSysVol
                    val startMpvVol = mpvView.playbackState.value.mpvVolume
                    var lastAppliedMpvVol = startMpvVol
                    val boostAllowed = latestSettings.volumeBoostEnabled && latestSettings.maxVolumeLimit > 100
                    val maxVolLimit = if (boostAllowed) latestSettings.maxVolumeLimit.coerceIn(100, 200).toFloat() else 100f
                    val startCombinedVol = if (startSysVol < maxSystemVolume || !boostAllowed) {
                        (startSysVol.toFloat() / maxSystemVolume) * 100f
                    } else {
                        startMpvVol.toFloat().coerceIn(100f, maxVolLimit)
                    }
                    val startPosSec = mpvView.positionSec.value
                    val totalDurationSec = mpvView.playbackState.value.durationSec
                    var pendingSeekTarget = startPosSec
                    var dragMode: GestureHudType? = null
                    var isPanningZoom = false
                    var totalDragX = 0f
                    var totalDragY = 0f
                    var didPinch = false
                    var workingScale = latestScale
                    var workingOffset = latestOffset
                    val dragRangePx = (size.height * 0.72f).coerceIn(minRangePx, maxRangePx)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (!didPinch && dragMode == GestureHudType.SEEK && totalDurationSec > 0.0) {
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
                        val stats = mpvView.playbackState.value.stats
                        val vw = stats.width
                        val vh = stats.height
                        val containerW = size.width.toFloat().coerceAtLeast(1f)
                        val containerH = size.height.toFloat().coerceAtLeast(1f)
                        val (baseDispW, baseDispH) = if (vw > 0 && vh > 0) {
                            val containerRatio = containerW / containerH
                            val videoRatio = vw.toFloat() / vh.toFloat()
                            if (videoRatio > containerRatio) {
                                containerW to (containerW / videoRatio).coerceAtLeast(1f)
                            } else {
                                (containerH * videoRatio).coerceAtLeast(1f) to containerH
                            }
                        } else {
                            containerW to containerH
                        }

                        if (pressed.size >= 2 && s.gesturePinchZoomEnabled) {
                            if (!didPinch) {
                                didPinch = true
                                if (dragMode != null) {
                                    dragMode = null
                                    hudState.clear()
                                }
                                isPanningZoom = false
                                workingScale = latestScale
                                workingOffset = latestOffset
                            }
                            val rawZoom = event.calculateZoom()
                            val sensFactor = when (s.pinchZoomSensitivity.uppercase()) {
                                "LOW", "SLOW" -> 1.0f
                                "HIGH", "FAST" -> 2.4f
                                "ULTRA" -> 3.5f
                                else -> 1.6f
                            }
                            val zoom = 1f + (rawZoom - 1f) * sensFactor
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                val nextScale = (workingScale * zoom).coerceIn(0.5f, 4.0f)
                                val deltaFracX = pan.x / (baseDispW * nextScale)
                                val deltaFracY = pan.y / (baseDispH * nextScale)
                                val maxPanFrac = (((nextScale - 1f).coerceAtLeast(0f) / nextScale) * 0.5f + 0.45f)
                                    .coerceIn(0.45f, 1.35f)
                                val nextOffset = Offset(
                                    x = (workingOffset.x + deltaFracX).coerceIn(-maxPanFrac, maxPanFrac),
                                    y = (workingOffset.y + deltaFracY).coerceIn(-maxPanFrac, maxPanFrac)
                                )
                                workingScale = nextScale
                                workingOffset = nextOffset
                                onScaleOffsetChange(nextScale, nextOffset)
                                hudState.update(
                                    type = GestureHudType.ZOOM,
                                    intVal = (nextScale * 100f).roundToInt(),
                                    timedAutoHide = true
                                )
                                event.changes.forEach { it.consume() }
                            }
                        } else if (didPinch && pressed.size == 1 && s.gesturePinchZoomEnabled) {
                            val change = pressed.first()
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            if (dx != 0f || dy != 0f) {
                                val deltaFracX = dx / (baseDispW * workingScale)
                                val deltaFracY = dy / (baseDispH * workingScale)
                                val maxPanFrac = (((workingScale - 1f).coerceAtLeast(0f) / workingScale) * 0.5f + 0.45f)
                                    .coerceIn(0.45f, 1.35f)
                                val nextOffset = Offset(
                                    x = (workingOffset.x + deltaFracX).coerceIn(-maxPanFrac, maxPanFrac),
                                    y = (workingOffset.y + deltaFracY).coerceIn(-maxPanFrac, maxPanFrac)
                                )
                                workingOffset = nextOffset
                                onScaleOffsetChange(workingScale, nextOffset)
                                change.consume()
                            }
                        } else if (!didPinch && pressed.size == 1) {
                            val change = pressed.first()
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            totalDragX += dx
                            totalDragY += dy

                            if (dragMode == null && !isPanningZoom) {
                                val touchSlop = viewConfiguration.touchSlop * 1.4f
                                if (abs(totalDragX) > touchSlop || abs(totalDragY) > touchSlop) {
                                    val isLeftHalf = startPos.x < size.width * 0.5f
                                    val isVolumeSide = if (s.volumeSwipeOnRight) !isLeftHalf else isLeftHalf
                                    val isInVerticalEdgeZone = startPos.y < verticalEdgeExclusionPx ||
                                        startPos.y > size.height - verticalEdgeExclusionPx
                                    val isOuterSideStrip = startPos.x < size.width * 0.18f ||
                                        startPos.x > size.width * 0.82f
                                    val isZoomedOrPanned = (abs(workingScale - 1f) > 0.02f ||
                                        abs(workingOffset.x) > 0.01f ||
                                        abs(workingOffset.y) > 0.01f) && s.gesturePinchZoomEnabled

                                    if (isZoomedOrPanned && !(isOuterSideStrip && abs(totalDragY) > abs(totalDragX))) {
                                        isPanningZoom = true
                                        workingOffset = latestOffset
                                    } else {
                                        dragMode = when {
                                            abs(totalDragX) > abs(totalDragY) && s.gestureSeekEnabled ->
                                                GestureHudType.SEEK
                                            !isInVerticalEdgeZone && !isVolumeSide && s.gestureBrightnessEnabled ->
                                                GestureHudType.BRIGHTNESS
                                            !isInVerticalEdgeZone && isVolumeSide && s.gestureVolumeEnabled ->
                                                GestureHudType.VOLUME
                                            else -> null
                                        }
                                        if (dragMode == GestureHudType.BRIGHTNESS || dragMode == GestureHudType.VOLUME) {
                                            onHideControlsForDrag()
                                        }
                                    }
                                }
                            }

                            if (isPanningZoom) {
                                val deltaFracX = dx / (baseDispW * workingScale)
                                val deltaFracY = dy / (baseDispH * workingScale)
                                val maxPanFrac = (((workingScale - 1f).coerceAtLeast(0f) / workingScale) * 0.5f + 0.45f)
                                    .coerceIn(0.45f, 1.35f)
                                val nextOffset = Offset(
                                    x = (workingOffset.x + deltaFracX).coerceIn(-maxPanFrac, maxPanFrac),
                                    y = (workingOffset.y + deltaFracY).coerceIn(-maxPanFrac, maxPanFrac)
                                )
                                workingOffset = nextOffset
                                onScaleOffsetChange(workingScale, nextOffset)
                                change.consume()
                            } else when (dragMode) {
                                GestureHudType.BRIGHTNESS -> {
                                    val delta = (-totalDragY / dragRangePx) * s.volBrightSensitivity.coerceIn(0.5f, 4.0f)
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
                                    val maxVolPercent = if (s.volumeBoostEnabled && s.maxVolumeLimit > 100) {
                                        s.maxVolumeLimit.coerceIn(100, 200).toFloat()
                                    } else 100f
                                    val delta = (-totalDragY / dragRangePx) * 100f * s.volBrightSensitivity.coerceIn(0.5f, 4.0f)
                                    val targetPercent = (startCombinedVol + delta).coerceIn(0f, maxVolPercent)
                                    if (mpvView.playbackState.value.isMuted && delta > 0f) {
                                        mpvView.setMuted(false)
                                    }
                                    if (targetPercent <= 100f) {
                                        val sysVol = ((targetPercent / 100f) * maxSystemVolume).roundToInt()
                                            .coerceIn(0, maxSystemVolume)
                                        if (sysVol != lastAppliedSysVol) {
                                            lastAppliedSysVol = sysVol
                                            runCatching {
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, sysVol, 0)
                                            }
                                        }
                                        if (lastAppliedMpvVol != 100) {
                                            lastAppliedMpvVol = 100
                                            mpvView.setMpvVolume(100)
                                        }
                                    } else {
                                        if (lastAppliedSysVol != maxSystemVolume) {
                                            lastAppliedSysVol = maxSystemVolume
                                            runCatching {
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxSystemVolume, 0)
                                            }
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
                                        val configuredSpan = s.swipeSeekSpanSeconds.coerceIn(30, 600).toDouble()
                                        val seekSpanSec = minOf(totalDurationSec, configuredSpan)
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
