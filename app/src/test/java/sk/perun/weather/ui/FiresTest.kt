package sk.perun.weather.ui

import sk.perun.weather.R
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.cos

class FiresTest : ResourceStringsTestBase() {
    // Bratislava.
    private val lat=48.15; private val lon=17.11
    private val now=Instant.parse("2026-12-05T16:10:00Z")
    private fun min(m: Long)=now.minusSeconds(m*60)
    private val letters={ b: Double -> when { b<22.5 || b>=337.5 ->"S"; b<67.5 ->"SV"; b<112.5 ->"V"; b<157.5 ->"JV"; b<202.5 ->"J"; b<247.5 ->"JZ"; b<292.5 ->"Z"; else ->"SZ" } }
    /** A detection x km east and y km north of the location. */
    private fun at(id: String,x: Double,y: Double,minutesAgo: Long,sat: String="NOAA-20/VIIRS",frp: Double?=1.0,conf: String="Nominal")=
        FireDetection("D:$id",min(minutesAgo),lat+y/111.195,lon+x/(111.195*cos(Math.toRadians(lat))),frp,conf,sat)

    // Trimmed from a real answer of ms:all.hs.query (propertyName=id,acq_at,frp,confidence,satellite), plus broken features.
    private val sample="""{
"type": "FeatureCollection",
"name": "all.hs.query",
"numberMatched": 12,
"features": [
{ "type": "Feature", "properties": { "id": "70432627323", "acq_at": "2026-11-29 11:17:00", "frp": "2.9000000000000000", "confidence": "High", "satellite": "NOAA-21/VIIRS" }, "geometry": { "type": "Point", "coordinates": [ 32.17698, 38.50224 ] } },
{ "type": "Feature", "properties": { "id": "70577553216", "acq_at": "2026-11-30 20:30:00", "frp": "0.60000000000000000000", "confidence": "High", "satellite": "SENTINEL-3A" }, "geometry": { "type": "Point", "coordinates": [ 11.502581, 45.515334 ] } },
{ "type": "Feature", "properties": { "id": "70420800129", "acq_at": "2026-11-29 08:09:00", "frp": "13.0000000000000000", "confidence": "Nominal", "satellite": "MODIS TERRA" }, "geometry": { "type": "Point", "coordinates": [ 18.72236, 52.64164 ] } },
{ "type": "Feature", "properties": { "id": "70507955556", "acq_at": "2026-11-30 08:52:00", "frp": "11.5000000000000000", "confidence": "Low", "satellite": "MODIS TERRA" }, "geometry": { "type": "Point", "coordinates": [ 4.87581, 43.44611 ] } },
{ "type": "Feature", "properties": { "id": "x1", "acq_at": "2026-11-30 08:52:00", "frp": "", "confidence": "High", "satellite": "S-NPP/VIIRS" }, "geometry": { "type": "Point", "coordinates": [ 4.9, 43.4 ] } },
{ "type": "Feature", "properties": { "id": "x2", "acq_at": "not a time", "frp": "1", "confidence": "High", "satellite": "S-NPP/VIIRS" }, "geometry": { "type": "Point", "coordinates": [ 4.9, 43.4 ] } },
{ "type": "Feature", "properties": { "id": "x3", "acq_at": "2026-11-30 08:52:00" }, "geometry": { "type": "Point", "coordinates": [ 4.9, 95.0 ] } },
{ "type": "Feature", "properties": { "acq_at": "2026-11-30 08:52:00" }, "geometry": { "type": "Point", "coordinates": [ 4.9, 43.4 ] } }
]
}"""

    @Test fun parsesTheGwisGeoJson() {
        val a=parseFires(sample)
        assertEquals(12,a.matched)
        assertEquals(listOf("D:70432627323","D:70577553216","D:70420800129","D:70507955556","D:x1"),a.detections.map { it.id })
        val d=a.detections[0]
        // acq_at is UTC; coordinates are longitude, latitude.
        assertEquals(Instant.parse("2026-11-29T11:17:00Z"),d.time)
        assertEquals(38.50224,d.latitude,1e-9); assertEquals(32.17698,d.longitude,1e-9)
        assertEquals(2.9,d.frp!!,1e-9); assertEquals("High",d.confidence); assertEquals("NOAA-21/VIIRS",d.satellite)
        assertNull(a.detections[4].frp)
        assertTrue(isLowConfidence(a.detections[3])); assertFalse(isLowConfidence(a.detections[2]))
        assertNull(parseFires("""{"type":"FeatureCollection","features":[]}""").matched)
        assertEquals(0,parseFires("""{"type":"FeatureCollection"}""").detections.size)
    }

