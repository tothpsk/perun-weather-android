package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class NearbyEventsTest : ResourceStringsTestBase() {
    // Banská Bystrica.
    private val lat=48.736; private val lon=19.146
    private val now=Instant.parse("2026-12-05T10:00:00Z")

    private val emsc="""{"type":"FeatureCollection","metadata":{"count":4},"features":[
      {"type":"Feature","geometry":{"type":"Point","coordinates":[14.835,49.309,-2.0]},"id":"20261204_0000310",
       "properties":{"source_id":"2099902","lastupdate":"2026-12-04T22:50:08.636991Z","time":"2026-12-04T22:34:13.1Z","flynn_region":"CZECH REPUBLIC",
       "lat":49.309,"lon":14.835,"depth":2.0,"evtype":"ke","auth":"GFU","mag":2.8,"magtype":"ml","unid":"20261204_0000310"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[19.9,49.2,-0.0]},"id":"20261204_0000200",
       "properties":{"time":"2026-12-04T09:10:00.0Z","flynn_region":"POLAND","lat":49.2,"lon":19.9,"depth":0.0,"evtype":"qb","mag":2.9,"unid":"20261204_0000200"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[20.5,48.0,-8.0]},"id":"20261203_0000100",
       "properties":{"lastupdate":"2026-12-03T12:00:00Z","time":"2026-12-03T11:00:00Z","flynn_region":"SLOVAKIA","lat":48.0,"lon":20.5,"depth":8.0,"evtype":"se","mag":2.5,"unid":"20261203_0000100"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[20.5,48.0,-8.0]},"id":"20261203_0000100",
       "properties":{"lastupdate":"2026-12-03T14:00:00Z","time":"2026-12-03T11:00:00Z","flynn_region":"SLOVAKIA","lat":48.0,"lon":20.5,"depth":8.0,"evtype":"ke","mag":2.7,"unid":"20261203_0000100"}}
    ]}"""

    private val usgs="""{"type":"FeatureCollection","metadata":{"title":"USGS Earthquakes"},"features":[
      {"type":"Feature","properties":{"mag":4.4,"place":"75 km SE of Iwaki, Japan","time":1796207425853,"updated":1796209385040,"type":"earthquake"},
       "geometry":{"type":"Point","coordinates":[141.5853,36.6745,35]},"id":"us6000uf10"},
      {"type":"Feature","properties":{"mag":2.6,"place":"10 km N of Somewhere, Japan","time":1796207000000,"updated":1796207100000,"type":"quarry blast"},
       "geometry":{"type":"Point","coordinates":[140.0,36.0,0]},"id":"us6000qb01"}
    ]}"""

    @Test fun emscKeepsOnlyEarthquakes() {
        val events=parseEmsc(emsc,lat,lon)
        assertEquals(listOf("20261204_0000310","20261203_0000100","20261203_0000100"),events.map { it.id })
        val cz=events.first()
        assertEquals(NearbyKind.Earthquake,cz.kind)
        assertEquals("Czech Republic",cz.title)
        assertEquals(2.8,cz.magnitude!!,1e-9)
        assertEquals(2.0,cz.depthKm!!,1e-9)
        assertEquals(EmscSource,cz.source)
        assertEquals(Instant.parse("2026-12-04T22:34:13.100Z"),cz.time)
    }

    @Test fun laterUpdateReplacesTheSameEvent() {
        val shown=selectEvents(parseEmsc(emsc,lat,lon),NearbySettings(radiusKm=500,minMagnitude=2.5,days=7),now)
        assertEquals(listOf("20261204_0000310","20261203_0000100"),shown.map { it.id })
        assertEquals(2.7,shown[1].magnitude!!,1e-9)
    }

    @Test fun radiusMagnitudeAndPeriodFilter() {
        val raw=parseEmsc(emsc,lat,lon)
        // Czech event is about 321 km away, the Slovak one about 129 km.
        assertEquals(listOf("20261203_0000100"),selectEvents(raw,NearbySettings(300,2.5,7),now).map { it.id })
        assertEquals(listOf("20261204_0000310"),selectEvents(raw,NearbySettings(500,2.8,7),now).map { it.id })
        assertEquals(listOf("20261204_0000310"),selectEvents(raw,NearbySettings(500,2.5,1),now).map { it.id })
    }

    @Test fun usgsKeepsOnlyEarthquakes() {
        val events=parseUsgs(usgs,35.0,139.0)
        assertEquals(1,events.size)
        val e=events.single()
        assertEquals("us6000uf10",e.id)
        assertEquals("Iwaki, Japan",e.title)
        assertEquals(35.0,e.depthKm!!,1e-9)
        assertEquals(Instant.ofEpochMilli(1796207425853),e.time)
        assertEquals(UsgsSource,e.source)
        assertTrue(e.distanceKm in 280.0..310.0)
    }

    @Test fun distanceAndBearing() {
        // Bratislava → Košice: about 315 km, roughly east.
        val d=distanceKm(48.1486,17.1077,48.7164,21.2611)
        assertTrue("distance $d",d in 305.0..325.0)
        assertEquals(0.0,bearingDeg(48.0,19.0,49.0,19.0),1e-6)
        assertEquals(180.0,bearingDeg(49.0,19.0,48.0,19.0),1e-6)
        assertEquals(90.0,bearingDeg(0.0,10.0,0.0,11.0),1e-6)
        assertEquals(270.0,bearingDeg(0.0,11.0,0.0,10.0),1e-6)
        assertEquals(111.2,distanceKm(48.0,19.0,49.0,19.0),0.2)
    }

    @Test fun sourceFollowsTheLocation() {
        assertEquals(EmscSource,quakeSourceFor(48.7,19.1))
        assertEquals(EmscSource,quakeSourceFor(64.1,-21.9))
        assertEquals(UsgsSource,quakeSourceFor(35.0,139.0))
        assertEquals(UsgsSource,quakeSourceFor(40.7,-74.0))
    }

    @Test fun urlsUseWholeHoursAndDegrees() {
        val s=NearbySettings(300,2.5,7)
        val at=Instant.parse("2026-12-05T10:42:17Z")
        val e=quakeUrl(EmscSource,48.736,19.146,s,at)
        assertTrue(e,e.startsWith("https://www.seismicportal.eu/fdsnws/event/1/query?format=json&lat=48.7360&lon=19.1460&maxradius=2.698&minmag=2.5&starttime=2026-11-28T10:00:00"))
        val u=quakeUrl(UsgsSource,35.0,139.0,s,at)
        assertTrue(u,u.contains("maxradiuskm=300&minmagnitude=2.5&starttime=2026-11-28T10:00:00&orderby=time"))
        assertEquals(e,quakeUrl(EmscSource,48.736,19.146,s,Instant.parse("2026-12-05T10:05:00Z")))
    }

    @Test fun cardLine() {
        val e=selectEvents(parseEmsc(emsc,lat,lon),NearbySettings(500,2.5,7),now).first()
        // The compass letters (cardinal in OverviewArt.kt) need the Android runtime; the bearing is about 283°, west.
        assertEquals(283.0,e.bearing,1.0)
        val west={ b: Double -> if (b in 247.5..292.5) "W" else "?" }
        assertEquals("321 km W · pred 11 h",quakeSubtitle(e,null,now,west))
        assertEquals(e.title,quakeTitle(e,null))
        val place=QuakePlace("Tábor","Jihočeský kraj","Česko")
        assertEquals("Tábor",quakeTitle(e,place))
        // The card names the country only; the region is in the detail. Without a country the source region, unless it is the title.
        assertEquals("321 km W · Česko · pred 11 h",quakeSubtitle(e,place,now,west))
        assertEquals("321 km W · "+e.title+" · pred 11 h",quakeSubtitle(e,QuakePlace("Tábor","Jihočeský kraj",""),now,west))
        // Map popup: the same place, country and magnitude as the card, the time as the app formats it.
        val pop=org.json.JSONObject(quakePopupJson(e,place,"4. 12. 23:34",3))
        // Place and the muted country on one line of the bubble, then "M 2,9 · time".
        assertEquals("Tábor",pop.getString("title")); assertEquals("Česko",pop.getString("country")); assertEquals(" · ",pop.getString("sep")); assertEquals("4. 12. 23:34",pop.getString("time"))
        assertEquals(magnitudePill(e),pop.getString("mag")); assertEquals(3,pop.getInt("tick")); assertEquals(e.id,pop.getString("id"))
        assertEquals(cssColor(magnitudeArgb(e.magnitude)),pop.getString("c")); assertEquals(QuakeGlyphD,pop.getString("icon"))
        val bare=org.json.JSONObject(quakePopupJson(e,null,"",0))
        assertEquals(e.title,bare.getString("title")); assertEquals("",bare.getString("country"))
        // Open sea or no locality: the source region stays the title, Nominatim adds region and country.
        assertEquals(e.title,quakeTitle(e,QuakePlace("","Jihočeský kraj","Česko")))
        // Bubble and detail pill: "M 2,9", never the type (the methods are not convertible); the card shows the bare number.
        assertEquals("M "+magnitudeText(e.magnitude),magnitudePill(e)); assertEquals(magnitudePill(e),magnitudePill(e.copy(magType=null)))
        // Detail grid: position, region, time on the left; distance, depth, magnitude on the right; felt and tsunami only when given.
        val (left,right)=quakeCells(e,place,"4. 12. 23:34",west)
        assertEquals(listOf(EventIcon.Position,EventIcon.Region,EventIcon.Time),left.map { it.icon })
        assertEquals(listOf(EventIcon.Distance,EventIcon.Depth,EventIcon.Magnitude),right.map { it.icon })
        assertEquals("Jihočeský kraj, Česko",left[1].value)
        assertEquals("4. 12. 23:34",left[2].value)
        assertEquals(null,left[2].note)
        assertEquals("321 km W",right[0].value)
        assertEquals("2 km",right[1].value)
        // The Magnitude item alone names the method, with its short name.
        assertEquals(magnitudeText(e.magnitude)+" (ML, lokálna (Richter))",right[2].value)
        assertEquals(e.title,quakeCells(e,null,"",west).first[1].value)
        val usgs=quakeCells(e.copy(felt=3,tsunami=true,depthKm=null),null,"",west)
        assertEquals(EventIcon.Felt,usgs.first.last().icon)
        assertEquals(EventIcon.Tsunami,usgs.second.last().icon)
        assertEquals("–",usgs.second[1].value)
        assertEquals("práve teraz",eventAgo(now,now))
        assertEquals("pred 5 min",eventAgo(now.minusSeconds(300),now))
        assertEquals("pred 3 d",eventAgo(now.minusSeconds(3*86400),now))
    }

    @Test fun titlesShowOnlyTheLocality() {
        fun usgs(place: String)=NearbyEvent(NearbyKind.Earthquake,"u",now.minusSeconds(120),4.6,-76.4,500.0,200.0,usgsPlace(place),4.5,10.0,UsgsSource)
        assertEquals("Bagadó" to "Colombia",splitPlace("5 km SW of Bagadó, Colombia"))
        assertEquals("Bagadó" to "Colombia",splitPlace("123 km SSW of Bagadó, Colombia"))
        assertEquals("Tonosí" to "Panama",splitPlace("Tonosí, Panama"))
        assertEquals("Palora" to null,splitPlace("Palora"))
        assertEquals("Northern Italy" to null,splitPlace("Northern Italy"))
        assertEquals("" to null,splitPlace(""))
        // Card, detail header and bubble: the locality only, the country in the second line.
        val bagado=usgs("5 km SW of Bagadó, Colombia")
        assertEquals("Bagadó",quakeTitle(bagado,null)); assertEquals("Colombia",quakeCountry(bagado,null))
        val west={ _: Double -> "W" }
        assertEquals("500 km W · Colombia · pred 2 min",quakeSubtitle(bagado,null,now,west))
        org.json.JSONObject(quakePopupJson(bagado,null,"t",1)).let { assertEquals("Bagadó",it.getString("title")); assertEquals("Colombia",it.getString("country")) }
        assertEquals("Tonosí",quakeTitle(usgs("Tonosí, Panama"),null)); assertEquals("Panama",quakeCountry(usgs("Tonosí, Panama"),null))
        assertEquals("Palora",quakeTitle(usgs("Palora"),null)); assertNull(quakeCountry(usgs("Palora"),null))
        assertEquals("Northern Italy",quakeTitle(usgs("Northern Italy"),null)); assertNull(quakeCountry(usgs("Northern Italy"),null))
        org.json.JSONObject(quakePopupJson(usgs("Northern Italy"),null,"t",1)).let { assertEquals("Northern Italy",it.getString("title")); assertEquals("",it.getString("country")) }
        // Nominatim wins; a locality never carries its country, the source country fills a missing one.
        assertEquals("Bagadó",quakeTitle(bagado,QuakePlace("Bagadó, Colombia","Chocó","Colombia")))
        assertEquals("Bagadó",quakeTitle(bagado,QuakePlace("Bagadó","Chocó","Colombia")))
        assertEquals("Colombia",quakeCountry(bagado,QuakePlace("Bagadó","Chocó","")))
        // Open sea: the source locality without the country.
        assertEquals("Tonosí",quakeTitle(usgs("Tonosí, Panama"),QuakePlace("","","Panamá")))
        assertEquals("Bagadó · Colombia",popupPlace("Bagadó","Colombia"))
        assertEquals("Colombia",popupCountry("Bagadó","Colombia")); assertEquals("",popupCountry("Colombia","Colombia")); assertEquals("",popupCountry("Palora",null))
        assertEquals("Colombia",popupPlace("Colombia","Colombia")); assertEquals("Palora",popupPlace("Palora",null)); assertEquals("Palora",popupPlace("Palora",""))
        assertEquals("Bagadó",withoutCountry("Bagadó, Colombia","Colombia")); assertEquals("Bagadó",withoutCountry("Bagadó",null))
    }

    @Test fun regionNames() {
        assertEquals("Poland-Belarus-Ukraine Border Region",regionName("POLAND-BELARUS-UKRAINE BORDER RG"))
        assertEquals("Strait of Gibraltar",regionName("STRAIT OF GIBRALTAR"))
    }

    @Test fun settingsChoices() {
        assertEquals(listOf(2.0,2.5,3.0,3.5,4.0,5.0),NearbySettings.Magnitudes)
        // One area for all event types; 2000 km is the LibreWXR limit.
        assertEquals(listOf(100,300,500,1000,2000),NearbySettings.Radii)
        assertEquals(listOf(1,3,7),NearbySettings.Days)
        assertEquals(1000,NearbySettings().radiusKm)
    }

    @Test fun placeKeys() {
        assertEquals("49.31,14.84",placeKey(49.309,14.835))
        assertEquals(placeKey(49.3051,14.8449),placeKey(49.309,14.8351))
        assertEquals("0.00,0.00",placeKey(-0.001,-0.004))
        assertEquals("-33.87,151.21",placeKey(-33.8688,151.2093))
        assertEquals("https://nominatim.openstreetmap.org/reverse?lat=49.3090&lon=14.8350&format=jsonv2&zoom=10&addressdetails=1&accept-language=en",placeUrl(49.309,14.835,"en"))
    }

    @Test fun nominatimPlaces() {
        assertEquals(QuakePlace("Tábor","Jihočeský kraj","Česko"),parsePlace("""{"place_id":1,"address":{"town":"Tábor","county":"okres Tábor","state":"Jihočeský kraj","country":"Česko","country_code":"cz"}}"""))
        assertEquals(QuakePlace("Brezno","Banskobystrický kraj","Slovensko"),parsePlace("""{"address":{"city":"Brezno","village":"X","region":"Stredné Slovensko","state":"Banskobystrický kraj","country":"Slovensko"}}"""))
        assertEquals(QuakePlace("Rakovec","Dolní Slezsko","Polska"),parsePlace("""{"address":{"municipality":"Rakovec","county":"Dolní Slezsko","country":"Polska"}}"""))
        // Only a region (open country or a lake): no locality, the card keeps the source region as its title.
        assertEquals(QuakePlace("","Kreta","Ελλάδα"),parsePlace("""{"address":{"state_district":"Kreta","country":"Ελλάδα"}}"""))
        assertEquals(null,parsePlace("""{"error":"Unable to geocode"}"""))
        assertEquals(null,parsePlace("""{"place_id":2}"""))
        assertEquals(null,parsePlace("""{"address":{}}"""))
    }
}
