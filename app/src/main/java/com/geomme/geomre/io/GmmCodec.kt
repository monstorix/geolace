package com.geomme.geomre.io

import com.geomme.geomre.geometry.Palettes
import com.geomme.geomre.model.DEFAULT_BACKGROUND
import com.geomme.geomre.model.DEFAULT_COLOR
import com.geomme.geomre.model.DrawingFile
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.InkState
import com.geomme.geomre.model.InkStroke
import com.geomme.geomre.model.PalettePrefs
import com.geomme.geomre.model.ShapeType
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
 * Version 3 keeps the complete version 2 shape, palette, colour-filter and camera fields and
 * adds an `ink` layer of freehand strokes with optional X/Y mirroring. Readers accept every
 * earlier geometry layout (missing `points` are recovered from tessellated `vertices`) and
 * version 2 files decode with an empty ink layer. Writers always emit version 3, normalise
 * the camera to fine world units (scale=1, maxZoom=100000) and also emit the short palette keys.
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
        val inkElement = root.get("ink")
        val ink = parseInk(inkElement)
        val version = if (sourceVersion >= 3 || (inkElement?.isJsonObject == true && inkElement.asJsonObject.has("strokes"))) 3 else 2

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
            version = version,
            ink = ink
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
                add("points", JsonArray().apply { shape.points.forEach { add(it) } })
                addProperty("SegmentFlag", shape.segmentFlag)
                addProperty("color", shape.color)
                addProperty("deleted", false)
                addProperty("shapeType", shape.shapeType)
                addProperty("vertexFormat", shape.vertexFormat)
            })
        }
        root.add("shapeArray", JsonObject().apply { add("shapeArray", shapes) })
        root.addProperty("bgColor", file.bgColor)
        root.addProperty("color", file.color)
        root.addProperty("maxZoom", 100000f)
        root.addProperty("scale", 1f)
        root.addProperty("surfaceChanged", true)
        root.addProperty("version", 3)
        root.addProperty("zoom", file.zoom)
        root.add("ink", JsonObject().apply {
            addProperty("mirror", file.ink.mirror.coerceIn(0, 3))
            add("strokes", JsonArray().apply {
                file.ink.strokes.forEach { stroke ->
                    if (stroke.points.size < 4 || stroke.points.size % 2 != 0) return@forEach
                    if (stroke.points.any { !it.isFinite() }) return@forEach
                    add(JsonObject().apply {
                        add("points", JsonArray().apply { stroke.points.forEach { add(it) } })
                        addProperty("color", stroke.color)
                        addProperty("thickness", stroke.thickness.takeIf { it.isFinite() && it > 0f } ?: 5f)
                        addProperty("closed", stroke.closed)
                    })
                }
            })
        })
        val filter = file.colorFilter.map { it }.toMutableList()
        while (filter.size < Palettes.defaultColorFilter.size) filter.add(false)
        root.add("colorFilter", JsonObject().apply {
            add("a", JsonArray().apply { filter.forEach { add(it) } })
        })
        return gson.toJson(root)
    }

    private fun parseInk(element: JsonElement?): InkState {
        if (element == null || element.isJsonNull) return InkState()
        val strokesArray: JsonArray
        val mirror: Int
        when {
            element.isJsonArray -> {
                strokesArray = element.asJsonArray
                mirror = InkState.MIRROR_NONE
            }
            element.isJsonObject -> {
                val obj = element.asJsonObject
                mirror = obj.intOr("mirror", InkState.MIRROR_NONE).coerceIn(0, 3)
                strokesArray = obj.get("strokes")?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()
            }
            else -> return InkState()
        }
        val strokes = ArrayList<InkStroke>()
        strokesArray.forEach { el ->
            if (!el.isJsonObject) return@forEach
            val obj = el.asJsonObject
            val points = obj.get("points")?.takeIf { it.isJsonArray }?.asJsonArray?.inkPoints()
            if (points != null && points.size >= 4) {
                val thickness = obj.floatOr("thickness", 5f)
                strokes.add(
                    InkStroke(
                        points = points,
                        color = obj.intOr("color", DEFAULT_COLOR),
                        thickness = if (thickness.isFinite() && thickness > 0f) thickness else 5f,
                        closed = obj.boolOr("closed", false)
                    )
                )
            }
        }
        return InkState(strokes = strokes, mirror = mirror)
    }

    private fun JsonArray.inkPoints(): List<Float>? {
        if (size() < 4 || size() % 2 != 0) return null
        val result = ArrayList<Float>(size())
        for (el in this) {
            if (!el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
            val v = el.asFloat
            if (!v.isFinite()) return null
            result.add(v)
        }
        return result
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
        val flag = obj.intAny("SegmentFlag", "segmentFlag") ?: 0
        var points = obj.get("points")?.takeIf { it.isJsonArray }?.asJsonArray?.floatList() ?: emptyList()
        if (points.size < 2) {
            val vertices = obj.get("vertices")?.takeIf { it.isJsonArray }?.asJsonArray?.floatList() ?: emptyList()
            points = recoverFromVertices(shapeType, flag, vertices)
        }
        if (points.isEmpty()) return null
        if (obj.boolOr("deleted", false)) return null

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
        return GeoShape(
            points = points,
            segmentFlag = if (type == ShapeType.ARC) flag else 0,
            color = obj.intOr("color", DEFAULT_COLOR),
            deleted = false,
            shapeType = type,
            vertexFormat = vertexFormat
        )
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
