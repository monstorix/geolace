package io.github.monstorix.geolace.io

import io.github.monstorix.geolace.geometry.Palettes
import io.github.monstorix.geolace.model.DEFAULT_BACKGROUND
import io.github.monstorix.geolace.model.DEFAULT_COLOR
import io.github.monstorix.geolace.model.DEFAULT_INK_GRID
import io.github.monstorix.geolace.model.DEFAULT_INK_HEIGHT
import io.github.monstorix.geolace.model.DEFAULT_INK_THICKNESS
import io.github.monstorix.geolace.model.DEFAULT_INK_WIDTH
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.GeneratorSpec
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.INK_LAYER_COUNT
import io.github.monstorix.geolace.model.INK_LAYER_COLORS
import io.github.monstorix.geolace.model.InkLineCap
import io.github.monstorix.geolace.model.InkLineJoin
import io.github.monstorix.geolace.model.InkPath
import io.github.monstorix.geolace.model.InkPoint
import io.github.monstorix.geolace.model.InkSegment
import io.github.monstorix.geolace.model.InkSegmentType
import io.github.monstorix.geolace.model.InkStyle
import io.github.monstorix.geolace.model.PalettePrefs
import io.github.monstorix.geolace.model.ShapeType
import io.github.monstorix.geolace.model.generatorSpec
import io.github.monstorix.geolace.geometry.InkRules
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlin.math.abs

class GmmFormatException(message: String) : Exception(message)

/**
 * Reader/writer for the Geomme `.gmm` format.
 *
 * Version 5 keeps the complete version 2 shape, palette, colour-filter and camera fields,
 * and stores point-defined strokes as [ShapeType.STROKE] objects in the same shape list.
 * Readers accept every earlier geometry layout (missing `points` are recovered from
 * tessellated `vertices`), convert version 4 board/layer ink into world-space stroke
 * objects. Writers always emit
 * version 5, normalise the camera to fine world units (scale=1, maxZoom=100000) and also
 * emit the short palette keys.
 */
object GmmCodec {
    private val gson = Gson()

    fun decode(text: String): DrawingFile {
        val parsed = try {
            JsonParser.parseString(text)
        } catch (e: Exception) {
            throw GmmFormatException("Not a valid JSON document: ${e.message}")
        }
        if (!parsed.isJsonObject) throw GmmFormatException("Top-level GMM value is not an object")
        val root = parsed.asJsonObject

        val paletteObj = root.get("geoColorPalette")?.takeIf { it.isJsonObject }?.asJsonObject
        val palette = PalettePrefs(
            hue = paletteObj?.intAny("hue", "a") ?: 0,
            scheme = paletteObj?.intAny("scheme", "b") ?: Palettes.DEFAULT_SCHEME,
            withNeutrals = paletteObj?.boolAny("withNeutrals", "c") ?: Palettes.DEFAULT_WITH_NEUTRALS
        )
        val colorFilter = parseColorFilter(root.get("colorFilter"))

        val shapes = ArrayList<GeoShape>()
        shapeArrayJson(root.get("shapeArray"))?.forEach { el ->
            if (el.isJsonObject) parseShape(el.asJsonObject)?.let { shapes.add(it) }
        }

        val scale = root.floatOr("scale", 1f)
        val surfaceChanged = root.boolOr("surfaceChanged", true)
        val rawCenter = root.get("center")?.takeIf { it.isJsonArray }?.asJsonArray?.floatList() ?: emptyList()
        val centerScale = if (surfaceChanged) scale else 1f
        val cx = (rawCenter.getOrNull(0) ?: 0f) * centerScale
        val cy = (rawCenter.getOrNull(1) ?: 0f) * centerScale
        val rawZoom = root.floatOr("zoom", -1f)
        val zoom = if (rawZoom > 0f) rawZoom * centerScale else rawZoom
        val sourceVersion = root.intOr("version", 2)
        val migratedInk = migrateLegacyInk(root.get("ink"))
        shapes.addAll(migratedInk)
        val hasStroke = shapes.any { it.shapeType == ShapeType.STROKE }
        val version = if (sourceVersion >= 4 || hasStroke) 5 else 2

        return DrawingFile(
            shapes = shapes,
            bgColor = root.intOr("bgColor", DEFAULT_BACKGROUND),
            color = root.intOr("color", DEFAULT_COLOR),
            palette = palette,
            colorFilter = colorFilter,
            center = listOf(cx, cy),
            zoom = zoom,
            maxZoom = 100000f,
            scale = 1f,
            surfaceChanged = true,
            version = version
        )
    }

