package sk.perun.weather.ui

import sk.perun.weather.R
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsMapTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private fun ev(type: GdacsType,n: Long,level: GdacsLevel,hoursAgo: Long,name: String="",country: String="")=
        GdacsEvent(type,type.code+":"+n,1,level,name,country,10.0,20.0,now.minusSeconds(hoursAgo*3600),now,null,null,true,null,500.0,0.0)

    @Test fun markers() {
        val red=ev(GdacsType.Cyclone,1,GdacsLevel.Red,9); val green=ev(GdacsType.Flood,2,GdacsLevel.Green,1); val far=ev(GdacsType.Volcano,3,GdacsLevel.Red,2)
        val items=gdacsMapItems(listOf(red,green,far),setOf(red.id,green.id))
        // Outside first, then weaker before stronger: the red event of the radius is drawn on top.
        assertEquals(listOf("VO:3","FL:2","TC:1"),items.map { it.getString("id") })
        assertTrue(items.all { it.getString("k")=="g" })
        assertEquals(listOf(false,true,true),items.map { it.getBoolean("in") })
        assertEquals(listOf(cssColor(QuakeOutsideArgb),"#66BB6A","#EF5350"),items.map { it.getString("c") })
        assertEquals(listOf(VolcanoGlyphD,FloodGlyphD,CycloneGlyphD),items.map { it.getString("d") })
        // One size for every level: the level is the colour of the fill.
        assertTrue(items.all { it.getDouble("r")==GdacsPx })
        // Under the other markers.
        val q=JSONObject().put("k","q"); val l=JSONObject().put("k","l"); val f=JSONObject().put("k","f")
        val json=JSONArray(eventsMapJson(listOf(q),listOf(l),listOf(f),items))
        assertEquals(listOf("g","g","g","q","f","l"),(0 until json.length()).map { json.getJSONObject(it).getString("k") })
    }

    @Test fun popup() {
        val named=JSONObject(gdacsPopupJson(ev(GdacsType.Cyclone,1,GdacsLevel.Orange,3,"BERTRAND-27","Madagascar"),"11. 12. 11:00",4))
        assertEquals("BERTRAND-27",named.getString("title")); assertEquals("Madagascar",named.getString("country"))
        assertEquals(uiText(R.string.events_gdacs_cyclone),named.getString("mag")); assertEquals(" \u00B7 ",named.getString("sep")); assertEquals("#FFA726",named.getString("c"))
        assertEquals("11. 12. 11:00",named.getString("time"))
        assertEquals(CycloneGlyphD,named.getString("icon")); assertEquals(4,named.getInt("tick")); assertEquals("TC:1",named.getString("id"))
        assertEquals(GdacsPx,named.getDouble("r"),0.0)
        // The country is the title: not repeated. No name and no country: the type is the title and is not repeated either.
        val flood=JSONObject(gdacsPopupJson(ev(GdacsType.Flood,2,GdacsLevel.Green,3,"","Indonesia"),"t",1))
        assertEquals("Indonesia",flood.getString("title")); assertEquals("",flood.getString("country"))
        val bare=JSONObject(gdacsPopupJson(ev(GdacsType.Volcano,3,GdacsLevel.Red,3),"t",1))
        assertEquals(uiText(R.string.events_gdacs_volcano),bare.getString("title")); assertEquals("t",bare.getString("time")); assertEquals("",bare.getString("mag")); assertEquals("",bare.getString("sep"))
    }

    @Test fun oneSizeAndThePill() {
        // Earthquakes, bolts and flames keep their size; a disaster is as large as the strongest earthquake.
        assertEquals(6.5,BoltPx,0.0); assertEquals(BoltPx,FlamePx,0.0); assertEquals(BoltPx,quakeDotPx(null),0.0)
        assertEquals(8.0,GdacsPx,0.0); assertEquals(GdacsPx,quakeDotPx(9.0),0.0)
        // Every disaster sits in a disc: nothing tells the page to draw a filled icon.
        assertTrue(gdacsMapItems(listOf(ev(GdacsType.Cyclone,1,GdacsLevel.Red,1)),emptySet()).none { it.has("f") })
        // The flood is three waves, the cyclone one spiral line; outlines of M and C only, which the page can measure.
        assertEquals(3,FloodGlyphD.split("M ").size-1); assertEquals(1,CycloneGlyphD.split("M ").size-1)
        assertTrue(Regex("[A-Za-z]").findAll(FloodGlyphD+CycloneGlyphD).all { it.value in setOf("M","C") })
        // The pill of the type: an enlarged megaphone to the right, its body and its handle without sound arcs, outlines only.
        assertEquals(2,DisasterGlyphD.split("M ").size-1)
        // In a popup the icon starts where the text of the first line starts.
        val html=sequenceOf(java.io.File("src/main/assets/map/events_map.html"),java.io.File("app/src/main/assets/map/events_map.html")).first { it.exists() }.readText()
        assertTrue(html.contains("function iconLeft(d)"))
    }

    @Test fun legend() {
        val d=mapLegend(false,false,1000,false,true).getJSONObject("disaster")
        assertEquals(3,d.getJSONArray("types").length()); assertEquals(3,d.getJSONArray("bands").length())
        assertEquals(VolcanoGlyphD,d.getJSONArray("types").getJSONObject(0).getString("d"))
        assertEquals(listOf("#66BB6A","#FFA726","#EF5350"),(0 until 3).map { d.getJSONArray("bands").getJSONObject(it).getString("c") })
        assertFalse(mapLegend(true,true,1000,true).has("disaster"))
        assertEquals(uiText(R.string.events_legend_world_disasters),worldNote(false,false,false,true))
        assertNull(worldNote(false,false,false))
        assertTrue(mapLegend(true,false,1000,false,true).getString("world").contains(uiText(R.string.events_legend_world_disasters)))
    }
}
