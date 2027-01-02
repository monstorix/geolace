package io.github.monstorix.geolace.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.animation.AnimationAspect
import io.github.monstorix.geolace.animation.AnimationBackground
import io.github.monstorix.geolace.animation.AnimationFrameRate
import io.github.monstorix.geolace.animation.AnimationLoopMode
import io.github.monstorix.geolace.animation.AnimationOrder
import io.github.monstorix.geolace.animation.AnimationTempo
import io.github.monstorix.geolace.animation.AnimationVideoExporter
import io.github.monstorix.geolace.animation.AnimationVideoQuality
import io.github.monstorix.geolace.animation.RevealCycle
import io.github.monstorix.geolace.animation.RevealPlan
import io.github.monstorix.geolace.animation.drawRevealFrame
import io.github.monstorix.geolace.animation.revealAspect
import io.github.monstorix.geolace.data.AppSettings
import io.github.monstorix.geolace.data.MAX_ANIMATION_DURATION_SECONDS
import io.github.monstorix.geolace.data.MIN_ANIMATION_DURATION_SECONDS
import io.github.monstorix.geolace.data.clampAnimationDurationSeconds
import io.github.monstorix.geolace.io.VideoSaver
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.render.ComposeScene
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimationPreviewScreen(
    shapes: List<GeoShape>,
    bgColor: Int,
    title: String,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onClose: () -> Unit
) {
    val plan = remember(
        shapes,
        bgColor,
        settings.animationOrder,
        settings.animationTempo,
        settings.animationCopyTransition
    ) {
        RevealPlan.build(
            shapes = shapes,
            bgColor = bgColor,
            order = settings.animationOrder,
            tempo = settings.animationTempo,
            generatorTransition = settings.animationCopyTransition
        )
    }
    var showOptions by remember { mutableStateOf(false) }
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
                },
                actions = {
                    if (plan != null) {
                        IconButton(onClick = { showOptions = true }) {
                            Icon(
                                painterResource(R.drawable.ic_more),
                                contentDescription = stringResource(R.string.animation_options)
                            )
                        }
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
                    title = title,
                    settings = settings,
                    onSettingsChange = onSettingsChange
                )
            }
        }
    }
    if (showOptions && plan != null) {
        AnimationOptionsDialog(
            settings = settings,
            onSettingsChange = onSettingsChange,
            onDismiss = { showOptions = false }
        )
    }
}

