package io.github.monstorix.geolace.data

import android.content.Context
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.io.GmmCodec
import io.github.monstorix.geolace.io.GmmFormatException
import io.github.monstorix.geolace.io.SvgExporter
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.render.PngExporter
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DrawingMeta(
    val id: String,
    val title: String,
    val createdAt: Long,
    val editedAt: Long,
    val archived: Boolean = false,
    val archivedAt: Long = 0L
)

class DrawingRepository(val context: Context) {
    private val drawingsDir = File(context.filesDir, "drawings").apply { mkdirs() }
    private val indexFile = File(context.filesDir, "index.json")
    private val gson = Gson()
    private val lock = Any()
    private var cachedIndex: MutableList<DrawingMeta>? = null
    private val thumbnailCache = object : LinkedHashMap<String, DrawingFile>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DrawingFile>?): Boolean =
            size > THUMBNAIL_CACHE_SIZE
    }

    private fun fileFor(id: String): File {
        val safe = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        return File(drawingsDir, "$safe.gmm")
    }

    private fun loadIndexLocked(): MutableList<DrawingMeta> {
        cachedIndex?.let { return it }
        val result = ArrayList<DrawingMeta>()
        if (indexFile.exists()) {
            try {
                val arr = JsonParser.parseString(indexFile.readText()).asJsonArray
                arr.forEach { el ->
                    if (!el.isJsonObject) return@forEach
                    val o = el.asJsonObject
                    val id = o.get("id")?.asString ?: return@forEach
                    if (!fileFor(id).exists()) return@forEach
                    result.add(
                        DrawingMeta(
                            id = id,
                            title = o.get("title")?.asString ?: context.getString(R.string.untitled),
                            createdAt = o.get("createdAt")?.asLong ?: System.currentTimeMillis(),
                            editedAt = o.get("editedAt")?.asLong ?: System.currentTimeMillis(),
                            archived = o.get("archived")?.asBoolean ?: false,
                            archivedAt = o.get("archivedAt")?.asLong ?: 0L
                        )
                    )
                }
            } catch (_: Exception) {
                // Fall back to scanning the drawings directory below.
            }
        }
        if (result.isEmpty()) {
            drawingsDir.listFiles { f -> f.isFile && f.name.endsWith(".gmm") }?.forEach { f ->
                val id = f.name.removeSuffix(".gmm")
                result.add(DrawingMeta(id, context.getString(R.string.untitled), f.lastModified(), f.lastModified()))
            }
        }
        result.sortByDescending { it.editedAt }
        cachedIndex = result
        return result
    }

    private fun writeIndexLocked() {
        val arr = JsonArray()
        cachedIndex?.forEach { m ->
            arr.add(JsonObject().apply {
                addProperty("id", m.id)
                addProperty("title", m.title)
                addProperty("createdAt", m.createdAt)
                addProperty("editedAt", m.editedAt)
                addProperty("archived", m.archived)
                addProperty("archivedAt", m.archivedAt)
            })
        }
        val tmp = File(context.filesDir, "index.json.tmp")
        tmp.writeText(gson.toJson(arr))
        if (!tmp.renameTo(indexFile)) {
            indexFile.writeText(gson.toJson(arr))
            tmp.delete()
        }
    }

    fun list(): List<DrawingMeta> = synchronized(lock) {
        ArrayList(loadIndexLocked()).filter { !it.archived }.sortedByDescending { it.editedAt }
    }

    fun trash(): List<DrawingMeta> = synchronized(lock) {
        ArrayList(loadIndexLocked()).filter { it.archived }.sortedByDescending {
            if (it.archivedAt > 0L) it.archivedAt else it.editedAt
        }
    }

    fun load(id: String): DrawingFile? = synchronized(lock) {
        val f = fileFor(id)
        if (!f.exists()) return null
        try {
            GmmCodec.decode(f.readText())
        } catch (_: Exception) {
            null
        }
    }

    /** Cached read for thumbnails; editor keeps using [load] for a fresh mutable model. */
    fun thumbnail(id: String): DrawingFile? = synchronized(lock) {
        thumbnailCache[id]?.let { return@synchronized it }
        val f = fileFor(id)
        if (!f.exists()) return@synchronized null
        try {
            GmmCodec.decode(f.readText()).also { thumbnailCache[id] = it }
        } catch (_: Exception) {
            null
        }
    }

    fun save(id: String, drawing: DrawingFile) = synchronized(lock) {
        val f = fileFor(id)
        val text = GmmCodec.encode(drawing)
        // Capture the index before creating a new file: otherwise a first-run
        // directory scan would see the new .gmm and add a duplicate entry.
        val list = loadIndexLocked()
        val tmp = File(drawingsDir, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) {
            f.writeText(text)
            tmp.delete()
        }
        val idx = list.indexOfFirst { it.id == id }
        val now = System.currentTimeMillis()
        if (idx >= 0) {
            list[idx] = list[idx].copy(editedAt = now)
        } else {
            list.add(DrawingMeta(id, context.getString(R.string.untitled), now, now))
        }
        thumbnailCache.remove(id)
        writeIndexLocked()
    }

    fun create(title: String? = null, drawing: DrawingFile = DrawingFile()): DrawingMeta =
        synchronized(lock) {
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val meta = DrawingMeta(id, (title ?: context.getString(R.string.untitled)).trim().ifBlank { context.getString(R.string.untitled) }, now, now)
            val list = loadIndexLocked()
            fileFor(id).writeText(GmmCodec.encode(drawing))
            list.add(meta)
            writeIndexLocked()
            meta
        }

    fun importText(text: String, title: String): DrawingMeta {
        val drawing = try {
            GmmCodec.decode(text)
        } catch (e: GmmFormatException) {
            throw e
        }
        return create(title, drawing)
    }

    fun rename(id: String, title: String) = synchronized(lock) {
        val list = loadIndexLocked()
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) {
            list[idx] = list[idx].copy(
                title = title.trim().ifBlank { context.getString(R.string.untitled) },
                editedAt = System.currentTimeMillis()
            )
            writeIndexLocked()
        }
    }

    fun duplicate(id: String): DrawingMeta? = synchronized(lock) {
        val list = loadIndexLocked()
        val meta = list.firstOrNull { it.id == id } ?: return null
        val drawing = load(id) ?: return null
        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val copy = DrawingMeta(newId, context.getString(R.string.title_copy, meta.title), now, now)
        fileFor(newId).writeText(GmmCodec.encode(drawing))
        list.add(copy)
        writeIndexLocked()
        copy
    }

    fun delete(id: String) = synchronized(lock) {
        val list = loadIndexLocked()
        fileFor(id).delete()
        thumbnailCache.remove(id)
        if (list.removeAll { it.id == id }) writeIndexLocked()
    }

    fun archive(id: String) = synchronized(lock) {
        val list = loadIndexLocked()
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) {
            list[idx] = list[idx].copy(archived = true, archivedAt = System.currentTimeMillis())
            writeIndexLocked()
        }
    }

    fun restore(id: String) = synchronized(lock) {
        val list = loadIndexLocked()
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) {
            list[idx] = list[idx].copy(archived = false, archivedAt = 0L)
            writeIndexLocked()
        }
    }

    fun emptyTrash(): Int = synchronized(lock) {
        val list = loadIndexLocked()
        val trashed = list.filter { it.archived }
        trashed.forEach {
            fileFor(it.id).delete()
            thumbnailCache.remove(it.id)
        }
        if (trashed.isNotEmpty()) {
            list.removeAll { it.archived }
            writeIndexLocked()
        }
        trashed.size
    }

    fun gmmString(id: String): String? = load(id)?.let { GmmCodec.encode(it) }

    fun svgString(id: String): String? = load(id)?.let {
        SvgExporter.export(it.shapes, it.bgColor)
    }

    fun pngBytes(id: String): ByteArray? {
        val drawing = load(id) ?: return null
        return PngExporter.bytes(drawing.shapes, drawing.bgColor)
    }

    fun safeName(title: String): String {
        val cleaned = title.trim().replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_")
        return cleaned.ifBlank { context.getString(R.string.untitled) }.take(60)
    }

    fun timestampName(): String =
        SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.US).format(Date())

    private companion object {
        const val THUMBNAIL_CACHE_SIZE = 24
    }
}
