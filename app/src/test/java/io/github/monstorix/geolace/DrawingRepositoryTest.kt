package io.github.monstorix.geolace

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.monstorix.geolace.data.DrawingRepository
import io.github.monstorix.geolace.data.SampleDrawing
import io.github.monstorix.geolace.io.GmmCodec
import io.github.monstorix.geolace.model.DrawingFile
import io.github.monstorix.geolace.model.GeoShape
import io.github.monstorix.geolace.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DrawingRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearLocalStorage() {
        context.filesDir.listFiles()?.forEach { it.deleteRecursively() }
        context.getSharedPreferences("geomme", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun sampleDrawingMatchesOriginalAsset() {
        val sample = SampleDrawing.load(context)
        assertEquals(10, sample.shapes.size)
        assertEquals(2, sample.shapes.count { it.shapeType == ShapeType.ARC })
        assertEquals(3, sample.shapes.count { it.shapeType == ShapeType.POLYGON })
        assertEquals(1, sample.shapes.count { it.shapeType == ShapeType.CIRCLE })
        assertEquals(4, sample.shapes.count { it.shapeType == ShapeType.STROKE })
        assertEquals(-725018, sample.bgColor)
        assertEquals(5, sample.version)
        val strokes = sample.shapes.filter { it.shapeType == ShapeType.STROKE }
        val bottomPath = strokes[0].stroke!!
        assertEquals(2, bottomPath.segments.size)
        assertEquals(true, bottomPath.style.fill)
        assertEquals(0, bottomPath.style.mirrorStyle)
        val middlePath = strokes[1].stroke!!
        assertEquals(2, middlePath.segments.size)
        assertEquals(1, middlePath.style.mirrorStyle)
        val boatPath = strokes[2].stroke!!
        assertEquals(2, boatPath.segments.size)
        assertEquals(4f, boatPath.style.thickness, 0.001f)
        assertEquals(0, boatPath.style.mirrorStyle)
        val ripplePath = strokes[3].stroke!!
        assertEquals(2, ripplePath.segments.size)
        assertEquals(2.5f, ripplePath.style.thickness, 0.001f)
        assertEquals(0, ripplePath.style.mirrorStyle)
    }

    @Test
    fun freshHomeIsEmpty() {
        val repository = DrawingRepository(context)
        assertTrue(repository.list().isEmpty())
    }

    @Test
    fun sampleInkSurvivesSaveLoadAndExport() {
        val repository = DrawingRepository(context)
        val meta = repository.create(SampleDrawing.TITLE, SampleDrawing.load(context))
        val stored = repository.load(meta.id)!!
        assertEquals(4, stored.shapes.count { it.shapeType == ShapeType.STROKE })
        val strokes = stored.shapes.filter { it.shapeType == ShapeType.STROKE }
        assertEquals(2, strokes[2].stroke!!.segments.size)
        assertEquals(2, strokes[3].stroke!!.segments.size)
        assertEquals(1, strokes[1].stroke!!.style.mirrorStyle)
        assertEquals(5, stored.version)
        val gmm = repository.gmmString(meta.id)!!
        assertTrue(gmm.contains("\"shapeType\":3"))
        assertTrue(gmm.contains("\"stroke\""))
        val decoded = GmmCodec.decode(gmm)
        assertEquals(4, decoded.shapes.count { it.shapeType == ShapeType.STROKE })
        assertEquals(2, decoded.shapes.filter { it.shapeType == ShapeType.STROKE }[0].stroke!!.segments.size)
        val svg = repository.svgString(meta.id)!!
        assertTrue(svg.contains("fill=\"none\""))
        val png = repository.pngBytes(meta.id)!!
        assertEquals(0x89.toByte(), png[0])
    }

    @Test
    fun createSaveDuplicateRenameDeleteAndExport() {
        val repository = DrawingRepository(context)
        val shape = GeoShape(
            points = listOf(0f, 0f, 100f, 0f, 0f, 100f),
            shapeType = ShapeType.POLYGON
        )
        val meta = repository.create(
            "  Triangle  ",
            DrawingFile(shapes = listOf(shape), zoom = 200f)
        )
        assertEquals("Triangle", repository.list().single().title)
        val drawing = repository.load(meta.id)
        assertNotNull(drawing)
        assertEquals(200f, drawing!!.zoom, 0.01f)

        repository.save(meta.id, drawing.copy(bgColor = 0xFF102030.toInt()))
        assertEquals(0xFF102030.toInt(), repository.load(meta.id)!!.bgColor)

        val duplicate = repository.duplicate(meta.id)
        assertNotNull(duplicate)
        assertEquals("Triangle copy", duplicate!!.title)
        assertEquals(2, repository.list().size)

        repository.rename(duplicate.id, "Renamed")
        val renamed = repository.list().first { it.id == duplicate.id }
        assertEquals("Renamed", renamed.title)

        // Exporters must work from the repository path.
        val gmm = repository.gmmString(meta.id)
        assertNotNull(gmm)
        assertEquals(1, GmmCodec.decode(gmm!!).shapes.size)
        val svg = repository.svgString(meta.id)
        assertNotNull(svg)
        assertTrue(svg!!.contains("<polygon"))
        val png = repository.pngBytes(meta.id)
        assertNotNull(png)
        assertTrue(png!!.size > 1000)
        assertEquals(0x89.toByte(), png[0])
        assertEquals(0x50.toByte(), png[1])

        repository.delete(duplicate.id)
        assertNull(repository.load(duplicate.id))
        assertEquals(1, repository.list().size)
        assertFalse(repository.list().any { it.id == duplicate.id })
    }

    @Test
    fun rejectsInvalidImport() {
        val repository = DrawingRepository(context)
        var threw = false
        try {
            repository.importText("not a drawing", "Bad")
        } catch (_: Exception) {
            threw = true
        }
        assertTrue(threw)
        assertTrue(repository.list().isEmpty())
    }

    @Test
    fun archiveMovesDrawingToTrashAndRestoreBringsItBack() {
        val repository = DrawingRepository(context)
        val keep = repository.create("Keep")
        val trashed = repository.create("Trashed")
        repository.archive(trashed.id)

        assertEquals(listOf(keep.id), repository.list().map { it.id })
        assertTrue(repository.trash().none { it.id == keep.id })

        val reopened = DrawingRepository(context)
        assertEquals(listOf(trashed.id), reopened.trash().map { it.id })
        assertTrue(reopened.trash().single().archivedAt > 0L)
        assertNotNull(reopened.load(trashed.id))

        reopened.restore(trashed.id)
        assertEquals(2, reopened.list().size)
        assertTrue(reopened.trash().isEmpty())
        assertEquals(0L, reopened.list().first { it.id == trashed.id }.archivedAt)
    }

    @Test
    fun emptyTrashRemovesOnlyArchivedDrawings() {
        val repository = DrawingRepository(context)
        val active = repository.create("Active")
        val first = repository.create("First")
        val second = repository.create("Second")
        repository.archive(first.id)
        repository.archive(second.id)

        val reopened = DrawingRepository(context)
        assertEquals(2, reopened.emptyTrash())
        assertEquals(listOf(active.id), reopened.list().map { it.id })
        assertNull(reopened.load(first.id))
        assertNull(reopened.load(second.id))
        assertNotNull(reopened.load(active.id))
        assertTrue(reopened.trash().isEmpty())
    }

    @Test
    fun thumbnailCacheIsReusedAndInvalidated() {
        val repository = DrawingRepository(context)
        val meta = repository.create("Cached", DrawingFile(bgColor = 0xFF112233.toInt()))

        val first = repository.thumbnail(meta.id)!!
        val second = repository.thumbnail(meta.id)!!
        assertSame(first, second)

        repository.save(meta.id, first.copy(bgColor = 0xFF445566.toInt()))
        val updated = repository.thumbnail(meta.id)!!
        assertNotSame(first, updated)
        assertEquals(0xFF445566.toInt(), updated.bgColor)

        repository.delete(meta.id)
        assertNull(repository.thumbnail(meta.id))
    }

    @Test
    fun emptyTrashInvalidatesThumbnailCache() {
        val repository = DrawingRepository(context)
        val meta = repository.create("Cached trash")
        assertNotNull(repository.thumbnail(meta.id))
        repository.archive(meta.id)
        assertEquals(1, repository.emptyTrash())
        assertNull(repository.thumbnail(meta.id))
    }
}
