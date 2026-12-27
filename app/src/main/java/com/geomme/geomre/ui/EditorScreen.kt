package com.geomme.geomre.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.geomme.geomre.data.DrawingRepository
import com.geomme.geomre.geometry.Palettes
import com.geomme.geomre.model.PalettePrefs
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
    BackHandler(onBack = onBack)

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
                    IconButton(onClick = { controller.undo() }, enabled = controller.canUndo) {
                        Icon(Icons.Default.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { controller.redo() }, enabled = controller.canRedo) {
                        Icon(Icons.Default.Redo, contentDescription = "Redo")
                    }
                    TextButton(onClick = { showPalette = true }) { Text("Colors") }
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
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            DrawingCanvas(controller, Modifier.weight(1f).fillMaxWidth())
            EditorControls(controller)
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
    val density = LocalDensity.current.density

    Box(
        modifier = modifier
            .background(Color(bgColor))
            .onSizeChanged { controller.onViewportChanged(it.width, it.height, density) }
            .pointerInput(controller.id) {
                detectTapGestures(
                    onTap = { controller.onTapScreen(it.x, it.y) },
                    onLongPress = { controller.onLongPressScreen(it.x, it.y) }
                )
            }
            .pointerInput(controller.id) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    controller.onTransform(centroid, pan, zoom)
                }
            }
            .pointerInput(controller.id) {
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
                        if (gridSpacingWorld > 0f) {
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
                        selectedIndex?.let { index ->
                            shapes.getOrNull(index)?.let { shape ->
                                drawPath(
                                    ShapeRenderer.composePath(shape),
                                    Color(0xFF1E88E5),
                                    style = Stroke(width = 2f * upp)
                                )
                            }
                        }
                        if (pending.size > 1) {
                            val path = Path()
                            path.moveTo(pending[0].first, pending[0].second)
                            for (i in 1 until pending.size) {
                                path.lineTo(pending[i].first, pending[i].second)
                            }
                            drawPath(path, gray, style = Stroke(width = 2f * upp))
                        }
                        if (previewArc.size > 1) {
                            val path = Path()
                            path.moveTo(previewArc[0].first, previewArc[0].second)
                            for (i in 1 until previewArc.size) {
                                path.lineTo(previewArc[i].first, previewArc[i].second)
                            }
                            drawPath(path, gray, style = Stroke(width = 2f * upp))
                        }
                        val halfSide = pointSizePx * 0.5f / pxPerWorld
                        val hasArcPreview = previewArc.isNotEmpty()
                        pending.forEachIndexed { index, p ->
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(Tool.DRAW, Tool.FILL, Tool.PICK, Tool.ERASE).forEach { t ->
                FilterChip(
                    selected = controller.tool == t,
                    onClick = { controller.chooseTool(t) },
                    label = { Text(toolLabel(t)) }
                )
            }
        }
        val hasPending = controller.pendingPoints.isNotEmpty()
        val hasSelection = controller.selectedIndex != null
        if (hasPending || hasSelection) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (hasPending) {
                    TextButton(
                        onClick = { controller.finishPolygon() },
                        enabled = controller.tool == Tool.DRAW && controller.pendingPoints.size >= 3
                    ) { Text("Finish") }
                    TextButton(onClick = { controller.cancelPending() }) { Text("Clear points") }
                }
                if (hasSelection) {
                    TextButton(onClick = { controller.sendToBack() }) { Text("To back") }
                    TextButton(onClick = { controller.sendBackward() }) { Text("Backward") }
                    TextButton(onClick = { controller.bringForward() }) { Text("Forward") }
                    TextButton(onClick = { controller.bringToFront() }) { Text("To front") }
                    TextButton(onClick = { controller.deleteSelected() }) { Text("Delete") }
                }
            }
        }
    }
}

private fun toolLabel(tool: Tool): String = when (tool) {
    Tool.DRAW -> "Draw"
    Tool.FILL -> "Fill"
    Tool.PICK -> "Pick"
    Tool.ERASE -> "Erase"
    Tool.SELECT -> "Select"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaletteSheet(controller: EditorController) {
    var tab by remember { mutableStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
    ) {
        Text("Colours", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Scheme") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Palette") })
        }
        if (tab == 0) {
            LazyRow(
                modifier = Modifier.padding(top = 8.dp),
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
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Base hue", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(Palettes.wheelColors.toList()) { index, color ->
                        val selected = controller.palette.hue == index
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(color))
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable {
                                    controller.choosePalette(controller.palette.copy(hue = index))
                                }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            FilterChip(
                selected = controller.palette.withNeutrals,
                onClick = {
                    controller.choosePalette(
                        controller.palette.copy(withNeutrals = !controller.palette.withNeutrals)
                    )
                },
                label = { Text("Include neutrals") }
            )
            Spacer(Modifier.height(8.dp))
            val colors = Palettes.shades(
                controller.palette.scheme,
                controller.palette.hue,
                controller.palette.withNeutrals
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.fillMaxWidth().height(220.dp)
            ) {
                items(colors) { color ->
                    ColorSwatch(color, selected = controller.color == color) {
                        controller.chooseColor(color)
                    }
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            Text("Show or hide colour groups", style = MaterialTheme.typography.labelLarge)
            LazyRow(
                modifier = Modifier.padding(top = 6.dp),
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
            Spacer(Modifier.height(8.dp))
            val filtered = Palettes.groups.flatMapIndexed { index, colors ->
                if (controller.colorFilter.getOrElse(index) { false }) colors.toList() else emptyList()
            }
            if (filtered.isEmpty()) {
                Text("All colour groups are hidden")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    modifier = Modifier.fillMaxWidth().height(240.dp)
                ) {
                    items(filtered) { color ->
                        ColorSwatch(color, selected = controller.color == color) {
                            controller.chooseColor(color)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(3.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(color))
            .then(
                if (selected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(4.dp))
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
    )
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
