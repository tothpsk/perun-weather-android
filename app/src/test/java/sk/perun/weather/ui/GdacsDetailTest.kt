package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import java.time.Instant

class GdacsDetailTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private val letters={ b: Double -> if (b<22.5 || b>=337.5) "S" else "V" }
    private fun ev(type: GdacsType,kmh: Double?=null)=
        GdacsEvent(type,type.code+":1",3,GdacsLevel.Orange,"X","Brazil",10.0,20.0,now.minusSeconds(3600),now,null,null,true,null,500.0,0.0,kmh,kmh?.let { "km/h" })

    @Test fun theDetailIsRead() {
        val json="{\"properties\":{\"additionalinfos\":{\"vei\":\"6\"},\"sendai\":[{\"sendainame\":\"dead\",\"sendaivalue\":\"90\"},{\"sendainame\":\"deaths\",\"sendaivalue\":\"6\"},{\"sendainame\":\"displaced\",\"sendaivalue\":\"15632\"},{\"sendainame\":\"affected\",\"sendaivalue\":\"48\"}],\"impacts\":[{\"resource\":{\"buffer74\":\"https://www.gdacs.org/gdacsapi/api/export/getimpact?id=1\"}}]}}"
        val a=parseGdacsDetail(json)
        assertEquals(6,a.detail.vei); assertEquals(96L,a.detail.deaths); assertEquals(15632L,a.detail.displaced)
        assertEquals("https://www.gdacs.org/gdacsapi/api/export/getimpact?id=1",a.buffer74)
        val none=parseGdacsDetail("{\"properties\":{\"additionalinfos\":{},\"sendai\":[{\"sendainame\":\"affected\",\"sendaivalue\":\"1\"}]}}").detail
        assertNull(none.vei); assertNull(none.deaths); assertNull(none.displaced)
    }

    @Test fun populationAndTrack() {
        assertEquals(1528757L,parseGdacsPopulation("{\"datums\":[{\"datum\":[{\"scalars\":{\"scalar\":[{\"name\":\"SUMPOP50.0\",\"value\":\"1528757\"}]}}]}]}"))
        assertNull(parseGdacsPopulation("{}"))
        val g="{\"features\":[{\"geometry\":{\"type\":\"Point\",\"coordinates\":[1,2]},\"properties\":{\"Class\":\"Point_Centroid\"}},{\"geometry\":{\"type\":\"LineString\",\"coordinates\":[[-166.0,-10.2],[-166.0,-10.9]]},\"properties\":{\"Class\":\"Line_Line_0\"}}]}"
        assertEquals(listOf(listOf(-10.2 to -166.0,-10.9 to -166.0)),parseGdacsTrack(g))
    }

    @Test fun pillsAndCells() {
        assertEquals("Kat. 1",gdacsPill(ev(GdacsType.Cyclone,148.1),null,true)); assertEquals("Kat. 4",gdacsPill(ev(GdacsType.Cyclone,211.1),null,false))
        assertEquals("TB",gdacsPill(ev(GdacsType.Cyclone,90.0),null,true)); assertEquals("TD",gdacsPill(ev(GdacsType.Cyclone,50.0),null,true))
        assertEquals("VEI 6",gdacsPill(ev(GdacsType.Volcano),GdacsDetail(vei=6),true)); assertEquals("Sopka",gdacsPill(ev(GdacsType.Volcano),GdacsDetail(vei=6),false))
        assertEquals("Oran\u017eov\u00e1",gdacsPill(ev(GdacsType.Volcano),null,true)); assertEquals("Povode\u0148",gdacsPill(ev(GdacsType.Flood),null,false))
        val flood=gdacsCells(ev(GdacsType.Flood),{ it.toString() },letters,null,GdacsDetail(deaths=96,displaced=15632)).first
        assertEquals(listOf("Poloha","Regi\u00f3n","Obete","Vys\u00eddlen\u00ed"),flood.map { it.label }); assertEquals("15\u00A0632",flood[3].value)
        assertEquals(listOf("Poloha","Zasiahnut\u00e9 krajiny","Zasiahnut\u00e9 obyvate\u013estvo"),gdacsCells(ev(GdacsType.Cyclone,148.0),{ it.toString() },letters,null,GdacsDetail(exposed=1528757)).first.map { it.label })
        assertEquals(listOf("Poloha","Regi\u00f3n","Max. explozivita"),gdacsCells(ev(GdacsType.Volcano),{ it.toString() },letters,null,GdacsDetail(vei=6)).first.map { it.label })
        assertEquals("500 km S \u00b7 Brazil \u00b7 pred 1 h",gdacsSubtitle(ev(GdacsType.Cyclone,148.0),now,letters))
    }

    @Test fun theTrackGoesToTheMap() {
        val e=ev(GdacsType.Cyclone,148.0)
        val o=gdacsMapItems(listOf(e),setOf(e.id),mapOf(e.id to GdacsDetail(track=listOf(listOf(1.0 to 2.0,3.0 to 4.0))))).single()
        assertEquals(1,o.getJSONArray("trk").length()); assertEquals(3.0,o.getJSONArray("trk").getJSONArray(0).getJSONArray(1).getDouble(0),0.0)
        assertTrue(!gdacsMapItems(listOf(e),setOf(e.id)).single().has("trk"))
    }
}
