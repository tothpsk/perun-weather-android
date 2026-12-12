package sk.perun.weather.ui

import android.content.SharedPreferences
import sk.perun.weather.R
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.cos

class LightningTest : ResourceStringsTestBase() {
    // Bratislava.
    private val lat=48.15; private val lon=17.11
    private val now=Instant.parse("2026-12-05T16:04:00Z")
    private fun min(m: Long)=now.minusSeconds(m*60)
    /** A point x km east and y km north of the location (flat approximation, fine for tens of km). */
    private fun at(xKm: Double,yKm: Double,minutesAgo: Long,sat: String="meteosat12")=
        Strike(min(minutesAgo),lat+yKm/111.195,lon+xKm/(111.195*cos(Math.toRadians(lat))),sat)
    // The compass letters (cardinal) need the Android runtime.
    private val letters={ b: Double -> when { b<22.5 || b>=337.5 ->"S"; b<67.5 ->"SV"; b<112.5 ->"V"; b<157.5 ->"JV"; b<202.5 ->"J"; b<247.5 ->"JZ"; b<292.5 ->"Z"; else ->"SZ" } }

    private val geojson="""{"type":"FeatureCollection","features":[
      {"type":"Feature","properties":{"utc":"2026-12-05T16:02:10+00:00","energy":50.0,"satellite":"meteosat12"},"geometry":{"type":"Point","coordinates":[17.5875,48.3772]}},
      {"type":"Feature","properties":{"utc":"2026-12-05T15:58:00Z","energy":1114.0,"satellite":"goes19"},"geometry":{"type":"Point","coordinates":[-80.1,25.7]}},
      {"type":"Feature","properties":{"utc":"2026-12-05T15:40:00+01:00","satellite":"goes18"},"geometry":{"type":"Point","coordinates":[-120.0,35.0]}},
      {"type":"Feature","properties":{"utc":"not a time","satellite":"meteosat12"},"geometry":{"type":"Point","coordinates":[17.0,48.0]}},
      {"type":"Feature","properties":{"utc":"2026-12-05T16:00:00+00:00"},"geometry":{"type":"Point","coordinates":[17.0,95.0]}},
      {"type":"Feature","properties":{"utc":"2026-12-05T16:00:00+00:00"}}
    ]}"""

    @Test fun parsesTheGeoJson() {
        val s=parseLightning(geojson)
        assertEquals(3,s.size)
        assertEquals(Instant.parse("2026-12-05T16:02:10Z"),s[0].time)
        assertEquals(48.3772,s[0].latitude,1e-9); assertEquals(17.5875,s[0].longitude,1e-9)
        assertEquals("meteosat12",s[0].satellite); assertEquals(50.0,s[0].energy!!,1e-9)
        // Offsets are converted to UTC.
        assertEquals(Instant.parse("2026-12-05T14:40:00Z"),s[2].time)
        assertNull(s[2].energy)
        assertEquals(emptyList<Strike>(),parseLightning("""{"type":"FeatureCollection"}"""))
        // The ID stays the same for the same strike, so the popup and the selection survive a refresh.
        assertEquals(parseLightning(geojson)[0].id,s[0].id)
        assertTrue(s[0].id.startsWith("L:"))
    }

    @Test fun eumetsatAttributionOnlyWithMeteosat() {
        val utc=java.time.ZoneOffset.UTC
        val t=Instant.parse("2026-12-05T16:00:00Z")
        assertEquals("Contains modified EUMETSAT Meteosat data 2026",eumetsatCredit(listOf(at(0.0,0.0,1,"goes19"),at(1.0,0.0,2)),t,utc))
        assertNull(eumetsatCredit(listOf(at(0.0,0.0,1,"goes19"),at(1.0,0.0,2,"goes18")),t,utc))
        assertNull(eumetsatCredit(emptyList(),t,utc))
        assertEquals("Contains modified EUMETSAT Meteosat data 2027",eumetsatCredit(listOf(at(0.0,0.0,1)),Instant.parse("2027-01-01T00:30:00Z"),utc))
    }