@Composable
private fun RevealPreviewContent(
    plan: RevealPlan,
    title: String,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initial = clampAnimationDurationSeconds(settings.animationDurationSeconds)
    var durationSeconds by rememberSaveable { mutableStateOf(initial) }
    val progressAnim = remember { Animatable(0f) }
    var playing by remember { mutableStateOf(true) }
    var finished by remember { mutableStateOf(false) }
    var restartNonce by remember { mutableIntStateOf(0) }
    var handledNonce by remember { mutableIntStateOf(0) }
    var exportProgress by remember { mutableStateOf<Float?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    val activeExportKey = remember { AtomicLong(0L) }
    val totalMs = (durationSeconds * 1000f).roundToLong().coerceAtLeast(1L)
    val loopMode = settings.animationLoopMode
    val cycle = remember(loopMode, totalMs) { RevealCycle(totalMs, loopMode) }
    val cycleValue = progressAnim.value.coerceIn(0f, 1f)
    val sample = cycle.sampleAt((cycleValue * cycle.totalDurationMs).roundToLong())
    val appBackgroundColor = MaterialTheme.colorScheme.background.toArgb()
    val effectiveBackground = if (settings.animationBackground == AnimationBackground.APP) {
        appBackgroundColor
    } else {
        plan.bgColor
    }

    var handledLoopMode by remember { mutableStateOf(loopMode) }
    LaunchedEffect(playing, totalMs, restartNonce, loopMode) {
        if (handledLoopMode != loopMode) {
            handledLoopMode = loopMode
            progressAnim.snapTo(0f)
            finished = false
        }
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
        val cycling = loopMode != AnimationLoopMode.NONE
        while (true) {
            val remainingMs = ((1f - progressAnim.value.coerceIn(0f, 1f)) *
                cycle.totalDurationMs)
                .roundToLong()
                .coerceAtLeast(1L)
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = remainingMs.toInt(),
                    easing = LinearEasing
                )
            )
            if (!cycling) {
                finished = true
                playing = false
                break
            }
            progressAnim.snapTo(0f)
        }
    }

    fun togglePlayback() {
        if (exportProgress != null) return
        if (playing) {
            playing = false
        } else {
            if (finished) {
                restartNonce += 1
            }
            playing = true
        }
    }

    fun startExport(shouldShare: Boolean) {
        if (exportJob?.isActive == true) return
        val key = System.nanoTime().let { if (it == 0L) 1L else it }
        activeExportKey.set(key)
        exportProgress = 0f
        playing = false
        val durationSnapshot = totalMs
        val titleSnapshot = title
        val planSnapshot = plan
        val aspectSnapshot = settings.animationAspect
        val qualitySnapshot = settings.animationQuality
        val frameRateSnapshot = settings.animationFrameRate
        val loopModeSnapshot = settings.animationLoopMode
        val backgroundSnapshot = effectiveBackground
        val job = scope.launch {
            var temp: File? = null
            try {
                val dir = File(context.cacheDir, "animation-export").apply { mkdirs() }
                val file = File(dir, "animation-$key.mp4")
                temp = file
                val encoded = AnimationVideoExporter.encode(
                    plan = planSnapshot,
                    durationMs = durationSnapshot,
                    outputFile = file,
                    aspect = aspectSnapshot,
                    quality = qualitySnapshot,
                    frameRate = frameRateSnapshot,
                    loopMode = loopModeSnapshot,
                    backgroundColor = backgroundSnapshot,
                    onProgress = { done, total ->
                        if (total > 0 && activeExportKey.get() == key) {
                            val fraction = done.toFloat() / total.toFloat()
                            scope.launch(Dispatchers.Main.immediate) {
                                if (activeExportKey.get() == key) exportProgress = fraction
                            }
                        }
                    }
                )
                if (shouldShare) {
                    shareFile(
                        context,
                        encoded,
                        safeTitle(context, titleSnapshot, "mp4"),
                        AnimationVideoExporter.MIME_TYPE
                    )
                } else {
                    VideoSaver.save(context, encoded)
                    Toast.makeText(
                        context,
                        context.getString(R.string.animation_saved_video),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                val message = if (shouldShare) {
                    R.string.animation_share_failed
                } else {
                    R.string.animation_save_failed
                }
                Toast.makeText(context, context.getString(message), Toast.LENGTH_LONG).show()
            } finally {
                temp?.delete()
                if (activeExportKey.get() == key) {
                    activeExportKey.set(0L)
                    exportProgress = null
                    exportJob = null
                }
            }
        }
        exportJob = job
    }

    fun cancelExport() {
        val job = exportJob
        activeExportKey.set(0L)
        exportProgress = null
        exportJob = null
        job?.cancel()
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startExport(false)
        } else {
            Toast.makeText(
                context,
                context.getString(R.string.storage_permission_required),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun onSaveClick() {
        if (exportJob?.isActive == true) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startExport(false)
        } else {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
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
    val fallbackAspect = remember(plan) { revealAspect(plan) }
    val canvasAspect = settings.animationAspect.aspect ?: fallbackAspect
    val canvasDescription = stringResource(R.string.cd_animation_preview)
    val exporting = exportProgress != null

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
            if (maxWidth / maxHeight > canvasAspect) {
                canvasHeight = maxHeight
                canvasWidth = maxHeight * canvasAspect
            } else {
                canvasWidth = maxWidth
                canvasHeight = maxWidth / canvasAspect
            }
            if (canvasWidth > 0.dp && canvasHeight > 0.dp) {
                Canvas(
                    modifier = Modifier
                        .size(canvasWidth, canvasHeight)
                        .clip(GeolaceMediaShape)
                        .background(Color(effectiveBackground))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, GeolaceMediaShape)
                        .semantics { contentDescription = canvasDescription }
                        .clickable(role = Role.Button, onClick = ::togglePlayback)
                ) {
                    drawRevealFrame(plan, sample.phaseProgress, prepared, sample.phase)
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
                        enabled = !exporting,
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
                                    onSettingsChange(settings.copy(animationDurationSeconds = clamped))
                                }
                            },
                            enabled = !exporting,
                            valueRange = MIN_ANIMATION_DURATION_SECONDS..MAX_ANIMATION_DURATION_SECONDS,
                            colors = geolaceSliderColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .semantics { contentDescription = durationLabel }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                val exportFraction = exportProgress
                if (exportFraction != null) {
                    val percent = (exportFraction * 100f).roundToInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { exportFraction.coerceIn(0f, 1f) },
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        )
                        Text(
                            stringResource(R.string.animation_export_progress, percent),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = ::cancelExport) {
                            Text(stringResource(R.string.animation_cancel_export))
                        }
                    }
                } else {
                    val saveLabel = stringResource(R.string.animation_save_video)
                    val shareLabel = stringResource(R.string.animation_share_video)
                    val hintLabel = stringResource(
                        if (settings.animationOrder == AnimationOrder.SIMULTANEOUS) {
                            R.string.animation_order_hint_together
                        } else {
                            R.string.animation_order_hint
                        }
                    )
                    val saveButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                        Button(
                            onClick = ::onSaveClick,
                            shape = GeolaceControlShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = buttonModifier.heightIn(min = 48.dp)
                        ) {
                            Text(saveLabel)
                        }
                    }
                    val shareButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                        FilledTonalButton(
                            onClick = { startExport(true) },
                            shape = GeolaceControlShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = buttonModifier.heightIn(min = 48.dp)
                        ) {
                            Text(shareLabel)
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val wide = maxWidth >= 480.dp
                        if (wide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    hintLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                saveButton(Modifier)
                                shareButton(Modifier)
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    hintLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    saveButton(Modifier.weight(1f))
                                    shareButton(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimationOptionsDialog(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.animation_options)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = maxContentHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimationOptionSection(stringResource(R.string.animation_order_label)) {
                    listOf(
                        AnimationOrder.SEQUENTIAL to R.string.animation_order_sequential,
                        AnimationOrder.SIMULTANEOUS to R.string.animation_order_simultaneous
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = settings.animationOrder == value,
                            onClick = {
                                if (settings.animationOrder != value) {
                                    onSettingsChange(settings.copy(animationOrder = value))
                                }
                            }
                        )
                    }
                }
                AnimationOptionSection(stringResource(R.string.animation_tempo_label)) {
                    listOf(
                        AnimationTempo.GENTLE to R.string.animation_tempo_gentle,
                        AnimationTempo.STANDARD to R.string.animation_tempo_standard,
                        AnimationTempo.CRISP to R.string.animation_tempo_crisp
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = settings.animationTempo == value,
                            onClick = {
                                if (settings.animationTempo != value) {
                                    onSettingsChange(settings.copy(animationTempo = value))
                                }
                            }
                        )
                    }
                }
                AnimationOptionSection(stringResource(R.string.animation_aspect_label)) {
                    listOf(
                        AnimationAspect.ORIGINAL to R.string.animation_aspect_original,
                        AnimationAspect.SQUARE to R.string.animation_aspect_square,
                        AnimationAspect.LANDSCAPE to R.string.animation_aspect_landscape,
                        AnimationAspect.PORTRAIT to R.string.animation_aspect_portrait
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = settings.animationAspect == value,
                            onClick = {
                                if (settings.animationAspect != value) {
                                    onSettingsChange(settings.copy(animationAspect = value))
                                }
                            }
                        )
                    }
                }
                AnimationOptionSection(stringResource(R.string.animation_background_label)) {
                    listOf(
                        AnimationBackground.ORIGINAL to R.string.animation_background_original,
                        AnimationBackground.APP to R.string.animation_background_app
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = settings.animationBackground == value,
                            onClick = {
                                if (settings.animationBackground != value) {
                                    onSettingsChange(settings.copy(animationBackground = value))
                                }
                            }
                        )
                    }
                }
                AnimationOptionSection(stringResource(R.string.animation_quality_label)) {
                    listOf(
                        AnimationVideoQuality.HD_720 to R.string.animation_quality_720p,
                        AnimationVideoQuality.FHD_1080 to R.string.animation_quality_1080p
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = settings.animationQuality == value,
                            onClick = {
                                if (settings.animationQuality != value) {
                                    onSettingsChange(settings.copy(animationQuality = value))
                                }
                            }
                        )
                    }
                }
                AnimationOptionSection(stringResource(R.string.animation_frame_rate_label)) {
                    listOf(
                        AnimationFrameRate.FPS_30 to R.string.animation_fps_30,
                        AnimationFrameRate.FPS_60 to R.string.animation_fps_60
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = settings.animationFrameRate == value,
                            onClick = {
                                if (settings.animationFrameRate != value) {
                                    onSettingsChange(settings.copy(animationFrameRate = value))
                                }
                            }
                        )
                    }
                }
                AnimationOptionSection(stringResource(R.string.animation_loop_label)) {
                    listOf(
                        AnimationLoopMode.NONE to R.string.animation_loop_none,
                        AnimationLoopMode.FORWARD to R.string.animation_loop_forward,
                        AnimationLoopMode.PING_PONG to R.string.animation_loop_ping_pong,
                        AnimationLoopMode.FORWARD_ERASE to R.string.animation_loop_forward_erase
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = settings.animationLoopMode == value,
                            onClick = {
                                if (settings.animationLoopMode != value) {
                                    onSettingsChange(settings.copy(animationLoopMode = value))
                                }
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = settings.animationCopyTransition,
                            role = Role.Switch,
                            onValueChange = {
                                onSettingsChange(settings.copy(animationCopyTransition = it))
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.animation_copy_transition_label),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.animationCopyTransition,
                        onCheckedChange = null
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.animation_options_done))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimationOptionSection(
    label: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun AnimationOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 2) },
        shape = GeolaceControlShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            labelColor = MaterialTheme.colorScheme.onSurface
        )
    )
}