    @Test fun sourcesBySatellite() {
        assertEquals("NASA FIRMS (VIIRS)",fireSourceName("NOAA-20/VIIRS"))
        assertEquals("NASA FIRMS (VIIRS)",fireSourceName("S-NPP/VIIRS"))
        assertEquals("NASA FIRMS (MODIS)",fireSourceName("MODIS AQUA"))
        assertEquals("Sentinel-3",fireSourceName("SENTINEL-3B"))
        assertTrue(isModis("MODIS TERRA")); assertFalse(isModis("SENTINEL-3A"))
    }

    @Test fun requestUrlWithTheFesFilter() {
        val start=fireQueryStart(Instant.parse("2026-12-05T16:47:12Z"),3)
        assertEquals(Instant.parse("2026-12-02T16:00:00Z"),start)
        val url=fireUrl(lat,lon,100,start,true)
        assertTrue(url.startsWith("https://maps.effis.emergency.copernicus.eu/gwis?service=WFS&version=2.0.0&request=GetFeature&typeNames=ms:all.hs.query&count=5000&outputFormat=geojson"))
        assertTrue(url.contains("&propertyName=id,acq_at,frp,confidence,satellite&sortBy=acq_at%20DESC&filter="))
        // Spaces as %20, never "+", which the server would keep.
        assertFalse(url.substringAfter("filter=").contains("+"))
        val filter=URLDecoder.decode(url.substringAfter("filter="),"UTF-8")
        assertTrue(filter.startsWith("<fes:Filter xmlns:fes=\"http://www.opengis.net/fes/2.0\""))
        assertTrue(filter.contains("<gml:Envelope srsName=\"urn:ogc:def:crs:EPSG::4326\"><gml:lowerCorner>47.2507 15.7621</gml:lowerCorner><gml:upperCorner>49.0493 18.4579</gml:upperCorner>"))
        assertTrue(filter.contains("<fes:ValueReference>acq_at</fes:ValueReference><fes:Literal>2026-12-02 16:00:00</fes:Literal>"))
        assertTrue(filter.contains("<fes:PropertyIsNotEqualTo><fes:ValueReference>confidence</fes:ValueReference><fes:Literal>Low</fes:Literal>"))
        assertFalse(URLDecoder.decode(fireUrl(lat,lon,100,start,false),"UTF-8").contains("PropertyIsNotEqualTo"))
        // The same hour gives the same URL (one cache entry).
        assertEquals(url,fireUrl(lat,lon,100,fireQueryStart(Instant.parse("2026-12-05T16:01:00Z"),3),true))
        // The box is clamped at the poles and the date line.
        val b=fireBox(80.0,170.0,2000)
        assertEquals(90.0,b[2],1e-9); assertEquals(180.0,b[3],1e-9)
    }

    @Test fun clustersByDistanceAndInstrument() {
        // VIIRS 2 km apart: one fire; 4 km apart: two.
        assertEquals(1,clusterFires(listOf(at("a",0.0,0.0,60),at("b",2.0,0.0,50))).size)
        assertEquals(2,clusterFires(listOf(at("a",0.0,0.0,60),at("b",4.0,0.0,50))).size)
        // With MODIS in the pair the link is 5 km.
        assertEquals(1,clusterFires(listOf(at("a",0.0,0.0,60),at("b",4.0,0.0,50,"MODIS AQUA"))).size)
        assertEquals(2,clusterFires(listOf(at("a",0.0,0.0,60),at("b",6.0,0.0,50,"MODIS AQUA"))).size)
        // A chain joins (single linkage), whatever the input order.
        val chain=listOf(at("c",5.0,0.0,40),at("a",0.0,0.0,60),at("b",2.5,0.0,50))
        val g=clusterFires(chain)
        assertEquals(1,g.size); assertEquals(listOf("D:a","D:b","D:c"),g[0].map { it.id })
        assertEquals(g,clusterFires(chain.reversed()))
    }

