package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsSettingsTest {
    private val now=Instant.parse("2026-12-12T12:00:00Z")
    private fun ev(type: GdacsType,level: GdacsLevel,from: Instant=now.minusSeconds(3600),kmh: Double?=null)=
        GdacsEvent(type,type.code+":1",1,level,"X","",0.0,0.0,from,now,null,null,true,null,100.0,0.0,kmh,kmh?.let { "km/h" })

    @Test fun eachTypeHasItsFilters() {
        val all=GdacsSettings()
        assertTrue(all.shows(ev(GdacsType.Volcano,GdacsLevel.Green),now)); assertTrue(all.shows(ev(GdacsType.Flood,GdacsLevel.Green,now.plusSeconds(86400)),now))
        val s=GdacsSettings(volcanoLevel=1,floodCurrent=true,cycloneCategory=3)
        assertFalse(s.shows(ev(GdacsType.Volcano,GdacsLevel.Green),now)); assertTrue(s.shows(ev(GdacsType.Volcano,GdacsLevel.Orange),now))
        assertFalse(s.shows(ev(GdacsType.Flood,GdacsLevel.Red,now.plusSeconds(86400)),now)); assertTrue(s.shows(ev(GdacsType.Flood,GdacsLevel.Green),now))
        assertFalse(s.shows(ev(GdacsType.Cyclone,GdacsLevel.Red,kmh=150.0),now)); assertTrue(s.shows(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=190.0),now))
        assertEquals(listOf("TC:1"),selectGdacs(listOf(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=190.0)),s,now).map { it.id })
        assertTrue(selectGdacs(listOf(ev(GdacsType.Cyclone,GdacsLevel.Red,kmh=150.0)),s,now).isEmpty())
    }
}
