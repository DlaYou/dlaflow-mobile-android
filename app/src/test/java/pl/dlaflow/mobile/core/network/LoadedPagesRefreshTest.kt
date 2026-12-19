package pl.dlaflow.mobile.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class LoadedPagesRefreshTest {
    private data class Page(val items: List<Int>, val next: String?, val total: Int)

    @Test
    fun refreshesTheLoadedRangeWithNewCursorsAndFirstPageMetadata() {
        val first = Page(listOf(4, 3), "fresh", 42)
        val requested = mutableListOf<String>()
        val refreshed = refreshLoadedPages(
            first, 4, Page::items, Page::next, { it },
            load = { cursor ->
                requested += cursor
                Page(listOf(2, 1), "more", 99)
            },
            combine = { page, items, next -> page.copy(items = items, next = next) },
        )
        assertEquals(listOf("fresh"), requested)
        assertEquals(Page(listOf(4, 3, 2, 1), "more", 42), refreshed)
    }

    @Test
    fun stopsWhenTheServerRepeatsACursor() {
        val first = Page(listOf(4, 3), "fresh", 42)
        val refreshed = refreshLoadedPages(
            first, 4, Page::items, Page::next, { it },
            load = { Page(listOf(3), "fresh", 42) },
            combine = { page, items, next -> page.copy(items = items, next = next) },
        )
        assertEquals(Page(listOf(4, 3), null, 42), refreshed)
    }
}
