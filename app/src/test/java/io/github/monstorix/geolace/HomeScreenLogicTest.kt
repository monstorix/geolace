package io.github.monstorix.geolace

import io.github.monstorix.geolace.data.DrawingMeta
import io.github.monstorix.geolace.ui.HomeSortOrder
import io.github.monstorix.geolace.ui.filterAndSortDrawings
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeScreenLogicTest {
    private val items = listOf(
        DrawingMeta("a", "湖畔习作", 10L, 10L),
        DrawingMeta("b", "Alpha", 20L, 20L),
        DrawingMeta("c", "beta", 30L, 30L),
        DrawingMeta("d", "Alpha", 40L, 40L)
    )

    @Test
    fun filtersByTitleCaseInsensitivelyAndTrimsQuery() {
        assertEquals(listOf("d", "b"), filterAndSortDrawings(items, "  ALP ", HomeSortOrder.RECENT).map { it.id })
        assertEquals(listOf("a"), filterAndSortDrawings(items, "湖", HomeSortOrder.RECENT).map { it.id })
        assertEquals(4, filterAndSortDrawings(items, "   ", HomeSortOrder.RECENT).size)
    }

    @Test
    fun sortsByRecentOrNameWithStableTieBreaks() {
        assertEquals(listOf("d", "c", "b", "a"), filterAndSortDrawings(items, "", HomeSortOrder.RECENT).map { it.id })
        assertEquals(listOf("d", "b", "c", "a"), filterAndSortDrawings(items, "", HomeSortOrder.NAME).map { it.id })
    }
}