    @Test fun satellites() {
        assertEquals("EUMETSAT MTG LI",satelliteName("meteosat12"))
        assertEquals("NOAA GOES GLM",satelliteName("goes18"))
        assertEquals("NOAA GOES GLM",satelliteName("GOES19"))
        assertEquals("HIMAWARI",satelliteName("himawari"))
    }

    @Test fun urlsAndSettings() {
        assertEquals("https://api.librewxr.net/v2/lightning?lat=48.1500&lon=17.1100&radius_km=100&minutes=30&limit=5000",lightningUrl(lat,lon,100,30,LightningRadiusLimit))
        assertTrue(lightningUrl(lat,lon,5000,500,1).contains("radius_km=2000&minutes=120&limit=1"))
        // The map's wider ring: twice the area, at most 2000 km, none at 2000 km.
        assertEquals(2000,lightningWideKm(LightningSettings()))
        assertEquals(200,lightningWideKm(LightningSettings(100,30)))
        assertEquals(2000,lightningWideKm(LightningSettings(1500,30)))
        assertNull(lightningWideKm(LightningSettings(2000,30)))
        assertEquals(LightningSettings(1000,30),LightningSettings())
        val p=FakePrefs()
        assertEquals(LightningSettings(),LightningSettings.read(p))
        // The radius is the shared area (radius_km, the earthquake key of earlier builds): no lightning radius of its own.
        p.edit().putInt("radius_km",300).apply()
        assertEquals(LightningSettings(300,30),LightningSettings.read(p))
        assertEquals(300,NearbySettings.read(p).radiusKm)
        p.edit().putInt("lightningRadiusKm",50).apply()
        assertEquals(300,LightningSettings.read(p).radiusKm)
        LightningSettings.write(p,LightningSettings(2000,60))
        assertEquals(60,p.getInt("lightningMinutes",0)); assertEquals(300,p.getInt("radius_km",0))
        assertEquals(LightningSettings(300,60),LightningSettings.read(p))
        NearbySettings.write(p,NearbySettings(2000,2.5,7))
        assertEquals(LightningSettings(2000,60),LightningSettings.read(p))
        p.edit().putInt("lightningMinutes",45).apply()
        assertEquals(30,LightningSettings.read(p).minutes)
        assertEquals(listOf(15,30,60,120),LightningSettings.Minutes)
    }

    @Test fun alertsTabIsRememberedAndTheBarTogglesIt() {
        val p=FakePrefs()
        assertEquals(0,readAlertsTab(p))
        writeAlertsTab(p,1); assertEquals(1,readAlertsTab(p))
        writeAlertsTab(p,0); assertEquals(0,readAlertsTab(p))
        p.edit().putInt(AlertsTabKey,7).apply(); assertEquals(0,readAlertsTab(p))
        // On the Alerts screen a tap on its icon switches the tab; from elsewhere it opens the remembered one.
        assertEquals(1,alertsTabAfterNavTap(0,true)); assertEquals(0,alertsTabAfterNavTap(1,true))
        assertEquals(1,alertsTabAfterNavTap(1,false)); assertEquals(0,alertsTabAfterNavTap(0,false))
    }

    @Test fun pillDescriptionsAndAgeLegend() {
        assertEquals("Zemetrasenia: 6",typeDescription("Zemetrasenia",6))
        assertEquals("Blesky: 0",typeDescription("Blesky",0))
        assertEquals("Požiare",typeDescription("Požiare",null))
        assertEquals(listOf(StrikeAge.Fresh,StrikeAge.Recent,StrikeAge.Old),ageLegend().map { it.first })
        assertEquals(listOf("do 15 min","15–30 min","nad 30 min"),ageLegend().map { uiText(it.second) })
        assertTrue(uiText(R.string.events_note_lightning).contains("červená – posledných 15 min, žltá – 15 až 30 min, sivá – staršie ako 30 min"))
        assertFalse(uiText(R.string.events_note_lightning).contains("reálnom"))
    }

