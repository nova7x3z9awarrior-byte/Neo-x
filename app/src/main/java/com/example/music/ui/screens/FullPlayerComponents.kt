package com.example.music.ui.screens

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.music.data.RepeatModeState
import com.example.music.ui.components.TrackArtworkLoader
import com.example.music.ui.components.TrackArtworkRequest

/**
 * Shape-aware hero artwork covering the upper section of the audio player.
 * Uses a silky S-curve progressive blur bridge ([mediumBlurredArtwork] behind crisp artwork)
 * that melts invisibly into the full-screen vertically mirrored liquid glass backdrop with
 * zero hard edges, zero excessive zooming, and optional top/side feathering for wide 16:9 or
 * ultra-tall covers.
 * When a track has no embedded thumbnail, renders ONLY the plain theme-colored surface
 * and a clean centered music note icon (no rings, waves, or decorative arcs).
 */
@Composable
fun FullBleedPlayerArtwork(
    trackUri: String?,
    mediumBlurredArtwork: ImageBitmap?,
    fadeBottomColor: Color,
    hasArtworkFallbackTint: Color,
    showNoArtworkNote: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
    contentAlignment: Alignment = Alignment.TopCenter,
    fadeTopEdge: Boolean = false,
    fadeSideEdges: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customLoader = remember(context) { TrackArtworkLoader.get(context) }
    val hasTrackUri = !trackUri.isNullOrBlank()
    val hasGlassBridge = mediumBlurredArtwork != null && hasTrackUri

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (hasGlassBridge) Color.Transparent else hasArtworkFallbackTint),
        contentAlignment = Alignment.Center
    ) {
        // Plain dark fallback with ONLY the centered music note icon when no artwork exists
        if (showNoArtworkNote && !hasGlassBridge) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier
                    .padding(bottom = 28.dp)
                    .size(112.dp)
            )
        }

        if (hasTrackUri) {
            val verticalMaskBrush = remember(fadeTopEdge) {
                if (fadeTopEdge) {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.05f to Color.Black.copy(alpha = 0.35f),
                            0.14f to Color.Black.copy(alpha = 0.90f),
                            0.20f to Color.Black,
                            0.68f to Color.Black,
                            0.79f to Color.Black.copy(alpha = 0.78f),
                            0.88f to Color.Black.copy(alpha = 0.40f),
                            0.95f to Color.Black.copy(alpha = 0.10f),
                            1.00f to Color.Transparent
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Black,
                            0.68f to Color.Black,
                            0.78f to Color.Black.copy(alpha = 0.80f),
                            0.87f to Color.Black.copy(alpha = 0.44f),
                            0.94f to Color.Black.copy(alpha = 0.12f),
                            0.98f to Color.Black.copy(alpha = 0.02f),
                            1.00f to Color.Transparent
                        )
                    )
                }
            }

            val bridgeMaskBrush = remember(fadeTopEdge) {
                if (fadeTopEdge) {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.10f to Color.Black.copy(alpha = 0.65f),
                            0.22f to Color.Black,
                            0.76f to Color.Black,
                            0.89f to Color.Black.copy(alpha = 0.48f),
                            0.96f to Color.Black.copy(alpha = 0.12f),
                            1.00f to Color.Transparent
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Black,
                            0.72f to Color.Black,
                            0.84f to Color.Black.copy(alpha = 0.68f),
                            0.93f to Color.Black.copy(alpha = 0.24f),
                            1.00f to Color.Transparent
                        )
                    )
                }
            }

            val sideFeatherBrush = remember {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.08f to Color.Black.copy(alpha = 0.72f),
                        0.15f to Color.Black,
                        0.85f to Color.Black,
                        0.92f to Color.Black.copy(alpha = 0.72f),
                        1.00f to Color.Transparent
                    )
                )
            }

            // Stage 1 (Transition Bridge): aspect-matched soft frosted blur melting smoothly into the mirror below
            if (mediumBlurredArtwork != null) {
                val baseBridge = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = bridgeMaskBrush, blendMode = BlendMode.DstIn)
                        if (fadeSideEdges) {
                            drawRect(brush = sideFeatherBrush, blendMode = BlendMode.DstIn)
                        }
                    }
                val bridgeModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    baseBridge.blur(16.dp, BlurredEdgeTreatment.Unbounded)
                } else {
                    baseBridge
                }
                Image(
                    bitmap = mediumBlurredArtwork,
                    contentDescription = null,
                    contentScale = contentScale,
                    alignment = contentAlignment,
                    modifier = bridgeModifier
                )
            }

            // Stage 2 (Crisp Hero Artwork): dissolves smoothly via S-curve so edges never leave a hard line
            val sharpModifier = if (hasGlassBridge) {
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = verticalMaskBrush, blendMode = BlendMode.DstIn)
                        if (fadeSideEdges) {
                            drawRect(brush = sideFeatherBrush, blendMode = BlendMode.DstIn)
                        }
                    }
            } else {
                Modifier.fillMaxSize()
            }

            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(TrackArtworkRequest(trackUri = trackUri, maxSizePx = 1080))
                    .placeholderMemoryCacheKey("track_art:sm:$trackUri")
                    .crossfade(false)
                    .build(),
                imageLoader = customLoader,
                contentDescription = "Album artwork",
                contentScale = contentScale,
                alignment = contentAlignment,
                modifier = sharpModifier
            )
        }

        // Top scrim so status bar, top drag handle, and "Now Playing" stay crisp over bright artwork/logos
        if (!fadeTopEdge) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Black.copy(alpha = 0.52f),
                                0.52f to Color.Black.copy(alpha = 0.26f),
                                1.00f to Color.Transparent
                            )
                        )
                    )
            )
        }

        // Fallback bottom fade only when no frosted glass backdrop is rendered beneath
        if (!hasGlassBridge) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.44f to Color.Transparent,
                                0.68f to fadeBottomColor.copy(alpha = 0.52f),
                                0.84f to fadeBottomColor.copy(alpha = 0.90f),
                                0.94f to fadeBottomColor,
                                1.00f to fadeBottomColor
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Bold filled double-left triangle Previous glyph matching the reference Apple Music screenshot.
 */
