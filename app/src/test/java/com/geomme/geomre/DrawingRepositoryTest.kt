package com.geomme.geomre

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.geomme.geomre.data.DrawingRepository
import com.geomme.geomre.data.SampleDrawing
import com.geomme.geomre.io.GmmCodec
import com.geomme.geomre.model.DrawingFile
import com.geomme.geomre.model.GeoShape
import com.geomme.geomre.model.ShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        assertEquals(16, sample.shapes.size)
        assertEquals(9, sample.shapes.count { it.shapeType == ShapeType.ARC })
        assertEquals(6, sample.shapes.count { it.shapeType == ShapeType.POLYGON })
        assertEquals(1, sample.shapes.count { it.shapeType == ShapeType.CIRCLE })
        assertEquals(-10453621, sample.bgColor)
    }

    @Test
    fun freshHomeDoesNotAutoSeedSampleDrawing() {
        val repository = DrawingRepository(context)
        repository.removeLegacyAutoSeed()
        assertTrue(repository.list().isEmpty())
    }

    @Test
    fun legacyAutoSeedIsRemovedOnlyWhenUntouched() {
        val repository = DrawingRepository(context)
        val untouched = repository.create("Chick tutorial", SampleDrawing.load(context))
        assertEquals(16, repository.load(untouched.id)!!.shapes.size)
        repository.removeLegacyAutoSeed()
        assertTrue(repository.list().isEmpty())

        // The migration runs once; a drawing created later is never auto-deleted.
        val later = repository.create("Chick tutorial", SampleDrawing.load(context))
        repository.removeLegacyAutoSeed()
        assertEquals(listOf(later.id), repository.list().map { it.id })
    }

    @Test
    fun editedLegacySampleIsKept() {
        val repository = DrawingRepository(context)
        val edited = SampleDrawing.load(context).copy(bgColor = 0xFF000000.toInt())
        val meta = repository.create("Chick tutorial", edited)
        repository.removeLegacyAutoSeed()
        assertEquals(listOf(meta.id), repository.list().map { it.id })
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
        assertNotNull(reopened.load(trashed.id))

        reopened.restore(trashed.id)
        assertEquals(2, reopened.list().size)
        assertTrue(reopened.trash().isEmpty())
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
}
