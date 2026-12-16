package com.pixxelight.satmeasure.ui.tutorial

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.annotation.RawRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Lightweight, zero-dependency offline tutorial video player using [TextureView] + [MediaPlayer].
 * Minimal surface stage adapts cleanly to both Light and Dark themes, and immediately stops
 * playback when [isActive] becomes false (e.g., when its parent card is collapsed).
 */
@Composable
fun TutorialVideoPlayer(
    @RawRes rawResId: Int,
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    var mediaPlayer by remember(rawResId) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(rawResId) { mutableStateOf(false) }
    var isPausedByUser by remember(rawResId) { mutableStateOf(false) }

    // Immediately pause & reset when the card collapses; resume when re-expanded
    LaunchedEffect(isActive, isPrepared, mediaPlayer) {
        val mp = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            if (!isActive) {
                if (mp.isPlaying) mp.pause()
                mp.seekTo(0)
            } else if (!isPausedByUser && !mp.isPlaying) {
                mp.start()
            }
        }
    }

    // Pause when activity goes to background; resume only if card is active and user didn't pause
    DisposableEffect(lifecycleOwner, mediaPlayer, isActive) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = mediaPlayer ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    runCatching { if (mp.isPlaying) mp.pause() }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isActive && !isPausedByUser && isPrepared) {
                        runCatching { if (!mp.isPlaying) mp.start() }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Release MediaPlayer cleanly when composable leaves composition or switches video
    DisposableEffect(rawResId) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
            isPrepared = false
        }
    }

    // Minimal adaptive stage (clean neutral surface in both Light & Dark mode)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        // Centered 9:20 phone frame
        Box(
            modifier = Modifier
                .height(386.dp)
                .aspectRatio(9f / 20f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable {
                    val mp = mediaPlayer ?: return@clickable
                    if (!isPrepared) return@clickable
                    runCatching {
                        if (mp.isPlaying) {
                            mp.pause()
                            isPausedByUser = true
                        } else {
                            mp.start()
                            isPausedByUser = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).apply {
                        isOpaque = false
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            private var activeSurface: Surface? = null

                            override fun onSurfaceTextureAvailable(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                                val surface = Surface(surfaceTexture)
                                activeSurface = surface
                                val uri = Uri.parse("android.resource://${ctx.packageName}/$rawResId")
                                val mp = MediaPlayer().apply {
                                    setDataSource(ctx, uri)
                                    setSurface(surface)
                                    isLooping = true
                                    setVolume(0f, 0f)
                                    setOnPreparedListener { player ->
                                        isPrepared = true
                                        if (isActive && !isPausedByUser) {
                                            player.start()
                                        }
                                    }
                                    prepareAsync()
                                }
                                mediaPlayer = mp
                            }

                            override fun onSurfaceTextureSizeChanged(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) = Unit

                            override fun onSurfaceTextureDestroyed(
                                surfaceTexture: SurfaceTexture
                            ): Boolean {
                                runCatching {
                                    mediaPlayer?.stop()
                                    mediaPlayer?.release()
                                }
                                mediaPlayer = null
                                isPrepared = false
                                activeSurface?.release()
                                activeSurface = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                        }
                    }
                }
            )

            if (isPausedByUser) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Minimal Replay button in bottom-right of stage
        IconButton(
            onClick = {
                val mp = mediaPlayer ?: return@IconButton
                if (!isPrepared) return@IconButton
                runCatching {
                    mp.seekTo(0)
                    if (!mp.isPlaying) {
                        mp.start()
                    }
                    isPausedByUser = false
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f))
        ) {
            Icon(
                imageVector = Icons.Rounded.Replay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
