package com.geomme.geomre.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.geomme.geomre.data.DrawingRepository
import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.geometry.Palettes
import com.geomme.geomre.io.GmmCodec
import com.geomme.geomre.io.SvgExporter
import com.geomme.geomre.model.DEFAULT_BACKGROUND
import com.geomme.geomre.model.DEFAULT_COLOR
import com.geomme.geomre.model.DrawingFile
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.PalettePrefs
import com.geomme.geomre.model.SegmentFlag
import com.geomme.geomre.model.ShapeType
import com.geomme.geomre.render.PngExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.max

enum class Tool { POLYGON, CIRCLE, ARC, FILL, PICK, ERASE, SELECT }

private data class EditorSnapshot(
    val shapes: List<GeoShape>,
    val bgColor: Int,
    val selectedIndex: Int?
)

/**
 * State holder for the editor. It mirrors Geomme's model closely:
 * shapes are stored as user-space points, undo/redo is snapshot based, and the camera
 * works in fine world units (halfHeight at the vertical centre of the viewport).
 */
class EditorController(
    private val repository: DrawingRepository,
    val id: String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val saveMutex = Mutex()
    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private var needsInitialFit = false

    var loaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var title by mutableStateOf("Untitled")
        private set
    var shapes by mutableStateOf<List<GeoShape>>(emptyList())
        private set
    var bgColor by mutableStateOf(DEFAULT_BACKGROUND)
        private set
    var color by mutableStateOf(DEFAULT_COLOR)
        private set
    var palette by mutableStateOf(PalettePrefs())
        private set
    var colorFilter by mutableStateOf(Palettes.defaultColorFilter.toList())
        private set
    var tool by mutableStateOf(Tool.POLYGON)
        private set
    var arcFlag by mutableStateOf(SegmentFlag.QUARTER_CLOCKWISE)
        private set
    var pendingPoints by mutableStateOf<List<Pair<Float, Float>>>(emptyList())
        private set
    var selectedIndex by mutableStateOf<Int?>(null)
        private set
    var centerX by mutableStateOf(0f)
        private set
    var centerY by mutableStateOf(0f)
        private set
    var halfHeight by mutableStateOf(100f)
        private set
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    private var viewWidth = 0
    private var viewHeight = 0

    init {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val meta = repository.list().firstOrNull { it.id == id }
                meta to repository.load(id)
            }
            val meta = result.first
            val file = result.second
            if (file == null) {
                error = "Drawing not found"
                loaded = true
                return@launch
            }
            title = meta?.title ?: "Untitled"
            shapes = file.shapes.filter { !it.deleted }
            bgColor = file.bgColor
            color = file.color
            palette = file.palette
            colorFilter = file.colorFilter
            centerX = file.center.getOrNull(0) ?: 0f
            centerY = file.center.getOrNull(1) ?: 0f
            halfHeight = if (file.zoom > 0f) file.zoom else 100f
            needsInitialFit = file.zoom <= 0f
            loaded = true
        }
    }

    fun onViewportChanged(width: Int, height: Int) {
        viewWidth = width
        viewHeight = height
        if (needsInitialFit && width > 0 && height > 0) {
            needsInitialFit = false
            fitTo()
        }
    }

    fun fitTo() {
        val bounds = GeoMath.bounds(shapes)
        if (bounds == null) {
            centerX = 0f; centerY = 0f; halfHeight = 100f
        } else {
            val aspect = if (viewWidth > 0 && viewHeight > 0) viewWidth.toFloat() / viewHeight else 1.4f
            val fit = GeoMath.fitCamera(bounds, aspect)
            centerX = fit.first; centerY = fit.second; halfHeight = fit.third
        }
        scheduleSave()
    }

    fun chooseTool(newTool: Tool) {
        if (tool == newTool) return
        tool = newTool
        pendingPoints = emptyList()
        if (newTool != Tool.SELECT) selectedIndex = null
    }

    fun chooseArcFlag(flag: Int) {
        arcFlag = flag
        pendingPoints = emptyList()
    }

    fun chooseColor(newColor: Int) {
        color = newColor
        scheduleSave()
    }

    fun choosePalette(prefs: PalettePrefs) {
        palette = prefs
        scheduleSave()
    }

    fun applyColorFilter(filter: List<Boolean>) {
        colorFilter = filter
        scheduleSave()
    }

    fun cancelPending() {
        pendingPoints = emptyList()
    }

    fun finishPolygon() {
        if (pendingPoints.size >= 3) addShape(
            GeoShape(
                points = flatten(pendingPoints),
                segmentFlag = 0,
                color = color,
                shapeType = ShapeType.POLYGON,
                vertexFormat = 0
            )
        )
        pendingPoints = emptyList()
    }

    fun onLongPressScreen(x: Float, y: Float) {
        val (wx, wy) = screenToWorld(x, y)
        val hit = findShapeAt(wx, wy)
        if (hit != null) {
            tool = Tool.SELECT
            pendingPoints = emptyList()
            selectedIndex = hit
        }
    }

    fun onTapScreen(x: Float, y: Float) {
        val (wx, wy) = screenToWorld(x, y)
        val worldPerPixel = 2f * halfHeight / max(1, viewHeight)
        val tolerance = 14f * worldPerPixel
        val p = wx to wy
        when (tool) {
            Tool.POLYGON -> {
                if (pendingPoints.isEmpty()) {
                    pendingPoints = listOf(p)
                } else if (pendingPoints.size >= 3 &&
                    hypot(p.first - pendingPoints.first().first, p.second - pendingPoints.first().second) <= tolerance
                ) {
                    finishPolygon()
                } else if (hypot(p.first - pendingPoints.last().first, p.second - pendingPoints.last().second) <= tolerance) {
                    // Ignore duplicate taps on the last vertex.
                } else if (pendingPoints.size >= 2 && hypot(
                        p.first - pendingPoints[pendingPoints.size - 2].first,
                        p.second - pendingPoints[pendingPoints.size - 2].second
                    ) <= tolerance
                ) {
                    // Tapping the previous vertex removes the last vertex (old last-point behaviour).
                    pendingPoints = pendingPoints.dropLast(1)
                } else {
                    pendingPoints = pendingPoints + p
                }
            }
            Tool.CIRCLE -> {
                if (pendingPoints.isEmpty()) {
                    pendingPoints = listOf(p)
                } else {
                    val c = pendingPoints[0]
                    val r = hypot(p.first - c.first, p.second - c.second)
                    if (r > tolerance) {
                        addShape(
                            GeoShape(
                                points = listOf(c.first, c.second, p.first, p.second),
                                segmentFlag = 0,
                                color = color,
                                shapeType = ShapeType.CIRCLE,
                                vertexFormat = 1
                            )
                        )
                        pendingPoints = emptyList()
                    }
                }
            }
            Tool.ARC -> {
                if (pendingPoints.isEmpty()) {
                    pendingPoints = listOf(p)
                } else {
                    val a = pendingPoints[0]
                    if (hypot(p.first - a.first, p.second - a.second) > tolerance) {
                        addShape(
                            GeoShape(
                                points = listOf(a.first, a.second, p.first, p.second),
                                segmentFlag = arcFlag,
                                color = color,
                                shapeType = ShapeType.ARC,
                                vertexFormat = 1
                            )
                        )
                        pendingPoints = emptyList()
                    }
                }
            }
            Tool.FILL -> {
                val hit = findShapeAt(wx, wy)
                if (hit != null) {
                    if (shapes[hit].color != color) {
                        pushUndo()
                        shapes = shapes.toMutableList().also { it[hit] = it[hit].copy(color = color) }
                        scheduleSave()
                    }
                } else if (bgColor != color) {
                    pushUndo()
                    bgColor = color
                    scheduleSave()
                }
            }
            Tool.PICK -> {
                val hit = findShapeAt(wx, wy)
                chooseColor(if (hit != null) shapes[hit].color else bgColor)
            }
            Tool.ERASE -> {
                val hit = findShapeAt(wx, wy)
                if (hit != null) {
                    pushUndo()
                    shapes = shapes.toMutableList().also { it.removeAt(hit) }
                    selectedIndex = null
                    scheduleSave()
                }
            }
            Tool.SELECT -> {
                selectedIndex = findShapeAt(wx, wy)
            }
        }
    }

    private fun addShape(shape: GeoShape) {
        pushUndo()
        shapes = shapes + shape
        selectedIndex = null
        scheduleSave()
    }

    private fun screenToWorld(x: Float, y: Float): Pair<Float, Float> {
        val upp = 2f * halfHeight / max(1, viewHeight)
        val wx = centerX + (x - viewWidth / 2f) * upp
        val wy = centerY - (y - viewHeight / 2f) * upp
        return wx to wy
    }

    private fun findShapeAt(wx: Float, wy: Float): Int? {
        for (i in shapes.indices.reversed()) {
            if (GeoMath.shapeContains(shapes[i], wx, wy)) return i
        }
        return null
    }

    fun onTransform(centroid: Offset, pan: Offset, zoom: Float) {
        if (viewWidth <= 0 || viewHeight <= 0) return
        val oldHalf = halfHeight
        val oldUpp = 2f * oldHalf / viewHeight
        val worldX = centerX + (centroid.x - viewWidth / 2f) * oldUpp
        val worldY = centerY - (centroid.y - viewHeight / 2f) * oldUpp
        val newHalf = (oldHalf / if (zoom > 0.0001f) zoom else 1f).coerceIn(0.05f, 1_000_000f)
        val newUpp = 2f * newHalf / viewHeight
        centerX = worldX - (centroid.x - viewWidth / 2f) * newUpp - pan.x * newUpp
        centerY = worldY + (centroid.y - viewHeight / 2f) * newUpp + pan.y * newUpp
        halfHeight = newHalf
    }

    private fun flatten(points: List<Pair<Float, Float>>): List<Float> {
        val result = ArrayList<Float>(points.size * 2)
        points.forEach { result.add(it.first); result.add(it.second) }
        return result
    }

    private fun pushUndo() {
        undoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndex))
        while (undoStack.size > 100) undoStack.removeFirst()
        redoStack.clear()
        updateUndoFlags()
    }

    fun undo() {
        if (pendingPoints.isNotEmpty()) {
            pendingPoints = emptyList()
            return
        }
        val snapshot = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndex))
        applySnapshot(snapshot)
        updateUndoFlags()
        scheduleSave()
    }

    fun redo() {
        val snapshot = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndex))
        applySnapshot(snapshot)
        updateUndoFlags()
        scheduleSave()
    }

    private fun applySnapshot(snapshot: EditorSnapshot) {
        shapes = snapshot.shapes
        bgColor = snapshot.bgColor
        selectedIndex = snapshot.selectedIndex?.takeIf { it in shapes.indices }
        pendingPoints = emptyList()
    }

    private fun updateUndoFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    fun moveSelectedTo(newIndex: Int) {
        val from = selectedIndex ?: return
        val to = newIndex.coerceIn(0, shapes.size - 1)
        if (from == to) return
        pushUndo()
        val list = shapes.toMutableList()
        val shape = list.removeAt(from)
        list.add(to, shape)
        shapes = list
        selectedIndex = to
        scheduleSave()
    }

    fun sendToBack() { moveSelectedTo(0) }
    fun sendBackward() { val i = selectedIndex ?: return; moveSelectedTo(i - 1) }
    fun bringForward() { val i = selectedIndex ?: return; moveSelectedTo(i + 1) }
    fun bringToFront() { moveSelectedTo(shapes.size - 1) }

    fun deleteSelected() {
        val i = selectedIndex ?: return
        pushUndo()
        shapes = shapes.toMutableList().also { it.removeAt(i) }
        selectedIndex = null
        scheduleSave()
    }

    fun renameTitle(newTitle: String) {
        val cleaned = newTitle.trim().ifBlank { "Untitled" }
        title = cleaned
        scope.launch { withContext(Dispatchers.IO) { repository.rename(id, cleaned) } }
    }

    fun currentFile(): DrawingFile = DrawingFile(
        shapes = shapes,
        bgColor = bgColor,
        color = color,
        palette = palette,
        colorFilter = colorFilter,
        center = listOf(centerX, centerY),
        zoom = halfHeight,
        maxZoom = 100000f,
        scale = 1f,
        surfaceChanged = true,
        version = 2
    )

    fun gmmBytes(): ByteArray = GmmCodec.encode(currentFile()).toByteArray(Charsets.UTF_8)
    fun svgBytes(): ByteArray = SvgExporter.export(shapes, bgColor).toByteArray(Charsets.UTF_8)
    fun pngBytes(): ByteArray? =
        if (shapes.isEmpty()) PngExporter.bytes(emptyList(), bgColor) else PngExporter.bytes(shapes, bgColor)

    fun saveNow() {
        val file = currentFile()
        scope.launch {
            saveMutex.withLock {
                withContext(Dispatchers.IO) { runCatching { repository.save(id, file) } }
            }
        }
    }

    private fun scheduleSave() {
        val file = currentFile()
        scope.launch {
            saveMutex.withLock {
                withContext(Dispatchers.IO) { runCatching { repository.save(id, file) } }
            }
        }
    }

    fun close() {
        val file = currentFile()
        scope.launch {
            saveMutex.withLock {
                withContext(Dispatchers.IO) { runCatching { repository.save(id, file) } }
            }
            scope.cancel()
        }
    }
}