    @Test fun singleLinkageClusters() {
        // A chain: a-b 10 km, b-c 10 km, so a and c (20 km apart) are one storm; d is 40 km further.
        val a=at(0.0,30.0,3); val b=at(10.0,30.0,2); val c=at(20.0,30.0,1); val d=at(60.0,30.0,20)
        val groups=clusterStrikes(listOf(c,d,a,b))
        assertEquals(2,groups.size)
        assertEquals(listOf(d),groups[0]); assertEquals(listOf(a,b,c),groups[1])
        // Deterministic: any order of the input gives the same groups; a duplicate counts once.
        assertEquals(groups,clusterStrikes(listOf(b,a,d,c,a)))
        assertEquals(groups,clusterStrikes(listOf(d,c,b,a)))
        assertEquals(emptyList<List<Strike>>(),clusterStrikes(emptyList()))
        // Just over the link distance stays apart.
        assertEquals(2,clusterStrikes(listOf(at(0.0,0.0,1),at(15.3,0.0,1))).size)
        assertEquals(1,clusterStrikes(listOf(at(0.0,0.0,1),at(14.7,0.0,1))).size)
    }

    @Test fun clustersThousandsQuickly() {
        val r=java.util.Random(7)
        // Three storms of 1000 strikes each, about 300 km apart.
        val strikes=(0 until 3000).map { i -> at((i%3)*300.0+r.nextGaussian()*4,r.nextGaussian()*4,(i%30).toLong()) }
        val t=System.nanoTime()
        val storms=stormsOf(strikes,lat,lon)
        val ms=(System.nanoTime()-t)/1_000_000
        assertEquals(3000,storms.sumOf { it.count })
        assertTrue("$ms ms",ms<3000)
        assertTrue(storms.size<=6)
    }

    @Test fun stormFields() {
        val s=stormsOf(listOf(at(30.0,30.0,20,"goes19"),at(34.0,30.0,2),at(32.0,33.0,9)),lat,lon).single()
        assertEquals(3,s.count)
        assertEquals(min(20),s.first); assertEquals(min(2),s.last)
        assertEquals(listOf("EUMETSAT MTG LI","NOAA GOES GLM"),s.satellites)
        assertEquals(hypot(30.0,30.0),s.nearestKm,0.5); assertEquals(45.0,s.nearestBearing,1.0)
        assertEquals(hypot(32.0,31.0),s.distanceKm,0.5)
        assertEquals("S:"+at(30.0,30.0,20).id.removePrefix("L:"),s.id)
        assertEquals("SV",letters(s.bearing))
        // Storms: the most recent first.
        val two=stormsOf(listOf(at(0.0,40.0,25),at(0.0,-40.0,5)),lat,lon)
        assertEquals(listOf(min(5),min(25)),two.map { it.last })
    }

    private fun hypot(a: Double,b: Double)=kotlin.math.hypot(a,b)

    @Test fun ageColours() {
        assertEquals(StrikeAge.Fresh,strikeAge(now.minusSeconds(14*60+59),now))
        assertEquals(StrikeAge.Recent,strikeAge(min(15),now))
        assertEquals(StrikeAge.Recent,strikeAge(now.minusSeconds(29*60+59),now))
        assertEquals(StrikeAge.Old,strikeAge(min(30),now))
        assertEquals(StrikeAge.Fresh,strikeAge(now.plusSeconds(30),now))
        assertEquals(0xFFFF5252,StrikeAge.Fresh.argb); assertEquals(0xFFFFD54F,StrikeAge.Recent.argb); assertEquals(0xFF9AA6B7,StrikeAge.Old.argb)
        // Not one of the magnitude colours of the earthquake dots.
        val magnitudes=listOf(1.0,2.5,3.5,4.5,5.5,6.5).map { magnitudeArgb(it) }.toSet()
        StrikeAge.entries.forEach { assertFalse(it.name,it.argb in magnitudes) }
    }