    @Test fun fireModelAndLines() {
        val group=listOf(at("1",20.0,20.0,27*60,frp=3.2),at("2",21.0,20.5,20*60,frp=12.4),at("3",20.5,19.5,3*60,"SENTINEL-3A",frp=null),
            at("4",19.8,20.2,3*60+5),at("5",20.2,19.9,3*60+10),at("6",20.9,20.1,3*60+20))
        val f=firesOf(group,lat,lon).single()
        assertEquals("F:1",f.id); assertEquals(6,f.count)
        assertEquals(min(27*60),f.first); assertEquals(min(3*60),f.last)
        assertEquals(12.4,f.maxFrp!!,1e-9)
        assertEquals(listOf("NASA FIRMS (VIIRS)","Sentinel-3"),f.sources)
        assertEquals("SV",letters(f.nearestBearing))
        val place=QuakePlace("Senec","Bratislavský kraj","Slovensko")
        assertEquals("Senec",fireTitle(place)); assertEquals("Požiar",fireTitle(null))
        assertEquals("${f.nearestKm.let { Math.round(it) }} km SV · Slovensko · pred 3 h",fireSubtitle(f,place,now,letters))
        assertEquals("6 detekcií",firePill(f))
        assertEquals("Aktívny požiar zachytený satelitom – posledná detekcia pred 3 h",fireClass(f,now))
        assertEquals("6 (najvyššia 12,4 MW)",fireDetectionsText(f))
        val (left,right)=fireCells(f,place,{ it.atZone(ZoneOffset.UTC).toLocalTime().toString() },letters)
        assertEquals(listOf("Poloha","Región","Detekcie"),left.map { it.label })
        assertEquals(listOf("Vzdialenosť","Prvá","Posledná"),right.map { it.label })
        assertEquals("Bratislavský kraj, Slovensko",left[1].value); assertEquals("6 (najvyššia 12,4 MW)",left[2].value)
        assertEquals(EventIcon.Fire,left[2].icon)
        assertEquals("13:10",right[2].value)
        // Without any FRP only the count.
        assertEquals("1",fireDetectionsText(firesOf(listOf(at("x",0.0,0.0,10,frp=null)),lat,lon).single()))
    }

    @Test fun detectionPlurals() {
        fun pill(n: Int)=firePill(firesOf((1..n).map { at("p$it",it*0.5,0.0,10) },lat,lon).single())
        assertEquals("1 detekcia",pill(1)); assertEquals("3 detekcie",pill(3)); assertEquals("5 detekcií",pill(5))
    }

    @Test fun ageColours() {
        assertEquals(FireAge.Fresh,fireAge(min(5*60+59),now))
        assertEquals(FireAge.Recent,fireAge(min(6*60),now))
        assertEquals(FireAge.Recent,fireAge(min(23*60+59),now))
        assertEquals(FireAge.Old,fireAge(min(24*60),now))
        assertEquals("#FF6D00",cssColor(FireAge.Fresh.argb)); assertEquals("#FFA000",cssColor(FireAge.Recent.argb)); assertEquals("#9AA6B7",cssColor(FireAge.Old.argb))
        // Distinct from lightning red and yellow and from the magnitude palette.
        val others=StrikeAge.values().filter { it!=StrikeAge.Old }.map { it.argb }+listOf(1.0,2.0,3.0,4.0,5.0,6.0).map { magnitudeArgb(it) }
        FireAge.values().filter { it!=FireAge.Old }.forEach { assertFalse(it.argb in others) }
        assertEquals(listOf("do 6 h","6–24 h","nad 24 h"),fireAgeLegend().map { uiText(it.second) })
    }

