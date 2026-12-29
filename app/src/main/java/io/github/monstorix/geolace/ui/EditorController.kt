package io.github.monstorix.geolace.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.geometry.GeoMath
import io.github.monstorix.geolace.geometry.InkRules
import io.github.monstorix.geolace.geometry.Palettes
import io.github.monstorix.geolace.geometry.ShapeBuilder
import io.github.monstorix.geolace.geometry.StrokeMath
import io.github.monstorix.geolace.io.GmmCodec
import io.github.monstorix.geolace.io.SvgExporter
import io.github.monstorix.geolace.model.DEFAULT_BACKGROUND
import io.github.monstorix.geolace.model.DEFAULT_COLOR
import io.github.monstorix.geolace.model.DEFAULT_INK_GRID
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.PalettePrefs
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.render.PngExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

enum class Tool { DRAW, INK, FILL, PICK, ERASE, SELECT }

private data class EditorSnapshot(
    val shapes: List<GeoShape>,
    val bgColor: Int,
    val selectedIndex: Int?
)

/**
 * State holder for the editor.
 *
 * Filled shapes (polygon/circle/arc) and point-defined strokes are entries in the same
 * [shapes] list, share the same world coordinate system and participate in the same
 * undo, pick, erase, reorder and export flow. The grid is an adaptive multiple of the
 * 15-unit world lattice used by both point tools.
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
    var title by mutableStateOf(repository.context.getString(R.string.untitled))
        private set
    var shapes by mutableStateOf<List<GeoShape>>(emptyList())
        private set
    var bgColor by mutableStateOf(DEFAULT_BACKGROUND)
        private set
    var color by mutableStateOf(DEFAULT_COLOR)
        private set
    var recentColors by mutableStateOf<List<Int>>(emptyList())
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
    var inkType by mutableStateOf(InkSegmentType.LINE)
        private set
    var inkPending by mutableStateOf<List<InkPoint>>(emptyList())
        private set
    var inkStyle by mutableStateOf(InkStyle())
        private set
    var geometryMirrorStyle by mutableStateOf(0)
        private set
    /** Shared by the geometry and point-stroke tools: closed shapes are filled or outlined. */
    var fillClosedShapes by mutableStateOf(true)
        private set
    private var viewWidth by mutableStateOf(0)
    private var viewHeight by mutableStateOf(0)
    private var arcDragging = false
    private var arcDownX = 0f
    private var arcDownY = 0f
    private var dragShapeIndex: Int? = null
    private var dragLastWorldX = 0f
    private var dragLastWorldY = 0f
    private var dragUndoSaved = false

    init {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val meta = repository.list().firstOrNull { it.id == id }
                meta to repository.load(id)
            }
            val meta = result.first
            val file = result.second
            if (file == null) {
                error = repository.context.getString(R.string.error_drawing_not_found)
                loaded = true
                return@launch
            }
            title = meta?.title ?: repository.context.getString(R.string.untitled)
            shapes = file.shapes.filter { !it.deleted }
            bgColor = file.bgColor
            color = file.color
            recentColors = listOf(file.color)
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
        val bounds = GeoMath.bounds(shapes)
        val aspect = if (viewWidth > 0 && viewHeight > 0) viewWidth.toFloat() / viewHeight else 1.4f
        if (bounds == null) {
            centerX = 0f
            centerY = 0f
            halfHeight = 100f
        } else {
            val fit = GeoMath.fitCamera(bounds, aspect)
            centerX = fit.first
            centerY = fit.second
            halfHeight = fit.third
        }
        scheduleSave()
    }

    /** Shared world lattice spacing: a power-of-two multiple of 15 world units. */
    fun gridSpacing(): Float {
        if (viewHeight <= 0) return DEFAULT_INK_GRID
        val dpHeight = viewHeight / density
        if (dpHeight <= 0f) return DEFAULT_INK_GRID
        val target = halfHeight * 192f / dpHeight
        if (!target.isFinite() || target <= 0f) return DEFAULT_INK_GRID
        var spacing = DEFAULT_INK_GRID
        while (spacing * 2f <= target) spacing *= 2f
        while (spacing > target && spacing > MIN_GRID_SPACING) spacing /= 2f
        return spacing
    }

    /** True while the viewport is pinned at the finest allowed magnification. */
    val maxZoomReached: Boolean
        get() = halfHeight <= MIN_HALF_HEIGHT + 0.0001f

    fun chooseTool(newTool: Tool) {
        if (newTool == Tool.SELECT) return
        tool = if (tool == newTool && newTool != Tool.DRAW) Tool.DRAW else newTool
        cancelPending()
        selectedIndex = null
    }

    fun chooseColor(newColor: Int) {
        color = newColor
        recentColors = (listOf(newColor) + recentColors.filter { it != newColor }).take(8)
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

    fun activeInkStyle(): InkStyle = inkStyle.copy(color = color, fill = fillClosedShapes)

    fun chooseClosedFill(filled: Boolean) {
        fillClosedShapes = filled
    }

    fun chooseInkType(type: InkSegmentType) {
        if (inkType == type) return
        inkType = type
        inkPending = emptyList()
    }

    fun chooseInkThickness(thickness: Float) {
        inkStyle = inkStyle.copy(thickness = InkRules.clampThickness(thickness))
    }

    /** Largest width the current viewport exposes in the width picker. */
    fun thicknessLimit(): Float = InkRules.thicknessLimit(halfHeight)

    /** Width in actual screen pixels at the current zoom. */
    fun thicknessPixels(thickness: Float): Float =
        if (viewHeight > 0 && halfHeight > 0f) {
            thickness * viewHeight / (2f * halfHeight)
        } else 0f

    fun stepInkThickness(delta: Int) {
        val limit = InkRules.MAX_INK_THICKNESS.roundToInt()
        val current = inkStyle.thickness.roundToInt().coerceIn(1, limit)
        val stepCeiling = if (delta > 0) inkStyle.thickness + delta else inkStyle.thickness
        val ceiling = maxOf(thicknessLimit(), stepCeiling).roundToInt().coerceIn(1, limit)
        chooseInkThickness((current + delta).coerceIn(1, ceiling).toFloat())
    }

    fun chooseInkMirror(mirrorStyle: Int) {
        inkStyle = inkStyle.copy(mirrorStyle = mirrorStyle.coerceIn(0, 3))
    }

    fun cycleInkMirror() {
        inkStyle = inkStyle.copy(mirrorStyle = (inkStyle.mirrorStyle + 1) % 4)
    }

    fun chooseGeometryMirror(mirrorStyle: Int) {
        geometryMirrorStyle = mirrorStyle.coerceIn(0, 3)
    }

    fun cycleGeometryMirror() {
        geometryMirrorStyle = (geometryMirrorStyle + 1) % 4
    }

    fun cycleInkLineCap() {
        val entries = InkLineCap.entries
        inkStyle = inkStyle.copy(lineCap = entries[(inkStyle.lineCap.ordinal + 1) % entries.size])
    }

    fun cycleInkLineJoin() {
        val entries = InkLineJoin.entries
        inkStyle = inkStyle.copy(lineJoin = entries[(inkStyle.lineJoin.ordinal + 1) % entries.size])
    }

    fun hasInkSegments(): Boolean = shapes.any { it.shapeType == ShapeType.STROKE }

    /** Whether the current point-defined authoring state can be finished. */
    fun canFinishPending(): Boolean = when (tool) {
        Tool.DRAW -> builder.points.size >= 3
        Tool.INK -> InkRules.canCommit(inkType, inkPending)
        else -> false
    }

    /** The current ink points can be closed back to the first point. */
    fun canCloseInkPending(): Boolean =
        inkPending.size >= (if (inkType == InkSegmentType.LINE) 3 else 2) &&
            InkRules.canCommit(inkType, inkPending)

    fun finishPending() {
        when (tool) {
            Tool.DRAW -> finishPolygon()
            Tool.INK -> finishInkPath(closed = false)
            else -> Unit
        }
    }

    fun cancelPending() {
        builder.clear()
        syncBuilder()
        inkPending = emptyList()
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
                vertexFormat = 0,
                mirrorStyle = geometryMirrorStyle,
                fill = fillClosedShapes,
                outlineThickness = InkRules.clampThickness(inkStyle.thickness)
            )
            builder.clear()
            syncBuilder()
            addShape(shape)
        }
    }

    private fun finishInkPath(closed: Boolean) {
        val style = activeInkStyle()
        val path = InkRules.makePath(inkType, inkPending, style, closed = closed) ?: return
        val shape = GeoShape(
            points = emptyList(),
            segmentFlag = 0,
            color = style.color,
            deleted = false,
            shapeType = ShapeType.STROKE,
            vertexFormat = 0,
            stroke = path
        )
        inkPending = emptyList()
        addShape(shape)
    }

    fun onLongPressScreen(x: Float, y: Float) {
        if (cameraMode) return
        cancelPending()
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

    private fun onInkTapScreen(x: Float, y: Float) {
        if (cameraMode) return
        val (wx, wy) = screenToWorld(x, y)
        val spacing = gridSpacing()
        val point = InkRules.snap(wx, wy, spacing)
        if (abs(point.x) >= MAX_WORLD || abs(point.y) >= MAX_WORLD) return
        if (inkPending.isNotEmpty() && InkRules.samePoint(inkPending.last(), point)) {
            inkPending = inkPending.dropLast(1)
            return
        }
        if (canCloseInkPending() && InkRules.samePoint(inkPending.first(), point)) {
            finishInkPath(closed = true)
            return
        }
        if (inkType == InkSegmentType.BEZIER && inkPending.size >= 9) return
        if (inkPending.size >= 64) return
        inkPending = inkPending + point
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
                if (builder.closed) {
                    val shape = builder.buildShape(color)?.copy(
                        mirrorStyle = geometryMirrorStyle,
                        fill = fillClosedShapes,
                        outlineThickness = InkRules.clampThickness(inkStyle.thickness)
                    )
                    builder.clear()
                    syncBuilder()
                    if (shape != null) addShape(shape)
                } else {
                    syncBuilder()
                }
            }
            Tool.INK -> onInkTapScreen(x, y)
            Tool.FILL -> {
                val hit = findShapeAt(wx, wy)
                if (hit != null) {
                    if (shapes[hit].color != color) {
                        pushUndo()
                        shapes = shapes.toMutableList().also { it[hit] = recolor(shapes[hit], color) }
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

    private fun recolor(shape: GeoShape, newColor: Int): GeoShape {
        val stroke = shape.stroke
        if (shape.shapeType != ShapeType.STROKE || stroke == null) return shape.copy(color = newColor)
        return shape.copy(
            color = newColor,
            stroke = stroke.copy(style = stroke.style.copy(color = newColor))
        )
    }

    /** Starts an arc drag when there are exactly two pending points and the touch is within 24dp. */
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
        val shape = builder.buildArcShape(color)?.copy(
            mirrorStyle = geometryMirrorStyle,
            fill = fillClosedShapes,
            outlineThickness = InkRules.clampThickness(inkStyle.thickness)
        )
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

    private fun shapeContainsAt(shape: GeoShape, wx: Float, wy: Float, tolerance: Float): Boolean =
        if (shape.shapeType == ShapeType.STROKE) {
            shape.stroke?.let { StrokeMath.hitTest(it, wx, wy, tolerance) } ?: false
        } else {
            GeoMath.shapeContains(shape, wx, wy, tolerance)
        }

    private fun findShapeAt(wx: Float, wy: Float): Int? {
        val upp = 2f * halfHeight / max(1, viewHeight)
        val tolerance = 12f * density * upp
        for (i in shapes.indices.reversed()) {
            val shape = shapes[i]
            if (shape.deleted) continue
            if (shapeContainsAt(shape, wx, wy, tolerance)) return i
        }
        return null
    }

    /**
     * Starts dragging the selected object. Geometry and strokes share the same gesture:
     * one undo entry is recorded for the entire drag.
     */
    fun beginSelectedDrag(x: Float, y: Float): Boolean {
        if (cameraMode || tool != Tool.SELECT) return false
        val index = selectedIndex ?: return false
        val shape = shapes.getOrNull(index) ?: return false
        val (wx, wy) = screenToWorld(x, y)
        val upp = 2f * halfHeight / max(1, viewHeight)
        val tolerance = 12f * density * upp
        if (!shapeContainsAt(shape, wx, wy, tolerance)) return false
        dragShapeIndex = index
        dragLastWorldX = wx
        dragLastWorldY = wy
        dragUndoSaved = false
        return true
    }

    fun onSelectedDragMove(x: Float, y: Float) {
        val index = dragShapeIndex ?: return
        if (cameraMode) {
            endSelectedDrag()
            return
        }
        if (index !in shapes.indices) {
            endSelectedDrag()
            return
        }
        val (wx, wy) = screenToWorld(x, y)
        val dx = wx - dragLastWorldX
        val dy = wy - dragLastWorldY
        if (dx == 0f && dy == 0f) return
        if (!dragUndoSaved) {
            pushUndo()
            dragUndoSaved = true
        }
        val moved = translateShape(shapes[index], dx, dy)
        shapes = shapes.toMutableList().also { it[index] = moved }
        dragLastWorldX = wx
        dragLastWorldY = wy
        scheduleSave()
    }

    fun endSelectedDrag() {
        dragShapeIndex = null
        dragUndoSaved = false
    }

    /** Copies the selected object and selects the new copy. Works for geometry and strokes. */
    fun duplicateSelected() {
        val index = selectedIndex ?: return
        val shape = shapes.getOrNull(index) ?: return
        val offset = gridSpacing().coerceAtLeast(1f)
        val copy = translateShape(shape, offset, offset)
        pushUndo()
        shapes = shapes + copy
        selectedIndex = shapes.lastIndex
        scheduleSave()
    }

    private fun translateShape(shape: GeoShape, dx: Float, dy: Float): GeoShape {
        if (shape.shapeType != ShapeType.STROKE) {
            val moved = shape.points.toMutableList()
            var i = 0
            while (i + 1 < moved.size) {
                moved[i] += dx
                moved[i + 1] += dy
                i += 2
            }
            return shape.copy(points = moved)
        }
        val stroke = shape.stroke ?: return shape
        val segments = stroke.segments.map { segment ->
            segment.copy(
                vertices = segment.vertices.map { InkPoint(it.x + dx, it.y + dy) }
            )
        }
        return shape.copy(stroke = stroke.copy(segments = segments))
    }

    fun onTransform(centroid: Offset, pan: Offset, zoom: Float) {
        if (arcDragging || dragShapeIndex != null) return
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

    private fun pushUndo() {
        undoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndex))
        while (undoStack.size > 100) undoStack.removeFirst()
        redoStack.clear()
        updateUndoFlags()
    }

    fun undo() {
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
        dragShapeIndex = null
        dragUndoSaved = false
        shapes = snapshot.shapes
        bgColor = snapshot.bgColor
        selectedIndex = snapshot.selectedIndex?.takeIf { it in shapes.indices }
        inkPending = emptyList()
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
        val cleaned = newTitle.trim().ifBlank { repository.context.getString(R.string.untitled) }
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
        version = 5
    )

    fun gmmBytes(): ByteArray = GmmCodec.encode(currentFile()).toByteArray(Charsets.UTF_8)
    fun svgBytes(): ByteArray = SvgExporter.export(shapes, bgColor).toByteArray(Charsets.UTF_8)
    fun pngBytes(): ByteArray? = PngExporter.bytes(shapes, bgColor)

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
            halfHeight = halfHeight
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
        const val MIN_GRID_SPACING = 0.001f
    }
}
