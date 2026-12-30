package com.vutheanh.gameemuandroid.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.io.IOException

@Composable
internal fun IntroVideo(movie: Int, image: Int, visible: Boolean, modifier: Modifier) {
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    Box(modifier) {
        Image(painterResource(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (visible && resumed) key(movie) {
            AndroidView(factory = { context ->
                TextureView(context).apply {
                    alpha = 0f
                    surfaceTextureListener = MovieListener(this, movie)
                }
            }, modifier = Modifier.fillMaxSize(), onRelease = { view ->
                (view.surfaceTextureListener as? MovieListener)?.release()
                view.surfaceTextureListener = null
            })
        }
    }
}

private class MovieListener(private val view: TextureView, private val movie: Int) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        release()
        try {
            val media = MediaPlayer()
            player = media
            view.resources.openRawResourceFd(movie).use { media.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val surface = Surface(texture)
            try { media.setSurface(surface) } finally { surface.release() }
            media.setVolume(0f, 0f)
            media.isLooping = true
            media.setOnPreparedListener {
                if (it === player) {
                    crop(it, view.width, view.height)
                    it.start()
                }
            }
            media.setOnErrorListener { source, _, _ ->
                if (source === player) release()
                true
            }
            media.prepareAsync()
        } catch (_: IOException) {
            release()
        } catch (_: RuntimeException) {
            release()
        }
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
        if (player != null) view.alpha = 1f
    }

    private fun crop(media: MediaPlayer, width: Int, height: Int) {
        if (width <= 0 || height <= 0 || media.videoWidth <= 0 || media.videoHeight <= 0) return
        val ratio = media.videoWidth.toFloat() / media.videoHeight * height / width
        view.setTransform(Matrix().apply {
            setScale(maxOf(1f, ratio), maxOf(1f, 1f / ratio), width / 2f, height / 2f)
        })
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        player?.let { crop(it, width, height) }
    }
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    fun release() {
        view.alpha = 0f
        player?.release()
        player = null
    }
}