    @Test fun stormCardAndDetail() {
        val s=stormsOf(listOf(at(30.0,30.0,20),at(34.0,30.0,2),at(32.0,33.0,9)),lat,lon).single()
        val place=QuakePlace("Trnava","Trnavský kraj","Slovensko")
        assertEquals("Trnava",stormTitle(place))
        // A locality never carries its country.
        assertEquals("Trnava",stormTitle(QuakePlace("Trnava, Slovensko","Trnavský kraj","Slovensko")))
        assertEquals("42 km SV · Slovensko · pred 2 min",stormSubtitle(s,place,now,letters))
        // Without a locality: the region; without a place: "Búrka" and no country.
        assertEquals("Trnavský kraj",stormTitle(QuakePlace("","Trnavský kraj","Slovensko")))
        assertEquals("Búrka",stormTitle(null))
        assertEquals("42 km SV · pred 2 min",stormSubtitle(s,null,now,letters))
        assertEquals("Búrka s bleskami – posledný blesk pred 2 min",stormClass(s,now))
        val (left,right)=stormCells(s,place,{ "t"+it.epochSecond },30,letters)
        assertEquals(listOf(EventIcon.Position,EventIcon.Region,EventIcon.Strikes),left.map { it.icon })
        assertEquals(listOf(EventIcon.Distance,EventIcon.Time,EventIcon.Time),right.map { it.icon })
        assertEquals(listOf("Poloha","Región","Blesky"),left.map { it.label })
        assertEquals(listOf("Vzdialenosť","Prvý","Posledný"),right.map { it.label })
        assertEquals("Trnavský kraj, Slovensko",left[1].value)
        assertEquals("t"+s.first.epochSecond,right[1].value); assertEquals("t"+s.last.epochSecond,right[2].value)
        // The distance of the nearest strike, as on the card, without an extra note.
        assertEquals("42 km SV",right[0].value); assertNull(right[0].note)
        assertEquals("3 za 30 min",left[2].value)
        assertEquals("–",stormCells(s,null,{ "" },30,letters).first[1].value)
        assertEquals(placeKey(48.4,17.6),stormPlacePoint(s.copy(latitude=48.4321,longitude=17.5876)).let { placeKey(it.first,it.second) })
    }

    @Test fun plurals() {
        val s=stormsOf(listOf(at(0.0,0.0,1)),lat,lon).single()
        assertEquals("1 blesk",stormPill(s))
        assertEquals("3 blesky",stormPill(s.copy(strikes=List(3) { s.strikes[0] })))
        assertEquals("24 bleskov",stormPill(s.copy(strikes=List(24) { s.strikes[0] })))
    }

    @Test fun mapBoltsAndPopup() {
        val inside=at(5.0,5.0,2); val older=at(6.0,5.0,20); val far=at(400.0,0.0,40)
        val items=strikeMapItems(listOf(far,inside,older),setOf(inside.id,older.id),now)
        // Outside first, then inside oldest to newest: the newest strike in the radius is drawn on top.
        assertEquals(listOf(far.id,older.id,inside.id),items.map { it.getString("id") })
        assertEquals(listOf("#9AA6B7","#FFD54F","#FF5252"),items.map { it.getString("c") })
        assertEquals(listOf(false,true,true),items.map { it.getBoolean("in") })
        assertTrue(items.all { it.getString("k")=="l" })
        // Earthquakes before the bolts.
        val q=NearbyEvent(NearbyKind.Earthquake,"q1",min(60),48.0,17.0,20.0,180.0,"Slovakia",2.6,5.0,EmscSource)
        val json=JSONArray(eventsMapJson(quakeMapItems(listOf(q),setOf("q1")),items))
        assertEquals("q",json.getJSONObject(0).getString("k")); assertEquals("l",json.getJSONObject(3).getString("k"))
        // At most MaxBolts, the radius first.
        val many=(0 until MaxBolts+50).map { at(500.0+it*0.1,0.0,1) }
        val capped=strikeMapItems(many+inside,setOf(inside.id),now)
        assertEquals(MaxBolts,capped.size); assertEquals(inside.id,capped.last().getString("id"))
        val pop=JSONObject(strikePopupJson(inside,QuakePlace("Trnava","Trnavský kraj","Slovensko"),uiText(R.string.events_popup_lightning),"5. 12. 16:02",now,4))
        // Place in bold, the country muted on the same line (the page adds " · ").
        assertEquals("Trnava",pop.getString("title")); assertEquals("Slovensko",pop.getString("country"))
        assertEquals(BoltPx,pop.getDouble("r"),0.0)
        // Without a locality the region, then the country once.
        JSONObject(strikePopupJson(inside,QuakePlace("","","Slovensko"),"x","t",now,1)).let { assertEquals("Slovensko",it.getString("title")); assertEquals("",it.getString("country")) }
        assertEquals("blesk",pop.getString("mag")); assertEquals(BoltGlyphD,pop.getString("icon")); assertEquals(" · ",pop.getString("sep")); assertEquals("5. 12. 16:02",pop.getString("time"))
        assertEquals("#FF5252",pop.getString("c")); assertEquals(4,pop.getInt("tick")); assertEquals(inside.id,pop.getString("id"))
    }

