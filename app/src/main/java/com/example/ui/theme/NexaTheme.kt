package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class NexaPalette(
    val isDark: Boolean,
    val bgPlain: Color,
    val surfaceElevated: Color,
    val surfaceHover: Color,
    val pillBg: Color,
    val pillActiveBg: Color,
    val pillActiveInk: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val lineSubtle: Color,
    val borderPopover: Color,
    val thumbBg: Color,
    val toggleOff: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color = Color.White,
    val danger: Color = if (isDark) Color(0xFFFF5A5F) else Color(0xFFDC2626)
)

fun buildNexaPalette(isDark: Boolean, accent: Color): NexaPalette =
    if (isDark) {
        NexaPalette(
            isDark = true,
            bgPlain = Color(0xFF0F0F11),
            surfaceElevated = Color(0xFF18181B),
            surfaceHover = Color(0xFF222226),
            pillBg = Color(0xFF1E1E22),
            pillActiveBg = Color(0xFFFFFFFF),
            pillActiveInk = Color(0xFF0F0F11),
            inkPrimary = Color(0xFFF5F5F7),
            inkSecondary = Color(0xFFA1A1AA),
            lineSubtle = Color(0xFF26262A),
            borderPopover = Color(0xFF34343A),
            thumbBg = Color(0xFF1A1A1E),
            toggleOff = Color(0xFF3A3A40),
            accent = accent,
            accentSoft = accent.copy(alpha = 0.18f)
        )
    } else {
        NexaPalette(
            isDark = false,
            bgPlain = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFF4F4F6),
            surfaceHover = Color(0xFFEAEAEF),
            pillBg = Color(0xFFF2F2F5),
            pillActiveBg = Color(0xFF111114),
            pillActiveInk = Color(0xFFFFFFFF),
            inkPrimary = Color(0xFF111114),
            inkSecondary = Color(0xFF63636B),
            lineSubtle = Color(0xFFE5E5EA),
            borderPopover = Color(0xFFD4D4DC),
            thumbBg = Color(0xFFEFEFF3),
            toggleOff = Color(0xFFD1D1D6),
            accent = accent,
            accentSoft = accent.copy(alpha = 0.12f)
        )
    }

val LocalNexaPalette = staticCompositionLocalOf {
    buildNexaPalette(isDark = true, accent = AccentPreset.ORANGE.color)
}

object NexaTheme {
    val colors: NexaPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalNexaPalette.current
}

/**
 * Custom FolderIconDrawable equivalent rendered in Compose Canvas.
 * Matches NexaTheme.FolderIconDrawable(darkMode, highlighted, accentColor).
 */
@Composable
fun NexaFolderIcon(
    darkMode: Boolean,
    highlighted: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier.size(48.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val backColor = when {
            highlighted -> accentColor.copy(alpha = 0.72f)
            darkMode -> Color(0xFF2E2E34)
            else -> Color(0xFFD2D2DA)
        }
        val frontColor = when {
            highlighted -> accentColor
            darkMode -> Color(0xFF3E3E46)
            else -> Color(0xFFE4E4EC)
        }
        val tabHighlight = if (highlighted) {
            Color.White.copy(alpha = 0.18f)
        } else if (darkMode) {
            Color.White.copy(alpha = 0.08f)
        } else {
            Color.White.copy(alpha = 0.45f)
        }

        // Folder back silhouette with raised left tab
        val backPath = Path().apply {
            val r = w * 0.10f
            val topY = h * 0.12f
            val tabEnd = w * 0.44f
            val shoulderY = h * 0.24f
            moveTo(0f, topY + r)
            quadraticTo(0f, topY, r, topY)
            lineTo(tabEnd - r * 0.35f, topY)
            lineTo(tabEnd + w * 0.08f, shoulderY)
            lineTo(w - r, shoulderY)
            quadraticTo(w, shoulderY, w, shoulderY + r)
            lineTo(w, h * 0.86f - r)
            quadraticTo(w, h * 0.86f, w - r, h * 0.86f)
            lineTo(r, h * 0.86f)
            quadraticTo(0f, h * 0.86f, 0f, h * 0.86f - r)
            close()
        }
        drawPath(backPath, color = backColor)

        // Subtle inner paper strip visible between back and front flaps
        drawRoundRect(
            color = if (darkMode) Color(0xFF52525C) else Color(0xFFFFFFFF),
            topLeft = Offset(w * 0.08f, h * 0.27f),
            size = Size(w * 0.84f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )

        // Front rounded flap
        drawRoundRect(
            color = frontColor,
            topLeft = Offset(0f, h * 0.33f),
            size = Size(w, h * 0.55f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )

        // Top sheen on front flap
        drawLine(
            color = tabHighlight,
            start = Offset(w * 0.10f, h * 0.355f),
            end = Offset(w * 0.90f, h * 0.355f),
            strokeWidth = (h * 0.032f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )

        // Minimal play notch on highlighted folder
        if (highlighted) {
            val playPath = Path().apply {
                val cx = w * 0.50f
                val cy = h * 0.61f
                val s = w * 0.11f
                moveTo(cx - s * 0.55f, cy - s * 0.72f)
                lineTo(cx + s * 0.85f, cy)
                lineTo(cx - s * 0.55f, cy + s * 0.72f)
                close()
            }
            drawPath(playPath, color = Color.White.copy(alpha = 0.92f))
        }
    }
}

/**
 * Custom FolderPermissionIconDrawable equivalent rendered in Compose Canvas.
 */
@Composable
fun NexaFolderPermissionIcon(
    darkMode: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier.size(64.dp)
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        NexaFolderIcon(
            darkMode = darkMode,
            highlighted = false,
            accentColor = accentColor,
            modifier = Modifier.size(56.dp)
        )
        Canvas(modifier = Modifier.size(64.dp)) {
            val cx = size.width * 0.74f
            val cy = size.height * 0.70f
            val r = size.minDimension * 0.19f
            drawCircle(
                color = if (darkMode) Color(0xFF0F0F11) else Color.White,
                radius = r + 3.dp.toPx(),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = accentColor,
                radius = r,
                center = Offset(cx, cy)
            )
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            val pad = r * 0.42f
            drawLine(
                color = Color.White,
                start = Offset(cx - pad, cy),
                end = Offset(cx + pad, cy),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(cx, cy - pad),
                end = Offset(cx, cy + pad),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Exact NexaTheme pill switch: 44dp x 24dp track, accent when on / toggleOff(dark) when off.
 * Zero animations, preserves >= 48dp accessible touch target.
 */
@Composable
fun NexaPillSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val palette = NexaTheme.colors
    val trackColor = when {
        !enabled -> palette.toggleOff.copy(alpha = 0.5f)
        checked -> accentColor
        else -> palette.toggleOff
    }
    val thumbColor = if (enabled) Color.White else Color.White.copy(alpha = 0.7f)
    val trackWidth: Dp = 44.dp
    val trackHeight: Dp = 24.dp

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(trackWidth)
                .height(trackHeight)
                .clip(RoundedCornerShape(trackHeight / 2))
                .background(trackColor)
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = if (checked) 20.dp else 0.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}