@Composable
fun ScreenshotDoublePrevIcon(
    color: Color,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cy = h * 0.5f
        val triH = h * 0.56f
        val halfH = triH * 0.5f
        val strokeW = w * 0.09f
        val stroke = Stroke(width = strokeW, join = StrokeJoin.Round)

        val leftPath = Path().apply {
            moveTo(w * 0.09f, cy)
            lineTo(w * 0.47f, cy - halfH)
            lineTo(w * 0.47f, cy + halfH)
            close()
        }
        val rightPath = Path().apply {
            moveTo(w * 0.48f, cy)
            lineTo(w * 0.88f, cy - halfH)
            lineTo(w * 0.88f, cy + halfH)
            close()
        }
        drawPath(leftPath, color = color, style = Fill)
        drawPath(leftPath, color = color, style = stroke)
        drawPath(rightPath, color = color, style = Fill)
        drawPath(rightPath, color = color, style = stroke)
    }
}

/**
 * Bold filled double-right triangle Next glyph matching the reference Apple Music screenshot.
 */
@Composable
fun ScreenshotDoubleNextIcon(
    color: Color,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cy = h * 0.5f
        val triH = h * 0.56f
        val halfH = triH * 0.5f
        val strokeW = w * 0.09f
        val stroke = Stroke(width = strokeW, join = StrokeJoin.Round)

        val leftPath = Path().apply {
            moveTo(w * 0.52f, cy)
            lineTo(w * 0.12f, cy - halfH)
            lineTo(w * 0.12f, cy + halfH)
            close()
        }
        val rightPath = Path().apply {
            moveTo(w * 0.91f, cy)
            lineTo(w * 0.53f, cy - halfH)
            lineTo(w * 0.53f, cy + halfH)
            close()
        }
        drawPath(leftPath, color = color, style = Fill)
        drawPath(leftPath, color = color, style = stroke)
        drawPath(rightPath, color = color, style = Fill)
        drawPath(rightPath, color = color, style = stroke)
    }
}

/**
 * Bold frameless rounded-triangle Play glyph used in both Full Player and Mini Player.
 */
@Composable
fun ScreenshotPlayIcon(
    color: Color,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.10f
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.24f, h * 0.84f)
            close()
        }
        drawPath(path, color = color, style = Fill)
        drawPath(path, color = color, style = Stroke(width = strokeW, join = StrokeJoin.Round))
    }
}

/**
 * Bold frameless twin rounded-bar Pause glyph used in both Full Player and Mini Player.
 */
@Composable
fun ScreenshotPauseIcon(
    color: Color,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.22f
        val barH = h * 0.72f
        val top = (h - barH) * 0.5f
        val corner = CornerRadius(barW * 0.42f, barW * 0.42f)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.21f, top),
            size = Size(barW, barH),
            cornerRadius = corner
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.57f, top),
            size = Size(barW, barH),
            cornerRadius = corner
        )
    }
}

