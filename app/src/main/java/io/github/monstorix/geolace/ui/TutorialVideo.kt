package io.github.monstorix.geolace.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.util.AttributeSet
import android.view.Surface
import android.view.TextureView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.monstorix.geolace.R

/**
 * Compose tutorial player.
 *
 * The player uses TextureView rather than a SurfaceView-backed video widget.
 * A SurfaceView cannot be composited inside the clipped/graphics-layer hierarchy
 * Compose creates for rounded cards; TextureView draws into the ordinary view
 * hierarchy and works inside Compose clipping, rounded corners and scrolling
 * containers.
 */
@Composable
fun TutorialVideo(
    @RawRes videoResource: Int,
    @DrawableRes posterResource: Int?,
    title: String,
    modifier: Modifier = Modifier
) {
    var playing by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var playerView by remember { mutableStateOf<TutorialVideoView?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, playerView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> playerView?.onHostPause()
                Lifecycle.Event.ON_RESUME -> playerView?.onHostResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.medium)
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { context ->
                TutorialVideoView(context).apply {
                    onPlayingChanged = { nowPlaying ->
                        playing = nowPlaying
                        if (nowPlaying) started = true
                    }
                    onError = { failed = true }
                    setVideoResource(videoResource)
                    playerView = this
                }
            },
            update = { it.setVideoResource(videoResource) },
            onRelease = { it.release() },
            modifier = Modifier.fillMaxSize()
        )

        if (!failed && posterResource != null && !started) {
            Image(
                painter = painterResource(posterResource),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (failed) {
            Text(
                stringResource(R.string.video_unavailable),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            val label = if (playing) {
                stringResource(R.string.tutorial_pause_desc, title)
            } else {
                stringResource(R.string.tutorial_play_desc, title)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = label }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClickLabel = label
                    ) { playerView?.togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                if (!playing) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        contentColor = Color.White,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_play),
                            contentDescription = null,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(40.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_pause),
                            contentDescription = null,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Minimal TextureView-backed player: muted, looping, lazy prepare, released with
 * the view/composition, and paused while the host lifecycle is stopped.
 */
class TutorialVideoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextureView(context, attrs) {

    var onPlayingChanged: ((Boolean) -> Unit)? = null
    var onError: (() -> Unit)? = null

    private var resourceId = 0
    private var player: MediaPlayer? = null
    private var mediaSurface: Surface? = null
    private var prepared = false
    private var playing = false
    private var playRequested = false
    private var userPaused = false
    private var hostPaused = false
    private var resumeAfterHostPause = false

    private val textureListener = object : SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            prepare()
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            releasePlayer(notify = false)
            return true
        }

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
    }

    init {
        surfaceTextureListener = textureListener
    }

    fun setVideoResource(@RawRes resource: Int) {
        if (resource == resourceId && (player != null || !isAvailable)) return
        resourceId = resource
        releasePlayer(notify = true)
        playRequested = false
        userPaused = false
        hostPaused = false
        resumeAfterHostPause = false
        if (isAvailable) prepare()
    }

    private fun prepare() {
        if (resourceId == 0 || player != null) return
        val texture = surfaceTexture ?: return
        val mediaPlayer = MediaPlayer()
        val surface = Surface(texture)
        player = mediaPlayer
        mediaSurface = surface
        prepared = false
        try {
            mediaPlayer.setDataSource(
                context,
                Uri.parse("android.resource://${context.packageName}/$resourceId")
            )
            mediaPlayer.setSurface(surface)
            mediaPlayer.isLooping = true
            mediaPlayer.setVolume(0f, 0f)
            mediaPlayer.setOnPreparedListener { mp ->
                if (mp !== player) return@setOnPreparedListener
                prepared = true
                if (playRequested && !userPaused && !hostPaused) {
                    playRequested = false
                    startPlayback()
                }
            }
            mediaPlayer.setOnErrorListener { mp, _, _ ->
                if (mp === player) {
                    onError?.invoke()
                    releasePlayer(notify = true)
                }
                true
            }
            mediaPlayer.prepareAsync()
        } catch (_: Exception) {
            onError?.invoke()
            releasePlayer(notify = true)
        }
    }

    fun togglePlay() {
        val mp = player
        if (!prepared || mp == null) {
            playRequested = true
            return
        }
        try {
            if (mp.isPlaying) {
                mp.pause()
                userPaused = true
                setPlaying(false)
            } else {
                playRequested = false
                userPaused = false
                startPlayback()
            }
        } catch (_: IllegalStateException) {
            // Ignore a tap that races with surface/buffer teardown.
        }
    }

    fun onHostPause() {
        hostPaused = true
        val mp = player
        if (mp != null && prepared && playing) {
            try {
                mp.pause()
            } catch (_: IllegalStateException) {
                // Ignore teardown races.
            }
            resumeAfterHostPause = true
            setPlaying(false)
        }
    }

    fun onHostResume() {
        hostPaused = false
        val shouldResume = resumeAfterHostPause && !userPaused
        resumeAfterHostPause = false
        if (shouldResume) startPlayback()
    }

    fun release() {
        onPlayingChanged = null
        onError = null
        releasePlayer(notify = false)
    }

    private fun startPlayback() {
        val mp = player ?: return
        if (!prepared) {
            playRequested = true
            return
        }
        try {
            mp.start()
            setPlaying(true)
        } catch (_: IllegalStateException) {
            onError?.invoke()
        }
    }

    private fun setPlaying(value: Boolean) {
        if (playing == value) return
        playing = value
        onPlayingChanged?.invoke(value)
    }

    private fun releasePlayer(notify: Boolean) {
        val mp = player
        player = null
        if (mp != null) {
            mp.setOnPreparedListener(null)
            mp.setOnErrorListener(null)
            runCatching { mp.pause() }
            runCatching { mp.setSurface(null) }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        mediaSurface?.release()
        mediaSurface = null
        prepared = false
        resumeAfterHostPause = false
        playing = false
        if (notify) onPlayingChanged?.invoke(false)
    }

    override fun onDetachedFromWindow() {
        releasePlayer(notify = false)
        super.onDetachedFromWindow()
    }
}
