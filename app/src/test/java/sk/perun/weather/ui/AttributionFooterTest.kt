package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AttributionFooterTest {
    @Test fun footerNamesTheSourcesOfTheScreenShortly() {
        fun labels(o: Boolean,m: Boolean,e: Boolean)=footerSources(o,m,e).map { it.label }
        // Short names only; the licences and the full credits are in the More sheet.
        assertEquals(listOf("Open-Meteo","MeteoAlarm","EFFIS"),labels(true,true,true))
        // Alerts without the local estimates: no Open-Meteo data on the screen.
        assertEquals(listOf("MeteoAlarm","EFFIS"),labels(false,true,true))
        assertEquals(listOf("Open-Meteo"),labels(true,false,false))
        assertEquals(emptyList<String>(),labels(false,false,false))
        assertEquals(EffisLicence,footerSources(false,false,true).single().url)
        assertEquals("https://forest-fire.emergency.copernicus.eu/about-effis/data-license",EffisLicence)
    }

    @Test fun footerWrapsAtTheSeparatorsOntoAsManyLinesAsNeeded() {
        // Open-Meteo, MeteoAlarm, EFFIS, More with a separator of 10.
        val w=listOf(80,80,40,40)
        assertEquals(listOf(listOf(0,1,2,3)),footerLines(w,10,270))
        assertEquals(listOf(listOf(0,1,2),listOf(3)),footerLines(w,10,269))
        assertEquals(listOf(listOf(0,1),listOf(2,3)),footerLines(w,10,200))
        assertEquals(listOf(listOf(0),listOf(1),listOf(2,3)),footerLines(w,10,90))
        // An item wider than the line still gets its own line, never dropped.
        assertEquals(listOf(listOf(0),listOf(1)),footerLines(listOf(300,40),10,100))
        assertEquals(emptyList<List<Int>>(),footerLines(emptyList(),10,100))
    }
}