    @Test fun dataInsideOutsideAndPeriod() {
        val near=at("n",10.0,0.0,60); val far=at("f",150.0,0.0,60); val far2=at("g",151.0,0.0,50)
        val d=FireData(listOf(near,far,far2),FireSettings(100,3,true),now,lat,lon)
        assertEquals(setOf("D:n"),d.inside)
        assertEquals(1,d.fires.size)
        assertEquals(2,d.fireOf("D:f")!!.count)
        assertEquals(d.fireOf("D:f"),d.fire("F:f"))
        assertNull(d.fireOf("D:none"))
        val low=at("l",1.0,0.0,60,conf="Low"); val old=at("o",1.0,0.0,4*24*60)
        assertEquals(listOf("D:n"),selectDetections(listOf(near,low,old),FireSettings(100,3,true),now).map { it.id })
        assertEquals(listOf("D:n","D:l"),selectDetections(listOf(near,low,old),FireSettings(100,3,false),now).map { it.id })
        assertEquals(3,selectDetections(listOf(near,low,old),FireSettings(100,7,false),now).size)
    }

    @Test fun settingsDefaults() {
        val p=FakePrefs()
        assertEquals(FireSettings(1000,3,true),FireSettings.read(p))
        FireSettings.write(p,FireSettings(1000,7,false))
        assertEquals(FireSettings(1000,7,false),FireSettings.read(p))
        p.edit().putInt("fireDays",5).apply()
        assertEquals(3,FireSettings.read(p).days)
    }

    @Test fun creditsAndMap() {
        val v=at("v",0.0,0.0,30); val s=at("s",1.0,0.0,8*60,"SENTINEL-3B"); val m=at("m",150.0,0.0,30*60,"MODIS AQUA")
        assertEquals("Contains modified Copernicus Sentinel data 2026",sentinelCredit(listOf(v,s),now,ZoneOffset.UTC))
        assertNull(sentinelCredit(listOf(v),now,ZoneOffset.UTC))
        assertEquals("Contains modified Copernicus Sentinel data 2027",sentinelCreditText(2027))
        // The fire detail has no credit line; the More sheet credits Sentinel, NASA FIRMS (LANCE) with its disclaimer and EFFIS.
        fun source(name: String)=sequenceOf(java.io.File("src/main/java/sk/perun/weather/ui/$name"),java.io.File("app/src/main/java/sk/perun/weather/ui/$name")).first { it.exists() }.readText()
        val more=source("AttributionFooter.kt")
        listOf("sentinelCreditText(","FirmsAcknowledgement","\$FirmsSource (LANCE)","\$EffisCredit").forEach { assertTrue(it,more.contains(it)) }
        val detail=source("AlertEvents.kt").substringAfter("private fun FireDetail(").substringBefore("\n}")
        listOf("fireCredit","sentinelCredit","FirmsAcknowledgement","EffisCredit","LANCE").forEach { assertFalse(it,detail.contains(it)) }
        val items=fireMapItems(listOf(v,s,m),setOf("D:v","D:s"),now)
        // Outside first (drawn below), then inside oldest to newest; colour by age, flame size as the bolt.
        assertEquals(listOf("D:m","D:s","D:v"),items.map { it.getString("id") })
        assertEquals(listOf("f","f","f"),items.map { it.getString("k") })
        assertEquals(listOf("#9AA6B7","#FFA000","#FF6D00"),items.map { it.getString("c") })
        assertFalse(items[0].getBoolean("in")); assertEquals(BoltPx,items[0].getDouble("r"),1e-9)
        val json=JSONArray(eventsMapJson(emptyList(),listOf(JSONObject().put("id","L:1").put("k","l")),items))
        assertEquals("D:m",json.getJSONObject(0).getString("id")); assertEquals("L:1",json.getJSONObject(3).getString("id"))
        val legend=mapLegend(false,false,500,true)
        assertEquals("Požiar (satelitná detekcia), farba podľa veku",legend.getJSONObject("fire").getString("label"))
        assertEquals(3,legend.getJSONObject("fire").getJSONArray("bands").length())
        assertFalse(mapLegend(true,true,500).has("fire"))
        val popup=JSONObject(firePopupJson(v,QuakePlace("Senec","Bratislavský kraj","Slovensko"),uiText(R.string.events_popup_fire),"5. 12. 15:40",now,3))
        assertEquals("Senec",popup.getString("title")); assertEquals("Slovensko",popup.getString("country"))
        assertEquals("požiar",popup.getString("mag")); assertEquals(FireGlyphD,popup.getString("icon")); assertEquals("#FF6D00",popup.getString("c"))
        assertNotEquals(FlamePx,0.0)
    }
}
