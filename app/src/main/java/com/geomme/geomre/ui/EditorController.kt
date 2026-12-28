package com.geomme.geomre.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.geomme.geomre.data.DrawingRepository
import com.geomme.geomre.geometry.GeoMath
import com.geomme.geomre.geometry.Palettes
import com.geomme.geomre.geometry.ShapeBuilder
import com.geomme.geomre.io.GmmCodec
import com.geomme.geomre.io.SvgExporter
import com.geomme.geomre.model.DEFAULT_BACKGROUND
import com.geomme.geomre.model.DEFAULT_COLOR
import com.geomme.geomre.model.DrawingFile
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.InkState
import com.geomme.geomre.model.InkStroke
import com.geomme.geomre.model.PalettePrefs
import com.geomme.geomre.model.ShapeType
import com.geomme.geomre.render.InkRenderer
import com.geomme.geomre.render.PngExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

enum class Tool { DRAW, INK, FILL, PICK, ERASE, SELECT }

private data class EditorSnapshot(
    val shapes: List<GeoShape>,
    val bgColor: Int,
    val selectedIndex: Int?,
    val ink: InkState
)

/**
 * State holder for the editor. Shapes and ink are stored in fine world coordinates,
 * undo/redo is snapshot based, and the camera is described by the world centre and
 * the world-space half-height at the vertical centre of the viewport.
 */
