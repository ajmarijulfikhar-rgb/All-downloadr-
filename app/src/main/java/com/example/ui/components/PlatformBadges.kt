package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.SourcePlatform

/**
 * Crisp vector-style Canvas logos matching the 14 platform cards shown in the reference screenshots.
 * Drawn cleanly in Compose Canvas so they stay sharp at every DPI with zero raster artifacts.
 */
@Composable
fun PlatformOutlineLogo(
    platform: SourcePlatform,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier
) {
    val tilt = when (platform) {
        SourcePlatform.YOUTUBE -> -10f
        SourcePlatform.INSTAGRAM -> -10f
        SourcePlatform.FACEBOOK -> 10f
        SourcePlatform.KWAI -> -8f
        SourcePlatform.SOUNDCLOUD -> 10f
        else -> 0f
    }

    Canvas(
        modifier = modifier
            .size(size)
            .rotate(tilt)
    ) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.068f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thinStroke = Stroke(width = w * 0.052f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = w / 2f
        val cy = h / 2f

        when (platform) {
            SourcePlatform.YOUTUBE -> {
                val red = Color(0xFFFF0000)
                drawRoundRect(
                    color = red,
                    topLeft = Offset(w * 0.08f, h * 0.22f),
                    size = Size(w * 0.84f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                    style = stroke
                )
                val tri = Path().apply {
                    moveTo(w * 0.42f, h * 0.37f)
                    lineTo(w * 0.65f, h * 0.50f)
                    lineTo(w * 0.42f, h * 0.63f)
                    close()
                }
                drawPath(tri, color = red)
            }

            SourcePlatform.WHATSAPP_STATUS -> {
                val green = Color(0xFF16C667)
                drawCircle(color = green, radius = w * 0.40f, center = Offset(cx, cy * 0.96f), style = stroke)
                val tail = Path().apply {
                    moveTo(w * 0.22f, h * 0.72f)
                    lineTo(w * 0.12f, h * 0.90f)
                    lineTo(w * 0.34f, h * 0.82f)
                }
                drawPath(tail, color = green, style = stroke)
                // Phone handset curve inside
                val phone = Path().apply {
                    moveTo(w * 0.38f, h * 0.33f)
                    cubicTo(w * 0.31f, h * 0.44f, w * 0.44f, h * 0.63f, w * 0.62f, h * 0.60f)
                    lineTo(w * 0.67f, h * 0.55f)
                    lineTo(w * 0.59f, h * 0.51f)
                    lineTo(w * 0.55f, h * 0.55f)
                    cubicTo(w * 0.49f, h * 0.54f, w * 0.43f, h * 0.48f, w * 0.42f, h * 0.42f)
                    lineTo(w * 0.46f, h * 0.37f)
                    close()
                }
                drawPath(phone, color = green)
            }

            SourcePlatform.INSTAGRAM -> {
                val igBrush = Brush.linearGradient(
                    listOf(Color(0xFF9C27B0), Color(0xFFE91E63), Color(0xFFFF7043))
                )
                drawRoundRect(
                    brush = igBrush,
                    topLeft = Offset(w * 0.10f, h * 0.10f),
                    size = Size(w * 0.80f, h * 0.80f),
                    cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
                    style = stroke
                )
                drawCircle(brush = igBrush, radius = w * 0.20f, center = Offset(cx, cy), style = stroke)
                drawCircle(brush = igBrush, radius = w * 0.048f, center = Offset(w * 0.72f, h * 0.28f))
            }

            SourcePlatform.PINTEREST -> {
                val red = Color(0xFFE60023)
                drawCircle(color = red, radius = w * 0.42f, center = Offset(cx, cy), style = stroke)
                val pStem = Path().apply {
                    moveTo(w * 0.42f, h * 0.77f)
                    lineTo(w * 0.48f, h * 0.40f)
                }
                drawPath(pStem, color = red, style = stroke)
                drawArc(
                    color = red,
                    startAngle = -140f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(w * 0.30f, h * 0.26f),
                    size = Size(w * 0.38f, h * 0.34f),
                    style = stroke
                )
            }

            SourcePlatform.TIKTOK -> {
                val note = Path().apply {
                    moveTo(w * 0.56f, h * 0.18f)
                    lineTo(w * 0.56f, h * 0.65f)
                    cubicTo(w * 0.56f, h * 0.80f, w * 0.30f, h * 0.84f, w * 0.28f, h * 0.66f)
                    cubicTo(w * 0.27f, h * 0.53f, w * 0.42f, h * 0.48f, w * 0.50f, h * 0.53f)
                    moveTo(w * 0.56f, h * 0.22f)
                    cubicTo(w * 0.59f, h * 0.34f, w * 0.68f, h * 0.38f, w * 0.77f, h * 0.38f)
                }
                drawCircle(color = Color(0xFF00F2EA).copy(alpha = 0.7f), radius = w * 0.38f, center = Offset(cx - 2f, cy - 2f), style = thinStroke)
                drawCircle(color = Color(0xFFFF0050).copy(alpha = 0.7f), radius = w * 0.38f, center = Offset(cx + 2f, cy + 2f), style = thinStroke)
                drawPath(note, color = Color(0xFF141816), style = stroke)
            }

            SourcePlatform.FACEBOOK -> {
                val blue = Color(0xFF1877F2)
                drawRoundRect(
                    color = blue,
                    topLeft = Offset(w * 0.10f, h * 0.10f),
                    size = Size(w * 0.80f, h * 0.80f),
                    cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
                    style = stroke
                )
                val fPath = Path().apply {
                    moveTo(w * 0.52f, h * 0.86f)
                    lineTo(w * 0.52f, h * 0.42f)
                    cubicTo(w * 0.52f, h * 0.28f, w * 0.62f, h * 0.24f, w * 0.72f, h * 0.26f)
                    moveTo(w * 0.40f, h * 0.52f)
                    lineTo(w * 0.68f, h * 0.52f)
                }
                drawPath(fPath, color = blue, style = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            SourcePlatform.TWITTER -> {
                val ink = Color(0xFF141816)
                drawCircle(color = ink, radius = w * 0.42f, center = Offset(cx, cy), style = thinStroke)
                // Stylized X
                val bar = Path().apply {
                    moveTo(w * 0.31f, h * 0.28f)
                    lineTo(w * 0.43f, h * 0.28f)
                    lineTo(w * 0.69f, h * 0.72f)
                    lineTo(w * 0.57f, h * 0.72f)
                    close()
                }
                drawPath(bar, color = ink, style = Stroke(width = w * 0.042f, join = StrokeJoin.Round))
                drawLine(color = ink, start = Offset(w * 0.67f, h * 0.28f), end = Offset(w * 0.33f, h * 0.72f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
            }

            SourcePlatform.KWAI -> {
                val orange = Color(0xFFFF5500)
                // Retro twin-reel camera outline
                drawCircle(color = orange, radius = w * 0.14f, center = Offset(w * 0.34f, h * 0.28f), style = stroke)
                drawCircle(color = orange, radius = w * 0.14f, center = Offset(w * 0.62f, h * 0.28f), style = stroke)
                drawRoundRect(
                    color = orange,
                    topLeft = Offset(w * 0.18f, h * 0.42f),
                    size = Size(w * 0.48f, h * 0.38f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke
                )
                val lens = Path().apply {
                    moveTo(w * 0.66f, h * 0.54f)
                    lineTo(w * 0.85f, h * 0.44f)
                    lineTo(w * 0.85f, h * 0.78f)
                    lineTo(w * 0.66f, h * 0.68f)
                    close()
                }
                drawPath(lens, color = orange, style = stroke)
            }

            SourcePlatform.THREADS -> {
                val ink = Color(0xFF141816)
                drawCircle(color = ink, radius = w * 0.42f, center = Offset(cx, cy), style = thinStroke)
                val spiral = Path().apply {
                    moveTo(w * 0.64f, h * 0.47f)
                    cubicTo(w * 0.64f, h * 0.26f, w * 0.32f, h * 0.26f, w * 0.32f, h * 0.50f)
                    cubicTo(w * 0.32f, h * 0.74f, w * 0.66f, h * 0.74f, w * 0.66f, h * 0.54f)
                    cubicTo(w * 0.66f, h * 0.40f, w * 0.44f, h * 0.40f, w * 0.44f, h * 0.53f)
                    cubicTo(w * 0.44f, h * 0.62f, w * 0.58f, h * 0.62f, w * 0.58f, h * 0.48f)
                }
                drawPath(spiral, color = ink, style = thinStroke)
            }

            SourcePlatform.SNAPCHAT -> {
                val yellow = Color(0xFFFFFC00)
                val ink = Color(0xFF141816)
                drawCircle(color = yellow, radius = w * 0.42f, center = Offset(cx, cy), style = stroke)
                val ghost = Path().apply {
                    moveTo(w * 0.50f, h * 0.22f)
                    cubicTo(w * 0.34f, h * 0.22f, w * 0.32f, h * 0.40f, w * 0.32f, h * 0.48f)
                    lineTo(w * 0.25f, h * 0.54f)
                    lineTo(w * 0.33f, h * 0.57f)
                    cubicTo(w * 0.29f, h * 0.66f, w * 0.24f, h * 0.70f, w * 0.23f, h * 0.73f)
                    cubicTo(w * 0.32f, h * 0.75f, w * 0.42f, h * 0.79f, w * 0.50f, h * 0.79f)
                    cubicTo(w * 0.58f, h * 0.79f, w * 0.68f, h * 0.75f, w * 0.77f, h * 0.73f)
                    cubicTo(w * 0.76f, h * 0.70f, w * 0.71f, h * 0.66f, w * 0.67f, h * 0.57f)
                    lineTo(w * 0.75f, h * 0.54f)
                    lineTo(w * 0.68f, h * 0.48f)
                    cubicTo(w * 0.68f, h * 0.40f, w * 0.66f, h * 0.22f, w * 0.50f, h * 0.22f)
                    close()
                }
                drawPath(ghost, color = yellow)
                drawPath(ghost, color = ink, style = Stroke(width = w * 0.042f, join = StrokeJoin.Round))
            }

            SourcePlatform.DAILYMOTION -> {
                val pink = Color(0xFFEC4899)
                val lightPink = Color(0xFFF9A8D4)
                drawCircle(color = pink, radius = w * 0.42f, center = Offset(cx, cy), style = stroke)
                drawArc(
                    brush = Brush.verticalGradient(listOf(lightPink, pink)),
                    startAngle = -85f,
                    sweepAngle = 215f,
                    useCenter = false,
                    topLeft = Offset(w * 0.28f, h * 0.28f),
                    size = Size(w * 0.44f, h * 0.44f),
                    style = Stroke(width = w * 0.14f, cap = StrokeCap.Round)
                )
            }

            SourcePlatform.SOUNDCLOUD -> {
                val orange = Color(0xFFFF5500)
                drawRoundRect(
                    color = orange,
                    topLeft = Offset(w * 0.09f, h * 0.14f),
                    size = Size(w * 0.82f, h * 0.72f),
                    cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
                    style = stroke
                )
                // Audio wave bars + mini cloud right arc
                val barHeights = listOf(0.18f, 0.28f, 0.36f, 0.44f)
                barHeights.forEachIndexed { idx, frac ->
                    val x = w * (0.24f + idx * 0.095f)
                    drawLine(
                        color = orange,
                        start = Offset(x, h * 0.64f),
                        end = Offset(x, h * (0.64f - frac)),
                        strokeWidth = w * 0.055f,
                        cap = StrokeCap.Round
                    )
                }
                drawArc(
                    color = orange,
                    startAngle = -120f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(w * 0.56f, h * 0.40f),
                    size = Size(w * 0.24f, h * 0.24f),
                    style = thinStroke
                )
            }

            SourcePlatform.BLUESKY -> {
                val blue = Color(0xFF0085FF)
                drawCircle(color = blue, radius = w * 0.42f, center = Offset(cx, cy), style = stroke)
                val butterfly = Path().apply {
                    moveTo(cx, h * 0.50f)
                    cubicTo(w * 0.34f, h * 0.28f, w * 0.24f, h * 0.36f, w * 0.32f, h * 0.54f)
                    cubicTo(w * 0.24f, h * 0.68f, w * 0.40f, h * 0.74f, cx, h * 0.60f)
                    cubicTo(w * 0.60f, h * 0.74f, w * 0.76f, h * 0.68f, w * 0.68f, h * 0.54f)
                    cubicTo(w * 0.76f, h * 0.36f, w * 0.66f, h * 0.28f, cx, h * 0.50f)
                    close()
                }
                drawPath(butterfly, color = blue, style = thinStroke)
            }

            SourcePlatform.OKRU -> {
                val orange = Color(0xFFEE8208)
                drawCircle(color = orange, radius = w * 0.42f, center = Offset(cx, cy), style = stroke)
                // Head
                drawCircle(color = orange, radius = w * 0.12f, center = Offset(cx, h * 0.35f), style = stroke)
                // Arms & legs curve
                val body = Path().apply {
                    moveTo(w * 0.34f, h * 0.54f)
                    quadraticTo(cx, h * 0.64f, w * 0.66f, h * 0.54f)
                    moveTo(cx, h * 0.60f)
                    lineTo(w * 0.36f, h * 0.78f)
                    moveTo(cx, h * 0.60f)
                    lineTo(w * 0.64f, h * 0.78f)
                }
                drawPath(body, color = orange, style = stroke)
            }

            else -> {
                drawCircle(color = Color(0xFF00E65B), radius = w * 0.40f, center = Offset(cx, cy), style = stroke)
            }
        }
    }
}
