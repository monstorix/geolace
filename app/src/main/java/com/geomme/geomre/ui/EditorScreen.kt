package com.geomme.geomre.ui

import android.Manifest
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
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.geomme.geomre.R
import com.geomme.geomre.data.DrawingRepository
import com.geomme.geomre.geometry.Palettes
import com.geomme.geomre.io.GallerySaver
import com.geomme.geomre.model.PalettePrefs
import com.geomme.geomre.render.InkRenderer
import com.geomme.geomre.render.ShapeRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

@Composable
fun EditorScreen(repository: DrawingRepository, id: String, onBack: () -> Unit) {
    val controller = remember(id) { EditorController(repository, id) }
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
            Button(onClick = onBack) { Text("Go back") }
        }
    } else {
        EditorContent(controller = controller, onBack = onBack)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorContent(controller: EditorController, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPalette by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }

    val gmmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val bytes = controller.gmmBytes()
            scope.launch { writeBytes(context, uri, bytes, "Saved drawing") }
        }
    }
    val svgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        if (uri != null) {
            val bytes = controller.svgBytes()
            scope.launch { writeBytes(context, uri, bytes, "Saved SVG") }
        }
    }
    val pngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            val bytes = controller.pngBytes()
            if (bytes != null) {
                scope.launch { writeBytes(context, uri, bytes, "Saved PNG") }
            }
        }
    }

    var captureInProgress by remember { mutableStateOf(false) }

    fun saveViewportToGallery() {
        if (captureInProgress) return
        val bytes = controller.viewportPngBytes()
        if (bytes == null) {
            Toast.makeText(context, "Could not capture drawing", Toast.LENGTH_SHORT).show()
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
                if (saved.isSuccess) "Screenshot saved to gallery" else "Could not save screenshot",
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
            Toast.makeText(context, "Storage permission is required", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(context, "Could not export drawing", Toast.LENGTH_LONG).show()
                return@launch
            }
            val (name, mime) = when (kind) {
                "gmm" -> safeTitle(controller.title, "gmm") to "application/octet-stream"
                "svg" -> safeTitle(controller.title, "svg") to "image/svg+xml"
                else -> safeTitle(controller.title, "png") to "image/png"
            }
            runCatching { shareBytes(context, bytes, name, mime) }
                .onFailure { Toast.makeText(context, "Sharing failed", Toast.LENGTH_LONG).show() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                            Icon(painterResource(R.drawable.ic_undo), contentDescription = "Undo")
                        }
                        IconButton(onClick = { controller.redo() }, enabled = controller.canRedo) {
                            Icon(painterResource(R.drawable.ic_redo), contentDescription = "Redo")
                        }
                        IconButton(onClick = { showPalette = true }) {
                            Icon(
                                painterResource(R.drawable.ic_palette),
                                contentDescription = "Colors"
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.Share, contentDescription = "Export or share")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Save a copy (.gmm)") },
                                    onClick = {
                                        menuOpen = false
                                        gmmLauncher.launch(safeTitle(controller.title, "gmm"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export SVG") },
                                    onClick = {
                                        menuOpen = false
                                        svgLauncher.launch(safeTitle(controller.title, "svg"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export PNG") },
                                    onClick = {
                                        menuOpen = false
                                        pngLauncher.launch(safeTitle(controller.title, "png"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share .gmm") },
                                    onClick = { menuOpen = false; share("gmm") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share SVG") },
                                    onClick = { menuOpen = false; share("svg") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share PNG") },
                                    onClick = { menuOpen = false; share("png") }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            DrawingCanvas(controller, Modifier.fillMaxSize())
            AnimatedVisibility(
                visible = !controller.cameraMode,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                EditorControls(controller)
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
                            contentDescription = "Take screenshot"
                        )
                    }
                }
            }
        }
    }

    if (showPalette) {
        ModalBottomSheet(onDismissRequest = { showPalette = false }) {
            PaletteSheet(controller)
        }
    }

    if (showTitleDialog) {
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            title = { Text("Rename drawing") },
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
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showTitleDialog = false }) { Text("Cancel") }
            }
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
    val selectedIndex = controller.selectedIndex
    val cameraMode = controller.cameraMode
    val ink = controller.ink
    val inkDraft = controller.inkDraft
    val tool = controller.tool
    val density = LocalDensity.current.density

    Box(
        modifier = modifier
            .background(Color(bgColor))
            .semantics { contentDescription = "Drawing canvas" }
            .onSizeChanged { controller.onViewportChanged(it.width, it.height, density) }
            .pointerInput(controller.id, tool) {
                detectTapGestures(
                    onTap = { controller.onTapScreen(it.x, it.y) },
                    onLongPress = { controller.onLongPressScreen(it.x, it.y) }
                )
            }
            .pointerInput(controller.id, tool) {
                if (tool != Tool.INK) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        controller.onTransform(centroid, pan, zoom)
                    }
                }
            }
            .pointerInput(controller.id, tool) {
                if (tool != Tool.INK) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (controller.cameraMode) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    var strokeStarted = false
                    var transforming = false
                    var transformed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (controller.cameraMode) {
                            controller.cancelInkStroke()
                            strokeStarted = false
                            break
                        }
                        if (pressed.size >= 2 || transforming) {
                            if (strokeStarted) {
                                controller.cancelInkStroke()
                                strokeStarted = false
                            }
                            transforming = true
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) transformed = true
                            if (transformed) {
                                val centroid = pressed.fold(Offset.Zero) { acc, change ->
                                    acc + change.position
                                } / pressed.size.toFloat()
                                controller.onTransform(centroid, panChange, zoomChange)
                            }
                            event.changes.forEach { it.consume() }
                        } else {
                            val change = pressed.first()
                            if (transforming) {
                                change.consume()
                            } else if (!strokeStarted) {
                                if ((change.position - down.position).getDistance() > slop) {
                                    controller.beginInkStroke(down.position.x, down.position.y)
                                    strokeStarted = true
                                    controller.appendInkStroke(change.position.x, change.position.y)
                                    change.consume()
                                }
                            } else {
                                controller.appendInkStroke(change.position.x, change.position.y)
                                change.consume()
                            }
                        }
                    }
                    if (strokeStarted) controller.endInkStroke()
                }
            }
            .pointerInput(controller.id, tool) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!controller.onArcDragStart(down.position.x, down.position.y)) {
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
                            controller.onArcDragMove(change.position.x, change.position.y)
                        }
                    }
                    controller.onArcDragEnd()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val safeHalf = halfHeight.coerceAtLeast(0.001f)
            val upp = 2f * safeHalf / size.height.coerceAtLeast(1f)
            val pxPerWorld = size.height.coerceAtLeast(1f) / (2f * safeHalf)
            val s = size.height / (2f * safeHalf)
            val gridSpacingWorld = controller.gridSpacing()
            val pointSizePx = round(1.6f * density) * 4f
            val gridDiameterPx = round(1.6f * density).coerceAtLeast(1f)
            val gray = Color(0xFF808080)
            translate(left = size.width / 2f, top = size.height / 2f) {
                scale(scaleX = s, scaleY = -s, pivot = Offset.Zero) {
                    translate(left = -centerX, top = -centerY) {
                        shapes.forEach { shape ->
                            drawPath(ShapeRenderer.composePath(shape), Color(shape.color))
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
                                        drawCircle(
                                            gray,
                                            radius = radius,
                                            center = Offset(wx, j * gridSpacingWorld)
                                        )
                                    }
                                }
                            }
                        }
                        ink.strokes.forEach { stroke ->
                            val width = if (stroke.thickness.isFinite() && stroke.thickness > 0f) {
                                stroke.thickness
                            } else {
                                5f
                            }
                            drawPath(
                                InkRenderer.composePath(stroke, ink.mirror),
                                Color(stroke.color),
                                style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        inkDraft?.let { stroke ->
                            val width = if (stroke.thickness.isFinite() && stroke.thickness > 0f) {
                                stroke.thickness
                            } else {
                                5f
                            }
                            drawPath(
                                InkRenderer.composePath(stroke, ink.mirror),
                                Color(stroke.color),
                                style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        if (!cameraMode) selectedIndex?.let { index ->
                            shapes.getOrNull(index)?.let { shape ->
                                drawPath(
                                    ShapeRenderer.composePath(shape),
                                    Color(0xFF1E88E5),
                                    style = Stroke(width = 2f * upp)
                                )
                            }
                        }
                        if (!cameraMode && pending.size > 1) {
                            val path = Path()
                            path.moveTo(pending[0].first, pending[0].second)
                            for (i in 1 until pending.size) {
                                path.lineTo(pending[i].first, pending[i].second)
                            }
                            drawPath(path, gray, style = Stroke(width = 2f * upp))
                        }
                        if (!cameraMode && previewArc.size > 1) {
                            val path = Path()
                            path.moveTo(previewArc[0].first, previewArc[0].second)
                            for (i in 1 until previewArc.size) {
                                path.lineTo(previewArc[i].first, previewArc[i].second)
                            }
                            drawPath(path, gray, style = Stroke(width = 2f * upp))
                        }
                        val halfSide = pointSizePx * 0.5f / pxPerWorld
                        val hasArcPreview = previewArc.isNotEmpty()
                        if (!cameraMode) pending.forEachIndexed { index, p ->
                            val pointColor = if (hasArcPreview && index >= pending.size - 2) {
                                Color(color)
                            } else {
                                gray
                            }
                            drawRect(
                                color = pointColor,
                                topLeft = Offset(p.first - halfSide, p.second - halfSide),
                                size = Size(halfSide * 2f, halfSide * 2f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorControls(controller: EditorController) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolToggle(
                    icon = { Icon(Icons.Default.Edit, contentDescription = "Draw") },
                    selected = controller.tool == Tool.DRAW,
                    onClick = { controller.chooseTool(Tool.DRAW) }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_ink),
                            contentDescription = "Ink"
                        )
                    },
                    selected = controller.tool == Tool.INK,
                    onClick = { controller.chooseTool(Tool.INK) }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_fill),
                            contentDescription = "Fill"
                        )
                    },
                    selected = controller.tool == Tool.FILL,
                    onClick = { controller.chooseTool(Tool.FILL) }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_pick),
                            contentDescription = "Pick"
                        )
                    },
                    selected = controller.tool == Tool.PICK,
                    onClick = { controller.chooseTool(Tool.PICK) }
                )
                ToolToggle(
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_eraser),
                            contentDescription = "Erase"
                        )
                    },
                    selected = controller.tool == Tool.ERASE,
                    onClick = { controller.chooseTool(Tool.ERASE) }
                )
            }
            if (controller.tool == Tool.INK) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(2, 4, 8).forEach { width ->
                        FilterChip(
                            selected = controller.inkWidthDp == width,
                            onClick = { controller.chooseInkWidth(width) },
                            label = { Text("${width}dp") }
                        )
                    }
                    listOf(
                        0 to "No mirror",
                        1 to "Mirror X",
                        2 to "Mirror Y",
                        3 to "Both"
                    ).forEach { (mirror, label) ->
                        FilterChip(
                            selected = controller.ink.mirror == mirror,
                            onClick = { controller.chooseInkMirror(mirror) },
                            label = { Text(label) }
                        )
                    }
                    TextButton(
                        onClick = { controller.clearInk() },
                        enabled = controller.ink.strokes.isNotEmpty()
                    ) { Text("Clear ink") }
                }
            }
            val hasPending = controller.pendingPoints.isNotEmpty()
            val hasSelection = controller.selectedIndex != null
            if (hasPending || hasSelection) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasPending) {
                        FilledTonalIconButton(
                            onClick = { controller.finishPolygon() },
                            enabled = controller.tool == Tool.DRAW && controller.pendingPoints.size >= 3
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = "Finish"
                            )
                        }
                        FilledTonalIconButton(onClick = { controller.cancelPending() }) {
                            Icon(
                                painterResource(R.drawable.ic_clear),
                                contentDescription = "Clear points"
                            )
                        }
                    }
                    if (hasSelection) {
                        FilledTonalIconButton(onClick = { controller.sendToBack() }) {
                            Icon(
                                painterResource(R.drawable.send_to_back),
                                contentDescription = "To back"
                            )
                        }
                        FilledTonalIconButton(onClick = { controller.sendBackward() }) {
                            Icon(
                                painterResource(R.drawable.send_backward),
                                contentDescription = "Backward"
                            )
                        }
                        FilledTonalIconButton(onClick = { controller.bringForward() }) {
                            Icon(
                                painterResource(R.drawable.bring_forward),
                                contentDescription = "Forward"
                            )
                        }
                        FilledTonalIconButton(onClick = { controller.bringToFront() }) {
                            Icon(
                                painterResource(R.drawable.bring_to_front),
                                contentDescription = "To front"
                            )
                        }
                        FilledTonalIconButton(onClick = { controller.deleteSelected() }) {
                            Icon(
                                painterResource(R.drawable.ic_delete),
                                contentDescription = "Delete"
                            )
                        }
                    }
                }
            }
        }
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
        modifier = Modifier.size(52.dp)
    ) { icon() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaletteSheet(controller: EditorController) {
    var tab by remember { mutableStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Colors",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Current color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(controller.color))
                    .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
        }
        Spacer(Modifier.height(10.dp))
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Scheme") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Palette") })
        }
        if (tab == 0) {
            Column(Modifier.padding(top = 10.dp)) {
                Text("Scheme", style = MaterialTheme.typography.titleSmall)
                LazyRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(Palettes.schemeNames) { index, name ->
                        FilterChip(
                            selected = controller.palette.scheme == index,
                            onClick = {
                                controller.choosePalette(controller.palette.copy(scheme = index))
                            },
                            label = { Text(name) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Base hue", style = MaterialTheme.typography.titleSmall)
                LazyRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(Palettes.wheelColors.toList()) { index, color ->
                        val selected = controller.palette.hue == index
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(color))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape
                                )
                                .clickable {
                                    controller.choosePalette(controller.palette.copy(hue = index))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Selected hue",
                                    tint = if (Color(color).luminance() > 0.5f) {
                                        Color.Black
                                    } else {
                                        Color.White
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FilterChip(
                    selected = controller.palette.withNeutrals,
                    onClick = {
                        controller.choosePalette(
                            controller.palette.copy(withNeutrals = !controller.palette.withNeutrals)
                        )
                    },
                    label = { Text("Include neutrals") }
                )
                Spacer(Modifier.height(12.dp))
                val colors = Palettes.shadeColors(
                    controller.palette.scheme,
                    controller.palette.hue,
                    controller.palette.withNeutrals
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Colors", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(
                        colors.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier.fillMaxWidth().height(216.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(colors, key = { it }) { color ->
                        ColorSwatch(color, selected = controller.color == color) {
                            controller.chooseColor(color)
                        }
                    }
                }
            }
        } else {
            Column(Modifier.padding(top = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Color groups", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${controller.colorFilter.count { it }} of ${Palettes.groupNames.size} groups",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            controller.applyColorFilter(List(Palettes.groupNames.size) { true })
                        }
                    ) { Text("All") }
                    TextButton(
                        onClick = {
                            controller.applyColorFilter(List(Palettes.groupNames.size) { false })
                        }
                    ) { Text("None") }
                }
                LazyRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(Palettes.groupNames) { index, name ->
                        FilterChip(
                            selected = controller.colorFilter.getOrElse(index) { false },
                            onClick = {
                                val filter = controller.colorFilter.toMutableList()
                                if (index in filter.indices) {
                                    filter[index] = !filter[index]
                                }
                                controller.applyColorFilter(filter)
                            },
                            label = { Text(name) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val filtered = Palettes.filteredGroups(controller.colorFilter)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Colors", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text(
                        filtered.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "All color groups are hidden",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(42.dp),
                        modifier = Modifier.fillMaxWidth().height(240.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it }) { color ->
                            ColorSwatch(color, selected = controller.color == color) {
                                controller.chooseColor(color)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    val swatch = Color(color)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(swatch)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = "Selected color",
                tint = if (swatch.luminance() > 0.55f) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private suspend fun writeBytes(context: Context, uri: Uri, bytes: ByteArray, successMessage: String) {
    val ok = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Cannot open output")
        }.isSuccess
    }
    Toast.makeText(
        context,
        if (ok) successMessage else "Could not write file",
        Toast.LENGTH_SHORT
    ).show()
}

private fun safeTitle(title: String, extension: String): String {
    val cleaned = title.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "drawing" }
    return "$cleaned.$extension"
}