    @Test fun outsideStrikeGetsItsStorm() {
        val a=at(5.0,5.0,2); val b=at(300.0,0.0,3); val c=at(305.0,0.0,4)
        val d=LightningData(listOf(a),listOf(a,b,c),LightningSettings(),now,lat,lon)
        assertEquals(1,d.storms.size); assertEquals(3,d.all.size)
        assertEquals(1,d.stormOf(a.id)!!.count)
        val far=d.stormOf(b.id)!!
        assertEquals(2,far.count); assertEquals(far,d.storm(far.id))
        assertNull(d.stormOf("L:0:0,0"))
        // The list keeps only strikes in the radius and the period.
        assertEquals(listOf(a),selectStrikes(listOf(a,b,at(1.0,1.0,45)),lat,lon,LightningSettings(100,30),now))
    }

    @Test fun togglesKeepOneTypeOn() {
        val both=setOf(NearbyType.Earthquake,NearbyType.Lightning)
        val all=both+NearbyType.Fire
        assertEquals(setOf(NearbyType.Lightning),toggleType(both,NearbyType.Earthquake))
        assertEquals(setOf(NearbyType.Lightning),toggleType(setOf(NearbyType.Lightning),NearbyType.Lightning))
        assertEquals(both,toggleType(setOf(NearbyType.Lightning),NearbyType.Earthquake))
        // Fires are a type like the others now.
        assertEquals(all,toggleType(both,NearbyType.Fire))
        assertEquals(setOf(NearbyType.Fire),toggleType(setOf(NearbyType.Fire,NearbyType.Lightning),NearbyType.Lightning))
        assertEquals(setOf(NearbyType.Fire),toggleType(setOf(NearbyType.Fire),NearbyType.Fire))
        val p=FakePrefs()
        // Disasters (GDACS) are on by default too.
        assertEquals(all+NearbyType.Disaster,readTypes(p))
        writeTypes(p,setOf(NearbyType.Lightning))
        assertEquals(setOf(NearbyType.Lightning),readTypes(p))
        p.edit().putBoolean("showLightning",false).apply()
        assertEquals(setOf(NearbyType.Earthquake),readTypes(p))
        writeTypes(p,setOf(NearbyType.Fire))
        assertEquals(setOf(NearbyType.Fire),readTypes(p))
    }

    @Test fun combinedListNewestFirst() {
        val q1=NearbyEvent(NearbyKind.Earthquake,"q1",min(60),48.0,17.0,20.0,180.0,"Slovakia",2.6,5.0,EmscSource)
        val q2=NearbyEvent(NearbyKind.Earthquake,"q2",min(1),48.0,17.0,20.0,180.0,"Slovakia",2.6,5.0,EmscSource)
        val storms=stormsOf(listOf(at(0.0,40.0,25),at(0.0,40.0,30),at(0.0,-40.0,5)),lat,lon)
        val all=nearbyItems(listOf(q1,q2),storms,setOf(NearbyType.Earthquake,NearbyType.Lightning))
        // A storm sorts by its last strike.
        assertEquals(listOf(min(1),min(5),min(25),min(60)),all.map { it.time })
        assertEquals("q2",all[0].id); assertTrue(all[1] is NearbyItem.Lightning)
        assertEquals(listOf("q2","q1"),nearbyItems(listOf(q1,q2),storms,setOf(NearbyType.Earthquake)).map { it.id })
        assertEquals(2,nearbyItems(listOf(q1,q2),storms,setOf(NearbyType.Lightning)).size)
        assertEquals(2,nearbyItems(null,storms,setOf(NearbyType.Earthquake,NearbyType.Lightning)).size)
    }

