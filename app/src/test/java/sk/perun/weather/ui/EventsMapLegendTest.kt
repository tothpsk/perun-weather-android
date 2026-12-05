package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventsMapLegendTest : ResourceStringsTestBase() {
    @Test fun magnitudeTypeOnlyInTheDetail() {
        // Different methods, not convertible: the type and its short name only in the Magnitude cell of the detail.
        assertEquals("4,6 (mb, objemové vlny)",magnitudeDetail(4.6,"mb"))
        assertEquals("3,1 (ML, lokálna (Richter))",magnitudeDetail(3.1,"ml"))
        assertEquals("5,2 (Ms, povrchové vlny)",magnitudeDetail(5.2,"ms"))
        assertEquals("6,0 (Mww, momentová magnitúda)",magnitudeDetail(6.0,"mww"))
        assertEquals("6,0 (Mw, momentová magnitúda)",magnitudeDetail(6.0,"Mw"))
        assertEquals("4,4 (Mwr, momentová magnitúda)",magnitudeDetail(4.4,"mwr"))
        assertEquals("2,0 (Md, z trvania)",magnitudeDetail(2.0,"md"))
        assertEquals("4,6 (Mh)",magnitudeDetail(4.6,"mh"))
        assertEquals("4,6",magnitudeDetail(4.6,null)); assertEquals("4,6",magnitudeDetail(4.6," "))
        assertEquals(null,magnitudeTypeName("mh"))
    }

    @Test fun quakeMarker() {
        // About the size of the lightning bolt (13 px), a little bigger for stronger earthquakes, at most 16 px.
        assertEquals(BoltPx,quakeDotPx(0.5),0.0); assertEquals(BoltPx,quakeDotPx(null),0.0)
        assertTrue(quakeDotPx(6.2)>quakeDotPx(2.8)); assertEquals(8.0,quakeDotPx(9.0),0.0)
        assertEquals(7.5,quakeDotPx(5.0),1e-9)
        // Dark seismogram on the light colours, white on the dark red and magenta.
        assertEquals(GlyphDark,glyphOn(0xFF9CCC65)); assertEquals(GlyphDark,glyphOn(0xFFD4E157)); assertEquals(GlyphDark,glyphOn(0xFFFFB74D))
        assertEquals(GlyphLight,glyphOn(0xFFE53935)); assertEquals(GlyphLight,glyphOn(0xFFAD1457))
        assertEquals(GlyphDark,glyphOn(QuakeOutsideArgb))
        val e=NearbyEvent(NearbyKind.Earthquake,"q1",java.time.Instant.EPOCH,48.0,17.0,20.0,180.0,"Slovakia",5.4,5.0,EmscSource)
        val items=quakeMapItems(listOf(e,e.copy(id="q2")),setOf("q1"))
        assertEquals(listOf("q2","q1"),items.map { it.getString("id") })
        assertEquals(GlyphLight,items[1].getString("g")); assertEquals("#E53935",items[1].getString("c"))
        assertEquals(GlyphDark,items[0].getString("g")); assertEquals("#9AA6B7",items[0].getString("c"))
    }

    @Test fun attributionOfTheSelectedSources() {
        val all=mapAttribution(listOf(LibreWxrSource,UsgsSource,EmscSource))
        assertEquals(listOf("EMSC","USGS","LibreWXR (EUMETSAT, NOAA)"),(0 until all.length()).map { all.getJSONObject(it).getString("name") })
        assertEquals(listOf("https://www.emsc-csem.org/","https://earthquake.usgs.gov/","https://librewxr.net/"),(0 until all.length()).map { all.getJSONObject(it).getString("url") })
        assertEquals(1,mapAttribution(listOf(LibreWxrSource)).length())
        assertEquals(0,mapAttribution(emptyList()).length())
    }

    @Test fun legendShowsTheColoursUsed() {
        val both=mapLegend(true,true,1000)
        val q=both.getJSONObject("quake").getJSONArray("bands")
        assertEquals(listOf("< 2","2–3","3–4","4–5","5–6","≥ 6"),(0 until q.length()).map { q.getJSONObject(it).getString("t") })
        assertEquals(listOf("#9CCC65","#D4E157","#FFB74D","#FF7043","#E53935","#AD1457"),(0 until q.length()).map { q.getJSONObject(it).getString("c") })
        val b=both.getJSONObject("bolt").getJSONArray("bands")
        assertEquals(listOf("#FF5252","#FFD54F","#9AA6B7"),(0 until b.length()).map { b.getJSONObject(it).getString("c") })
        assertEquals(listOf("do 15 min","15–30 min","nad 30 min"),(0 until b.length()).map { b.getJSONObject(it).getString("t") })
        assertEquals("Prerušovaný kruh: zvolená oblasť, 1000 km",both.getString("area"))
        assertEquals("#9AA6B7",both.getJSONObject("outside").getString("c"))
        val quakesOnly=mapLegend(true,false,300)
        assertTrue(quakesOnly.has("quake")); assertFalse(quakesOnly.has("bolt"))
    }
}
