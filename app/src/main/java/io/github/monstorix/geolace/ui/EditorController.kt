package io.github.monstorix.geolace.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.data.AppSettings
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
import io.github.monstorix.geolace.model.DrawingFrame
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.PalettePrefs
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.model.generatorSpec
import io.github.monstorix.geolace.model.withGenerator
import io.github.monstorix.geolace.render.PngExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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

data class SaveEvent(val generation: Long, val success: Boolean)

private data class EditorSnapshot(
    val shapes: List<GeoShape>,
    val bgColor: Int,
    val selectedIndices: Set<Int>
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
    val id: String,
    settings: AppSettings = AppSettings()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val saveMutex = Mutex()
    private var discardOnClose = false
    private var pendingSaveFile: DrawingFile? = null
    private var saveJob: Job? = null
    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private val builder = ShapeBuilder()
    private var needsInitialFit = false

    var loaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Most recent autosave/manual-save outcome, shown as transient feedback in the editor. */
    var saveEvent by mutableStateOf<SaveEvent?>(null)
        private set
    private var saveGeneration = 0L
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
    var selectedIndices by mutableStateOf<Set<Int>>(emptySet())
        private set
    /** Compatibility accessor for single-selection call sites and tests. */
    val selectedIndex: Int? get() = selectedIndices.singleOrNull()
    var selectedVertex by mutableStateOf<Int?>(null)
        private set
    private var clipboardShapes: List<GeoShape> = emptyList()
    var hasClipboard by mutableStateOf(false)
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
    var inkStyle by mutableStateOf(InkStyle(thickness = InkRules.clampThickness(settings.defaultInkThickness)))
        private set
    var geometryMirrorStyle by mutableStateOf(0)
        private set
    var geometryRotation by mutableStateOf(0f)
        private set
    var geometryScale by mutableStateOf(1f)
        private set
    var geometryOffsetX by mutableStateOf(0f)
        private set
    var geometryOffsetY by mutableStateOf(0f)
        private set
    /** Shared by the geometry and point-stroke tools: closed shapes are filled or outlined. */
    var fillClosedShapes by mutableStateOf(settings.defaultClosedFilled)
        private set
    private var viewWidth by mutableStateOf(0)
    private var viewHeight by mutableStateOf(0)
    private var arcDragging = false
    private var arcDownX = 0f
    private var arcDownY = 0f
    private var dragIndices: Set<Int> = emptySet()
    private var dragVertexIndex: Int? = null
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
        selectedIndices = emptySet()
        selectedVertex = null
    }

    fun chooseColor(newColor: Int, applyToSelection: Boolean = true) {
        color = newColor
        recentColors = (listOf(newColor) + recentColors.filter { it != newColor }).take(8)
        if (applyToSelection && selectedIndices.isNotEmpty()) {
            applyColorToSelection(newColor)
        }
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

    /** Applies the currently chosen color to the selection (used by the custom color tab). */
    fun applyCurrentColorToSelection(): Boolean {
        val changed = applyColorToSelection(color)
        if (changed) scheduleSave()
        return changed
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

    fun geometryGenerator(): GeneratorSpec = GeneratorSpec(
        mirrorStyle = geometryMirrorStyle,
        rotation = geometryRotation,
        scale = geometryScale,
        offsetX = geometryOffsetX,
        offsetY = geometryOffsetY
    ).normalized()

    fun inkGenerator(): GeneratorSpec = inkStyle.generatorSpec()

    fun chooseGeometryGenerator(spec: GeneratorSpec) {
        val normalized = spec.normalized()
        geometryMirrorStyle = normalized.mirrorStyle
        geometryRotation = normalized.rotation
        geometryScale = normalized.scale
        geometryOffsetX = normalized.offsetX
        geometryOffsetY = normalized.offsetY
    }

    fun chooseInkGenerator(spec: GeneratorSpec) {
        inkStyle = inkStyle.withGenerator(spec)
    }

    /**
     * Applies an object-level rigid transform to the current selection around the
     * center of its visible bounds. One undo entry covers the whole selection.
     */
    fun transformSelectedObjects(
        rotationDegrees: Float = 0f,
        flipHorizontal: Boolean = false,
        flipVertical: Boolean = false
    ): Boolean {
        val indices = selectedIndices.filter { it in shapes.indices }.sorted()
        if (indices.isEmpty()) return false
        if (rotationDegrees == 0f && !flipHorizontal && !flipVertical) return false
        val selected = indices.map { shapes[it] }
        val bounds = GeoMath.bounds(selected) ?: return false
        val pivotX = bounds.centerX
        val pivotY = bounds.centerY
        pushUndo()
        val updated = shapes.toMutableList()
        for (index in indices) {
            updated[index] = GeoMath.transformObject(
                shape = updated[index],
                rotationDegrees = rotationDegrees,
                flipHorizontal = flipHorizontal,
                flipVertical = flipVertical,
                pivotX = pivotX,
                pivotY = pivotY
            )
        }
        shapes = updated
        selectedIndices = indices.toSet()
        selectedVertex = null
        scheduleSave()
        return true
    }

    fun rotateSelected(clockwise: Boolean): Boolean =
        transformSelectedObjects(rotationDegrees = if (clockwise) -90f else 90f)

    fun flipSelectedHorizontal(): Boolean =
        transformSelectedObjects(flipHorizontal = true)

    fun flipSelectedVertical(): Boolean =
        transformSelectedObjects(flipVertical = true)

    private fun applyGeometryGenerator(shape: GeoShape): GeoShape = shape.copy(
        mirrorStyle = geometryMirrorStyle,
        generatorRotation = geometryRotation,
        generatorScale = geometryScale,
        generatorOffsetX = geometryOffsetX,
        generatorOffsetY = geometryOffsetY
    )

    fun cycleInkLineCap() {
        val entries = InkLineCap.entries
        inkStyle = inkStyle.copy(lineCap = entries[(inkStyle.lineCap.ordinal + 1) % entries.size])
    }

    fun cycleInkLineJoin() {
        val entries = InkLineJoin.entries
        inkStyle = inkStyle.copy(lineJoin = entries[(inkStyle.lineJoin.ordinal + 1) % entries.size])
    }

    fun chooseInkLineCap(cap: InkLineCap) {
        inkStyle = inkStyle.copy(lineCap = cap)
    }

    fun chooseInkLineJoin(join: InkLineJoin) {
        inkStyle = inkStyle.copy(lineJoin = join)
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
            val shape = applyGeometryGenerator(GeoShape(
                points = flatten(builder.points),
                segmentFlag = 0,
                color = color,
                shapeType = ShapeType.POLYGON,
                vertexFormat = 0,
                fill = fillClosedShapes,
                outlineThickness = InkRules.clampThickness(inkStyle.thickness)
            ))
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
            selectedIndices = emptySet()
            selectedVertex = null
            tool = Tool.DRAW
            return
        }
        val (wx, wy) = screenToWorld(x, y)
        val hit = findShapeAt(wx, wy)
        if (hit != null) {
            tool = Tool.SELECT
            selectedIndices = setOf(hit)
            selectedVertex = null
        } else {
            cameraMode = true
            selectedIndices = emptySet()
            selectedVertex = null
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
                    val shape = builder.buildShape(color)?.let { applyGeometryGenerator(it.copy(
                        fill = fillClosedShapes,
                        outlineThickness = InkRules.clampThickness(inkStyle.thickness)
                    )) }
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
                    if (selectedIndices.isNotEmpty() && hit in selectedIndices) {
                        applyColorToSelection(color)
                    } else if (shapes[hit].color != color) {
                        pushUndo()
                        shapes = shapes.toMutableList().also { it[hit] = recolor(shapes[hit], color) }
                    }
                    scheduleSave()
                } else if (bgColor != color) {
                    pushUndo()
                    bgColor = color
                    scheduleSave()
                }
            }
            Tool.PICK -> {
                val hit = findShapeAt(wx, wy)
                chooseColor(if (hit != null) shapes[hit].color else bgColor, applyToSelection = false)
            }
            Tool.ERASE -> {
                val hit = findShapeAt(wx, wy)
                if (hit != null) {
                    pushUndo()
                    shapes = shapes.toMutableList().also { it.removeAt(hit) }
                    selectedIndices = emptySet()
                    selectedVertex = null
                    scheduleSave()
                }
            }
            Tool.SELECT -> {
                val hit = findShapeAt(wx, wy)
                if (hit == null) {
                    selectedIndices = emptySet()
                    selectedVertex = null
                    tool = Tool.DRAW
                } else {
                    val single = selectedIndices.singleOrNull()
                    val vertex = single?.let { vertexAt(it, x, y) }
                    if (vertex != null) {
                        selectedVertex = vertex
                    } else {
                        selectedVertex = null
                        selectedIndices = if (hit in selectedIndices) {
                            selectedIndices - hit
                        } else {
                            selectedIndices + hit
                        }
                    }
                }
            }
        }
    }

    private fun applyColorToSelection(newColor: Int): Boolean {
        val indices = selectedIndices.filter { it in shapes.indices }
        if (indices.isEmpty()) return false
        val updated = shapes.toMutableList()
        var changed = false
        for (index in indices) {
            val recolored = recolor(updated[index], newColor)
            if (recolored != updated[index]) {
                updated[index] = recolored
                changed = true
            }
        }
        if (changed) {
            pushUndo()
            shapes = updated
        }
        return changed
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
        val shape = builder.buildArcShape(color)?.let { applyGeometryGenerator(it.copy(
            fill = fillClosedShapes,
            outlineThickness = InkRules.clampThickness(inkStyle.thickness)
        )) }
        builder.clear()
        syncBuilder()
        if (shape != null) addShape(shape)
        return shape != null
    }

    private fun addShape(shape: GeoShape) {
        pushUndo()
        shapes = shapes + shape
        selectedIndices = emptySet()
        selectedVertex = null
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

    /** World-space defining points suitable for direct editing. */
    fun editablePoints(shape: GeoShape): List<Pair<Float, Float>> {
        if (shape.shapeType == ShapeType.STROKE) {
            val stroke = shape.stroke ?: return emptyList()
            return stroke.segments.flatMap { segment ->
                segment.vertices.map { it.x to it.y }
            }
        }
        val result = ArrayList<Pair<Float, Float>>(shape.points.size / 2)
        var i = 0
        while (i + 1 < shape.points.size) {
            result.add(shape.points[i] to shape.points[i + 1])
            i += 2
        }
        return result
    }

    fun selectedEditablePoints(): List<Pair<Float, Float>> {
        val shape = selectedIndex?.let { shapes.getOrNull(it) } ?: return emptyList()
        return editablePoints(shape)
    }

    private fun vertexAt(shapeIndex: Int, screenX: Float, screenY: Float): Int? {
        val shape = shapes.getOrNull(shapeIndex) ?: return null
        val points = editablePoints(shape)
        if (points.isEmpty()) return null
        var best: Int? = null
        var bestDistance = 22f * density
        points.forEachIndexed { index, point ->
            val screen = worldToScreen(point.first, point.second)
            val distance = hypot(screen.x - screenX, screen.y - screenY)
            if (distance <= bestDistance) {
                best = index
                bestDistance = distance
            }
        }
        return best
    }

    private fun updateEditablePoint(shape: GeoShape, pointIndex: Int, wx: Float, wy: Float): GeoShape? {
        val spacing = gridSpacing()
        val sx = round(wx / spacing) * spacing
        val sy = round(wy / spacing) * spacing
        if (abs(sx) >= MAX_WORLD || abs(sy) >= MAX_WORLD) return null
        if (shape.shapeType != ShapeType.STROKE) {
            val updated = shape.points.toMutableList()
            val offset = pointIndex * 2
            if (offset < 0 || offset + 1 >= updated.size) return null
            updated[offset] = sx
            updated[offset + 1] = sy
            if (shape.shapeType == ShapeType.CIRCLE || shape.shapeType == ShapeType.ARC) {
                if (updated.size < 4) return null
                if (hypot(updated[0] - updated[2], updated[1] - updated[3]) < spacing * 0.25f) return null
            }
            return shape.copy(points = updated)
        }
        val stroke = shape.stroke ?: return null
        var remaining = pointIndex
        var segmentIndex = -1
        var vertexIndex = -1
        for ((index, segment) in stroke.segments.withIndex()) {
            if (remaining < segment.vertices.size) {
                segmentIndex = index
                vertexIndex = remaining
                break
            }
            remaining -= segment.vertices.size
        }
        if (segmentIndex < 0) return null
        val segment = stroke.segments[segmentIndex]
        val vertices = segment.vertices.toMutableList()
        vertices[vertexIndex] = InkPoint(sx, sy)
        val segments = stroke.segments.toMutableList()
        segments[segmentIndex] = segment.copy(vertices = vertices)
        return shape.copy(stroke = stroke.copy(segments = segments))
    }

    /**
     * Deletes the selected defining point. Polygons can drop a vertex while staying valid;
     * strokes drop one whole segment when more than one segment remains.
     */
    fun deleteSelectedPoint(): Boolean {
        val shapeIndex = selectedIndices.singleOrNull() ?: return false
        val pointIndex = selectedVertex ?: return false
        val shape = shapes.getOrNull(shapeIndex) ?: return false
        val updated: GeoShape? = when (shape.shapeType) {
            ShapeType.POLYGON -> {
                val points = shape.points
                if (points.size / 2 <= 3) null else {
                    val copy = points.toMutableList()
                    copy.removeAt(pointIndex * 2 + 1)
                    copy.removeAt(pointIndex * 2)
                    shape.copy(points = copy)
                }
            }
            ShapeType.STROKE -> {
                val stroke = shape.stroke ?: return false
                if (stroke.segments.size <= 1) return false
                var remaining = pointIndex
                var segmentIndex = -1
                for ((index, segment) in stroke.segments.withIndex()) {
                    if (remaining < segment.vertices.size) {
                        segmentIndex = index
                        break
                    }
                    remaining -= segment.vertices.size
                }
                if (segmentIndex < 0) return false
                shape.copy(
                    stroke = stroke.copy(
                        segments = stroke.segments.filterIndexed { index, _ -> index != segmentIndex }
                    )
                )
            }
            else -> null
        }
        if (updated == null) return false
        pushUndo()
        shapes = shapes.toMutableList().also { it[shapeIndex] = updated }
        selectedVertex = null
        scheduleSave()
        return true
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
        if (selectedIndices.isEmpty()) return false
        val single = selectedIndices.singleOrNull()
        if (single != null) {
            val vertex = vertexAt(single, x, y)
            if (vertex != null) {
                selectedVertex = vertex
                dragIndices = setOf(single)
                dragVertexIndex = vertex
                val (wx, wy) = screenToWorld(x, y)
                dragLastWorldX = wx
                dragLastWorldY = wy
                dragUndoSaved = false
                return true
            }
        }
        val (wx, wy) = screenToWorld(x, y)
        val hit = findShapeAt(wx, wy) ?: return false
        if (hit !in selectedIndices) return false
        dragIndices = selectedIndices
        dragVertexIndex = null
        dragLastWorldX = wx
        dragLastWorldY = wy
        dragUndoSaved = false
        return true
    }

    fun onSelectedDragMove(x: Float, y: Float) {
        if (dragIndices.isEmpty()) return
        if (cameraMode) {
            endSelectedDrag()
            return
        }
        val active = dragIndices.filter { it in shapes.indices }
        if (active.isEmpty()) {
            endSelectedDrag()
            return
        }
        val (wx, wy) = screenToWorld(x, y)
        val vertexIndex = dragVertexIndex
        if (vertexIndex != null && active.size == 1) {
            val index = active.first()
            if (wx == dragLastWorldX && wy == dragLastWorldY) return
            if (!dragUndoSaved) {
                pushUndo()
                dragUndoSaved = true
            }
            val updated = updateEditablePoint(shapes[index], vertexIndex, wx, wy)
            if (updated != null) {
                shapes = shapes.toMutableList().also { it[index] = updated }
                dragLastWorldX = wx
                dragLastWorldY = wy
                scheduleSave()
            }
            return
        }
        val dx = wx - dragLastWorldX
        val dy = wy - dragLastWorldY
        if (dx == 0f && dy == 0f) return
        if (!dragUndoSaved) {
            pushUndo()
            dragUndoSaved = true
        }
        val updated = shapes.toMutableList()
        for (index in active) {
            updated[index] = translateShape(updated[index], dx, dy)
        }
        shapes = updated
        dragLastWorldX = wx
        dragLastWorldY = wy
        scheduleSave()
    }

    fun endSelectedDrag() {
        dragIndices = emptySet()
        dragVertexIndex = null
        dragUndoSaved = false
    }

    /** Copies all selected objects and selects the new copies. */
    fun duplicateSelected() {
        val indices = selectedIndices.filter { it in shapes.indices }.sorted()
        if (indices.isEmpty()) return
        val offset = gridSpacing().coerceAtLeast(1f)
        val copies = indices.map { translateShape(shapes[it], offset, offset) }
        pushUndo()
        val start = shapes.size
        shapes = shapes + copies
        selectedIndices = (start until shapes.size).toSet()
        selectedVertex = null
        // Pasting is a one-shot action so the toolbar does not keep a paste
        // affordance after the clipboard has been placed on the canvas.
        clipboardShapes = emptyList()
        hasClipboard = false
        scheduleSave()
    }

    fun copySelected() {
        val indices = selectedIndices.filter { it in shapes.indices }.sorted()
        if (indices.isEmpty()) return
        clipboardShapes = indices.map { shapes[it] }
        hasClipboard = true
    }

    fun cutSelected() {
        if (selectedIndices.isEmpty()) return
        copySelected()
        deleteSelected()
    }

    fun pasteClipboard() {
        if (clipboardShapes.isEmpty()) return
        val offset = gridSpacing().coerceAtLeast(1f)
        val copies = clipboardShapes.map { translateShape(it, offset, offset) }
        pushUndo()
        val start = shapes.size
        shapes = shapes + copies
        selectedIndices = (start until shapes.size).toSet()
        selectedVertex = null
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
        if (arcDragging || dragIndices.isNotEmpty()) return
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
        undoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndices))
        while (undoStack.size > 100) undoStack.removeFirst()
        redoStack.clear()
        updateUndoFlags()
    }

    fun undo() {
        val snapshot = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndices))
        applySnapshot(snapshot)
        updateUndoFlags()
        scheduleSave()
    }

    fun redo() {
        val snapshot = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(EditorSnapshot(shapes, bgColor, selectedIndices))
        applySnapshot(snapshot)
        updateUndoFlags()
        scheduleSave()
    }

    private fun applySnapshot(snapshot: EditorSnapshot) {
        dragIndices = emptySet()
        dragVertexIndex = null
        dragUndoSaved = false
        shapes = snapshot.shapes
        bgColor = snapshot.bgColor
        selectedIndices = snapshot.selectedIndices.filter { it in shapes.indices }.toSet()
        selectedVertex = null
        inkPending = emptyList()
    }

    private fun updateUndoFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    fun moveSelectedTo(newIndex: Int) {
        if (selectedIndices.size != 1) return
        val from = selectedIndices.single()
        val to = newIndex.coerceIn(0, shapes.size - 1)
        if (from == to) return
        pushUndo()
        val list = shapes.toMutableList()
        val shape = list.removeAt(from)
        list.add(to, shape)
        shapes = list
        selectedIndices = setOf(to)
        selectedVertex = null
        scheduleSave()
    }

    fun sendToBack() { moveSelectedTo(0) }
    fun sendBackward() { val i = selectedIndex ?: return; moveSelectedTo(i - 1) }
    fun bringForward() { val i = selectedIndex ?: return; moveSelectedTo(i + 1) }
    fun bringToFront() { moveSelectedTo(shapes.size - 1) }

    fun deleteSelected() {
        val indices = selectedIndices.filter { it in shapes.indices }.sortedDescending()
        if (indices.isEmpty()) return
        pushUndo()
        shapes = shapes.toMutableList().also { list -> indices.forEach { list.removeAt(it) } }
        selectedIndices = emptySet()
        selectedVertex = null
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

    fun gmmBytes(file: DrawingFile = currentFile()): ByteArray =
        GmmCodec.encode(file).toByteArray(Charsets.UTF_8)

    fun svgBytes(file: DrawingFile = currentFile()): ByteArray =
        SvgExporter.export(file.shapes, file.bgColor).toByteArray(Charsets.UTF_8)

    fun pngBytes(file: DrawingFile = currentFile()): ByteArray? =
        PngExporter.bytes(file.shapes, file.bgColor)

    /**
     * Immutable snapshot of the current viewport for off-main capture and for future
     * frame-by-frame animation export.
     */
    fun captureFrame(): DrawingFrame? {
        if (viewWidth <= 0 || viewHeight <= 0) return null
        return DrawingFrame(
            shapes = shapes,
            bgColor = bgColor,
            widthPx = viewWidth * 2,
            heightPx = viewHeight * 2,
            centerX = centerX,
            centerY = centerY,
            halfHeight = halfHeight
        )
    }

    /** Renders the supplied viewport frame, or the current viewport when omitted. */
    fun viewportPngBytes(frame: DrawingFrame? = captureFrame()): ByteArray? =
        frame?.let { PngExporter.frameBytes(it) }

    /** True for a freshly created drawing the user has not drawn on, zoomed or panned. */
    fun isPristineUntitled(): Boolean =
        loaded &&
            error == null &&
            title == repository.context.getString(R.string.untitled) &&
            shapes.isEmpty() &&
            pendingPoints.isEmpty() &&
            inkPending.isEmpty() &&
            selectedIndices.isEmpty() &&
            selectedVertex == null &&
            centerX == 0f &&
            centerY == 0f &&
            halfHeight == 100f

    /**
     * Marks an untouched untitled drawing for deletion and waits for any in-flight save
     * to drain before removing it. Suspends instead of blocking the main thread so an
     * active save coroutine can resume and release [saveMutex].
     */
    suspend fun discardPristine(): Boolean {
        if (!isPristineUntitled()) return false
        discardOnClose = true
        pendingSaveFile = null
        saveJob?.cancel()
        saveJob = null
        withContext(Dispatchers.IO) {
            saveMutex.withLock {
                runCatching { repository.delete(id) }
            }
        }
        return true
    }

    fun saveNow() {
        requestSave()
    }

    private fun scheduleSave() {
        requestSave()
    }

    /**
     * Keeps only the newest snapshot while a previous write is in flight. Rapid drags
     * and color-slider changes coalesce instead of queuing one full encode/write per event.
     */
    private fun requestSave() {
        if (discardOnClose || !loaded || error != null) return
        pendingSaveFile = currentFile()
        if (saveJob?.isActive == true) return
        saveJob = scope.launch {
            while (true) {
                val file = pendingSaveFile ?: break
                pendingSaveFile = null
                val result = saveMutex.withLock {
                    if (discardOnClose) return@launch
                    withContext(Dispatchers.IO) {
                        runCatching { repository.save(id, file) }
                    }
                }
                if (discardOnClose) break
                publishSaveResult(result.isSuccess)
                if (pendingSaveFile == null) break
            }
        }
    }

    fun close() {
        if (discardOnClose) {
            pendingSaveFile = null
            saveJob?.cancel()
            saveJob = null
            scope.cancel()
            return
        }
        // Never persist the placeholder state over a drawing whose load did not finish.
        if (!loaded || error != null) {
            pendingSaveFile = null
            saveJob?.cancel()
            saveJob = null
            scope.cancel()
            return
        }
        val file = currentFile()
        pendingSaveFile = null
        scope.launch {
            saveMutex.withLock {
                if (discardOnClose) return@withLock
                val result = withContext(Dispatchers.IO) {
                    runCatching { repository.save(id, file) }
                }
                if (!discardOnClose) publishSaveResult(result.isSuccess)
            }
            scope.cancel()
        }
    }

    private fun publishSaveResult(success: Boolean) {
        saveGeneration += 1
        saveEvent = SaveEvent(saveGeneration, success)
    }

    private companion object {
        const val MAX_WORLD = 100_000f
        const val MIN_HALF_HEIGHT = 1f
        const val MIN_GRID_SPACING = 0.001f
    }
}
