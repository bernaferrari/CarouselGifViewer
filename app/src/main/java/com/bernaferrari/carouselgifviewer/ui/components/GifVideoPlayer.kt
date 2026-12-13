package com.bernaferrari.carouselgifviewer.ui.components

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.layout.ContentScale

@OptIn(UnstableApi::class)
@Composable
fun GifVideoPlayer(
    gifId: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val playerPool = remember { VideoPlayerPool.getInstance(context) }

    val currentPlayingId by playerPool.currentPlayingId.collectAsState()
    val isCurrentlyPlaying = currentPlayingId == gifId
    val isVideoReady = remember(gifId) { playerPool.isReady(gifId) }
    val hasError = playerPool.hasError(gifId)

    // Prepare video
    LaunchedEffect(gifId) {
        if (!playerPool.isReady(gifId) && !hasError) {
            playerPool.preparePlayer(gifId)
        }
    }

    // Handle play/pause
    LaunchedEffect(isPlaying, isVideoReady) {
        if (isPlaying && isVideoReady && !hasError) {
            kotlinx.coroutines.delay(100)
            playerPool.playVideo(gifId)
        } else if (!isPlaying) {
            playerPool.pauseAll()
        }
    }

    // Lifecycle management
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> playerPool.pauseAll()
                Lifecycle.Event.ON_RESUME -> {
                    if (isPlaying && isVideoReady && !hasError) {
                        playerPool.playVideo(gifId)
                    }
                }
                Lifecycle.Event.ON_DESTROY -> playerPool.release()
                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f))
    ) {
        // Always show your example GIF as the main content
        AsyncImage(
            model = "https://media4.giphy.com/media/v1.Y2lkPTc5MGI3NjExY2dzMW9jMjF6OWJnazBreHZiamNpM2RxdzFucnZyYTFrYnBmYzNtdyZlcD12MV9pbnRlcm5hbF9naWZfYnlfaWQmY3Q9Zw/sdsuC0s96kM1wQQdQr/giphy.gif",
            contentDescription = "Example GIF",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Video player overlay (if available)
        AnimatedVisibility(
            visible = isVideoReady && isCurrentlyPlaying && !hasError,
            enter = fadeIn(tween(600)),
            exit = fadeOut(tween(300))
        ) {
            val player = playerPool.getPlayer(gifId)
            if (player != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = false
                            setShutterBackgroundColor(Color.Transparent.toArgb())
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Error state
        if (hasError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = { playerPool.retryVideo(gifId) },
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            MaterialTheme.colorScheme.errorContainer,
                            CircleShape
                        )
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Retry",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // Loading state
        if (playerPool.isLoading(gifId)) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