    fun encode(file: DrawingFile): String {
        val root = JsonObject()
        root.add("center", JsonArray().apply {
            add(file.center.getOrNull(0) ?: 0f)
            add(file.center.getOrNull(1) ?: 0f)
        })
        val palette = JsonObject().apply {
            addProperty("hue", file.palette.hue)
            addProperty("scheme", file.palette.scheme)
            addProperty("withNeutrals", file.palette.withNeutrals)
            // Short palette keys written by earlier version-2 recorders.
            addProperty("a", file.palette.hue)
            addProperty("b", file.palette.scheme)
            addProperty("c", file.palette.withNeutrals)
        }
        root.add("geoColorPalette", palette)

        val shapes = JsonArray()
        file.shapes.forEach { shape ->
            if (shape.deleted) return@forEach
            shapes.add(JsonObject().apply {
                val stroke = if (shape.shapeType == ShapeType.STROKE) shape.stroke else null
                add("points", JsonArray().apply {
                    if (stroke == null) shape.points.forEach { add(it) }
                })
                addProperty("SegmentFlag", if (stroke != null) 0 else shape.segmentFlag)
                addProperty("color", if (stroke != null) stroke.style.color else shape.color)
                addProperty("deleted", false)
                addProperty("shapeType", shape.shapeType)
                addProperty("vertexFormat", if (stroke != null) 0 else shape.vertexFormat)
                if (stroke != null) add("stroke", encodeStroke(stroke))
                else {
                    val spec = shape.generatorSpec()
                    addProperty("mirrorStyle", spec.mirrorStyle)
                    addProperty("fill", shape.fill)
                    addProperty("outlineThickness", InkRules.clampThickness(shape.outlineThickness))
                    addProperty("generatorRotation", spec.rotation)
                    addProperty("generatorScale", spec.scale)
                    addProperty("generatorOffsetX", spec.offsetX)
                    addProperty("generatorOffsetY", spec.offsetY)
                }
            })
        }
        root.add("shapeArray", JsonObject().apply { add("shapeArray", shapes) })
        root.addProperty("bgColor", file.bgColor)
        root.addProperty("color", file.color)
        root.addProperty("maxZoom", 100000f)
        root.addProperty("scale", 1f)
        root.addProperty("surfaceChanged", true)
        root.addProperty("version", 5)
        root.addProperty("zoom", file.zoom)
        val filter = file.colorFilter.map { it }.toMutableList()
        while (filter.size < Palettes.defaultColorFilter.size) filter.add(false)
        root.add("colorFilter", JsonObject().apply {
            add("a", JsonArray().apply { filter.forEach { add(it) } })
        })
        return gson.toJson(root)
    }

    private fun encodeStroke(stroke: InkPath): JsonObject {
        val normalized = InkRules.normalizeClosedFill(stroke)
        return JsonObject().apply {
            add("segments", JsonArray().apply {
                normalized.segments.forEach { segment ->
                    add(JsonObject().apply {
                        addProperty("type", segment.type.key)
                        add("vertices", JsonArray().apply {
                            segment.vertices.forEach { point ->
                                add(JsonArray().apply {
                                    add(point.x)
                                    add(point.y)
                                })
                            }
                        })
                    })
                }
            })
            add("style", JsonObject().apply {
                val spec = normalized.style.generatorSpec()
                addProperty("thickness", InkRules.clampThickness(normalized.style.thickness))
                addProperty("lineCap", normalized.style.lineCap.key)
                addProperty("lineJoin", normalized.style.lineJoin.key)
                addProperty("color", normalized.style.color)
                addProperty("fill", normalized.style.fill)
                addProperty("mirrorStyle", spec.mirrorStyle)
                addProperty("generatorRotation", spec.rotation)
                addProperty("generatorScale", spec.scale)
                addProperty("generatorOffsetX", spec.offsetX)
                addProperty("generatorOffsetY", spec.offsetY)
            })
        }
    }