class EditorController(
    private val repository: DrawingRepository,
    val id: String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val saveMutex = Mutex()
    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private val builder = ShapeBuilder()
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
    var tool by mutableStateOf(Tool.DRAW)
        private set
    var pendingPoints by mutableStateOf<List<Pair<Float, Float>>>(emptyList())
        private set
    var previewStep by mutableStateOf(0)
        private set
    var selectedIndex by mutableStateOf<Int?>(null)
        private set
    var cameraMode by mutableStateOf(false)
        private set
    var centerX by mutableStateOf(0f)
        private set
    var centerY by mutableStateOf(0f)
        private set
    var halfHeight by mutableStateOf(100f)
        private set
    var density by mutableStateOf(1f)
        private set
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    var ink by mutableStateOf(InkState())
        private set
    var inkDraft by mutableStateOf<InkStroke?>(null)
        private set
    var inkWidthDp by mutableStateOf(4)
        private set
    private var viewWidth by mutableStateOf(0)
    private var viewHeight by mutableStateOf(0)
    private var arcDragging = false
    private var arcDownX = 0f
    private var arcDownY = 0f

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
            ink = file.ink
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

    fun onViewportChanged(width: Int, height: Int, newDensity: Float = density) {
        viewWidth = width
        viewHeight = height
        density = if (newDensity > 0f) newDensity else 1f
        if (needsInitialFit && width > 0 && height > 0) {
            needsInitialFit = false
            fitTo()
        }
    }

    fun fitTo() {
        val bounds = GeoMath.union(GeoMath.bounds(shapes), InkRenderer.bounds(ink))
        if (bounds == null) {
            centerX = 0f; centerY = 0f; halfHeight = 100f
        } else {
            val aspect = if (viewWidth > 0 && viewHeight > 0) viewWidth.toFloat() / viewHeight else 1.4f
            val fit = GeoMath.fitCamera(bounds, aspect)
            centerX = fit.first; centerY = fit.second; halfHeight = fit.third
        }
        scheduleSave()
    }

    /** Grid spacing in fine world units. */
    fun gridSpacing(): Float {
        if (viewHeight <= 0) return 1f
        val dpHeight = viewHeight / density
        if (dpHeight <= 0f) return 1f
        val j = halfHeight * 192f / dpHeight
        if (j <= 0f) return 1f
        return 2f.pow(floor(log2(j)))
    }

    fun chooseTool(newTool: Tool) {
        if (newTool == Tool.SELECT) return
        if (tool == newTool) {
            if (newTool == Tool.DRAW) return
            tool = Tool.DRAW
        } else {
            tool = newTool
        }
        cancelInkStroke()
        selectedIndex = null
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

    fun chooseInkWidth(widthDp: Int) {
        inkWidthDp = widthDp.coerceIn(1, 24)
    }

    fun chooseInkMirror(mirror: Int) {
        val next = mirror.coerceIn(0, 3)
        if (next == ink.mirror) return
        ink = ink.copy(mirror = next)
        scheduleSave()
    }

    /** Current brush width expressed in world units for the active zoom level. */
    fun currentInkThickness(): Float {
        if (viewWidth <= 0 || viewHeight <= 0) return 5f
        val upp = 2f * halfHeight / viewHeight
        return (inkWidthDp * density * upp).coerceIn(0.1f, 10000f)
    }

    fun beginInkStroke(x: Float, y: Float) {
        if (cameraMode || tool != Tool.INK) return
        val (wx, wy) = snapWorld(x, y)
        if (abs(wx) >= MAX_WORLD || abs(wy) >= MAX_WORLD) return
        inkDraft = InkStroke(
            points = listOf(wx, wy),
            color = color,
            thickness = currentInkThickness()
        )
    }

    fun appendInkStroke(x: Float, y: Float) {
        val draft = inkDraft ?: return
        if (cameraMode || tool != Tool.INK) return
        val (wx, wy) = screenToWorld(x, y)
        if (abs(wx) >= MAX_WORLD || abs(wy) >= MAX_WORLD) return
        val lastX = draft.points[draft.points.size - 2]
        val lastY = draft.points[draft.points.size - 1]
        val minStep = max(draft.thickness * 0.35f, 0.0005f)
        if (hypot(wx - lastX, wy - lastY) < minStep) return
        inkDraft = draft.copy(points = draft.points + wx + wy)
    }

    fun endInkStroke() {
        val draft = inkDraft ?: return
        inkDraft = null
        if (draft.points.size < 4) return
        pushUndo()
        ink = ink.copy(strokes = ink.strokes + draft)
        scheduleSave()
    }

    fun cancelInkStroke() {
        inkDraft = null
    }

    fun clearInk() {
        if (ink.strokes.isEmpty() && inkDraft == null) return
        inkDraft = null
        pushUndo()
        ink = ink.copy(strokes = emptyList())
        scheduleSave()
    }

    fun cancelPending() {
        builder.clear()
        syncBuilder()
    }

    fun previewArcOutline(): List<Pair<Float, Float>> =
        if (tool == Tool.DRAW && previewStep != 0) builder.previewArcOutline() else emptyList()

    fun finishPolygon() {
        if (builder.points.size >= 3) {
            val shape = GeoShape(
                points = flatten(builder.points),
                segmentFlag = 0,
                color = color,
                shapeType = ShapeType.POLYGON,
                vertexFormat = 0
            )
            builder.clear()
            syncBuilder()
            addShape(shape)
        }
    }

    fun onLongPressScreen(x: Float, y: Float) {
        if (cameraMode) return
        cancelInkStroke()
        if (tool == Tool.SELECT) {
            selectedIndex = null
            tool = Tool.DRAW
            return
        }
        val (wx, wy) = screenToWorld(x, y)
        val hit = findShapeAt(wx, wy)
        if (hit != null) {
            tool = Tool.SELECT
            selectedIndex = hit
        } else {
            cameraMode = true
            selectedIndex = null
        }
    }

    fun onTapScreen(x: Float, y: Float) {
        if (cameraMode) {
            exitCameraMode()
            return
        }
        val (wx, wy) = screenToWorld(x, y)
        when (tool) {
            Tool.DRAW -> {
                val spacing = gridSpacing()
                val sx = round(wx / spacing) * spacing
                val sy = round(wy / spacing) * spacing
                if (abs(sx) >= MAX_WORLD || abs(sy) >= MAX_WORLD) return
                builder.addPoint(sx, sy)
                val closed = builder.closed
                if (closed) {
                    val shape = builder.buildShape(color)
                    builder.clear()
                    syncBuilder()
                    if (shape != null) addShape(shape)
                } else {
                    syncBuilder()
                }
            }
            Tool.INK -> Unit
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
                val inkHit = if (hit == null) findInkAt(wx, wy) else null
                chooseColor(
                    when {
                        hit != null -> shapes[hit].color
                        inkHit != null -> ink.strokes[inkHit].color
                        else -> bgColor
                    }
                )
            }
            Tool.ERASE -> {
                val hit = findShapeAt(wx, wy)
                if (hit != null) {
                    pushUndo()
                    shapes = shapes.toMutableList().also { it.removeAt(hit) }
                    selectedIndex = null
                    scheduleSave()
                } else {
                    val inkHit = findInkAt(wx, wy)
                    if (inkHit != null) {
                        pushUndo()
                        ink = ink.copy(
                            strokes = ink.strokes.toMutableList().also { it.removeAt(inkHit) }
                        )
                        scheduleSave()
                    }
                }
            }
            Tool.SELECT -> {
                val hit = findShapeAt(wx, wy)
                if (hit == null) {
                    selectedIndex = null
                    tool = Tool.DRAW
                } else {
                    selectedIndex = hit
                }
            }
        }
    }

    /**
     * Starts an arc drag when there are exactly two pending points and the touch is within
     * 24dp of either endpoint. Returns true when the gesture was captured.
     */
    fun onArcDragStart(x: Float, y: Float): Boolean {
        if (cameraMode || tool != Tool.DRAW || builder.points.size != 2) return false
        val (wx, wy) = screenToWorld(x, y)
        val upp = 2f * halfHeight / max(1, viewHeight)
        val tolerance = 24f * density * upp
        val a = builder.points[0]
        val b = builder.points[1]
        val hit = hypot(wx - a.first, wy - a.second) <= tolerance ||
            hypot(wx - b.first, wy - b.second) <= tolerance
        if (!hit) return false
        arcDragging = true
        arcDownX = x
        arcDownY = y
        builder.setArcStep(0)
        syncBuilder()
        return true
    }

    fun onArcDragMove(x: Float, y: Float) {
        if (!arcDragging || builder.points.size != 2) return
        val a = worldToScreen(builder.points[0].first, builder.points[0].second)
        val b = worldToScreen(builder.points[1].first, builder.points[1].second)
        val chordX = b.x - a.x
        val chordY = b.y - a.y
        val len = hypot(chordX, chordY)
        if (len < 0.001f) return
        val cross = chordX * (y - arcDownY) - chordY * (x - arcDownX)
        val perpendicular = cross / len
        val threshold = 48f * density
        val target = (-(perpendicular / threshold)).toInt().coerceIn(-2, 2)
        if (target != builder.arcStep) {
            builder.setArcStep(target)
            syncBuilder()
        }
    }

    /** Finishes an arc drag. Returns true when an arc shape was created. */
    fun onArcDragEnd(): Boolean {
        if (!arcDragging) return false
        arcDragging = false
        val step = builder.arcStep
        if (step == 0) {
            builder.setArcStep(0)
            syncBuilder()
            return false
        }
        val shape = builder.buildArcShape(color)
        builder.clear()
        syncBuilder()
        if (shape != null) addShape(shape)
        return shape != null
    }

    private fun addShape(shape: GeoShape) {
        pushUndo()
        shapes = shapes + shape
        selectedIndex = null
        scheduleSave()
    }

    private fun syncBuilder() {
        pendingPoints = builder.points
        previewStep = builder.arcStep
    }

    private fun screenToWorld(x: Float, y: Float): Pair<Float, Float> {
        val upp = 2f * halfHeight / max(1, viewHeight)
        val wx = centerX + (x - viewWidth / 2f) * upp
        val wy = centerY - (y - viewHeight / 2f) * upp
        return wx to wy
    }

    private fun worldToScreen(wx: Float, wy: Float): Offset {
        val upp = 2f * halfHeight / max(1, viewHeight)
        val sx = (wx - centerX) / upp + viewWidth / 2f
        val sy = (centerY - wy) / upp + viewHeight / 2f
        return Offset(sx, sy)
    }

    private fun findShapeAt(wx: Float, wy: Float): Int? {
        for (i in shapes.indices.reversed()) {
            if (GeoMath.shapeContains(shapes[i], wx, wy)) return i
        }
        return null
    }

    private fun findInkAt(wx: Float, wy: Float): Int? {
        val upp = 2f * halfHeight / max(1, viewHeight)
        val tolerance = 12f * density * upp
        return InkRenderer.hitTest(ink, wx, wy, tolerance)
    }

    fun onTransform(centroid: Offset, pan: Offset, zoom: Float) {
        if (arcDragging) return
        if (viewWidth <= 0 || viewHeight <= 0) return
        val aspect = viewWidth.toFloat() / viewHeight
        val oldHalf = halfHeight
        val oldUpp = 2f * oldHalf / viewHeight
        val worldX = centerX + (centroid.x - viewWidth / 2f) * oldUpp
        val worldY = centerY - (centroid.y - viewHeight / 2f) * oldUpp
        val maxHalf = min(MAX_WORLD / aspect.coerceAtLeast(0.001f), MAX_WORLD)
        val newHalf = (oldHalf / if (zoom > 0.0001f) zoom else 1f).coerceIn(MIN_HALF_HEIGHT, maxHalf)
        val newUpp = 2f * newHalf / viewHeight
        var cx = worldX - (centroid.x - viewWidth / 2f) * newUpp - pan.x * newUpp
        var cy = worldY + (centroid.y - viewHeight / 2f) * newUpp + pan.y * newUpp
        val halfW = newHalf * aspect
        cx = if (halfW < MAX_WORLD) cx.coerceIn(-MAX_WORLD + halfW, MAX_WORLD - halfW) else 0f
        cy = if (newHalf < MAX_WORLD) cy.coerceIn(-MAX_WORLD + newHalf, MAX_WORLD - newHalf) else 0f
        centerX = cx
        centerY = cy
        halfHeight = newHalf
    }

    fun exitCameraMode() {
        cameraMode = false
    }

    private fun flatten(points: List<Pair<Float, Float>>): List<Float> {
        val result = ArrayList<Float>(points.size * 2)
        points.forEach { result.add(it.first); result.add(it.second) }
        return result
    }

    private fun snapWorld(x: Float, y: Float): Pair<Float, Float> {
        val (wx, wy) = screenToWorld(x, y)
        val spacing = gridSpacing()
        return round(wx / spacing) * spacing to round(wy / spacing) * spacing
    }

    private fun pushUndo() {
        undoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndex, ink))
        while (undoStack.size > 100) undoStack.removeFirst()
        redoStack.clear()
        updateUndoFlags()
    }

    fun undo() {
        val snapshot = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndex, ink))
        applySnapshot(snapshot)
        updateUndoFlags()
        scheduleSave()
    }

    fun redo() {
        val snapshot = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndex, ink))
        applySnapshot(snapshot)
        updateUndoFlags()
        scheduleSave()
    }

    private fun applySnapshot(snapshot: EditorSnapshot) {
        shapes = snapshot.shapes
        bgColor = snapshot.bgColor
        selectedIndex = snapshot.selectedIndex?.takeIf { it in shapes.indices }
        ink = snapshot.ink
        inkDraft = null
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
        version = 3,
        ink = ink
    )

    fun gmmBytes(): ByteArray = GmmCodec.encode(currentFile()).toByteArray(Charsets.UTF_8)
    fun svgBytes(): ByteArray = SvgExporter.export(shapes, bgColor, ink).toByteArray(Charsets.UTF_8)
    fun pngBytes(): ByteArray? = PngExporter.bytes(shapes, bgColor, ink)

    /** Renders the current viewport at 2x for the camera capture. */
    fun viewportPngBytes(): ByteArray? {
        if (viewWidth <= 0 || viewHeight <= 0) return null
        return PngExporter.viewportBytes(
            shapes = shapes,
            bgColor = bgColor,
            width = viewWidth * 2,
            height = viewHeight * 2,
            centerX = centerX,
            centerY = centerY,
            halfHeight = halfHeight,
            ink = ink
        )
    }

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

    private companion object {
        const val MAX_WORLD = 100_000f
        const val MIN_HALF_HEIGHT = 1f
    }
}
