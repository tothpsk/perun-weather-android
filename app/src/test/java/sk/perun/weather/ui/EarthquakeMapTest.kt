package sk.perun.weather.ui

import sk.perun.weather.R

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class EarthquakeMapTest : ResourceStringsTestBase() {
    // Banská Bystrica.
    private val lat=48.736; private val lon=19.146
    private val now=Instant.parse("2026-12-05T13:00:00Z")

    private val world="""{"type":"FeatureCollection","metadata":{"title":"USGS Magnitude 4.5+ Earthquakes, Past Week"},"features":[
      {"type":"Feature","properties":{"mag":4.7,"place":"40 km SSE of San Mateo del Mar, Mexico","time":1796467251235,"updated":1796468139040,"url":"https://earthquake.usgs.gov/earthquakes/eventpage/us6000ufwu",
       "felt":null,"tsunami":0,"magType":"mb","type":"earthquake"},"geometry":{"type":"Point","coordinates":[-94.8575,15.863,50.215]},"id":"us6000ufwu"},
      {"type":"Feature","properties":{"mag":6.2,"place":"120 km E of Hachinohe, Japan","time":1796400000000,"updated":1796401000000,"url":"https://earthquake.usgs.gov/earthquakes/eventpage/us6000ufaa",
       "felt":37,"tsunami":1,"magType":"mww","type":"earthquake"},"geometry":{"type":"Point","coordinates":[142.9,40.5,30.0]},"id":"us6000ufaa"},
      {"type":"Feature","properties":{"mag":4.6,"place":"Southern Greece","time":1796473601000,"updated":1796474000000,"url":"https://earthquake.usgs.gov/earthquakes/eventpage/us6000ufgr",
       "felt":null,"tsunami":0,"magType":"mb","type":"earthquake"},"geometry":{"type":"Point","coordinates":[21.05,37.91,20.0]},"id":"us6000ufgr"}
    ]}"""
    private val emsc="""{"type":"FeatureCollection","features":[
      {"type":"Feature","geometry":{"type":"Point","coordinates":[21.0429,37.9033,-23.8]},"id":"20261205_0000164",
       "properties":{"lastupdate":"2026-12-05T12:40:34.64175Z","time":"2026-12-05T12:26:39.85Z","flynn_region":"SOUTHERN GREECE","lat":37.9033,"lon":21.0429,"depth":23.8,"evtype":"ke","mag":4.6,"magtype":"mb","unid":"20261205_0000164"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[20.5,48.0,-8.0]},"id":"20261205_0000100",
       "properties":{"lastupdate":"2026-12-05T10:00:00Z","time":"2026-12-05T09:00:00Z","flynn_region":"SLOVAKIA","lat":48.0,"lon":20.5,"depth":8.0,"evtype":"ke","mag":2.8,"magtype":"ml","unid":"20261205_0000100"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[-17.0,28.5,-12.0]},"id":"20261204_0000050",
       "properties":{"time":"2026-12-04T09:00:00Z","flynn_region":"CANARY ISLANDS, SPAIN REGION","lat":28.5,"lon":-17.0,"depth":12.0,"evtype":"ke","mag":2.6,"magtype":"md","unid":"20261204_0000050"}}
    ]}"""

    @Test fun magnitudeColours() {
        assertEquals(0xFF9CCC65,magnitudeArgb(1.4))
        assertEquals(0xFF9CCC65,magnitudeArgb(null))
        assertEquals(0xFFD4E157,magnitudeArgb(2.0))
        assertEquals(0xFFD4E157,magnitudeArgb(2.9))
        // 2.96 is shown as 3,0, so it takes the colour of 3.
        assertEquals(0xFFFFB74D,magnitudeArgb(2.96))
        assertEquals(0xFFFF7043,magnitudeArgb(4.5))
        assertEquals(0xFFE53935,magnitudeArgb(5.9))
        assertEquals(0xFFAD1457,magnitudeArgb(6.0))
        assertEquals(0xFFAD1457,magnitudeArgb(8.3))
        assertEquals("#FFB74D",cssColor(magnitudeArgb(3.4)))
        assertEquals("#9AA6B7",cssColor(QuakeOutsideArgb))
    }

    @Test fun magnitudeClasses() {
        assertNull(magnitudeClass(null))
        assertEquals(R.string.events_class_minor,magnitudeClass(2.9))
        assertEquals(R.string.events_class_weak,magnitudeClass(3.0))
        assertEquals(R.string.events_class_light,magnitudeClass(4.9))
        assertEquals(R.string.events_class_moderate,magnitudeClass(5.2))
        assertEquals(R.string.events_class_strong,magnitudeClass(6.9))
        assertEquals(R.string.events_class_major,magnitudeClass(7.0))
        assertEquals(R.string.events_class_great,magnitudeClass(8.1))
        assertEquals("Slabé zemetrasenie – mohli ho pocítiť niektorí ľudia",uiText(magnitudeClass(3.4)!!))
    }

    @Test fun usgsFeedWithFeltTsunamiAndPage() {
        val events=parseUsgs(world,lat,lon)
        assertEquals(listOf("us6000ufwu","us6000ufaa","us6000ufgr"),events.map { it.id })
        val mx=events[0]
        assertEquals("San Mateo del Mar, Mexico",mx.title)
        assertNull(mx.felt); assertFalse(mx.tsunami); assertEquals("mb",mx.magType)
        assertEquals("https://earthquake.usgs.gov/earthquakes/eventpage/us6000ufwu",mx.url)
        val jp=events[1]
        assertEquals(37,jp.felt); assertTrue(jp.tsunami); assertEquals("mww",jp.magType); assertEquals(6.2,jp.magnitude!!,1e-9)
        assertEquals(Instant.ofEpochMilli(1796401000000),jp.updated)
    }

    @Test fun emscDetailUrlAndMagnitudeType() {
        assertEquals("https://www.seismicportal.eu/eventdetails.html?unid=20261205_0000164",emscEventUrl("20261205_0000164"))
        val e=parseEmsc(emsc,lat,lon).first()
        assertEquals("https://www.seismicportal.eu/eventdetails.html?unid=20261205_0000164",e.url)
        assertEquals("mb",e.magType)
        assertNull(e.felt); assertFalse(e.tsunami)
    }

    @Test fun scopes() {
        val s=NearbySettings(300,2.5,7)
        val europe=parseEmsc(emsc,lat,lon)
        assertEquals(listOf("20261205_0000100"),selectScope(europe,QuakeScope.Radius,s,now).map { it.id })
        assertEquals(listOf("20261205_0000164","20261205_0000100","20261204_0000050"),selectScope(europe,QuakeScope.Europe,s,now).map { it.id })
        // The minimum magnitude and the period of the settings apply to Europe too.
        assertEquals(listOf("20261205_0000164","20261205_0000100"),selectScope(europe,QuakeScope.Europe,NearbySettings(300,2.8,7),now).map { it.id })
        assertEquals(listOf("20261205_0000164","20261205_0000100"),selectScope(europe,QuakeScope.Europe,NearbySettings(300,2.5,1),now).map { it.id })
        // A point outside the box is not Europe.
        val far=europe.first().copy(id="x",latitude=20.0,longitude=60.0)
        assertTrue(selectScope(listOf(far),QuakeScope.Europe,s,now).isEmpty())
        // World: the feed as it comes, newest first, whatever the settings.
        val w=selectScope(parseUsgs(world,lat,lon),QuakeScope.World,NearbySettings(100,4.0,1),now)
        assertEquals(listOf("us6000ufgr","us6000ufwu","us6000ufaa"),w.map { it.id })
    }

    @Test fun europeQuery() {
        val u=europeUrl(NearbySettings(300,2.5,7),Instant.parse("2026-12-05T13:42:00Z"))
        assertEquals("https://www.seismicportal.eu/fdsnws/event/1/query?format=json&minlat=27&maxlat=72&minlon=-25&maxlon=45&minmag=2.5&starttime=2026-11-28T13:00:00&orderby=time&limit=1000",u)
        assertTrue(NetCache.eventUrl(u)); assertTrue(NetCache.eventUrl(WorldUrl))
    }

    @Test fun mapMergesTheSameEarthquake() {
        val local=selectScope(parseEmsc(emsc,lat,lon),QuakeScope.Radius,NearbySettings(300,2.5,7),now)
        val europe=selectScope(parseEmsc(emsc,lat,lon),QuakeScope.Europe,NearbySettings(300,2.5,7),now)
        val w=parseUsgs(world,lat,lon)
        // The Greek M 4.6 is in both EMSC and USGS (same time, about 1 km apart): drawn once, as EMSC.
        assertTrue(Duration.between(europe[0].time,w[2].time).abs().seconds<=90)
        val merged=mergeQuakes(listOf(local,europe,w))
        assertEquals(listOf("20261205_0000100","20261205_0000164","20261204_0000050","us6000ufwu","us6000ufaa"),merged.map { it.id })
        val json=JSONArray(quakeMapJson(merged,local.map { it.id }.toSet()))
        // Outside the radius first and grey; the one inside last, in its magnitude colour.
        val last=json.getJSONObject(json.length()-1)
        assertEquals("20261205_0000100",last.getString("id")); assertTrue(last.getBoolean("in")); assertEquals("#D4E157",last.getString("c"))
        assertEquals("#9AA6B7",json.getJSONObject(0).getString("c"))
        assertTrue(quakeDotPx(6.2)>quakeDotPx(2.8))
    }

    @Test fun position() {
        val letter={ d: Double -> when (d) { 0.0 ->"N"; 180.0 ->"S"; 90.0 ->"E"; else ->"W" } }
        assertEquals("49,309° N, 14,835° E",positionText(49.309,14.835,letter))
        assertEquals("33,900° S, 18,400° W",positionText(-33.9,-18.4,letter))
    }

    @Test fun pageCalls() {
        val js=mapCall("setData","""[{"id":"a","name":"x\u2028y"}]""".replace("\\u2028","\u2028"))
        assertTrue(js,js.contains("m.setData([{\"id\":\"a\",\"name\":\"x\\u2028y\"}])"))
        assertTrue(js,js.contains("PerunEventsMap missing"))
    }
}
