package com.example.ui.components

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onGloballyPositioned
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shared edge-to-edge modal bottom sheet dialog with:
 * - Reliable navigation bar bottom inset measurement from BOTH host and dialog windows so action
 *   rows (like Delete) sit cleanly above Android 3-button or gesture navigation bars.
 * - Zero-lag synchronous drag offset + single tracked animation Job so swipe-down / flick-down
 *   NEVER gets cancelled or stuck mid-screen.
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
    bottomPadding: Dp = 8.dp,
    bottomInsetExtra: Dp = 6.dp,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val hostView = LocalView.current

    val composeHostNavBottomPx = with(density) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().roundToPx()
    }
    val hostRootNavBottomPx = remember(hostView, composeHostNavBottomPx) {
        val insets = ViewCompat.getRootWindowInsets(hostView)
        val visible = insets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        max(visible, composeHostNavBottomPx)
    }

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
            WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
            dialogWindow.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            dialogWindow.setGravity(Gravity.BOTTOM)
            dialogWindow.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            dialogWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
            dialogWindow.statusBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dialogWindow.isNavigationBarContrastEnforced = false
                dialogWindow.isStatusBarContrastEnforced = false
            }
            val controller = WindowInsetsControllerCompat(dialogWindow, dialogWindow.decorView)
            controller.isAppearanceLightNavigationBars = !isDark
            controller.isAppearanceLightStatusBars = !isDark
        }

        val dialogComposeNavBottomPx = with(density) {
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().roundToPx()
        }
        val dialogVisibleNavBottomPx = ViewCompat.getRootWindowInsets(dialogView)
            ?.getInsets(WindowInsetsCompat.Type.navigationBars())
            ?.bottom ?: 0
        var measuredOverlapPx by remember { mutableIntStateOf(-1) }
        val effectiveNavOverlapPx = if (measuredOverlapPx >= 0) {
            measuredOverlapPx
        } else {
            max(dialogComposeNavBottomPx, dialogVisibleNavBottomPx)
        }
        val safeBottomInset = with(density) { effectiveNavOverlapPx.toDp() }

        val scope = rememberCoroutineScope()
        // Synchronous float state eliminates queued snapTo coroutines overwriting animateTo!
        var offsetPx by remember { mutableFloatStateOf(0f) }
        var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 420.dp.toPx() }) }
        var isDismissing by remember { mutableStateOf(false) }
        var settleJob by remember { mutableStateOf<Job?>(null) }

        val dismissThresholdPx = with(density) { 64.dp.toPx() }
        val dismissVelocityThreshold = with(density) { 480.dp.toPx() }
        val minDismissDistPx = with(density) { 360.dp.toPx() }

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
                        animationSpec = tween(durationMillis = 165)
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

        val nestedScrollConnection = remember(dismissThresholdPx, dismissVelocityThreshold) {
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

        val backdropProgress = (1f - (offsetPx / max(sheetHeightPx, 1f))).coerceIn(0f, 1f)
        val backdropInteraction = remember { MutableInteractionSource() }
        val sheetInteraction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    if (hostRootNavBottomPx > 0 && hostView.height > 0 && dialogView.height > 0) {
                        val hostLoc = IntArray(2)
                        val dialogLoc = IntArray(2)
                        hostView.getLocationOnScreen(hostLoc)
                        dialogView.getLocationOnScreen(dialogLoc)
                        val navTopOnScreen = (hostLoc[1] + hostView.height) - hostRootNavBottomPx
                        val dialogBottomOnScreen = dialogLoc[1] + dialogView.height
                        measuredOverlapPx = (dialogBottomOnScreen - navTopOnScreen).coerceIn(0, hostRootNavBottomPx)
                    } else {
                        measuredOverlapPx = 0
                    }
                }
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
                    .offset { IntOffset(0, offsetPx.roundToInt()) }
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
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = topPadding,
                        bottom = if (safeBottomInset > 0.dp) safeBottomInset + bottomInsetExtra else bottomPadding
                    )
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                content = content
            )
        }
    }
}