    /**
     * Migrates version 4 board/layer ink into world-space stroke objects. Board coordinates
     * (X right, Y down, 0..width / 0..height) map to fine world coordinates
     * (X right, Y up) by (x - width/2, height/2 - y). Layers are appended bottom-to-top
     * (layer 2, then 1, then 0) so existing drawings keep their visual stacking order.
     */
    private fun migrateLegacyInk(element: JsonElement?): List<GeoShape> {
        if (element == null || !element.isJsonObject) return emptyList()
        val obj = element.asJsonObject
        if (!obj.has("layers")) return emptyList()
        val width = obj.floatOr("width", DEFAULT_INK_WIDTH)
            .takeIf { it.isFinite() && it > 0f } ?: DEFAULT_INK_WIDTH
        val height = obj.floatOr("height", DEFAULT_INK_HEIGHT)
            .takeIf { it.isFinite() && it > 0f } ?: DEFAULT_INK_HEIGHT
        val layerArray = obj.get("layers")?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()
        val result = ArrayList<GeoShape>()
        for (index in INK_LAYER_COUNT - 1 downTo 0) {
            val fallbackColor = INK_LAYER_COLORS.getOrElse(index) { DEFAULT_COLOR }
            val layerObj = layerArray.get(index)?.takeIf { it.isJsonObject }?.asJsonObject
            val segments = ArrayList<InkSegment>()
            layerObj?.get("segments")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { segEl ->
                if (!segEl.isJsonObject) return@forEach
                val segObj = segEl.asJsonObject
                val type = InkSegmentType.fromKey(segObj.get("type")?.takeIf { it.isJsonPrimitive }?.asString ?: "")
                    ?: return@forEach
                val vertexArray = segObj.get("vertices")?.takeIf { it.isJsonArray }?.asJsonArray
                val vertices = ArrayList<InkPoint>()
                vertexArray?.forEach { pointEl ->
                    val point = parsePoint(pointEl) ?: return@forEach
                    val clampedX = point.x.coerceIn(0f, width) - width / 2f
                    val clampedY = height / 2f - point.y.coerceIn(0f, height)
                    vertices.add(InkPoint(clampedX, clampedY))
                }
                val segment = InkSegment(type, vertices)
                if (InkRules.isValidSegment(segment)) segments.add(segment)
            }
            val styleObj = layerObj?.get("style")?.takeIf { it.isJsonObject }?.asJsonObject
            val style = InkStyle(
                thickness = InkRules.clampThickness(
                    styleObj?.floatOr("thickness", DEFAULT_INK_THICKNESS) ?: DEFAULT_INK_THICKNESS
                ),
                lineCap = styleObj?.stringOr("lineCap")?.let { InkLineCap.fromKey(it) } ?: InkLineCap.ROUND,
                lineJoin = styleObj?.stringOr("lineJoin")?.let { InkLineJoin.fromKey(it) } ?: InkLineJoin.ROUND,
                color = styleObj?.intOr("color", fallbackColor)?.takeIf { it != 0 } ?: fallbackColor,
                fill = styleObj?.boolOr("fill", false) ?: false,
                mirrorStyle = (styleObj?.intOr("mirrorStyle", 0) ?: 0).coerceIn(0, 3)
            )
            val path = InkRules.makePath(segments, style)
            if (path != null) {
                result.add(
                    GeoShape(
                        points = emptyList(),
                        segmentFlag = 0,
                        color = style.color,
                        deleted = false,
                        shapeType = ShapeType.STROKE,
                        vertexFormat = 0,
                        stroke = path
                    )
                )
            }
        }
        return result
    }

