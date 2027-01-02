package io.github.monstorix.geolace.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.animation.RevealPlan
import io.github.monstorix.geolace.animation.drawRevealFrame
import io.github.monstorix.geolace.animation.revealAspect
import io.github.monstorix.geolace.data.MAX_ANIMATION_DURATION_SECONDS
import io.github.monstorix.geolace.data.MIN_ANIMATION_DURATION_SECONDS
import io.github.monstorix.geolace.data.clampAnimationDurationSeconds
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.render.ComposeScene
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimationPreviewScreen(
    shapes: List<GeoShape>,
    bgColor: Int,
    initialDurationSeconds: Float,
    onDurationChange: (Float) -> Unit,
    onClose: () -> Unit
) {
    val plan = remember(shapes, bgColor) { RevealPlan.build(shapes, bgColor) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.animation_preview_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.action_close),
                            modifier = Modifier.mirrorInRtl()
                        )
                    }
                }
            )
        }
    ) { padding ->
        CenteredContentFrame(Modifier.padding(padding), maxWidth = GalleryMaxWidth) {
            if (plan == null) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.animation_no_content),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                RevealPreviewContent(
                    plan = plan,
                    initialDurationSeconds = initialDurationSeconds,
                    onDurationChange = onDurationChange
                )
            }
        }
    }
}

@Composable
private fun RevealPreviewContent(
    plan: RevealPlan,
    initialDurationSeconds: Float,
    onDurationChange: (Float) -> Unit
) {
    val initial = clampAnimationDurationSeconds(initialDurationSeconds)
    var durationSeconds by rememberSaveable { mutableStateOf(initial) }
    val progressAnim = remember { Animatable(0f) }
    var playing by remember { mutableStateOf(true) }
    var finished by remember { mutableStateOf(false) }
    var restartNonce by remember { mutableIntStateOf(0) }
    var handledNonce by remember { mutableIntStateOf(0) }
    val totalMs = (durationSeconds * 1000f).roundToLong().coerceAtLeast(1L)
    val progress = progressAnim.value.coerceIn(0f, 1f)

    LaunchedEffect(playing, totalMs, restartNonce) {
        if (!playing) {
            if (restartNonce != handledNonce) {
                handledNonce = restartNonce
                progressAnim.snapTo(0f)
                finished = false
            }
            return@LaunchedEffect
        }
        if (restartNonce != handledNonce || finished) {
            handledNonce = restartNonce
            progressAnim.snapTo(0f)
            finished = false
        }
        val remainingMs = ((1f - progressAnim.value.coerceIn(0f, 1f)) * totalMs)
            .roundToLong()
            .coerceAtLeast(1L)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = remainingMs.toInt(),
                easing = LinearEasing
            )
        )
        finished = true
        playing = false
    }

    fun togglePlayback() {
        if (playing) {
            playing = false
        } else {
            if (finished) {
                restartNonce += 1
            }
            playing = true
        }
    }

    val playDescription = stringResource(
        when {
            playing -> R.string.cd_animation_pause
            finished -> R.string.cd_animation_replay
            else -> R.string.cd_animation_play
        }
    )
    val durationLabel = stringResource(R.string.animation_duration_label)
    val prepared = remember(plan) {
        ComposeScene.prepare(plan.elements.map { it.shape })
    }
    val aspect = remember(plan) { revealAspect(plan) }
    val canvasDescription = stringResource(R.string.cd_animation_preview)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val maxWidth = maxWidth
            val maxHeight = maxHeight
            val canvasWidth: androidx.compose.ui.unit.Dp
            val canvasHeight: androidx.compose.ui.unit.Dp
            if (maxWidth / maxHeight > aspect) {
                canvasHeight = maxHeight
                canvasWidth = maxHeight * aspect
            } else {
                canvasWidth = maxWidth
                canvasHeight = maxWidth / aspect
            }
            if (canvasWidth > 0.dp && canvasHeight > 0.dp) {
                Canvas(
                    modifier = Modifier
                        .size(canvasWidth, canvasHeight)
                        .clip(GeolaceMediaShape)
                        .background(Color(plan.bgColor))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, GeolaceMediaShape)
                        .semantics { contentDescription = canvasDescription }
                        .clickable(role = Role.Button, onClick = ::togglePlayback)
                ) {
                    drawRevealFrame(plan, progress, prepared)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = GeolaceCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = ::togglePlayback,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painterResource(
                                if (playing) R.drawable.ic_pause else R.drawable.ic_play
                            ),
                            contentDescription = playDescription,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                durationLabel,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                stringResource(
                                    R.string.animation_duration_value,
                                    durationSeconds
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = durationSeconds,
                            onValueChange = { value ->
                                val clamped = clampAnimationDurationSeconds(value)
                                if (clamped != durationSeconds) {
                                    durationSeconds = clamped
                                    restartNonce += 1
                                    finished = false
                                    onDurationChange(clamped)
                                }
                            },
                            valueRange = MIN_ANIMATION_DURATION_SECONDS..MAX_ANIMATION_DURATION_SECONDS,
                            colors = geolaceSliderColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .semantics { contentDescription = durationLabel }
                        )
                    }
                }
                Text(
                    stringResource(R.string.animation_order_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
