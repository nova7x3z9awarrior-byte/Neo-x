package com.example.ui.components

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
 * - Reliable WindowInsets safe bottom/top padding across Android 7-17 (including One UI edge-to-edge)
 *   so action/sort rows never clip under gesture pills or 3-button navigation bars.
 * - Container-aware max height via BoxWithConstraints so lists expand naturally without cutting off items.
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
    bottomPadding: Dp = 12.dp,
    bottomInsetExtra: Dp = 10.dp,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val hostView = LocalView.current

    val hostBottomInsetPx = with(density) {
        WindowInsets.safeDrawing.union(WindowInsets.tappableElement)
            .asPaddingValues().calculateBottomPadding().roundToPx()
    }
    val hostRootBottomPx = ViewCompat.getRootWindowInsets(hostView)
        ?.getInsets(
            WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.tappableElement() or
                WindowInsetsCompat.Type.ime()
        )?.bottom ?: 0
    val hostTopInsetPx = with(density) {
        WindowInsets.safeDrawing
            .asPaddingValues().calculateTopPadding().roundToPx()
    }
    val hostRootTopPx = ViewCompat.getRootWindowInsets(hostView)
        ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        ?.top ?: 0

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
            dialogWindow.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                @Suppress("DEPRECATION")
                dialogWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                dialogWindow.statusBarColor = android.graphics.Color.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dialogWindow.isNavigationBarContrastEnforced = false
                dialogWindow.isStatusBarContrastEnforced = false
            }
            val controller = WindowInsetsControllerCompat(dialogWindow, dialogWindow.decorView)
            controller.isAppearanceLightNavigationBars = !isDark
            controller.isAppearanceLightStatusBars = !isDark

            val attrs = dialogWindow.attributes
            val desiredFlags = (attrs.flags
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                or WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS) and
                WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv() and
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS.inv()
            val desiredCutoutMode = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                else -> attrs.layoutInDisplayCutoutMode
            }
            val desiredSoftInput = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            val needsFitInsetsClear = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                attrs.fitInsetsTypes != 0
            val needsUpdate = attrs.width != WindowManager.LayoutParams.MATCH_PARENT ||
                attrs.height != WindowManager.LayoutParams.MATCH_PARENT ||
                attrs.gravity != Gravity.FILL ||
                attrs.x != 0 ||
                attrs.y != 0 ||
                attrs.flags != desiredFlags ||
                attrs.softInputMode != desiredSoftInput ||
                needsFitInsetsClear ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    attrs.layoutInDisplayCutoutMode != desiredCutoutMode)

            if (needsUpdate) {
                attrs.width = WindowManager.LayoutParams.MATCH_PARENT
                attrs.height = WindowManager.LayoutParams.MATCH_PARENT
                attrs.gravity = Gravity.FILL
                attrs.x = 0
                attrs.y = 0
                attrs.flags = desiredFlags
                attrs.softInputMode = desiredSoftInput
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    attrs.layoutInDisplayCutoutMode = desiredCutoutMode
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    attrs.fitInsetsTypes = 0
                }
                dialogWindow.attributes = attrs
                ViewCompat.requestApplyInsets(dialogView)
            }
        }
        LaunchedEffect(dialogView) {
            ViewCompat.requestApplyInsets(dialogView)
        }

        val dialogBottomInsetPx = with(density) {
            WindowInsets.safeDrawing.union(WindowInsets.tappableElement)
                .asPaddingValues().calculateBottomPadding().roundToPx()
        }
        val dialogRootBottomPx = ViewCompat.getRootWindowInsets(dialogView)
            ?.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.tappableElement() or
                    WindowInsetsCompat.Type.ime()
            )?.bottom ?: 0
        val dialogTopInsetPx = with(density) {
            WindowInsets.safeDrawing
                .asPaddingValues().calculateTopPadding().roundToPx()
        }
        val dialogRootTopPx = ViewCompat.getRootWindowInsets(dialogView)
            ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            ?.top ?: 0

        val effectiveBottomPx = max(
            max(dialogBottomInsetPx, dialogRootBottomPx),
            max(hostBottomInsetPx, hostRootBottomPx)
        )
        val effectiveTopPx = max(
            max(dialogTopInsetPx, dialogRootTopPx),
            max(hostTopInsetPx, hostRootTopPx)
        )
        val safeBottomInset = with(density) { effectiveBottomPx.toDp() }
        val safeTopInset = with(density) { effectiveTopPx.toDp() }
        val effectiveExtra = maxOf(bottomInsetExtra, 10.dp)
        val computedBottomPadding = maxOf(
            bottomPadding,
            if (safeBottomInset > 0.dp) safeBottomInset + effectiveExtra
            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) 28.dp
            else 18.dp
        )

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

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha * backdropProgress))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = { animateDismiss() }
                )
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.BottomCenter
        ) {
            val maxSheetHeight = (maxHeight - safeTopInset - 24.dp)
                .coerceAtLeast(220.dp)
                .coerceAtMost(maxHeight * 0.88f)
            Column(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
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
                        bottom = computedBottomPadding
                    )
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                content = content
            )
        }
    }
}
