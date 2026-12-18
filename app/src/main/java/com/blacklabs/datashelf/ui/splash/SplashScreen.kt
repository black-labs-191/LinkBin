package com.blacklabs.datashelf.ui.splash

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.blacklabs.datashelf.R
import kotlinx.coroutines.delay

/** Play the actual preview. Keep a matching still over the decoder until it delivers a frame. */
@Composable
fun SplashScreen(seconds: Float = 5f, tapToSkip: Boolean = true, onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val duration = seconds.coerceIn(2f, 20f)
    var done by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    fun complete() {
        if (!done) {
            done = true
            finish()
        }
    }

    val resources = LocalContext.current.resources
    val playback = remember(duration) {
        OpeningPlayer(resources, duration, { ready = true }, { complete() })
    }
    DisposableEffect(playback) {
        onDispose { playback.release() }
    }
    // A broken or unavailable hardware decoder must never trap the user here.
    LaunchedEffect(playback, ready) {
        delay(if (ready) (duration * 1000).toLong() + 350L else 1800L)
        complete()
    }
    val night = Color(0xFF131F33)
    val sky = Brush.horizontalGradient(listOf(Color(0xFF102445), Color(0xFF1A2349), Color(0xFF572666)))
    Box(Modifier.fillMaxSize().background(night).pointerInput(tapToSkip) {
        if (tapToSkip) detectTapGestures { complete() }
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(.5f).background(sky))
        Box(Modifier.aspectRatio(9f / 16f)) {
            AndroidView(factory = { context ->
                TextureView(context).apply {
                    isOpaque = false
                    surfaceTextureListener = playback
                }
            }, modifier = Modifier.matchParentSize())
            if (!ready) Image(painterResource(R.drawable.opening_poster), "LinkBin",
                Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
            // Blend only the outer margins into the sky and lower edge on tall phones.
            Box(Modifier.fillMaxWidth().fillMaxHeight(.029f).background(Brush.verticalGradient(listOf(Color(0x66152144), Color.Transparent))))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.022f)
                .background(Brush.verticalGradient(listOf(Color.Transparent, night))))
        }
    }
}

private class OpeningPlayer(
    private val resources: android.content.res.Resources,
    private val seconds: Float,
    private val firstFrame: () -> Unit,
    private val finish: () -> Unit
) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var shown = false
    private var closed = false
    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        if (closed) return
        val surface = Surface(texture)
        try {
            val media = MediaPlayer()
            player = media
            media.setSurface(surface)
            resources.openRawResourceFd(R.raw.linkbin_opening).use {
                media.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            media.setOnErrorListener { _, _, _ -> if (!closed) finish(); true }
            media.setOnCompletionListener { if (!closed) finish() }
            media.setOnPreparedListener { mp ->
                if (!closed) try {
                    mp.playbackParams = PlaybackParams().setSpeed(5f / seconds)
                    mp.start()
                } catch (_: Exception) { finish() }
            }
            media.prepareAsync()
        } catch (_: Exception) {
            finish()
        } finally {
            surface.release()
        }
    }
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
        if (!shown && !closed) {
            shown = true
            firstFrame()
        }
    }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {}
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        if (!closed) finish()
        release()
        return true
    }
    fun release() {
        closed = true
        player?.release()
        player = null
    }
}
