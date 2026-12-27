package com.geomme.geomre

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.geomme.geomre.data.DrawingRepository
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
    fun seedsSampleOnceAndPersistsIndex() {
        val repository = DrawingRepository(context)
        repository.ensureSeed()
        val items = repository.list()
        assertEquals(1, items.size)
        val sample = repository.load(items[0].id)
        assertNotNull(sample)
        assertEquals(16, sample!!.shapes.size)

        // A new repository instance must see the persisted index.
        val reloaded = DrawingRepository(context).list()
        assertEquals(1, reloaded.size)
        assertEquals(items[0].id, reloaded[0].id)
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
}
