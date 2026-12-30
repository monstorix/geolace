package io.github.monstorix.geolace.ui

import android.Manifest
import androidx.annotation.StringRes
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.AppSettings
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.data.OneHandedMode
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.GeneratorMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.geometry.Palettes
import io.github.monstorix.geolace.io.GallerySaver
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.MAX_GENERATOR_OFFSET
import io.github.monstorix.geolace.model.MAX_GENERATOR_SCALE
import io.github.monstorix.geolace.model.MIN_GENERATOR_SCALE
import io.github.monstorix.geolace.model.PalettePrefs
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.InkRenderer
import io.github.monstorix.geolace.render.ShapeRenderer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.round
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    repository: DrawingRepository,
    id: String,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onBack: () -> Unit
) {
    val controller = remember(id) { EditorController(repository, id, settings) }
    BackHandler {
        if (controller.cameraMode) controller.exitCameraMode() else onBack()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.saveNow()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.close()
        }
    }

    val loaded = controller.loaded
    val error = controller.error
    if (!loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (error != null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(error)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onBack) { Text(stringResource(R.string.editor_go_back)) }
        }
    } else {
        EditorContent(
            controller = controller,
            onBack = onBack,
            oneHandedMode = settings.oneHandedMode,
            showToolbar = settings.showToolbar,
            onShowToolbarChange = { onSettingsChange(settings.copy(showToolbar = it)) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorContent(
    controller: EditorController,
    onBack: () -> Unit,
    oneHandedMode: OneHandedMode,
    showToolbar: Boolean,
    onShowToolbarChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPalette by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }

    BackHandler(enabled = showPalette) { showPalette = false }

    val gmmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val bytes = controller.gmmBytes()
            scope.launch { writeBytes(context, uri, bytes, R.string.saved_drawing) }
        }
    }
    val svgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        if (uri != null) {
            val bytes = controller.svgBytes()
            scope.launch { writeBytes(context, uri, bytes, R.string.saved_svg) }
        }
    }
    val pngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            val bytes = controller.pngBytes()
            if (bytes != null) {
                scope.launch { writeBytes(context, uri, bytes, R.string.saved_png) }
            }
        }
    }

    var captureInProgress by remember { mutableStateOf(false) }

    fun saveViewportToGallery() {
        if (captureInProgress) return
        val bytes = controller.viewportPngBytes()
        if (bytes == null) {
            Toast.makeText(context, context.getString(R.string.could_not_capture), Toast.LENGTH_SHORT).show()
            return
        }
        captureInProgress = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { GallerySaver.save(context, bytes) }
            }
            captureInProgress = false
            Toast.makeText(
                context,
                if (saved.isSuccess) context.getString(R.string.screenshot_saved) else context.getString(R.string.could_not_save_screenshot),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            saveViewportToGallery()
        } else {
            Toast.makeText(context, context.getString(R.string.storage_permission_required), Toast.LENGTH_SHORT).show()
        }
    }

    fun onCaptureClick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            saveViewportToGallery()
        } else {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    fun share(kind: String) {
        scope.launch {
            val bytes = when (kind) {
                "gmm" -> controller.gmmBytes()
                "svg" -> controller.svgBytes()
                else -> controller.pngBytes()
            }
            if (bytes == null || bytes.isEmpty()) {
                Toast.makeText(context, context.getString(R.string.could_not_export), Toast.LENGTH_LONG).show()
                return@launch
            }
            val (name, mime) = when (kind) {
                "gmm" -> safeTitle(context, controller.title, "gmm") to "application/octet-stream"
                "svg" -> safeTitle(context, controller.title, "svg") to "image/svg+xml"
                else -> safeTitle(context, controller.title, "png") to "image/png"
            }
            runCatching { shareBytes(context, bytes, name, mime) }
                .onFailure { Toast.makeText(context, context.getString(R.string.sharing_failed), Toast.LENGTH_LONG).show() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = {
                    Text(
                        controller.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            titleDraft = controller.title
                            showTitleDialog = true
                        }
                    )
                },
                actions = {
                    if (!controller.cameraMode) {
                        IconButton(onClick = { controller.undo() }, enabled = controller.canUndo) {
                            Icon(painterResource(R.drawable.ic_undo), contentDescription = stringResource(R.string.cd_undo))
                        }
                        IconButton(onClick = { controller.redo() }, enabled = controller.canRedo) {
                            Icon(painterResource(R.drawable.ic_redo), contentDescription = stringResource(R.string.cd_redo))
                        }
                        IconButton(onClick = { showPalette = !showPalette }) {
                            Icon(
                                painterResource(R.drawable.ic_palette),
                                contentDescription = stringResource(R.string.cd_colors)
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.cd_export_or_share))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_save), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_save_copy)) },
                                    onClick = {
                                        menuOpen = false
                                        gmmLauncher.launch(safeTitle(context, controller.title, "gmm"))
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_file), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_export_svg)) },
                                    onClick = {
                                        menuOpen = false
                                        svgLauncher.launch(safeTitle(context, controller.title, "svg"))
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_image), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_export_png)) },
                                    onClick = {
                                        menuOpen = false
                                        pngLauncher.launch(safeTitle(context, controller.title, "png"))
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_share_gmm)) },
                                    onClick = { menuOpen = false; share("gmm") }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_share_svg)) },
                                    onClick = { menuOpen = false; share("svg") }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) },
                                    text = { Text(stringResource(R.string.menu_share_png)) },
                                    onClick = { menuOpen = false; share("png") }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val paletteWidth = minOf(maxWidth * 0.82f, 320.dp)
            DrawingCanvas(controller, Modifier.fillMaxSize())
            if (!controller.cameraMode && controller.maxZoomReached) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp)
                        )
                )
            }
            val selectedCount = controller.selectedIndices.size
            if (!controller.cameraMode &&
                (selectedCount > 0 || controller.maxZoomReached)
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedCount > 0) {
                        val hint = when {
                            selectedCount > 1 -> stringResource(R.string.selection_multi_hint, selectedCount)
                            controller.selectedVertex != null -> stringResource(R.string.point_selected_hint)
                            else -> stringResource(R.string.selection_point_hint)
                        }
                        CanvasHint(hint)
                    }
                    if (controller.maxZoomReached) {
                        CanvasHint(stringResource(R.string.zoom_max_hint))
                    }
                }
            }
            if (!controller.cameraMode) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    val controlsAlignment = when (oneHandedMode) {
                        OneHandedMode.LEFT -> Alignment.Start
                        OneHandedMode.RIGHT -> Alignment.End
                        OneHandedMode.OFF -> Alignment.CenterHorizontally
                    }
                    val floatingAlignment = when (oneHandedMode) {
                        OneHandedMode.LEFT -> Alignment.BottomStart
                        OneHandedMode.RIGHT -> Alignment.BottomEnd
                        OneHandedMode.OFF -> Alignment.BottomCenter
                    }
                    AnimatedVisibility(
                        visible = showToolbar,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        EditorControls(
                            controller = controller,
                            horizontalAlignment = controlsAlignment,
                            onHideToolbar = { onShowToolbarChange(false) }
                        )
                    }
                    if (!showToolbar) {
                        FilledTonalIconButton(
                            onClick = { onShowToolbarChange(true) },
                            modifier = Modifier
                                .align(floatingAlignment)
                                .navigationBarsPadding()
                                .padding(12.dp)
                                .size(40.dp)
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_chevron_down),
                                contentDescription = stringResource(R.string.cd_show_toolbar),
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(180f)
                            )
                        }
                    }
                }
            }
            if (showPalette) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable { showPalette = false }
                )
            }
            AnimatedVisibility(
                visible = showPalette,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut()
            ) {
                Surface(
                    modifier = Modifier.fillMaxHeight().width(paletteWidth),
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 3.dp,
                    shadowElevation = 12.dp
                ) {
                    PaletteSheet(
                        controller = controller,
                        onClose = { showPalette = false }
                    )
                }
            }
            AnimatedVisibility(
                visible = controller.cameraMode,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
                    .navigationBarsPadding(),
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                FloatingActionButton(onClick = { onCaptureClick() }) {
                    if (captureInProgress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            painterResource(R.drawable.ic_camera),
                            contentDescription = stringResource(R.string.cd_take_screenshot)
                        )
                    }
                }
            }
        }
    }

    if (showTitleDialog) {
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            title = { Text(stringResource(R.string.rename_drawing)) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.renameTitle(titleDraft)
                    showTitleDialog = false
                }) { Text(stringResource(R.string.action_rename)) }
            },
            dismissButton = {
                TextButton(onClick = { showTitleDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun CanvasHint(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun DrawingCanvas(controller: EditorController, modifier: Modifier = Modifier) {
    val shapes = controller.shapes
    val bgColor = controller.bgColor
    val centerX = controller.centerX
    val centerY = controller.centerY
    val halfHeight = controller.halfHeight
    val color = controller.color
    val pending = controller.pendingPoints
    val previewArc = controller.previewArcOutline()
    val selectedIndices = controller.selectedIndices
    val selectedVertex = controller.selectedVertex
    val cameraMode = controller.cameraMode
    val inkPending = controller.inkPending
    val inkType = controller.inkType
    val inkStyle = controller.activeInkStyle()
    val tool = controller.tool
    val geometryGenerator = controller.geometryGenerator()
    val density = LocalDensity.current.density
    val canvasDescription = stringResource(R.string.cd_drawing_canvas)
    val paintedShapes = remember(shapes) {
        shapes.map { shape -> shape to GeoMath.bounds(listOf(shape)) }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color(bgColor))
            .semantics { contentDescription = canvasDescription }
            .onSizeChanged { controller.onViewportChanged(it.width, it.height, density) }
            .pointerInput(controller.id, tool) {
                detectTapGestures(
                    onTap = { controller.onTapScreen(it.x, it.y) },
                    onLongPress = { controller.onLongPressScreen(it.x, it.y) }
                )
            }
            .pointerInput(controller.id, tool) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    controller.onTransform(centroid, pan, zoom)
                }
            }
            .pointerInput(controller.id, tool, selectedIndices) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val arcDrag = controller.onArcDragStart(down.position.x, down.position.y)
                    val shapeDrag = !arcDrag &&
                        controller.beginSelectedDrag(down.position.x, down.position.y)
                    if (!arcDrag && !shapeDrag) {
                        return@awaitEachGesture
                    }
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!dragging &&
                            (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                        ) {
                            dragging = true
                        }
                        if (dragging) {
                            change.consume()
                            if (arcDrag) {
                                controller.onArcDragMove(change.position.x, change.position.y)
                            } else {
                                controller.onSelectedDragMove(change.position.x, change.position.y)
                            }
                        }
                    }
                    if (arcDrag) controller.onArcDragEnd() else controller.endSelectedDrag()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val safeHalf = halfHeight.coerceAtLeast(0.001f)
            val upp = 2f * safeHalf / size.height.coerceAtLeast(1f)
            val pxPerWorld = size.height.coerceAtLeast(1f) / (2f * safeHalf)
            val s = size.height / (2f * safeHalf)
            val gridSpacingWorld = controller.gridSpacing()
            val selectionAccent = Color(0xFF1E88E5)
            val pointSizePx = round(1.6f * density) * 4f
            val gridDiameterPx = round(1.6f * density).coerceAtLeast(1f)
            fun surfaceColorAt(wx: Float, wy: Float): Color {
                for (i in paintedShapes.indices.reversed()) {
                    val (shape, bounds) = paintedShapes[i]
                    if (bounds == null || wx < bounds.minX || wx > bounds.maxX ||
                        wy < bounds.minY || wy > bounds.maxY
                    ) continue
                    if (!GeoMath.shapeContains(shape, wx, wy)) continue
                    return if (shape.shapeType == ShapeType.STROKE) {
                        shape.stroke?.style?.color?.let { Color(it) } ?: Color(shape.color)
                    } else {
                        Color(shape.color)
                    }
                }
                return Color(bgColor)
            }
            fun geometryVariants(points: List<Pair<Float, Float>>): List<List<Pair<Float, Float>>> {
                if (!geometryGenerator.isActive) return listOf(points)
                val generated = points.map { point ->
                    val (x, y) = GeneratorMath.transformPoint(point.first, point.second, geometryGenerator)
                    x to y
                }
                return listOf(points, generated)
            }
            translate(left = size.width / 2f, top = size.height / 2f) {
                scale(scaleX = s, scaleY = -s, pivot = Offset.Zero) {
                    translate(left = -centerX, top = -centerY) {
                        shapes.forEach { shape ->
                            val path = ShapeRenderer.composePath(shape)
                            val stroke = shape.stroke
                            if (shape.shapeType == ShapeType.STROKE && stroke != null) {
                                val style = stroke.style
                                if (InkRules.isFilled(stroke)) drawPath(path, Color(style.color))
                                drawPath(
                                    path,
                                    Color(style.color),
                                    style = Stroke(
                                        width = InkRules.previewThickness(style.thickness, pxPerWorld),
                                        cap = InkRenderer.composeCap(style.lineCap),
                                        join = InkRenderer.composeJoin(style.lineJoin)
                                    )
                                )
                            } else {
                                val shapeColor = Color(shape.color)
                                if (shape.fill) {
                                    drawPath(path, shapeColor)
                                } else {
                                    drawPath(
                                        path,
                                        shapeColor,
                                        style = Stroke(
                                            width = InkRules.previewThickness(
                                                shape.outlineThickness,
                                                pxPerWorld
                                            ),
                                            cap = InkRenderer.composeCap(InkLineCap.ROUND),
                                            join = InkRenderer.composeJoin(InkLineJoin.ROUND)
                                        )
                                    )
                                }
                            }
                        }
                        if (!cameraMode && gridSpacingWorld > 0f) {
                            val spacingPx = gridSpacingWorld * pxPerWorld
                            if (spacingPx >= 2f) {
                                val left = centerX - (size.width / 2f) * upp
                                val right = centerX + (size.width / 2f) * upp
                                val bottom = centerY - (size.height / 2f) * upp
                                val top = centerY + (size.height / 2f) * upp
                                val i0 = ceil(left / gridSpacingWorld).toInt()
                                val i1 = floor(right / gridSpacingWorld).toInt()
                                val j0 = ceil(bottom / gridSpacingWorld).toInt()
                                val j1 = floor(top / gridSpacingWorld).toInt()
                                val radius = (gridDiameterPx * 0.5f) / pxPerWorld
                                for (i in i0..i1) {
                                    val wx = i * gridSpacingWorld
                                    for (j in j0..j1) {
                                        val wy = j * gridSpacingWorld
                                        drawCircle(
                                            CanvasContrast.adaptiveColor(
                                                surfaceColorAt(wx, wy),
                                                targetContrast = 4.5f,
                                                minAlpha = 0.45f
                                            ),
                                            radius = radius,
                                            center = Offset(wx, wy)
                                        )
                                    }
                                }
                            }
                        }
                        if (!cameraMode) {
                            for (index in selectedIndices.sorted()) {
                                val entry = paintedShapes.getOrNull(index) ?: continue
                                val shape = entry.first
                                val bounds = entry.second
                                val path = ShapeRenderer.composePath(shape)
                                val stroke = shape.stroke
                                if (shape.shapeType == ShapeType.STROKE && stroke != null) {
                                    val style = stroke.style
                                    if (InkRules.isFilled(stroke)) {
                                        drawPath(path, selectionAccent.copy(alpha = 0.18f))
                                    }
                                    val width = InkRules.previewThickness(style.thickness, pxPerWorld)
                                    drawPath(
                                        path,
                                        selectionAccent.copy(alpha = 0.24f),
                                        style = Stroke(
                                            width = width + 10f * upp,
                                            cap = InkRenderer.composeCap(style.lineCap),
                                            join = InkRenderer.composeJoin(style.lineJoin)
                                        )
                                    )
                                    drawPath(
                                        path,
                                        selectionAccent,
                                        style = Stroke(
                                            width = 3f * upp,
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(10f * upp, 6f * upp)
                                            )
                                        )
                                    )
                                } else {
                                    if (shape.fill) {
                                        drawPath(path, selectionAccent.copy(alpha = 0.18f))
                                    }
                                    drawPath(
                                        path,
                                        Color(bgColor),
                                        style = Stroke(width = 6f * upp)
                                    )
                                    drawPath(
                                        path,
                                        selectionAccent,
                                        style = Stroke(
                                            width = 3f * upp,
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(10f * upp, 6f * upp)
                                            )
                                        )
                                    )
                                }
                                bounds?.let {
                                    val pad = 8f * upp
                                    val topLeft = Offset(it.minX - pad, it.minY - pad)
                                    val boxSize = Size(
                                        (it.maxX - it.minX) + pad * 2f,
                                        (it.maxY - it.minY) + pad * 2f
                                    )
                                    drawRect(
                                        color = selectionAccent.copy(alpha = 0.75f),
                                        topLeft = topLeft,
                                        size = boxSize,
                                        style = Stroke(
                                            width = 2f * upp,
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(6f * upp, 5f * upp)
                                            )
                                        )
                                    )
                                }
                            }
                            if (selectedIndices.size == 1) {
                                val shape = shapes.getOrNull(selectedIndices.first())
                                if (shape != null) {
                                    val pointHalf = 4f * density * upp
                                    val haloHalf = pointHalf + 1.5f * upp
                                    controller.editablePoints(shape).forEachIndexed { pointIndex, point ->
                                        val background = surfaceColorAt(point.first, point.second)
                                        val selected = pointIndex == selectedVertex
                                        drawRect(
                                            color = CanvasContrast.adaptiveColor(
                                                background,
                                                targetContrast = 4.5f,
                                                minAlpha = 0.85f
                                            ),
                                            topLeft = Offset(
                                                point.first - haloHalf,
                                                point.second - haloHalf
                                            ),
                                            size = Size(haloHalf * 2f, haloHalf * 2f)
                                        )
                                        drawRect(
                                            color = if (selected) selectionAccent else background,
                                            topLeft = Offset(
                                                point.first - pointHalf,
                                                point.second - pointHalf
                                            ),
                                            size = Size(pointHalf * 2f, pointHalf * 2f),
                                            style = if (selected) {
                                                androidx.compose.ui.graphics.drawscope.Fill
                                            } else {
                                                Stroke(width = 1.5f * upp)
                                            }
                                        )
                                        if (selected) {
                                            val innerHalf = pointHalf * 0.35f
                                            drawRect(
                                                color = Color.White,
                                                topLeft = Offset(
                                                    point.first - innerHalf,
                                                    point.second - innerHalf
                                                ),
                                                size = Size(innerHalf * 2f, innerHalf * 2f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (!cameraMode && pending.size > 1) {
                            val last = pending.last()
                            val pendingColor = CanvasContrast.adaptiveColor(
                                surfaceColorAt(last.first, last.second),
                                targetContrast = 3f,
                                minAlpha = 0.55f
                            )
                            for (variant in geometryVariants(pending)) {
                                val path = Path()
                                val first = variant[0]
                                path.moveTo(first.first, first.second)
                                for (i in 1 until variant.size) {
                                    val point = variant[i]
                                    path.lineTo(point.first, point.second)
                                }
                                drawPath(path, pendingColor, style = Stroke(width = 2f * upp))
                            }
                        }
                        if (!cameraMode && previewArc.size > 1) {
                            val firstPoint = previewArc[0]
                            val arcColor = CanvasContrast.adaptiveColor(
                                surfaceColorAt(firstPoint.first, firstPoint.second),
                                targetContrast = 3f,
                                minAlpha = 0.55f
                            )
                            for (variant in geometryVariants(previewArc)) {
                                val path = Path()
                                val first = variant[0]
                                path.moveTo(first.first, first.second)
                                for (i in 1 until variant.size) {
                                    val point = variant[i]
                                    path.lineTo(point.first, point.second)
                                }
                                drawPath(path, arcColor, style = Stroke(width = 2f * upp))
                            }
                        }
                        val halfSide = pointSizePx * 0.5f / pxPerWorld
                        val hasArcPreview = previewArc.isNotEmpty()
                        if (!cameraMode) {
                            geometryVariants(pending).forEachIndexed { variant, variantPoints ->
                                variantPoints.forEachIndexed { index, p ->
                                    val background = surfaceColorAt(p.first, p.second)
                                    val colored = hasArcPreview && index >= pending.size - 2
                                    if (colored) {
                                        val haloHalf = halfSide + 1.5f * upp
                                        drawRect(
                                            color = CanvasContrast.adaptiveColor(
                                                background,
                                                targetContrast = 4.5f,
                                                minAlpha = 0.85f
                                            ),
                                            topLeft = Offset(p.first - haloHalf, p.second - haloHalf),
                                            size = Size(haloHalf * 2f, haloHalf * 2f)
                                        )
                                    }
                                    val pointColor = if (colored) {
                                        Color(color)
                                    } else {
                                        CanvasContrast.adaptiveColor(
                                            background,
                                            targetContrast = 4.5f,
                                            minAlpha = if (variant == 0) 0.75f else 0.55f
                                        )
                                    }
                                    drawRect(
                                        color = pointColor,
                                        topLeft = Offset(p.first - halfSide, p.second - halfSide),
                                        size = Size(halfSide * 2f, halfSide * 2f)
                                    )
                                }
                            }
                        }
                        if (!cameraMode && tool == Tool.INK && inkPending.isNotEmpty()) {
                            val vertexColor = Color(inkStyle.color)
                            val canClose = controller.canCloseInkPending()
                            if (inkType != InkSegmentType.CLOSE) {
                                drawPath(
                                    InkRenderer.composePreview(
                                        inkType,
                                        inkPending,
                                        inkStyle
                                    ),
                                    vertexColor,
                                    style = Stroke(width = 2f * upp)
                                )
                            }
                            if (canClose) {
                                val firstPoint = inkPending.first()
                                val lastPoint = inkPending.last()
                                val closePath = Path().apply {
                                    moveTo(lastPoint.x, lastPoint.y)
                                    lineTo(firstPoint.x, firstPoint.y)
                                }
                                drawPath(
                                    closePath,
                                    CanvasContrast.adaptiveColor(
                                        surfaceColorAt(firstPoint.x, firstPoint.y),
                                        targetContrast = 3f,
                                        minAlpha = 0.55f
                                    ),
                                    style = Stroke(
                                        width = 1.6f * upp,
                                        pathEffect = PathEffect.dashPathEffect(
                                            floatArrayOf(8f * upp, 6f * upp)
                                        )
                                    )
                                )
                            }
                            val pendingHalf = 3.5f * density * upp
                            inkPending.forEach { point ->
                                val haloHalf = pendingHalf + 1.5f * upp
                                drawRect(
                                    color = CanvasContrast.adaptiveColor(
                                        surfaceColorAt(point.x, point.y),
                                        targetContrast = 4.5f,
                                        minAlpha = 0.85f
                                    ),
                                    topLeft = Offset(point.x - haloHalf, point.y - haloHalf),
                                    size = Size(haloHalf * 2f, haloHalf * 2f)
                                )
                                drawRect(
                                    color = vertexColor,
                                    topLeft = Offset(point.x - pendingHalf, point.y - pendingHalf),
                                    size = Size(pendingHalf * 2f, pendingHalf * 2f)
                                )
                            }
                            if (canClose) {
                                val firstPoint = inkPending.first()
                                val ringCenter = Offset(firstPoint.x, firstPoint.y)
                                val ringRadius = pendingHalf * 2.35f
                                drawCircle(
                                    color = surfaceColorAt(firstPoint.x, firstPoint.y),
                                    radius = ringRadius,
                                    center = ringCenter,
                                    style = Stroke(width = 3.2f * upp)
                                )
                                drawCircle(
                                    color = selectionAccent,
                                    radius = ringRadius,
                                    center = ringCenter,
                                    style = Stroke(width = 1.6f * upp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class InlinePanel {
    Thickness,
    Style,
    GeneratorDraw,
    GeneratorInk
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun EditorControls(
    controller: EditorController,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    onHideToolbar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activePanel by remember { mutableStateOf<InlinePanel?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_edit),
                            contentDescription = stringResource(R.string.tool_draw)
                        )
                    },
                    selected = controller.tool == Tool.DRAW,
                    onClick = {
                        activePanel = null
                        controller.chooseTool(Tool.DRAW)
                    }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_ink),
                            contentDescription = stringResource(R.string.tool_ink)
                        )
                    },
                    selected = controller.tool == Tool.INK,
                    onClick = {
                        activePanel = null
                        controller.chooseTool(Tool.INK)
                    }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_fill),
                            contentDescription = stringResource(R.string.tool_fill)
                        )
                    },
                    selected = controller.tool == Tool.FILL,
                    onClick = {
                        activePanel = null
                        controller.chooseTool(Tool.FILL)
                    }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_pick),
                            contentDescription = stringResource(R.string.tool_pick)
                        )
                    },
                    selected = controller.tool == Tool.PICK,
                    onClick = {
                        activePanel = null
                        controller.chooseTool(Tool.PICK)
                    }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_eraser),
                            contentDescription = stringResource(R.string.tool_erase)
                        )
                    },
                    selected = controller.tool == Tool.ERASE,
                    onClick = {
                        activePanel = null
                        controller.chooseTool(Tool.ERASE)
                    }
                )
                FilledTonalIconButton(
                    onClick = onHideToolbar,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_down),
                        contentDescription = stringResource(R.string.cd_hide_toolbar),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (controller.tool == Tool.INK) {
                val inkStyle = controller.activeInkStyle()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            InkSegmentType.LINE to R.drawable.ic_line,
                            InkSegmentType.ARC_C to R.drawable.ic_arc,
                            InkSegmentType.BEZIER to R.drawable.ic_curve
                        ).forEach { (type, iconRes) ->
                            FilterChip(
                                selected = controller.inkType == type,
                                onClick = { controller.chooseInkType(type) },
                                leadingIcon = {
                                    Icon(
                                        painterResource(iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = { Text(inkTypeLabel(type)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FillModeChip(controller)
                        AssistChip(
                            onClick = {
                                activePanel = if (activePanel == InlinePanel.Thickness) null else InlinePanel.Thickness
                            },
                            label = { Text(stringResource(R.string.thickness_chip_value, inkStyle.thickness.roundToInt())) },
                            leadingIcon = {
                                Icon(
                                    painterResource(R.drawable.ic_stroke),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        )
                        AssistChip(
                            onClick = {
                                activePanel = if (activePanel == InlinePanel.GeneratorInk) null else InlinePanel.GeneratorInk
                            },
                            label = { Text(stringResource(R.string.generator_chip)) },
                            leadingIcon = {
                                Icon(
                                    painterResource(R.drawable.ic_generator),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        )
                        AssistChip(
                            onClick = {
                                activePanel = if (activePanel == InlinePanel.Style) null else InlinePanel.Style
                            },
                            label = { Text(stringResource(R.string.ink_style_chip)) },
                            leadingIcon = {
                                Icon(
                                    painterResource(R.drawable.ic_join),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        )
                    }
                    if (controller.canCloseInkPending()) {
                        Text(
                            text = stringResource(
                                if (controller.fillClosedShapes) {
                                    R.string.ink_close_fill_hint
                                } else {
                                    R.string.ink_close_outline_hint
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            if (controller.tool == Tool.DRAW) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, horizontalAlignment),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FillModeChip(controller)
                    if (!controller.fillClosedShapes) {
                        AssistChip(
                            onClick = {
                                activePanel = if (activePanel == InlinePanel.Thickness) null else InlinePanel.Thickness
                            },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.thickness_chip_value,
                                        controller.activeInkStyle().thickness.roundToInt()
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    painterResource(R.drawable.ic_stroke),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        )
                    }
                    AssistChip(
                        onClick = {
                            activePanel = if (activePanel == InlinePanel.GeneratorDraw) null else InlinePanel.GeneratorDraw
                        },
                        label = { Text(stringResource(R.string.generator_chip)) },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_generator),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    )
                }
            }
            val hasPending = controller.pendingPoints.isNotEmpty() || controller.inkPending.isNotEmpty()
            val hasSelection = controller.selectedIndices.isNotEmpty()
            val hasClipboard = controller.hasClipboard
            if (hasPending || hasSelection || hasClipboard) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, horizontalAlignment),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasPending) {
                        ActionIconButton(
                            iconRes = R.drawable.ic_check,
                            description = stringResource(R.string.action_finish),
                            enabled = controller.canFinishPending(),
                            onClick = { controller.finishPending() }
                        )
                        ActionIconButton(
                            iconRes = R.drawable.ic_clear,
                            description = stringResource(R.string.action_clear_points),
                            onClick = { controller.cancelPending() }
                        )
                    }
                    if (hasSelection) {
                        ActionIconButton(
                            iconRes = R.drawable.ic_rotate_left,
                            description = stringResource(R.string.action_rotate_left),
                            onClick = { controller.rotateSelected(clockwise = false) }
                        )
                        ActionIconButton(
                            iconRes = R.drawable.ic_rotate_right,
                            description = stringResource(R.string.action_rotate_right),
                            onClick = { controller.rotateSelected(clockwise = true) }
                        )
                        ActionIconButton(
                            iconRes = R.drawable.ic_flip_horizontal,
                            description = stringResource(R.string.action_flip_horizontal),
                            onClick = { controller.flipSelectedHorizontal() }
                        )
                        ActionIconButton(
                            iconRes = R.drawable.ic_flip_vertical,
                            description = stringResource(R.string.action_flip_vertical),
                            onClick = { controller.flipSelectedVertical() }
                        )
                        ActionIconButton(
                            iconRes = R.drawable.ic_copy,
                            description = stringResource(R.string.action_copy),
                            onClick = { controller.copySelected() }
                        )
                    }
                    if (hasClipboard) {
                        ActionIconButton(
                            iconRes = R.drawable.ic_paste,
                            description = stringResource(R.string.action_paste),
                            onClick = { controller.pasteClipboard() }
                        )
                    }
                    if (hasSelection) {
                        ActionIconButton(
                            iconRes = R.drawable.ic_duplicate,
                            description = stringResource(R.string.action_duplicate),
                            onClick = { controller.duplicateSelected() }
                        )
                        ActionIconButton(
                            iconRes = R.drawable.ic_delete,
                            description = stringResource(R.string.action_delete),
                            onClick = { controller.deleteSelected() }
                        )
                        Box {
                            ActionIconButton(
                                iconRes = R.drawable.ic_more,
                                description = stringResource(R.string.action_more),
                                onClick = { showMoreMenu = true }
                            )
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                if (controller.selectedIndices.size == 1 &&
                                    controller.selectedVertex != null
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_delete_point)) },
                                        leadingIcon = {
                                            Icon(
                                                painterResource(R.drawable.ic_clear),
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            controller.deleteSelectedPoint()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_cut)) },
                                    leadingIcon = {
                                        Icon(
                                            painterResource(R.drawable.ic_cut),
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        controller.cutSelected()
                                    }
                                )
                                if (controller.selectedIndices.size == 1) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_to_back)) },
                                        leadingIcon = {
                                            Icon(
                                                painterResource(R.drawable.send_to_back),
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            controller.sendToBack()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_backward)) },
                                        leadingIcon = {
                                            Icon(
                                                painterResource(R.drawable.send_backward),
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            controller.sendBackward()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_forward)) },
                                        leadingIcon = {
                                            Icon(
                                                painterResource(R.drawable.bring_forward),
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            controller.bringForward()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_to_front)) },
                                        leadingIcon = {
                                            Icon(
                                                painterResource(R.drawable.bring_to_front),
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            controller.bringToFront()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val visiblePanel = when (activePanel) {
                InlinePanel.Thickness -> if (
                    controller.tool == Tool.INK ||
                    (controller.tool == Tool.DRAW && !controller.fillClosedShapes)
                ) activePanel else null
                InlinePanel.Style -> if (controller.tool == Tool.INK) activePanel else null
                InlinePanel.GeneratorDraw -> if (controller.tool == Tool.DRAW) activePanel else null
                InlinePanel.GeneratorInk -> if (controller.tool == Tool.INK) activePanel else null
                null -> null
            }
            if (visiblePanel != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .heightIn(max = 320.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        when (visiblePanel) {
                            InlinePanel.Thickness -> ThicknessControls(
                                thickness = controller.activeInkStyle().thickness,
                                maxThickness = controller.thicknessLimit(),
                                pixelWidth = controller.thicknessPixels(controller.activeInkStyle().thickness),
                                onThicknessChange = { controller.chooseInkThickness(it) },
                                onThicknessStep = { controller.stepInkThickness(it) },
                                onDismiss = { activePanel = null }
                            )
                            InlinePanel.Style -> InkStyleControls(
                                lineCap = controller.activeInkStyle().lineCap,
                                lineJoin = controller.activeInkStyle().lineJoin,
                                onCap = { controller.chooseInkLineCap(it) },
                                onJoin = { controller.chooseInkLineJoin(it) },
                                onDismiss = { activePanel = null }
                            )
                            InlinePanel.GeneratorDraw -> GeneratorControls(
                                spec = controller.geometryGenerator(),
                                onSpecChange = { controller.chooseGeometryGenerator(it) },
                                onDismiss = { activePanel = null }
                            )
                            InlinePanel.GeneratorInk -> GeneratorControls(
                                spec = controller.inkGenerator(),
                                onSpecChange = { controller.chooseInkGenerator(it) },
                                onDismiss = { activePanel = null }
                            )
                            null -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FillModeChip(controller: EditorController) {
    val filled = controller.fillClosedShapes
    AssistChip(
        onClick = { controller.chooseClosedFill(!filled) },
        label = {
            Text(
                stringResource(
                    R.string.fill_mode_label,
                    stringResource(
                        if (filled) R.string.fill_mode_filled else R.string.fill_mode_outline
                    )
                )
            )
        },
        leadingIcon = {
            Icon(
                painterResource(if (filled) R.drawable.ic_filled else R.drawable.ic_outline),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    )
}

@Composable
private fun InkStyleControls(
    lineCap: InkLineCap,
    lineJoin: InkLineJoin,
    onCap: (InkLineCap) -> Unit,
    onJoin: (InkLineJoin) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.ink_style_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
        Text(
            stringResource(R.string.ink_cap_section),
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkLineCap.entries.forEach { cap ->
                val label = inkCapLabel(cap)
                val description = stringResource(R.string.ink_cap_label, label)
                FilterChip(
                    selected = lineCap == cap,
                    onClick = { onCap(cap) },
                    label = { Text(label) },
                    modifier = Modifier.semantics {
                        contentDescription = description
                    }
                )
            }
        }
        Text(
            stringResource(R.string.ink_join_section),
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkLineJoin.entries.forEach { join ->
                val label = inkJoinLabel(join)
                val description = stringResource(R.string.ink_join_label, label)
                FilterChip(
                    selected = lineJoin == join,
                    onClick = { onJoin(join) },
                    label = { Text(label) },
                    modifier = Modifier.semantics {
                        contentDescription = description
                    }
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun GeneratorControls(
    spec: GeneratorSpec,
    onSpecChange: (GeneratorSpec) -> Unit,
    onDismiss: () -> Unit
) {
    val normalized = spec.normalized()
    val offsetLimit = minOf(MAX_GENERATOR_OFFSET, 500f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.generator_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onSpecChange(GeneratorSpec()) }) {
                Text(stringResource(R.string.generator_reset))
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.generator_done))
            }
        }
        Text(
            stringResource(R.string.generator_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
                Text(
                    stringResource(R.string.generator_mirror_section),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    (0..3).forEach { style ->
                        FilterChip(
                            selected = normalized.mirrorStyle == style,
                            onClick = { onSpecChange(normalized.copy(mirrorStyle = style)) },
                            label = { Text(inkMirrorLabel(style)) }
                        )
                    }
                }
                Text(
                    stringResource(R.string.generator_rotation),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Slider(
                        value = normalized.rotation,
                        onValueChange = {
                            onSpecChange(normalized.copy(rotation = it.roundToInt().toFloat()))
                        },
                        valueRange = 0f..359f,
                        modifier = Modifier.weight(1f)
                    )
                    Text(stringResource(R.string.generator_rotation_value, normalized.rotation.roundToInt()))
                }
                Text(
                    stringResource(R.string.generator_scale),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Slider(
                        value = normalized.scale,
                        onValueChange = {
                            val rounded = (it * 20f).roundToInt() / 20f
                            onSpecChange(normalized.copy(scale = rounded))
                        },
                        valueRange = MIN_GENERATOR_SCALE..MAX_GENERATOR_SCALE,
                        modifier = Modifier.weight(1f)
                    )
                    Text(stringResource(R.string.generator_scale_value, normalized.scale))
                }
                Text(
                    stringResource(R.string.generator_offset_x),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Slider(
                        value = normalized.offsetX,
                        onValueChange = {
                            onSpecChange(normalized.copy(offsetX = it.roundToInt().toFloat()))
                        },
                        valueRange = -offsetLimit..offsetLimit,
                        modifier = Modifier.weight(1f)
                    )
                    Text(stringResource(R.string.generator_offset_value, normalized.offsetX.roundToInt()))
                }
                Text(
                    stringResource(R.string.generator_offset_y),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Slider(
                        value = normalized.offsetY,
                        onValueChange = {
                            onSpecChange(normalized.copy(offsetY = it.roundToInt().toFloat()))
                        },
                        valueRange = -offsetLimit..offsetLimit,
                        modifier = Modifier.weight(1f)
                    )
                    Text(stringResource(R.string.generator_offset_value, normalized.offsetY.roundToInt()))
                }
    }
}

@Composable
private fun ThicknessControls(
    thickness: Float,
    maxThickness: Float,
    pixelWidth: Float,
    onThicknessChange: (Float) -> Unit,
    onThicknessStep: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val limit = remember { maxOf(maxThickness, thickness, 1f) }
    val maxValue = limit.roundToInt().coerceAtLeast(1)
    val current = thickness.roundToInt().coerceIn(1, maxValue)
    val logMax = ln(limit)
    val sliderValue = if (logMax > 0f) (ln(current.toFloat()) / logMax).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.thickness_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
                Text(
                    stringResource(R.string.stroke_thickness, current),
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ThicknessStepButton(
                        label = "−5",
                        description = stringResource(R.string.thickness_decrease_five)
                    ) { onThicknessStep(-5) }
                    ThicknessStepButton(
                        label = "−1",
                        description = stringResource(R.string.thickness_decrease_one)
                    ) { onThicknessStep(-1) }
                    ThicknessStepButton(
                        label = "+1",
                        description = stringResource(R.string.thickness_increase_one)
                    ) { onThicknessStep(1) }
                    ThicknessStepButton(
                        label = "+5",
                        description = stringResource(R.string.thickness_increase_five)
                    ) { onThicknessStep(5) }
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { fraction ->
                        val raw = if (logMax > 0f) exp(fraction * logMax) else 1f
                        onThicknessChange(
                            raw.roundToInt().coerceIn(1, maxValue).toFloat()
                        )
                    },
                    valueRange = 0f..1f
                )
                Text(
                    stringResource(R.string.thickness_pixels, pixelWidth),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.thickness_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
    }
}

@Composable
private fun ThicknessStepButton(
    label: String,
    description: String,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .height(40.dp)
            .semantics { contentDescription = description },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
    ) {
        Text(label)
    }
}

@Composable
private fun ToolToggle(
    icon: @Composable () -> Unit,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilledIconToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) { icon() }
}

@Composable
private fun ActionIconButton(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier.size(48.dp)
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = description,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PaletteSheet(
    controller: EditorController,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null
) {
    val groupNames = stringArrayResource(R.array.palette_group_names)
    var familyIndex by remember {
        val initial = if (controller.palette == PalettePrefs()) {
            Palettes.groups.indexOfFirst { it.contains(controller.color) }
                .takeIf { it >= 0 } ?: 0
        } else {
            controller.palette.hue.coerceIn(0, Palettes.groups.lastIndex)
        }
        mutableStateOf(initial)
    }
    var familyMenu by remember { mutableStateOf(false) }
    var schemeMenu by remember { mutableStateOf(false) }
    var customExpanded by remember { mutableStateOf(false) }
    var hsv by remember {
        mutableStateOf(FloatArray(3).also { android.graphics.Color.colorToHSV(controller.color, it) })
    }
    val currentHex = hexColor(controller.color)
    val scheme = controller.palette.scheme.coerceIn(0, Palettes.TONES_SCHEME)
    val withNeutrals = controller.palette.withNeutrals
    val graphite = familyIndex == Palettes.groups.lastIndex
    val selectionCount = controller.selectedIndices.size
    val familyDesc = stringResource(R.string.palette_family_label)
    val schemeDesc = stringResource(R.string.palette_scheme_label)
    val customToggleDesc = stringResource(R.string.palette_custom_title)
    val legacySchemeLabels = listOf(
        R.string.palette_scheme_open_hues,
        R.string.palette_scheme_analogous,
        R.string.palette_scheme_monochrome,
        R.string.palette_scheme_complement,
        R.string.palette_scheme_split_complement,
        R.string.palette_scheme_rectangle,
        R.string.palette_scheme_triad,
        R.string.palette_scheme_square
    )
    val schemeEntries = listOf(Palettes.TONES_SCHEME to R.string.palette_scheme_tones) +
        legacySchemeLabels.mapIndexed { index, label -> index to label }
    val schemeLabel = when (scheme) {
        Palettes.TONES_SCHEME -> R.string.palette_scheme_tones
        else -> legacySchemeLabels[scheme.coerceIn(0, legacySchemeLabels.lastIndex)]
    }
    val shades = Palettes.schemeColors(scheme, familyIndex, withNeutrals).distinct()
    val familyName = groupNames.getOrElse(familyIndex) { "" }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.palette_colors),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.palette_current_color),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        currentHex,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(controller.color))
                    .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            if (onClose != null) {
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_clear),
                        contentDescription = stringResource(R.string.action_close),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (selectionCount > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.palette_selection_hint, selectionCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(8.dp))
        if (controller.recentColors.size > 1) {
            Text(
                stringResource(R.string.palette_recent),
                style = MaterialTheme.typography.titleSmall
            )
            LazyRow(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(controller.recentColors) { _, color ->
                    ColorSwatch(
                        color = color,
                        selected = controller.color == color,
                        modifier = Modifier.size(38.dp)
                    ) { controller.chooseColor(color) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.palette_standard),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box {
                AssistChip(
                    onClick = { familyMenu = true },
                    label = {
                        Text(
                            stringResource(R.string.palette_family_chip, familyName),
                            maxLines = 1
                        )
                    },
                    trailingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_chevron_down),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.semantics { contentDescription = familyDesc }
                )
                DropdownMenu(
                    expanded = familyMenu,
                    onDismissRequest = { familyMenu = false }
                ) {
                    groupNames.forEachIndexed { index, name ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                familyMenu = false
                                familyIndex = index
                                val isGraphite = index == Palettes.groups.lastIndex
                                controller.choosePalette(
                                    controller.palette.copy(
                                        hue = index,
                                        scheme = if (isGraphite) Palettes.TONES_SCHEME else controller.palette.scheme
                                    )
                                )
                            }
                        )
                    }
                }
            }
            if (!graphite) {
                Box {
                    AssistChip(
                        onClick = { schemeMenu = true },
                        label = {
                            Text(
                                stringResource(R.string.palette_scheme_chip, stringResource(schemeLabel)),
                                maxLines = 1
                            )
                        },
                        trailingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_chevron_down),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.semantics { contentDescription = schemeDesc }
                    )
                    DropdownMenu(
                        expanded = schemeMenu,
                        onDismissRequest = { schemeMenu = false }
                    ) {
                        schemeEntries.forEach { (value, labelRes) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(labelRes)) },
                                onClick = {
                                    schemeMenu = false
                                    controller.choosePalette(controller.palette.copy(scheme = value))
                                }
                            )
                        }
                    }
                }
            }
        }
        Text(
            stringResource(R.string.palette_final_colors_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (!graphite && scheme != Palettes.TONES_SCHEME) {
            FilterChip(
                selected = withNeutrals,
                onClick = { controller.choosePalette(controller.palette.copy(withNeutrals = !withNeutrals)) },
                label = { Text(stringResource(R.string.palette_include_neutrals)) },
                leadingIcon = if (withNeutrals) {
                    {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.palette_shades),
            style = MaterialTheme.typography.titleSmall
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val colWidth = (maxWidth - 24.dp) / 4
            val rows = (shades.size + 3) / 4
            val gridHeight = colWidth * rows.toFloat() +
                8.dp * (rows - 1).coerceAtLeast(0).toFloat() + 16.dp
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().height(gridHeight),
                contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                userScrollEnabled = false
            ) {
                items(shades, key = { it }) { color ->
                    ColorSwatch(
                        color = color,
                        selected = controller.color == color,
                        modifier = Modifier.fillMaxWidth()
                    ) { controller.chooseColor(color) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .semantics { contentDescription = customToggleDesc }
                .clickable {
                    if (!customExpanded) {
                        hsv = FloatArray(3).also {
                            android.graphics.Color.colorToHSV(controller.color, it)
                        }
                    }
                    customExpanded = !customExpanded
                }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.palette_custom_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                currentHex,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(if (customExpanded) 180f else 0f)
            )
        }
        if (customExpanded) {
            Column(Modifier.padding(top = 6.dp)) {
                Text(
                    stringResource(R.string.palette_custom_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                ColorSlider(
                    label = stringResource(R.string.palette_hue),
                    value = hsv[0],
                    valueRange = 0f..360f,
                    valueText = "${hsv[0].roundToInt()}\u00b0"
                ) { value ->
                    hsv = floatArrayOf(value, hsv[1], hsv[2])
                    controller.chooseColor(
                        android.graphics.Color.HSVToColor(hsv),
                        applyToSelection = false
                    )
                }
                ColorSlider(
                    label = stringResource(R.string.palette_saturation),
                    value = hsv[1],
                    valueRange = 0f..1f,
                    valueText = "${(hsv[1] * 100).roundToInt()}%"
                ) { value ->
                    hsv = floatArrayOf(hsv[0], value, hsv[2])
                    controller.chooseColor(
                        android.graphics.Color.HSVToColor(hsv),
                        applyToSelection = false
                    )
                }
                ColorSlider(
                    label = stringResource(R.string.palette_brightness),
                    value = hsv[2],
                    valueRange = 0f..1f,
                    valueText = "${(hsv[2] * 100).roundToInt()}%"
                ) { value ->
                    hsv = floatArrayOf(hsv[0], hsv[1], value)
                    controller.chooseColor(
                        android.graphics.Color.HSVToColor(hsv),
                        applyToSelection = false
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.palette_tones),
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(Palettes.tonalScale(hsv[0], hsv[1])) { _, color ->
                        ColorSwatch(
                            color = color,
                            selected = controller.color == color,
                            modifier = Modifier.size(38.dp)
                        ) {
                            controller.chooseColor(color, applyToSelection = false)
                            hsv = FloatArray(3).also {
                                android.graphics.Color.colorToHSV(color, it)
                            }
                        }
                    }
                }
                if (selectionCount > 0) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { controller.applyCurrentColorToSelection() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.palette_apply_to_selection))
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(66.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f)
        )
        Text(
            valueText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp)
        )
    }
}

@Composable
private fun ColorSwatch(
    color: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val swatch = Color(color)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(swatch)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                shape = shape
            )
            .semantics { contentDescription = hexColor(color) }
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = stringResource(R.string.palette_selected_color),
                tint = if (swatch.luminance() > 0.55f) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun hexColor(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

private suspend fun writeBytes(context: Context, uri: Uri, bytes: ByteArray, @StringRes successRes: Int) {
    val ok = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Cannot open output")
        }.isSuccess
    }
    Toast.makeText(
        context,
        if (ok) context.getString(successRes) else context.getString(R.string.error_write_file),
        Toast.LENGTH_SHORT
    ).show()
}

private fun safeTitle(context: Context, title: String, extension: String): String {
    val cleaned = title.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { context.getString(R.string.drawing_file_fallback) }
    return "$cleaned.$extension"
}

@Composable
private fun inkTypeLabel(type: InkSegmentType): String = when (type) {
    InkSegmentType.LINE -> stringResource(R.string.ink_line)
    InkSegmentType.ARC_C -> stringResource(R.string.ink_arc)
    InkSegmentType.ARC_R -> stringResource(R.string.ink_arc_reverse)
    InkSegmentType.ARC_C_FULL -> stringResource(R.string.ink_arc_full)
    InkSegmentType.ARC_R_FULL -> stringResource(R.string.ink_full_reverse)
    InkSegmentType.BEZIER -> stringResource(R.string.ink_curve)
    InkSegmentType.CLOSE -> stringResource(R.string.ink_close)
}

@Composable
private fun inkMirrorLabel(mirrorStyle: Int): String = when (mirrorStyle) {
    1 -> stringResource(R.string.mirror_x)
    2 -> stringResource(R.string.mirror_y)
    3 -> stringResource(R.string.mirror_both)
    else -> stringResource(R.string.mirror_none)
}

@Composable
private fun inkCapLabel(cap: InkLineCap): String = when (cap) {
    InkLineCap.BUTT -> stringResource(R.string.ink_cap_butt)
    InkLineCap.ROUND -> stringResource(R.string.ink_cap_round)
    InkLineCap.SQUARE -> stringResource(R.string.ink_cap_square)
}

@Composable
private fun inkJoinLabel(join: InkLineJoin): String = when (join) {
    InkLineJoin.MITER -> stringResource(R.string.ink_join_miter)
    InkLineJoin.ROUND -> stringResource(R.string.ink_join_round)
    InkLineJoin.BEVEL -> stringResource(R.string.ink_join_bevel)
}