/**
 * Cohesive bold rounded Close (X) glyph matching the Mini/Full Player icon weight.
 */
@Composable
fun ScreenshotCloseIcon(
    color: Color,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val sw = 2.45f * s
        drawLine(
            color = color,
            start = Offset(6.2f * s, 6.2f * s),
            end = Offset(17.8f * s, 17.8f * s),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(17.8f * s, 6.2f * s),
            end = Offset(6.2f * s, 17.8f * s),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Refined rounded heart Favorite glyph harmonized with the bold player icons.
 */
@Composable
fun PlayerFavoriteIcon(
    filled: Boolean,
    color: Color,
    size: Dp = 23.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val heart = Path().apply {
            moveTo(12f * s, 20.1f * s)
            cubicTo(11.6f * s, 20.1f * s, 3.2f * s, 14.9f * s, 3.2f * s, 8.9f * s)
            cubicTo(3.2f * s, 5.75f * s, 5.65f * s, 3.7f * s, 8.2f * s, 3.7f * s)
            cubicTo(9.9f * s, 3.7f * s, 11.2f * s, 4.65f * s, 12f * s, 5.85f * s)
            cubicTo(12.8f * s, 4.65f * s, 14.1f * s, 3.7f * s, 15.8f * s, 3.7f * s)
            cubicTo(18.35f * s, 3.7f * s, 20.8f * s, 5.75f * s, 20.8f * s, 8.9f * s)
            cubicTo(20.8f * s, 14.9f * s, 12.4f * s, 20.1f * s, 12f * s, 20.1f * s)
            close()
        }
        if (filled) {
            drawPath(heart, color = color, style = Fill)
            drawPath(heart, color = color, style = Stroke(width = 0.8f * s, join = StrokeJoin.Round))
        } else {
            drawPath(
                heart,
                color = color,
                style = Stroke(width = 2.25f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Refined Add-to-Playlist glyph with bold rounded lines matching the hero transport style.
 */
@Composable
fun PlayerPlaylistAddIcon(
    color: Color,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val st = Stroke(width = 2.3f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val lines = Path().apply {
            moveTo(3.5f * s, 6.4f * s); lineTo(18.5f * s, 6.4f * s)
            moveTo(3.5f * s, 11.6f * s); lineTo(14.0f * s, 11.6f * s)
            moveTo(3.5f * s, 16.8f * s); lineTo(10.6f * s, 16.8f * s)
            // Bold plus badge
            moveTo(17.5f * s, 13.4f * s); lineTo(17.5f * s, 19.8f * s)
            moveTo(14.3f * s, 16.6f * s); lineTo(20.7f * s, 16.6f * s)
        }
        drawPath(lines, color = color, style = st)
    }
}

/**
 * Bold rounded 3-dots options glyph matching the optical weight of Favorite & Add-to-Playlist.
 */
@Composable
fun PlayerMoreDotsIcon(
    color: Color,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val r = 2.15f * s
        val cy = 12f * s
        drawCircle(color = color, radius = r, center = Offset(5.2f * s, cy))
        drawCircle(color = color, radius = r, center = Offset(12f * s, cy))
        drawCircle(color = color, radius = r, center = Offset(18.8f * s, cy))
    }
}

/**
 * Bold rounded Shuffle / Play-In-Order glyph for the bottom utility dock.
 */
@Composable
fun PlayerShuffleIcon(
    isShuffleOn: Boolean,
    color: Color,
    size: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val st = Stroke(width = 2.25f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            if (isShuffleOn) {
                moveTo(3.4f * s, 16.8f * s)
                lineTo(6.0f * s, 16.8f * s)
                cubicTo(9.3f * s, 16.8f * s, 11.0f * s, 12.0f * s, 11.9f * s, 10.6f * s)
                cubicTo(12.8f * s, 9.0f * s, 14.3f * s, 7.2f * s, 17.6f * s, 7.2f * s)
                lineTo(20.1f * s, 7.2f * s)
                moveTo(17.3f * s, 4.3f * s); lineTo(20.3f * s, 7.2f * s); lineTo(17.3f * s, 10.1f * s)

                moveTo(3.4f * s, 7.2f * s)
                lineTo(6.0f * s, 7.2f * s)
                cubicTo(8.0f * s, 7.2f * s, 9.3f * s, 8.3f * s, 10.2f * s, 9.8f * s)
                moveTo(13.6f * s, 14.2f * s)
                cubicTo(14.6f * s, 15.7f * s, 15.9f * s, 16.8f * s, 17.6f * s, 16.8f * s)
                lineTo(20.1f * s, 16.8f * s)
                moveTo(17.3f * s, 13.9f * s); lineTo(20.3f * s, 16.8f * s); lineTo(17.3f * s, 19.7f * s)
            } else {
                moveTo(3.6f * s, 7.6f * s); lineTo(19.9f * s, 7.6f * s)
                moveTo(16.8f * s, 4.6f * s); lineTo(20.1f * s, 7.6f * s); lineTo(16.8f * s, 10.6f * s)
                moveTo(3.6f * s, 16.4f * s); lineTo(19.9f * s, 16.4f * s)
                moveTo(16.8f * s, 13.4f * s); lineTo(20.1f * s, 16.4f * s); lineTo(16.8f * s, 19.4f * s)
            }
        }
        drawPath(p, color = color, style = st)
    }
}

/**
 * Bold rounded Repeat / Repeat-One glyph for the bottom utility dock.
 */
@Composable
fun PlayerRepeatIcon(
    mode: RepeatModeState,
    color: Color,
    size: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val st = Stroke(width = 2.25f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(3.7f * s, 11.0f * s)
            lineTo(3.7f * s, 9.6f * s)
            cubicTo(3.7f * s, 7.5f * s, 5.2f * s, 6.1f * s, 7.3f * s, 6.1f * s)
            lineTo(19.2f * s, 6.1f * s)
            moveTo(16.3f * s, 3.2f * s); lineTo(19.4f * s, 6.1f * s); lineTo(16.3f * s, 9.0f * s)

            moveTo(20.3f * s, 13.0f * s)
            lineTo(20.3f * s, 14.4f * s)
            cubicTo(20.3f * s, 16.5f * s, 18.8f * s, 17.9f * s, 16.7f * s, 17.9f * s)
            lineTo(4.8f * s, 17.9f * s)
            moveTo(7.7f * s, 15.0f * s); lineTo(4.6f * s, 17.9f * s); lineTo(7.7f * s, 20.8f * s)
        }
        drawPath(p, color = color, style = st)

        if (mode == RepeatModeState.ONE) {
            // Crisp integrated "1" centered inside the loop
            val one = Path().apply {
                moveTo(10.6f * s, 10.6f * s)
                lineTo(12.2f * s, 9.4f * s)
                lineTo(12.2f * s, 14.7f * s)
            }
            drawPath(one, color = color, style = Stroke(width = 2.0f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/**
 * Bold rounded 3-capsule Equalizer glyph matching the ScreenshotPauseIcon capsule geometry.
 */
@Composable
fun PlayerEqualizerIcon(
    color: Color,
    size: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val barW = 3.2f * s
        val r = CornerRadius(1.6f * s, 1.6f * s)
        // Left medium bar
        drawRoundRect(
            color = color,
            topLeft = Offset(4.4f * s, 10.0f * s),
            size = Size(barW, 9.8f * s),
            cornerRadius = r
        )
        // Center tall bar
        drawRoundRect(
            color = color,
            topLeft = Offset(10.4f * s, 4.2f * s),
            size = Size(barW, 15.6f * s),
            cornerRadius = r
        )
        // Right medium-tall bar
        drawRoundRect(
            color = color,
            topLeft = Offset(16.4f * s, 7.2f * s),
            size = Size(barW, 12.6f * s),
            cornerRadius = r
        )
    }
}

/**
 * Bold rounded Up Next Queue glyph matching the cohesive player icon weight.
 */
@Composable
fun PlayerQueueIcon(
    color: Color,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val st = Stroke(width = 2.3f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val lines = Path().apply {
            moveTo(9.2f * s, 6.2f * s); lineTo(20.4f * s, 6.2f * s)
            moveTo(9.2f * s, 12.0f * s); lineTo(20.4f * s, 12.0f * s)
            moveTo(4.0f * s, 17.8f * s); lineTo(20.4f * s, 17.8f * s)
        }
        drawPath(lines, color = color, style = st)

        // Small rounded play marker beside the top two bars
        val marker = Path().apply {
            moveTo(3.8f * s, 5.4f * s)
            lineTo(7.1f * s, 9.1f * s)
            lineTo(3.8f * s, 12.8f * s)
            close()
        }
        drawPath(marker, color = color, style = Fill)
        drawPath(marker, color = color, style = Stroke(width = 1.1f * s, join = StrokeJoin.Round))
    }
}
