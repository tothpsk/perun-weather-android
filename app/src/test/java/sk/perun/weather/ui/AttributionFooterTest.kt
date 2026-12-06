package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AttributionFooterTest {
    @Test fun footerNamesTheSourcesOfTheScreen() {
        fun labels(o: Boolean,m: Boolean,e: Boolean)=footerSources(o,m,e).map { it.label }
        // Now with MeteoAlarm alerts and the fire danger tile.
        assertEquals(listOf("Open-Meteo (CC BY 4.0)","EUMETNET – MeteoAlarm","EFFIS (CC BY 4.0)"),labels(true,true,true))
        // Alerts without the local estimates: no Open-Meteo data on the screen.
        assertEquals(listOf("EUMETNET – MeteoAlarm","EFFIS (CC BY 4.0)"),labels(false,true,true))
        assertEquals(listOf("Open-Meteo (CC BY 4.0)"),labels(true,false,false))
        assertEquals(emptyList<String>(),labels(false,false,false))
        assertEquals(EffisLicence,footerSources(false,false,true).single().url)
        assertEquals("https://forest-fire.emergency.copernicus.eu/about-effis/data-license",EffisLicence)
    }
}