    @Test fun stormsInTheAreaReachTheList() {
        // The owner's case: strikes 150-250 km away. With an area of 100 km they stay on the map only; with the shared
        // default of 1000 km they are storms in the list, next to the earthquakes, and counted on the tab.
        val strikes=listOf(at(150.0,0.0,3),at(152.0,1.0,2),at(0.0,-250.0,12),at(3.0,-251.0,8))
        val q=NearbyEvent(NearbyKind.Earthquake,"q",min(90),lat+1,lon,111.0,0.0,"Poland",3.0,10.0,EmscSource)
        val both=setOf(NearbyType.Earthquake,NearbyType.Lightning)
        fun data(km: Int)=LightningData(selectStrikes(strikes,lat,lon,LightningSettings(km,30),now),strikes,LightningSettings(km,30),now,lat,lon)
        val small=data(100)
        assertEquals(0,small.storms.size); assertEquals(4,small.all.size)
        assertEquals(listOf("q"),nearbyItems(listOf(q),small.storms,both).map { it.id })
        val wide=data(LightningSettings.read(FakePrefs()).radiusKm)
        assertEquals(2,wide.storms.size)
        val items=nearbyItems(listOf(q),wide.storms,both)
        assertEquals(3,items.size)
        // Newest first: the storm with the last strike 2 min ago, the one of 8 min, then the earthquake of 90 min.
        assertEquals(listOf(min(2),min(8),min(90)),items.map { it.time })
        assertTrue(items[0] is NearbyItem.Lightning && items[1] is NearbyItem.Lightning && items[2] is NearbyItem.Quake)
        assertEquals(2,(items[0] as NearbyItem.Lightning).storm.count)
        // Only lightning, only earthquakes.
        assertEquals(2,nearbyItems(listOf(q),wide.storms,setOf(NearbyType.Lightning)).size)
        assertEquals(1,nearbyItems(listOf(q),wide.storms,setOf(NearbyType.Earthquake)).size)
    }
}

/** SharedPreferences in memory for the JVM tests. */
internal class FakePrefs : SharedPreferences {
    val map=HashMap<String,Any?>()
    override fun getAll(): MutableMap<String,*> = map
    override fun getString(key: String,defValue: String?) = map[key] as? String ?: defValue
    override fun getStringSet(key: String,defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String,defValue: Int) = map[key] as? Int ?: defValue
    override fun getLong(key: String,defValue: Long) = map[key] as? Long ?: defValue
    override fun getFloat(key: String,defValue: Float) = map[key] as? Float ?: defValue
    override fun getBoolean(key: String,defValue: Boolean) = map[key] as? Boolean ?: defValue
    override fun contains(key: String) = key in map
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        val put=HashMap<String,Any?>()
        override fun putString(key: String,value: String?): SharedPreferences.Editor { put[key]=value; return this }
        override fun putStringSet(key: String,values: MutableSet<String>?): SharedPreferences.Editor { put[key]=values; return this }
        override fun putInt(key: String,value: Int): SharedPreferences.Editor { put[key]=value; return this }
        override fun putLong(key: String,value: Long): SharedPreferences.Editor { put[key]=value; return this }
        override fun putFloat(key: String,value: Float): SharedPreferences.Editor { put[key]=value; return this }
        override fun putBoolean(key: String,value: Boolean): SharedPreferences.Editor { put[key]=value; return this }
        override fun remove(key: String): SharedPreferences.Editor { put[key]=null; return this }
        override fun clear(): SharedPreferences.Editor { map.clear(); return this }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() { map.putAll(put) }
    }
}
