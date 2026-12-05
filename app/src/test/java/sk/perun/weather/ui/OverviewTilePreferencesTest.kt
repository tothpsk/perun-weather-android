package sk.perun.weather.ui

import org.junit.Assert.*
import org.junit.Test

class OverviewTilePreferencesTest : ResourceStringsTestBase() {
    @Test fun defaultsShowAll() { assertEquals(OverviewTileId.entries.toSet(),overviewTileSelection(null)) }
    @Test fun emptySelectionStaysEmpty() { assertTrue(overviewTileSelection(emptySet()).isEmpty()) }
    @Test fun explicitKeysAreNotTranslatedTitles() { assertEquals(setOf(OverviewTileId.Wind,OverviewTileId.Sun),overviewTileSelection(setOf("wind","sun"))) }
    @Test fun unknownKeysDoNotEnableTiles() { assertEquals(setOf(OverviewTileId.Uv),overviewTileSelection(setOf("uv","unknown"))) }
    @Test fun identifiersAreUnique() { assertEquals(OverviewTileId.entries.size,OverviewTileId.entries.map { it.key }.toSet().size) }
    @Test fun fireDangerTileIsAddedOnceToCustomSelections() {
        assertNull(migrateTileSelection(null,false))
        assertEquals(setOf("wind","fire_danger"),migrateTileSelection(setOf("wind"),false))
        // After the first read a hidden tile stays hidden.
        assertEquals(setOf("wind"),migrateTileSelection(setOf("wind"),true))
        assertTrue(OverviewTileId.FireDanger in overviewTileSelection(null))
        assertTrue("fire_danger" in defaultOverviewTileOrder())
    }
}
