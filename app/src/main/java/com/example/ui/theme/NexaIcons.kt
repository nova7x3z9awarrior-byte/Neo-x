package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.player.HomeQuickFilter

/**
 * Exact HTML Footer Home icon (filled when active, stroked outline when inactive).
 */
@Composable
fun NexaHomeNavIcon(
    filled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val path = Path().apply {
            moveTo(12f * sx, 3.172f * sy)
            lineTo(3f * sx, 10.672f * sy)
            lineTo(3f * sx, 20f * sy)
            quadraticTo(3f * sx, 21f * sy, 4f * sx, 21f * sy)
            lineTo(9f * sx, 21f * sy)
            lineTo(9f * sx, 15f * sy)
            lineTo(15f * sx, 15f * sy)
            lineTo(15f * sx, 21f * sy)
            lineTo(20f * sx, 21f * sy)
            quadraticTo(21f * sx, 21f * sy, 21f * sx, 20f * sy)
            lineTo(21f * sx, 10.672f * sy)
            close()
        }
        if (filled) {
            drawPath(path, color = tint, style = Fill)
        } else {
            drawPath(
                path,
                color = tint,
                style = Stroke(width = 2.0f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Exact HTML Footer Me icon (circle head + shoulders arc, filled when active, stroked when inactive).
 */
@Composable
fun NexaMeNavIcon(
    filled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 2.0f * sx
        val style = if (filled) Fill else Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(
            color = tint,
            radius = 4f * sx,
            center = Offset(12f * sx, 7f * sy),
            style = style
        )

        val bodyPath = Path().apply {
            moveTo(4f * sx, 21f * sy)
            lineTo(4f * sx, 19f * sy)
            cubicTo(4f * sx, 16.791f * sy, 5.791f * sx, 15f * sy, 8f * sx, 15f * sy)
            lineTo(16f * sx, 15f * sy)
            cubicTo(18.209f * sx, 15f * sy, 20f * sx, 16.791f * sy, 20f * sx, 19f * sy)
            lineTo(20f * sx, 21f * sy)
            if (filled) close()
        }
        drawPath(bodyPath, color = tint, style = style)
    }
}

/**
 * Crisp geometric Play triangle matching HTML Floating Resume FAB (<polygon points="6 4 20 12 6 20 6 4"/>).
 */
@Composable
fun NexaPlayTriangleIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val path = Path().apply {
            moveTo(7.5f * sx, 4f * sy)
            lineTo(21.5f * sx, 12f * sy)
            lineTo(7.5f * sx, 20f * sy)
            close()
        }
        drawPath(path, color = tint, style = Fill)
    }
}

/**
 * Exact HTML QuickFilterStrip & Me tile icons.
 */
@Composable
fun NexaQuickFilterIcon(
    filter: HomeQuickFilter,
    tint: Color,
    modifier: Modifier = Modifier.size(16.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 2.0f * sx
        val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (filter) {
            HomeQuickFilter.RECENTLY_PLAYED -> {
                drawCircle(
                    color = tint,
                    radius = 9f * sx,
                    center = Offset(12f * sx, 12f * sy),
                    style = strokeStyle
                )
                val hands = Path().apply {
                    moveTo(12f * sx, 7f * sy)
                    lineTo(12f * sx, 12f * sy)
                    lineTo(15.5f * sx, 14f * sy)
                }
                drawPath(hands, color = tint, style = strokeStyle)
            }
            HomeQuickFilter.PRIVATE_VAULT -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(4f * sx, 11f * sy),
                    size = Size(16f * sx, 10f * sy),
                    cornerRadius = CornerRadius(2.2f * sx, 2.2f * sy),
                    style = strokeStyle
                )
                val shackle = Path().apply {
                    moveTo(8f * sx, 11f * sy)
                    lineTo(8f * sx, 7f * sy)
                    cubicTo(8f * sx, 4.79f * sy, 9.79f * sy, 3f * sy, 12f * sx, 3f * sy)
                    cubicTo(14.21f * sx, 3f * sy, 16f * sx, 4.79f * sy, 16f * sx, 7f * sy)
                    lineTo(16f * sx, 11f * sy)
                }
                drawPath(shackle, color = tint, style = strokeStyle)
            }
            HomeQuickFilter.RECENTLY_ADDED -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(3f * sx, 5f * sy),
                    size = Size(18f * sx, 14f * sy),
                    cornerRadius = CornerRadius(2.6f * sx, 2.6f * sy),
                    style = strokeStyle
                )
                drawLine(tint, Offset(12f * sx, 9f * sy), Offset(12f * sx, 15f * sy), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, Offset(9f * sx, 12f * sy), Offset(15f * sx, 12f * sy), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            HomeQuickFilter.PLAYLISTS -> {
                drawLine(tint, Offset(4f * sx, 6f * sy), Offset(16f * sx, 6f * sy), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, Offset(4f * sx, 12f * sy), Offset(16f * sx, 12f * sy), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, Offset(4f * sx, 18f * sy), Offset(11f * sx, 18f * sy), strokeWidth = stroke, cap = StrokeCap.Round)
                val tri = Path().apply {
                    moveTo(15f * sx, 15f * sy)
                    lineTo(21f * sx, 18f * sy)
                    lineTo(15f * sx, 21f * sy)
                    close()
                }
                drawPath(tri, color = tint, style = Fill)
            }
            HomeQuickFilter.FAVORITES -> {
                val heart = Path().apply {
                    moveTo(12f * sx, 21.2f * sy)
                    lineTo(10.6f * sx, 19.9f * sy)
                    cubicTo(5.6f * sx, 15.35f * sy, 2.3f * sx, 12.35f * sy, 2.3f * sx, 8.65f * sy)
                    cubicTo(2.3f * sx, 5.65f * sy, 4.65f * sx, 3.3f * sy, 7.65f * sx, 3.3f * sy)
                    cubicTo(9.35f * sx, 3.3f * sy, 10.98f * sx, 4.1f * sy, 12f * sx, 5.35f * sy)
                    cubicTo(13.02f * sx, 4.1f * sy, 14.65f * sx, 3.3f * sy, 16.35f * sx, 3.3f * sy)
                    cubicTo(19.35f * sx, 3.3f * sy, 21.7f * sx, 5.65f * sy, 21.7f * sx, 8.65f * sy)
                    cubicTo(21.7f * sx, 12.35f * sy, 18.4f * sx, 15.35f * sy, 13.4f * sx, 19.9f * sy)
                    close()
                }
                drawPath(heart, color = tint, style = strokeStyle)
            }
            HomeQuickFilter.CONTINUE_PLAY -> {
                val tri = Path().apply {
                    moveTo(6f * sx, 4f * sy)
                    lineTo(15f * sx, 12f * sy)
                    lineTo(6f * sx, 20f * sy)
                    close()
                }
                drawPath(tri, color = tint, style = Fill)
                drawLine(tint, Offset(18f * sx, 5f * sy), Offset(18f * sx, 19f * sy), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * Crisp outlined settings gear matching HTML Me card & dropdown menu SVG.
 */
@Composable
fun NexaSettingsGearIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 2.0f * sx
        val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color = tint, radius = 3.2f * sx, center = Offset(12f * sx, 12f * sy), style = style)
        drawCircle(color = tint, radius = 7.4f * sx, center = Offset(12f * sx, 12f * sy), style = Stroke(width = 1.85f * sx))
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            val cos = kotlin.math.cos(angle).toFloat()
            val sin = kotlin.math.sin(angle).toFloat()
            drawLine(
                color = tint,
                start = Offset((12f + 7.4f * cos) * sx, (12f + 7.4f * sin) * sy),
                end = Offset((12f + 10.2f * cos) * sx, (12f + 10.2f * sin) * sy),
                strokeWidth = 2.3f * sx,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Modern minimalist Trash icon (tapered rounded bin, arched handle, delicate inner slats).
 */
@Composable
fun NexaTrashIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(21.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 1.85f * sx
        val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Lid bar
        drawLine(
            color = tint,
            start = Offset(4.2f * sx, 6.8f * sy),
            end = Offset(19.8f * sx, 6.8f * sy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        // Rounded top handle arch
        val handle = Path().apply {
            moveTo(9.0f * sx, 6.8f * sy)
            lineTo(9.0f * sx, 4.9f * sy)
            quadraticTo(9.0f * sx, 3.6f * sy, 10.3f * sx, 3.6f * sy)
            lineTo(13.7f * sx, 3.6f * sy)
            quadraticTo(15.0f * sx, 3.6f * sy, 15.0f * sx, 4.9f * sy)
            lineTo(15.0f * sx, 6.8f * sy)
        }
        drawPath(handle, color = tint, style = strokeStyle)

        // Slightly tapered rounded bin
        val bin = Path().apply {
            moveTo(6.0f * sx, 6.8f * sy)
            lineTo(6.9f * sx, 18.4f * sy)
            quadraticTo(7.05f * sx, 20.2f * sy, 8.85f * sx, 20.2f * sy)
            lineTo(15.15f * sx, 20.2f * sy)
            quadraticTo(16.95f * sx, 20.2f * sy, 17.1f * sx, 18.4f * sy)
            lineTo(18.0f * sx, 6.8f * sy)
        }
        drawPath(bin, color = tint, style = strokeStyle)

        // Subtle inner vertical lines
        drawLine(
            color = tint,
            start = Offset(10.2f * sx, 11.0f * sy),
            end = Offset(10.45f * sx, 16.4f * sy),
            strokeWidth = 1.6f * sx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(13.8f * sx, 11.0f * sy),
            end = Offset(13.55f * sx, 16.4f * sy),
            strokeWidth = 1.6f * sx,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Clean Search magnifying-glass icon with a compact shorter handle.
 */
@Composable
fun NexaSearchIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 2.0f * sx
        val cx = 10.8f * sx
        val cy = 10.8f * sy
        val radius = 6.4f * sx

        drawCircle(
            color = tint,
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = stroke)
        )
        // Compact short handle starting cleanly at outer circle edge (45 deg)
        drawLine(
            color = tint,
            start = Offset((10.8f + 4.7f) * sx, (10.8f + 4.7f) * sy),
            end = Offset((10.8f + 7.2f) * sx, (10.8f + 7.2f) * sy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Modern Share icon with a sleek curved forward-out arrow and open rounded tray.
 */
@Composable
fun NexaShareIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 1.9f * sx
        val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Sleek open rounded container tray (open at top-right for the curved arrow)
        val tray = Path().apply {
            moveTo(10.8f * sx, 5.2f * sy)
            lineTo(7.4f * sx, 5.2f * sy)
            quadraticTo(4.5f * sx, 5.2f * sy, 4.5f * sx, 8.1f * sy)
            lineTo(4.5f * sx, 16.4f * sy)
            quadraticTo(4.5f * sx, 19.3f * sy, 7.4f * sx, 19.3f * sy)
            lineTo(16.2f * sx, 19.3f * sy)
            quadraticTo(19.1f * sx, 19.3f * sy, 19.1f * sx, 16.4f * sy)
            lineTo(19.1f * sx, 13.8f * sy)
        }
        drawPath(tray, color = tint, style = strokeStyle)

        // Graceful curved forward-out arrow
        val arrowShaft = Path().apply {
            moveTo(9.6f * sx, 14.4f * sy)
            cubicTo(
                10.3f * sx, 9.8f * sy,
                13.5f * sx, 6.7f * sy,
                19.2f * sx, 5.6f * sy
            )
        }
        drawPath(arrowShaft, color = tint, style = strokeStyle)

        // Crisp rounded arrowhead
        val arrowHead = Path().apply {
            moveTo(14.5f * sx, 4.7f * sy)
            lineTo(19.4f * sx, 5.5f * sy)
            lineTo(17.9f * sx, 10.0f * sy)
        }
        drawPath(arrowHead, color = tint, style = strokeStyle)
    }
}