    private fun parsePoint(element: JsonElement): InkPoint? {
        if (element.isJsonArray) {
            val arr = element.asJsonArray
            if (arr.size() >= 2 && arr.get(0).isJsonPrimitive && arr.get(1).isJsonPrimitive) {
                val x = arr.get(0).asFloat
                val y = arr.get(1).asFloat
                if (x.isFinite() && y.isFinite()) return InkPoint(x, y)
            }
            return null
        }
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            if (obj.has("x") && obj.has("y")) {
                val x = obj.floatOr("x", Float.NaN)
                val y = obj.floatOr("y", Float.NaN)
                if (x.isFinite() && y.isFinite()) return InkPoint(x, y)
            }
        }
        return null
    }

    private fun shapeArrayJson(element: JsonElement?): JsonArray? {
        if (element == null) return null
        if (element.isJsonArray) return element.asJsonArray
        if (element.isJsonObject) {
            val inner = element.asJsonObject.get("shapeArray")
            if (inner != null && inner.isJsonArray) return inner.asJsonArray
        }
        return null
    }

    private fun parseColorFilter(element: JsonElement?): List<Boolean> {
        val defaults = Palettes.defaultColorFilter.toList()
        val arr = when {
            element == null -> null
            element.isJsonArray -> element.asJsonArray
            element.isJsonObject -> {
                val obj = element.asJsonObject
                (obj.get("a") ?: obj.get("colorFilter"))?.takeIf { it.isJsonArray }?.asJsonArray
            }
            else -> null
        } ?: return defaults
        val result = defaults.toMutableList()
        arr.forEachIndexed { index, el ->
            if (index < result.size && el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) {
                result[index] = el.asBoolean
            }
        }
        return result
    }

    private fun parseShape(obj: JsonObject): GeoShape? {
        val shapeType = obj.intOr("shapeType", ShapeType.POLYGON)
        if (obj.boolOr("deleted", false)) return null
        if (shapeType == ShapeType.STROKE || (obj.has("stroke") && obj.get("stroke")?.isJsonObject == true)) {
            val strokeObj = obj.get("stroke")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
            val fallbackColor = obj.intOr("color", DEFAULT_COLOR)
            val path = parseStrokePath(strokeObj, fallbackColor) ?: return null
            return GeoShape(
                points = emptyList(),
                segmentFlag = 0,
                color = path.style.color,
                deleted = false,
                shapeType = ShapeType.STROKE,
                vertexFormat = 0,
                stroke = path
            )
        }
        val flag = obj.intAny("SegmentFlag", "segmentFlag") ?: 0
        var points = obj.get("points")?.takeIf { it.isJsonArray }?.asJsonArray?.floatList() ?: emptyList()
        if (points.size < 2) {
            val vertices = obj.get("vertices")?.takeIf { it.isJsonArray }?.asJsonArray?.floatList() ?: emptyList()
            points = recoverFromVertices(shapeType, flag, vertices)
        }
        if (points.isEmpty()) return null
        var type = shapeType
        if (type != ShapeType.POLYGON && type != ShapeType.CIRCLE && type != ShapeType.ARC) {
            type = ShapeType.POLYGON
        }
        points = when (type) {
            ShapeType.CIRCLE, ShapeType.ARC -> if (points.size >= 4) points.subList(0, 4) else return null
            else -> {
                val even = points.size - (points.size % 2)
                if (even < 6) return null
                points.subList(0, even)
            }
        }
        val vertexFormat = obj.intOr("vertexFormat", if (type == ShapeType.POLYGON) 0 else 1)
        val generator = GeneratorSpec(
            mirrorStyle = obj.intOr("mirrorStyle", 0).coerceIn(0, 3),
            rotation = obj.floatOr("generatorRotation", 0f),
            scale = obj.floatOr("generatorScale", 1f),
            offsetX = obj.floatOr("generatorOffsetX", 0f),
            offsetY = obj.floatOr("generatorOffsetY", 0f)
        ).normalized()
        return GeoShape(
            points = points,
            segmentFlag = if (type == ShapeType.ARC) flag else 0,
            color = obj.intOr("color", DEFAULT_COLOR),
            deleted = false,
            shapeType = type,
            vertexFormat = vertexFormat,
            mirrorStyle = generator.mirrorStyle,
            fill = obj.boolOr("fill", true),
            outlineThickness = InkRules.clampThickness(
                obj.floatOr("outlineThickness", DEFAULT_INK_THICKNESS)
            ),
            generatorRotation = generator.rotation,
            generatorScale = generator.scale,
            generatorOffsetX = generator.offsetX,
            generatorOffsetY = generator.offsetY
        )
    }

    private fun parseStrokePath(obj: JsonObject, fallbackColor: Int): InkPath? {
        val segments = ArrayList<InkSegment>()
        obj.get("segments")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { segEl ->
            if (!segEl.isJsonObject) return@forEach
            val segObj = segEl.asJsonObject
            val type = InkSegmentType.fromKey(segObj.get("type")?.takeIf { it.isJsonPrimitive }?.asString ?: "")
                ?: return@forEach
            val vertices = ArrayList<InkPoint>()
            segObj.get("vertices")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { pointEl ->
                parsePoint(pointEl)?.let { vertices.add(it) }
            }
            val segment = InkSegment(type, vertices)
            if (InkRules.isValidSegment(segment)) segments.add(segment)
        }
        val styleObj = obj.get("style")?.takeIf { it.isJsonObject }?.asJsonObject
        val generator = GeneratorSpec(
            mirrorStyle = (styleObj?.intOr("mirrorStyle", 0) ?: 0).coerceIn(0, 3),
            rotation = styleObj?.floatOr("generatorRotation", 0f) ?: 0f,
            scale = styleObj?.floatOr("generatorScale", 1f) ?: 1f,
            offsetX = styleObj?.floatOr("generatorOffsetX", 0f) ?: 0f,
            offsetY = styleObj?.floatOr("generatorOffsetY", 0f) ?: 0f
        ).normalized()
        val style = InkStyle(
            thickness = InkRules.clampThickness(
                styleObj?.floatOr("thickness", DEFAULT_INK_THICKNESS) ?: DEFAULT_INK_THICKNESS
            ),
            lineCap = styleObj?.stringOr("lineCap")?.let { InkLineCap.fromKey(it) } ?: InkLineCap.ROUND,
            lineJoin = styleObj?.stringOr("lineJoin")?.let { InkLineJoin.fromKey(it) } ?: InkLineJoin.ROUND,
            color = styleObj?.intOr("color", fallbackColor)?.takeIf { it != 0 } ?: fallbackColor,
            fill = styleObj?.boolOr("fill", false) ?: false,
            mirrorStyle = generator.mirrorStyle,
            generatorRotation = generator.rotation,
            generatorScale = generator.scale,
            generatorOffsetX = generator.offsetX,
            generatorOffsetY = generator.offsetY
        )
        return InkRules.makePath(segments, style)
    }

    /** Rebuilds user-facing points from the tessellated vertex buffer of version-2 files. */
    internal fun recoverFromVertices(shapeType: Int, flag: Int, vertices: List<Float>): List<Float> {
        if (vertices.size < 12) return emptyList()
        return when (shapeType) {
            ShapeType.CIRCLE -> listOf(vertices[0], vertices[1], vertices[6], vertices[7])
            ShapeType.ARC -> when {
                abs(flag) == 1 && vertices.size >= 152 ->
                    listOf(vertices[6], vertices[7], vertices[150], vertices[151])
                abs(flag) >= 2 && vertices.size >= 308 ->
                    listOf(vertices[6], vertices[7], vertices[306], vertices[307])
                vertices.size >= 308 ->
                    listOf(vertices[6], vertices[7], vertices[306], vertices[307])
                vertices.size >= 152 ->
                    listOf(vertices[6], vertices[7], vertices[150], vertices[151])
                else -> emptyList()
            }
            else -> recoverPolygonFromTriangles(vertices)
        }
    }

    private data class Pt(val x: Float, val y: Float)

    private fun recoverPolygonFromTriangles(vertices: List<Float>): List<Float> {
        if (vertices.size < 18) return emptyList()
        val triple = HashMap<String, Pair<Pt, Pt>>()
        val canonical = HashMap<String, String>()
        val points = HashMap<String, Pt>()
        fun keyOf(p: Pt) = "${Math.round(p.x * 100f)}:${Math.round(p.y * 100f)}"
        fun addEdge(a: Pt, b: Pt) {
            val ka = keyOf(a)
            val kb = keyOf(b)
            if (ka == kb) return
            val (lo, hi) = if (ka < kb) ka to kb else kb to ka
            val ek = "$lo|$hi"
            if (triple.remove(ek) == null) {
                triple[ek] = a to b
                canonical[ek] = ek
                points[ka] = a
                points[kb] = b
            }
        }
        var offset = 0
        while (offset + 18 <= vertices.size) {
            val a = Pt(vertices[offset], vertices[offset + 1])
            val b = Pt(vertices[offset + 6], vertices[offset + 7])
            val c = Pt(vertices[offset + 12], vertices[offset + 13])
            addEdge(a, b)
            addEdge(b, c)
            addEdge(c, a)
            offset += 18
        }
        if (triple.isEmpty()) return emptyList()
        val adjacency = HashMap<String, MutableList<String>>()
        triple.forEach { (ek, _) ->
            val parts = ek.split("|")
            adjacency.getOrPut(parts[0]) { ArrayList() }.add(parts[1])
            adjacency.getOrPut(parts[1]) { ArrayList() }.add(parts[0])
        }
        val used = HashSet<String>()
        fun edgeKey(a: String, b: String): String = if (a < b) "$a|$b" else "$b|$a"
        var start = adjacency.keys.firstOrNull { adjacency[it]?.size == 1 } ?: adjacency.keys.first()
        val loop = ArrayList<String>()
        var current = start
        var previous: String? = null
        while (true) {
            loop.add(current)
            val next = adjacency[current]?.firstOrNull { it != previous && edgeKey(current, it) !in used }
                ?: adjacency[current]?.firstOrNull { edgeKey(current, it) in used && it == start && loop.size >= 3 }
                ?: break
            if (next == start) break
            used.add(edgeKey(current, next))
            previous = current
            current = next
            if (loop.size > adjacency.size + 1) break
        }
        if (loop.size < 3) return emptyList()
        val result = ArrayList<Float>(loop.size * 2)
        for (k in loop) {
            val p = points[k] ?: return emptyList()
            result.add(p.x)
            result.add(p.y)
        }
        return result
    }

    private fun JsonObject.floatOr(name: String, default: Float): Float {
        val el = get(name) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asFloat else default
    }

    private fun JsonObject.intOr(name: String, default: Int): Int {
        val el = get(name) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asInt else default
    }

    private fun JsonObject.intAny(vararg names: String): Int? {
        for (n in names) {
            val el = get(n) ?: continue
            if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) return el.asInt
        }
        return null
    }

    private fun JsonObject.boolOr(name: String, default: Boolean): Boolean {
        val el = get(name) ?: return default
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) el.asBoolean else default
    }

    private fun JsonObject.stringOr(name: String): String? {
        val el = get(name) ?: return null
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isString) el.asString else null
    }

    private fun JsonObject.boolAny(vararg names: String): Boolean? {
        for (n in names) {
            val el = get(n) ?: continue
            if (el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) return el.asBoolean
        }
        return null
    }

    private fun JsonArray.floatList(): List<Float> {
        val result = ArrayList<Float>(size())
        for (el in this) {
            if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return emptyList()
            val v = el.asFloat
            if (!v.isFinite()) return emptyList()
            result.add(v)
        }
        return result
    }
}
