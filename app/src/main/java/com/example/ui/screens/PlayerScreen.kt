package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.core.Formatters
import com.example.data.DownloadItemEntity
import com.example.data.MediaKind
import com.example.ui.components.CdDiscAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandYellow
import com.example.ui.theme.BrandYellowDeep
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LocalAjmeriColors
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun PlayerScreen(
    selectedItem: DownloadItemEntity?,
    completedItems: List<DownloadItemEntity>,
    onSelectItem: (DownloadItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeItem = selectedItem ?: completedItems.firstOrNull()
    var isFullscreen by remember { mutableStateOf(false) }

    if (isFullscreen && activeItem?.mediaKindEnum == MediaKind.VIDEO) {
        BackHandler { isFullscreen = false }
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                MediaExoPlayerCard(
                    item = activeItem,
                    isFullscreen = true,
                    onToggleFullscreen = { isFullscreen = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Built-in Media Player",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Media3 ExoPlayer video/audio playback & pinch-to-zoom image viewer",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (activeItem == null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = LocalAjmeriColors.current.cyanAccent,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("No downloaded media selected", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Download an authorized video, audio file, or image from Home or Batch Queue to play it right here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (!isFullscreen) {
            item(key = "player_${activeItem.id}") {
                when (activeItem.mediaKindEnum) {
                    MediaKind.IMAGE -> ZoomableImageCard(item = activeItem)
                    MediaKind.VIDEO, MediaKind.AUDIO -> MediaExoPlayerCard(
                        item = activeItem,
                        isFullscreen = false,
                        onToggleFullscreen = { isFullscreen = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (completedItems.isNotEmpty()) {
            item {
                Text(
                    text = "Downloaded Library (${completedItems.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(completedItems, key = { it.id }) { item ->
                val isSelected = activeItem?.id == item.id
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectItem(item) }
                        .testTag("player_library_item_${item.id}"),
                    borderColor = if (isSelected) LocalAjmeriColors.current.cyanAccent
                    else LocalAjmeriColors.current.cardBorder.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CdDiscAvatar(
                            mediaType = item.mediaType,
                            isSpinning = isSelected,
                            size = 46.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${item.mediaKindEnum.label} · ${Formatters.formatBytes(item.downloadedBytes)}")
                                    if (!item.galleryUri.isNullOrBlank()) append(" · Gallery")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            StatusPill("NOW", LocalAjmeriColors.current.cyanAccent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaExoPlayerCard(
    item: DownloadItemEntity,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalAjmeriColors.current
    val mediaUri = remember(item.id, item.localPath, item.safUri, item.url) {
        when {
            !item.localPath.isNullOrBlank() && File(item.localPath).exists() -> Uri.fromFile(File(item.localPath))
            !item.safUri.isNullOrBlank() -> Uri.parse(item.safUri)
            else -> Uri.parse(item.url)
        }
    }

    val exoPlayer = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            prepare()
            playWhenReady = false
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var volume by remember { mutableFloatStateOf(1f) }
    var muted by remember { mutableStateOf(false) }
    var tick by remember { mutableFloatStateOf(0f) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (isPlaying) tick += 0.3f
            delay(200L)
        }
    }

    LaunchedEffect(volume, muted) {
        exoPlayer.volume = if (muted) 0f else volume
    }

    val isVideo = item.mediaKindEnum == MediaKind.VIDEO

    GlassCard(
        modifier = modifier,
        containerColor = if (isFullscreen) Color.Black else MaterialTheme.colorScheme.surface
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isFullscreen) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f))
                        .clip(RoundedCornerShape(if (isFullscreen) 0.dp else 20.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                player = exoPlayer
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { it.player = exoPlayer },
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .testTag("player_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = "Toggle fullscreen",
                            tint = PureWhite
                        )
                    }
                }
            } else {
                // Audio Waveform Visual
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.verticalGradient(listOf(DarkBackground, Color(0xFF0A0A0C)))),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .padding(horizontal = 24.dp)
                    ) {
                        val barCount = 28
                        val gap = 6.dp.toPx()
                        val barWidth = (size.width - gap * (barCount - 1)) / barCount
                        for (i in 0 until barCount) {
                            val wave = if (isPlaying) {
                                0.25f + 0.75f * abs(sin(tick + i * 0.42f))
                            } else {
                                0.2f + 0.35f * abs(sin(i * 0.55f))
                            }
                            val h = size.height * wave
                            val x = i * (barWidth + gap)
                            drawRoundRect(
                                brush = Brush.verticalGradient(listOf(BrandYellow, BrandYellowDeep)),
                                topLeft = Offset(x, (size.height - h) / 2f),
                                size = Size(barWidth, h),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                        }
                    }
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = BrandYellow.copy(alpha = 0.3f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isFullscreen) PureWhite else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Seek Bar
                val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = positionMs.coerceIn(0L, safeDuration.toLong()).toFloat(),
                    onValueChange = { exoPlayer.seekTo(it.toLong()) },
                    valueRange = 0f..safeDuration,
                    colors = SliderDefaults.colors(
                        thumbColor = extras.cyanAccent,
                        activeTrackColor = extras.cyanAccent
                    ),
                    modifier = Modifier.testTag("player_seek_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        Formatters.formatDurationMs(positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFullscreen) PureWhite.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        Formatters.formatDurationMs(durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFullscreen) PureWhite.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        modifier = Modifier.testTag("player_rewind_button")
                    ) {
                        Icon(
                            Icons.Rounded.Replay10,
                            contentDescription = "Back 10s",
                            tint = if (isFullscreen) PureWhite else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    FilledIconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    IconButton(
                        onClick = {
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs.coerceAtLeast(0L)))
                        },
                        modifier = Modifier.testTag("player_forward_button")
                    ) {
                        Icon(
                            Icons.Rounded.Forward10,
                            contentDescription = "Forward 10s",
                            tint = if (isFullscreen) PureWhite else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Volume Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { muted = !muted },
                        modifier = Modifier.testTag("player_mute_button")
                    ) {
                        Icon(
                            imageVector = if (muted || volume == 0f) Icons.AutoMirrored.Rounded.VolumeMute
                            else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Toggle mute",
                            tint = if (isFullscreen) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Slider(
                        value = if (muted) 0f else volume,
                        onValueChange = {
                            volume = it
                            if (it > 0f) muted = false
                        },
                        valueRange = 0f..1f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_volume_slider")
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomableImageCard(item: DownloadItemEntity) {
    val imageModel = remember(item.id, item.localPath, item.safUri, item.url) {
        when {
            !item.localPath.isNullOrBlank() && File(item.localPath).exists() -> File(item.localPath)
            !item.safUri.isNullOrBlank() -> Uri.parse(item.safUri)
            else -> item.url
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        })
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            if (nextScale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Pinch or double-tap to zoom", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
