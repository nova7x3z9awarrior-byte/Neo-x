package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shared edge-to-edge modal bottom sheet dialog with:
 * - Reliable navigation bar bottom inset measurement taken from BOTH the host window
 *   (outside Dialog) and the Dialog window so action rows (like Delete) never sit under
 *   Android 3-button or gesture navigation bars.
 * - Smooth drag/flick swipe-down to dismiss via both direct gesture on the sheet/handle
 *   and NestedScrollConnection handoff from inner verticalScroll lists.
 */
@Composable
internal fun NexaBottomSheetDialog(
    sheetBackground: Color,
    isDark: Boolean,
    onDismiss: () -> Unit,
    scrimAlpha: Float = 0.65f,
    cornerRadius: Dp = 26.dp,
    maxWidth: Dp = 520.dp,
    horizontalPadding: Dp = 18.dp,
    topPadding: Dp = 14.dp,
    bottomPadding: Dp = 16.dp,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val hostView = LocalView.current

    // Read navigation bar height OUTSIDE the Dialog window where insets are always accurate.
    val composeHostNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val viewRootNavBottomPx = remember(hostView) {
        val insets = ViewCompat.getRootWindowInsets(hostView)
        val visible = insets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        val ignoringVis = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        max(visible, ignoringVis)
    }
    val viewRootNavBottom = with(density) { viewRootNavBottomPx.toDp() }
    val hostBottomInset = if (composeHostNavBottom > viewRootNavBottom) composeHostNavBottom else viewRootNavBottom

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            dialogWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
            dialogWindow.statusBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dialogWindow.isNavigationBarContrastEnforced = false
            }
            val controller = WindowInsetsControllerCompat(dialogWindow, dialogWindow.decorView)
            controller.isAppearanceLightNavigationBars = !isDark
            controller.isAppearanceLightStatusBars = !isDark
        }

        val dialogComposeNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val dialogRootNavBottomPx = ViewCompat.getRootWindowInsets(dialogView)
            ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
            ?.bottom ?: 0
        val dialogRootNavBottom = with(density) { dialogRootNavBottomPx.toDp() }
        val safeBottomInset = maxOf(hostBottomInset, dialogComposeNavBottom, dialogRootNavBottom)

        val scope = rememberCoroutineScope()
        val offsetY = remember { Animatable(0f) }
        var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 420.dp.toPx() }) }
        val dismissThresholdPx = with(density) { 84.dp.toPx() }
        val dismissVelocityThreshold = with(density) { 650.dp.toPx() }
        var isDismissing by remember { mutableFloatStateOf(0f) }

        fun animateDismiss() {
            if (isDismissing != 0f) return
            isDismissing = 1f
            scope.launch {
                val target = max(sheetHeightPx, with(density) { 360.dp.toPx() })
                offsetY.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 170)
                )
                onDismiss()
            }
        }

        fun settleAfterDrag(velocityY: Float) {
            if (offsetY.value > dismissThresholdPx || velocityY > dismissVelocityThreshold) {
                animateDismiss()
            } else {
                scope.launch {
                    offsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }
        }

        val nestedScrollConnection = remember(dismissThresholdPx, dismissVelocityThreshold) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // When sheet is already pulled down, consume upward drag to pull sheet back up first.
                    if (available.y < 0f && offsetY.value > 0f) {
                        val consumedY = available.y.coerceAtLeast(-offsetY.value)
                        scope.launch {
                            offsetY.snapTo((offsetY.value + consumedY).coerceAtLeast(0f))
                        }
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    // Once inner list hits top, dragging further down pulls the sheet down.
                    if (available.y > 0f && source == NestedScrollSource.UserInput) {
                        scope.launch {
                            offsetY.snapTo((offsetY.value + available.y).coerceAtLeast(0f))
                        }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (offsetY.value > 0f) {
                        settleAfterDrag(available.y)
                        return available
                    }
                    return Velocity.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (offsetY.value > 0f) {
                        settleAfterDrag(available.y)
                    }
                    return Velocity.Zero
                }
            }
        }

        val backdropProgress = (1f - (offsetY.value / max(sheetHeightPx, 1f))).coerceIn(0f, 1f)
        val backdropInteraction = remember { MutableInteractionSource() }
        val sheetInteraction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha * backdropProgress))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = { animateDismiss() }
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                    .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    .nestedScroll(nestedScrollConnection)
                    .clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
                    .background(sheetBackground)
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .pointerInput(dismissThresholdPx, dismissVelocityThreshold) {
                        val velocityTracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { velocityTracker.resetTracking() },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val next = (offsetY.value + dragAmount).coerceAtLeast(0f)
                                scope.launch { offsetY.snapTo(next) }
                            },
                            onDragCancel = { settleAfterDrag(0f) },
                            onDragEnd = {
                                val vy = velocityTracker.calculateVelocity().y
                                settleAfterDrag(vy)
                            }
                        )
                    }
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = topPadding,
                        bottom = if (safeBottomInset > 0.dp) safeBottomInset + 6.dp else bottomPadding
                    )
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                content = content
            )
        }
    }
}
