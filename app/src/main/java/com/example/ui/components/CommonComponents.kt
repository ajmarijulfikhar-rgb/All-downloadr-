package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteSearch
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.PlatformDetector
import com.example.data.MediaKind
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.BrandYellowDeep
import com.example.ui.theme.BrandYellowSoft
import com.example.ui.theme.LocalAjmeriColors
import com.example.ui.theme.NeonGreenGlow
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextDark

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalAjmeriColors.current.cardBorder,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        content()
    }
}

@Composable
fun StatusPill(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (accentColor == BrandYellow || accentColor == NeonGreenGlow) TextDark else accentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

/**
 * Sleek CD / Vinyl Disc visual for downloaded & active media items in चलाएँ tab.
 */
@Composable
fun CdDiscAvatar(
    mediaType: String,
    isSpinning: Boolean = false,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    val rotation = if (isSpinning) {
        val transition = rememberInfiniteTransition(label = "cd_spin")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "cd_angle"
        )
        angle
    } else 0f

    val kind = runCatching { MediaKind.valueOf(mediaType) }.getOrDefault(MediaKind.VIDEO)
    val accent = when (kind) {
        MediaKind.AUDIO -> NeonGreenGlow
        MediaKind.VIDEO -> BrandYellow
        MediaKind.IMAGE -> BrandYellowDeep
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            rotate(degrees = rotation, pivot = center) {
                // Disc outer dark body
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color(0xFF141816),
                            Color(0xFF2B352E),
                            Color(0xFF141816),
                            Color(0xFF1F3827),
                            Color(0xFF141816)
                        ),
                        center = center
                    ),
                    radius = radius,
                    center = center
                )
                // Grooves
                drawCircle(
                    color = accent.copy(alpha = 0.28f),
                    radius = radius * 0.84f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = PureWhite.copy(alpha = 0.16f),
                    radius = radius * 0.68f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                // Neon green sheen arc highlight
                drawArc(
                    color = accent.copy(alpha = 0.65f),
                    startAngle = -40f,
                    sweepAngle = 55f,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx())
                )
                // Inner neon green label ring
                drawCircle(
                    color = accent,
                    radius = radius * 0.36f,
                    center = center
                )
                // Spindle hole
                drawCircle(
                    color = PureWhite,
                    radius = radius * 0.14f,
                    center = center
                )
            }
        }
    }
}

@Composable
fun MediaTypeAvatar(
    mediaType: String,
    modifier: Modifier = Modifier
) {
    val kind = runCatching { MediaKind.valueOf(mediaType) }.getOrDefault(MediaKind.VIDEO)
    val extras = LocalAjmeriColors.current
    val (icon, tint, bg) = when (kind) {
        MediaKind.VIDEO -> Triple(Icons.Rounded.PlayCircle, TextDark, BrandYellowSoft)
        MediaKind.AUDIO -> Triple(Icons.Rounded.GraphicEq, extras.success, BrandYellowSoft)
        MediaKind.IMAGE -> Triple(Icons.Rounded.Image, extras.success, extras.success.copy(alpha = 0.14f))
    }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = kind.label,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun ClipboardPromptBanner(
    candidateUrl: String?,
    onAnalyze: () -> Unit,
    onQueue: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = candidateUrl != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        if (candidateUrl != null) {
            val platform = PlatformDetector.detect(candidateUrl)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("clipboard_prompt_banner"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, BrandYellow),
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(BrandYellowSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPasteSearch,
                                contentDescription = stringResource(R.string.clipboard_detected_title),
                                tint = TextDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.clipboard_detected_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StatusPill(label = platform.badge, accentColor = BrandYellow)
                            }
                            Text(
                                text = candidateUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("clipboard_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.clipboard_dismiss),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (platform.supportsDirectDownloadByDefault) {
                            TextButton(
                                onClick = onQueue,
                                modifier = Modifier.testTag("clipboard_queue_button")
                            ) {
                                Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.btn_add_queue), color = MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Button(
                            onClick = onAnalyze,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandYellow,
                                contentColor = TextDark
                            ),
                            modifier = Modifier.testTag("clipboard_analyze_button")
                        ) {
                            Text(stringResource(R.string.clipboard_paste_analyze), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
