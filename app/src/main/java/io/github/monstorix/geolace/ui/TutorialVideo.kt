package io.github.monstorix.geolace.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Surface
import android.view.TextureView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.monstorix.geolace.R
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compose tutorial player.
 *
 * The video uses TextureView rather than a SurfaceView-backed video widget.
 * A SurfaceView cannot be composited inside the clipped/graphics-layer hierarchy
 * Compose creates for rounded cards; TextureView draws into the ordinary view
 * hierarchy and works inside Compose clipping, rounded corners and scrolling
 * containers. Playback controls live below the 16:9 picture in a separate
 * transport bar instead of covering the bottom of the clip.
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
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val videoDescription = stringResource(R.string.tutorial_video_desc, title)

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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(GeolaceMediaShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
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
                        onProgress = { position, duration ->
                            durationMs = duration
                            if (!scrubbing) positionMs = position
                        }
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = videoDescription }
                        .pointerInput(playerView) {
                            detectTapGestures { playerView?.togglePlay() }
                        },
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
                    }
                }
            }
        }

        if (!failed) {
            val label = if (playing) {
                stringResource(R.string.tutorial_pause_desc, title)
            } else {
                stringResource(R.string.tutorial_play_desc, title)
            }
            val shownPosition = if (scrubbing) scrubPositionMs else positionMs
            val shownClamped = if (durationMs > 0) {
                shownPosition.coerceIn(0, durationMs)
            } else {
                0
            }
            val timeText = stringResource(
                R.string.tutorial_time_range,
                formatDuration(shownClamped),
                formatDuration(durationMs)
            )
            val progressDescription = stringResource(R.string.tutorial_progress_desc, title)
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                thickness = 1.dp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(start = 4.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { playerView?.togglePlay() },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Slider(
                    value = shownClamped.toFloat(),
                    onValueChange = { value ->
                        if (durationMs > 0) {
                            scrubbing = true
                            scrubPositionMs = value.roundToInt().coerceIn(0, durationMs)
                        }
                    },
                    onValueChangeFinished = {
                        if (durationMs > 0) {
                            playerView?.seekTo(scrubPositionMs)
                            positionMs = scrubPositionMs
                        }
                        scrubbing = false
                    },
                    valueRange = 0f..(if (durationMs > 0) durationMs.toFloat() else 1f),
                    enabled = durationMs > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .semantics {
                            contentDescription = progressDescription
                            stateDescription = timeText
                        },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                        disabledThumbColor = MaterialTheme.colorScheme.outline,
                        disabledActiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                        disabledInactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    )
                )
                Text(
                    timeText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp)
                )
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
    var onProgress: ((positionMs: Int, durationMs: Int) -> Unit)? = null

    private var resourceId = 0
    private var player: MediaPlayer? = null
    private var mediaSurface: Surface? = null
    private var prepared = false
    private var playing = false
    private var playRequested = false
    private var userPaused = false
    private var hostPaused = false
    private var resumeAfterHostPause = false
    private val progressHandler = Handler(Looper.getMainLooper())
    private val progressTicker = object : Runnable {
        override fun run() {
            publishProgress()
            if (playing && player != null) {
                progressHandler.postDelayed(this, 250L)
            }
        }
    }

    private val textureListener = object : SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            prepare()
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            releasePlayer(notify = true)
            return true
        }

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
    }

    init {
        surfaceTextureListener = textureListener
    }

    fun setVideoResource(@RawRes resource: Int) {
        // `update` runs on every recomposition; re-preparing an unchanged (or
        // previously failed) resource would restart or loop the MediaPlayer.
        if (resource == resourceId) return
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
                publishProgress()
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
            if (playRequested) {
                playRequested = false
            } else {
                playRequested = true
                if (mp == null && isAvailable) prepare()
            }
            return
        }
        try {
            if (mp.isPlaying) {
                mp.pause()
                userPaused = true
                if (activeView === this) activeView = null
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
        val shouldResume = (resumeAfterHostPause || playRequested) && !userPaused
        resumeAfterHostPause = false
        if (shouldResume) startPlayback()
    }

    fun seekTo(positionMs: Int) {
        val mp = player ?: return
        if (!prepared) return
        runCatching { mp.seekTo(positionMs.coerceAtLeast(0)) }
        publishProgress()
    }

    fun release() {
        onPlayingChanged = null
        onError = null
        onProgress = null
        stopProgressUpdates()
        releasePlayer(notify = false)
    }

    private fun startPlayback() {
        val mp = player ?: return
        if (!prepared) {
            playRequested = true
            return
        }
        try {
            if (!mp.isPlaying) mp.start()
            activeView?.takeIf { it !== this }?.pauseForOtherVideo()
            activeView = this
            setPlaying(true)
        } catch (_: IllegalStateException) {
            onError?.invoke()
        }
    }

    private fun pauseForOtherVideo() {
        playRequested = false
        userPaused = true
        val mp = player
        if (prepared && mp != null) {
            runCatching { mp.pause() }
        }
        setPlaying(false)
    }

    private fun setPlaying(value: Boolean) {
        if (playing == value) return
        playing = value
        onPlayingChanged?.invoke(value)
        if (value) {
            startProgressUpdates()
        } else {
            stopProgressUpdates()
            publishProgress()
        }
    }

    private fun releasePlayer(notify: Boolean) {
        stopProgressUpdates()
        if (activeView === this) activeView = null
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

    private fun startProgressUpdates() {
        progressHandler.removeCallbacks(progressTicker)
        progressHandler.post(progressTicker)
    }

    private fun stopProgressUpdates() {
        progressHandler.removeCallbacks(progressTicker)
    }

    private fun publishProgress() {
        val mp = player ?: return
        if (!prepared) return
        val duration = runCatching { mp.duration }.getOrDefault(0).coerceAtLeast(0)
        val position = runCatching { mp.currentPosition }.getOrDefault(0).coerceAtLeast(0)
        onProgress?.invoke(position, duration)
    }

    override fun onDetachedFromWindow() {
        releasePlayer(notify = true)
        super.onDetachedFromWindow()
    }

    private companion object {
        /** Only one tutorial clip should play at a time to avoid overlapping motion and CPU load. */
        var activeView: TutorialVideoView? = null
    }
}

private fun formatDuration(durationMs: Int): String {
    val totalSeconds = durationMs.coerceAtLeast(0) / 1000
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
