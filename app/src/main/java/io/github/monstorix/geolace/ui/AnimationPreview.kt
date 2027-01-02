package io.github.monstorix.geolace.ui

import android.Manifest
import android.content.Context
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import io.github.monstorix.geolace.animation.AnimationOrder
import io.github.monstorix.geolace.animation.AnimationVideoExporter
import io.github.monstorix.geolace.animation.RevealPlan
import io.github.monstorix.geolace.animation.drawRevealFrame
import io.github.monstorix.geolace.animation.revealAspect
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
    initialDurationSeconds: Float,
    initialOrder: AnimationOrder,
    initialAspect: AnimationAspect,
    onDurationChange: (Float) -> Unit,
    onOrderChange: (AnimationOrder) -> Unit,
    onAspectChange: (AnimationAspect) -> Unit,
    onClose: () -> Unit
) {
    val basePlan = remember(shapes, bgColor) { RevealPlan.build(shapes, bgColor) }
    var order by remember { mutableStateOf(initialOrder) }
    var aspect by remember { mutableStateOf(initialAspect) }
    var showOptions by remember { mutableStateOf(false) }
    val plan = remember(basePlan, order) {
        if (basePlan == null) {
            null
        } else if (order == AnimationOrder.SEQUENTIAL) {
            basePlan
        } else {
            RevealPlan.build(shapes, bgColor, order) ?: basePlan
        }
    }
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
                key(order, aspect) {
                    RevealPreviewContent(
                        plan = plan,
                        title = title,
                        order = order,
                        aspectPreset = aspect,
                        initialDurationSeconds = initialDurationSeconds,
                        onDurationChange = onDurationChange
                    )
                }
            }
        }
    }
    if (showOptions && plan != null) {
        AnimationOptionsDialog(
            order = order,
            aspect = aspect,
            onOrderSelect = { selected ->
                if (order != selected) {
                    order = selected
                    onOrderChange(selected)
                }
            },
            onAspectSelect = { selected ->
                if (aspect != selected) {
                    aspect = selected
                    onAspectChange(selected)
                }
            },
            onDismiss = { showOptions = false }
        )
    }
}

@Composable
private fun RevealPreviewContent(
    plan: RevealPlan,
    title: String,
    order: AnimationOrder,
    aspectPreset: AnimationAspect,
    initialDurationSeconds: Float,
    onDurationChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initial = clampAnimationDurationSeconds(initialDurationSeconds)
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
        val job = scope.launch {
            var temp: File? = null
            try {
                val dir = File(context.cacheDir, "animation-export").apply { mkdirs() }
                val file = File(dir, "animation-$key.mp4")
                temp = file
                val encoded = AnimationVideoExporter.encode(
                    plan = plan,
                    durationMs = durationSnapshot,
                    outputFile = file,
                    aspect = aspectPreset,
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
    val canvasAspect = aspectPreset.aspect ?: remember(plan) { revealAspect(plan) }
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
                                    onDurationChange(clamped)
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
                        if (order == AnimationOrder.SIMULTANEOUS) {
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
    order: AnimationOrder,
    aspect: AnimationAspect,
    onOrderSelect: (AnimationOrder) -> Unit,
    onAspectSelect: (AnimationAspect) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.animation_options)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.animation_order_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AnimationOrder.SEQUENTIAL to R.string.animation_order_sequential,
                        AnimationOrder.SIMULTANEOUS to R.string.animation_order_simultaneous
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = order == value,
                            onClick = { onOrderSelect(value) }
                        )
                    }
                }
                Text(
                    stringResource(R.string.animation_aspect_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AnimationAspect.ORIGINAL to R.string.animation_aspect_original,
                        AnimationAspect.SQUARE to R.string.animation_aspect_square,
                        AnimationAspect.LANDSCAPE to R.string.animation_aspect_landscape,
                        AnimationAspect.PORTRAIT to R.string.animation_aspect_portrait
                    ).forEach { (value, labelRes) ->
                        AnimationOptionChip(
                            label = stringResource(labelRes),
                            selected = aspect == value,
                            onClick = { onAspectSelect(value) }
                        )
                    }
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
