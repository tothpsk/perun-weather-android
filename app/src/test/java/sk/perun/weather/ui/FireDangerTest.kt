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

    @Test fun indexThresholds() {
        // The EFFIS table: the first value of each class (a boundary belongs to the higher class).
        val table=mapOf(
            FwiIndex.FFMC to listOf(82.7,86.1,89.2,93.0,96.0),FwiIndex.DMC to listOf(15.7,27.9,53.1,83.6,160.7),
            FwiIndex.DC to listOf(256.1,334.1,450.6,600.0,749.4),FwiIndex.ISI to listOf(3.2,5.0,7.5,13.4,26.8),
            FwiIndex.BUI to listOf(24.2,40.7,73.3,133.1,193.1),FwiIndex.FWI to listOf(11.2,21.3,38.0,50.0,70.0))
        assertEquals(FwiIndex.entries.toSet(),table.keys)
        for ((ix,bounds) in table) {
            assertEquals(FireDangerClass.Low,ix.classOf(0.0))
            bounds.forEachIndexed { i,b ->
                assertEquals(ix.code+" "+b,FireDangerClass.entries[i],ix.classOf(b-0.01))
                assertEquals(ix.code+" "+b,FireDangerClass.entries[i+1],ix.classOf(b))
            }
        }
        // FWI by its own thresholds is the class of the band.
        for (x in listOf(0.0,11.2,21.29,38.0,50.0,69.9,70.0,120.0)) assertEquals(fireDangerClass(x),FwiIndex.FWI.classOf(x))
        assertEquals(listOf("FWI","ISI","BUI","FFMC","DMC","DC"),FwiIndex.entries.map { it.code })
        val v=FwiValues(41.25,14.12,72.0,91.4,48.0,310.0)
        assertEquals(listOf(41.25,14.12,72.0,91.4,48.0,310.0),FwiIndex.entries.map { it.of(v) })
        assertEquals("41,3",FwiIndex.FWI.format(41.25,Locale.forLanguageTag("sk"))); assertEquals("91",FwiIndex.FFMC.format(91.4,Locale.forLanguageTag("sk")))
        assertEquals("120",FwiIndex.FWI.format(120.4,Locale.ENGLISH))
        assertTrue(fireDangerInfo().contains("FFMC – "))
    }

    @Test fun requestUrl() {
        assertEquals("https://maps.effis.emergency.copernicus.eu/gwis?service=WMS&version=1.1.1&request=GetFeatureInfo&layers=ecmwf.query&query_layers=ecmwf.query&styles=&srs=EPSG:4326"+
            "&bbox=17.06,48.10,17.16,48.20&width=3&height=3&x=1&y=1&info_format=text/html&time=2026-12-07&feature_count=1",
            fwiUrl(48.1486,17.1077,LocalDate.of(2026,12,7)))
        // Places a few hundred metres apart share one request (and one cache entry).
        assertEquals(fwiUrl(48.1486,17.1077,LocalDate.of(2026,12,7)),fwiUrl(48.1512,17.1112,LocalDate.of(2026,12,7)))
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

    private fun band(today: LocalDate,fwi: List<Double?>)=FireDangerBand(48.15,17.11,today,
        fwi.mapIndexed { i,x -> FireDangerDay(today.plusDays(i.toLong()),x?.let { FwiValues(it,null,null,null,null,null) }) },java.time.Instant.EPOCH)

    @Test fun daySegmentsFollowMidnightsAndClasses() {
        val z=java.time.ZoneId.of("Europe/Bratislava")
        val b=band(LocalDate.of(2026,7,1),listOf(0.4,15.0,30.0,45.0,null,80.0))
        val s=dangerSegments(b,z)
        assertEquals(6,s.size)
        assertEquals(0f,s.first().start,1e-6f); assertEquals(1f,s.last().end,1e-6f)
        s.zipWithNext().forEach { (a,c) -> assertEquals(a.end,c.start,1e-6f) }
        s.forEach { assertEquals(1f/6,it.end-it.start,1e-5f) }
        assertEquals(listOf(FireDangerClass.Low,FireDangerClass.Moderate,FireDangerClass.High,FireDangerClass.VeryHigh,null,FireDangerClass.VeryExtreme),s.map { it.dangerClass })
        assertEquals(LocalDate.of(2026,7,1),dangerDayAt(s,0f)?.date)
        assertEquals(LocalDate.of(2026,7,3),dangerDayAt(s,.4f)?.date)
        assertEquals(LocalDate.of(2026,7,6),dangerDayAt(s,1f)?.date)
        // The day of the clock change (25 October 2026) has 25 hours, so its segment is longer.
        val autumn=dangerSegments(band(LocalDate.of(2026,10,24),List(6) { 1.0 }),z)
        assertEquals(25.0/(6*24+1),(autumn[1].end-autumn[1].start).toDouble(),1e-5)
        val (from,to)=dangerRange(b,z)
        assertEquals(LocalDate.of(2026,7,1).atStartOfDay(z).toInstant(),from); assertEquals(LocalDate.of(2026,7,7).atStartOfDay(z).toInstant(),to)
    }

    @Test fun classColoursAreReadableOnThePanels() {
        // Light classes keep their colour; dark ones are lightened in their own hue to 4.5:1 on the panel.
        assertEquals(0xFF9CFFC0,FireDangerClass.Low.textArgb())
        assertEquals(0xFFE6AC00,FireDangerClass.High.textArgb())
        FireDangerClass.entries.forEach {
            assertTrue(it.name,contrastOf(it.textArgb(),FirePanelArgb)>=4.5)
            assertTrue(it.name,contrastOf(it.argb,it.inkArgb())>=4.5)
        }
        val veryExtreme=FireDangerClass.VeryExtreme.textArgb()
        assertTrue(veryExtreme!=FireDangerClass.VeryExtreme.argb)
        assertTrue(((veryExtreme shr 16) and 0xFF)>((veryExtreme and 0xFF)))   // still a crimson, not grey
        assertTrue(veryExtreme!=FireDangerClass.Extreme.textArgb())
        // Only the dark classes get an outline; the fill of the badge is white text on dark, near black on light.
        assertEquals(listOf(FireDangerClass.Extreme,FireDangerClass.VeryExtreme),FireDangerClass.entries.filter { it.outlineArgb()!=null })
        assertEquals(0xFF10131A,FireDangerClass.Low.inkArgb()); assertEquals(0xFFFFFFFF,FireDangerClass.VeryExtreme.inkArgb())
    }

    @Test fun tileShowsTodaysFwiAndClass() {
        val sk=Locale.forLanguageTag("sk-SK")
        val today=LocalDate.of(2026,12,6)
        // As the other tiles ("2,4 km" + "Slabá"): the number is the value, FWI its unit, the class under it.
        val low=fireTileLook(band(today,listOf(0.39,30.0)),sk)!!
        assertEquals("0,4",low.number); assertEquals("FWI",low.unit); assertEquals(FireDangerClass.Low,low.dangerClass)
        assertEquals(0xFF9CFFC0,low.text); assertEquals(0xFF9CFFC0,low.fill)
        val top=fireTileLook(band(today,listOf(75.0)),Locale.ENGLISH)!!
        assertEquals("75.0",top.number); assertEquals(FireDangerClass.VeryExtreme,top.dangerClass)
        // The dark class keeps its colour as the fill of the flame, its name is in the lighter readable shade.
        assertEquals(FireDangerClass.VeryExtreme.argb,top.fill); assertEquals(FireDangerClass.VeryExtreme.textArgb(),top.text)
        assertTrue(contrastOf(top.text,FirePanelArgb)>=4.5)
        assertEquals("120",fireTileLook(band(today,listOf(120.4)),sk)!!.number)
        assertNull(fireTileLook(band(today,listOf(null,5.0)),sk))
        assertNull(fireTileLook(null,sk))
    }

    @Test fun dayCapsulesAreSeparateAndTapsFindTheirDay() {
        val z=java.time.ZoneId.of("Europe/Bratislava")
        val s=dangerSegments(band(LocalDate.of(2026,7,1),List(6) { 5.0 }),z)
        val w=600f; val gap=8f
        val caps=s.map { dangerCapsule(it,w,gap) }
        assertEquals(4f,caps.first().first,1e-3f); assertEquals(96f,caps.first().second,1e-3f)
        assertEquals(596f,caps.last().second,1e-3f)
        // A gap of the full width between neighbours, centred on the midnight.
        caps.zipWithNext().forEachIndexed { i,(a,b) ->
            assertEquals(gap,b.first-a.second,1e-3f)
            assertEquals(s[i].end*w,(a.second+b.first)/2,1e-3f)
        }
        // A tap in the gap belongs to one of the two days around it; inside a capsule to its own day.
        assertEquals(LocalDate.of(2026,7,1),dangerDayAt(s,98f/w)?.date)
        assertEquals(LocalDate.of(2026,7,2),dangerDayAt(s,101f/w)?.date)
        assertEquals(LocalDate.of(2026,7,4),dangerDayAt(s,350f/w)?.date)
        assertNull(dangerDayAt(emptyList(),.5f))
        // Never narrower than a pixel.
        assertEquals(1f,dangerCapsule(DangerSegment(LocalDate.of(2026,7,1),.5f,.5f,null),w,gap).let { it.second-it.first },1e-3f)
    }

    @Test fun cursorFindsTheDayUnderIt() {
        val z=java.time.ZoneId.of("Europe/Bratislava")
        val b=band(LocalDate.of(2026,7,1),listOf(1.0,6.0,15.0,25.0,40.0,60.0))
        val s=dangerSegments(b,z); val (from,to)=dangerRange(b,z)
        fun at(d: Int,h: Int)=dangerDayAtTime(s,from,to,LocalDate.of(2026,7,d).atTime(h,0).atZone(z).toInstant())
        assertEquals(LocalDate.of(2026,7,1),at(1,0)?.date)
        assertEquals(LocalDate.of(2026,7,1),at(1,23)?.date)
        assertEquals(LocalDate.of(2026,7,2),at(2,0)?.date)
        assertEquals(FireDangerClass.High,at(4,12)?.dangerClass)
        assertEquals(LocalDate.of(2026,7,6),dangerDayAtTime(s,from,to,to)?.date)
        assertNull(dangerDayAtTime(s,from,to,from.minusSeconds(1)))
        assertNull(dangerDayAtTime(s,from,to,to.plusSeconds(1)))
    }
}
