package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class FireDangerTest : ResourceStringsTestBase() {
    // A real answer of ecmwf.query GetFeatureInfo (text/html), Bratislava, December.
    private val sample="""<H2>Fire Danger</H2>
<table id="main">
    <tr><td>Fire Weather Index (FWI)</td><td>0.39367679</td></tr>
    <tr><td>Initial Spread Index (ISI)</td><td>1.1398417</td></tr>
    <tr><td>Build Up Index (BUI)</td><td>2.8334706</td></tr>
    <tr><td>Fine Fuel Moisture Code (FFMC)</td><td>77.21196</td></tr>
    <tr><td>Duff Moisture Code (DMC)</td><td>1.4267521</td></tr>
    <tr><td>Drought Code (DC)</td><td>504.48849</td></tr>
    <tr><td>Anomaly Index</td><td>-0.34087595</td></tr>
    <tr><td>Ranking Index</td><td>0.44522721</td></tr>
</table>
"""

    @Test fun parsesGetFeatureInfo() {
        val v=parseFwi(sample)!!
        assertEquals(0.39367679,v.fwi,1e-9); assertEquals(1.1398417,v.isi!!,1e-9); assertEquals(2.8334706,v.bui!!,1e-9)
        assertEquals(77.21196,v.ffmc!!,1e-9); assertEquals(1.4267521,v.dmc!!,1e-9); assertEquals(504.48849,v.dc!!,1e-9)
        assertEquals(FireDangerClass.Low,fireDangerClass(v.fwi))
        // Over the sea every value is -9999; beyond the forecast the body is empty.
        assertNull(parseFwi(sample.replace(Regex("<td>[-0-9.]+</td>"),"<td>-9999</td>")))
        assertNull(parseFwi(""))
        assertNull(parseFwi("<H2>Fire Danger</H2>\n<table id=\"main\">\n</table>"))
    }

    @Test fun classBoundaries() {
        fun c(x: Double)=fireDangerClass(x)
        assertEquals(FireDangerClass.Low,c(0.0)); assertEquals(FireDangerClass.Low,c(11.19))
        assertEquals(FireDangerClass.Moderate,c(11.2)); assertEquals(FireDangerClass.Moderate,c(21.29))
        assertEquals(FireDangerClass.High,c(21.3)); assertEquals(FireDangerClass.High,c(37.99))
        assertEquals(FireDangerClass.VeryHigh,c(38.0)); assertEquals(FireDangerClass.VeryHigh,c(49.99))
        assertEquals(FireDangerClass.Extreme,c(50.0)); assertEquals(FireDangerClass.Extreme,c(69.99))
        assertEquals(FireDangerClass.VeryExtreme,c(70.0)); assertEquals(FireDangerClass.VeryExtreme,c(150.0))
        // The official EFFIS colours.
        assertEquals(listOf("#9CFFC0","#CDE24E","#E6AC00","#D97010","#AD060E","#3A0015"),FireDangerClass.values().map { cssColor(it.argb) })
        assertEquals(listOf("nízke","stredné","vysoké","veľmi vys.","extrémne","mim. extr."),FireDangerClass.values().map { uiText(it.short) })
    }

    @Test fun requestUrl() {
        assertEquals("https://maps.effis.emergency.copernicus.eu/gwis?service=WMS&version=1.1.1&request=GetFeatureInfo&layers=ecmwf.query&query_layers=ecmwf.query&styles=&srs=EPSG:4326"+
            "&bbox=17.06,48.10,17.16,48.20&width=3&height=3&x=1&y=1&info_format=text/html&time=2026-12-07&feature_count=1",
            fwiUrl(48.1486,17.1077,LocalDate.of(2026,12,7)))
        // Places a few hundred metres apart share one request (and one cache entry).
        assertEquals(fwiUrl(48.1486,17.1077,LocalDate.of(2026,12,7)),fwiUrl(48.1512,17.1049,LocalDate.of(2026,12,7)))
    }

    @Test fun bandDaysAndLabels() {
        val today=LocalDate.of(2026,12,5) // Saturday
        val days=dangerDates(today)
        assertEquals(6,days.size); assertEquals(today,days[0]); assertEquals(LocalDate.of(2026,12,10),days[5])
        assertEquals(listOf("Dnes","Ne","Po","Ut","St","Št"),days.map { dangerDayLabel(it,today,Locale.forLanguageTag("sk-SK")) })
        assertEquals("Mon",dangerDayLabel(LocalDate.of(2026,12,7),today,Locale.UK))
        assertEquals("Požiarne nebezpečenstvo – Po 7. 12.",dangerDayTitle(LocalDate.of(2026,12,7),today,Locale.forLanguageTag("sk-SK")))
    }

    @Test fun panelLines() {
        val sk=Locale.forLanguageTag("sk-SK")
        val v=FwiValues(41.23,14.06,72.0,91.2,48.4,310.0)
        assertEquals("Veľmi vysoké · FWI 41,2",dangerMainLine(v,sk))
        assertEquals("ISI 14,1 · BUI 72,0 · FFMC 91 · DMC 48 · DC 310",dangerComponents(v,sk))
        assertEquals("ISI 14,1",dangerComponents(FwiValues(41.23,14.06,null,null,null,null),sk))
        assertTrue(dangerMainLine(FwiValues(75.0,null,null,null,null,null),sk).startsWith("Mimoriadne extrémne"))
    }
}
