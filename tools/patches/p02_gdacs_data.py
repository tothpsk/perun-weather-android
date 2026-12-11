import os,json,urllib.request,datetime
MAIN='app/src/main/java/sk/perun/weather/ui/Gdacs.kt'
TEST='app/src/test/java/sk/perun/weather/ui/GdacsTest.kt'
KT=r'''package sk.perun.weather.ui

import android.content.SharedPreferences
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CompletableFuture

/**
 * Disasters of the Nearby events tab: volcanic eruptions, floods and tropical cyclones of GDACS (Global Disaster Alert
 * and Coordination System of the United Nations and the European Commission). Earthquakes and wildfires of GDACS are
 * left out, the app has them from EMSC / USGS and EFFIS. Tsunami is left out too: the event list has no tsunami field,
 * only the detail of a single earthquake has, and that request is slow. Indicative information, not official warnings,
 * so outside UnifiedAlert.
 */
internal enum class GdacsType(val code: String) {
    Volcano("VO"), Flood("FL"), Cyclone("TC");
    companion object { fun of(code: String): GdacsType? = values().firstOrNull { it.code.equals(code.trim(),ignoreCase=true) } }
}
/** Alert levels of GDACS, weakest first, so they compare by their order. */
internal enum class GdacsLevel {
    Green, Orange, Red;
    companion object { fun of(name: String): GdacsLevel? = values().firstOrNull { it.name.equals(name.trim(),ignoreCase=true) } }
}

/**
 * One event of the list. id is the type code and the event ID of GDACS ("TC:1001353") and stays through the episodes
 * (updates) of the event. name is the proper name when GDACS gives one (a volcano, a cyclone), otherwise empty.
 * severity is the text of GDACS ("Intense Tropical Cyclone (maximum wind speed of 243 km/h)"), null when it says nothing.
 */
internal data class GdacsEvent(
    val type: GdacsType,val id: String,val episode: Long,val level: GdacsLevel,val name: String,val country: String,
    val latitude: Double,val longitude: Double,val from: Instant,val to: Instant,val modified: Instant?,
    val severity: String?,val current: Boolean,val url: String?,val distanceKm: Double,val bearing: Double,
)

/** Period (key gdacsDays, 3/7/14 days, default 7) and the types (keys gdacsVolcano, gdacsFlood, gdacsCyclone, default on); the radius is the shared area. */
internal data class GdacsSettings(val radiusKm: Int=1000,val days: Int=7,val volcano: Boolean=true,val flood: Boolean=true,val cyclone: Boolean=true) {
    val types: Set<GdacsType> get()=setOfNotNull(GdacsType.Volcano.takeIf { volcano },GdacsType.Flood.takeIf { flood },GdacsType.Cyclone.takeIf { cyclone })
    companion object {
        val Days=listOf(3,7,14)
        const val DaysKey="gdacsDays"
        const val VolcanoKey="gdacsVolcano"
        const val FloodKey="gdacsFlood"
        const val CycloneKey="gdacsCyclone"
        fun read(p: SharedPreferences)=GdacsSettings(
            NearbySettings.read(p).radiusKm,
            p.getInt(DaysKey,7).takeIf { it in Days } ?: 7,
            p.getBoolean(VolcanoKey,true),p.getBoolean(FloodKey,true),p.getBoolean(CycloneKey,true),
        )
        /** Only the GDACS keys: the radius is written by NearbySettings. */
        fun write(p: SharedPreferences,s: GdacsSettings) {
            p.edit().putInt(DaysKey,s.days).putBoolean(VolcanoKey,s.volcano).putBoolean(FloodKey,s.flood).putBoolean(CycloneKey,s.cyclone).apply()
        }
    }
}

internal const val GdacsSource="GDACS"
internal const val GdacsSite="https://www.gdacs.org/"
private const val GdacsList="https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH"
/** The request always asks for the last 30 days, the period of the settings is applied to the answer: an event that began earlier and still lasts stays in. */
internal const val GdacsQueryDays=30L
/** One answer carries at most 100 events. */
internal const val GdacsPageSize=100
internal const val GdacsCacheSeconds=30*60L

/** The list of one type, all alert levels; whole days (UTC), so the URL and its cache entry stay the same within a day. */
internal fun gdacsUrl(type: GdacsType,now: Instant): String {
    val today=now.atOffset(ZoneOffset.UTC).toLocalDate()
    return "$GdacsList?eventlist=${type.code}&alertlevel=green;orange;red&fromdate=${today.minusDays(GdacsQueryDays)}&todate=$today"
}

private fun JSONObject.gdacsText(k: String): String = if (isNull(k)) "" else optString(k).trim()
/** "2026-12-03T06:00:00", taken as UTC. */
private fun gdacsTime(s: String): Instant? =
    runCatching { LocalDateTime.parse(s).toInstant(ZoneOffset.UTC) }.getOrNull() ?: runCatching { Instant.parse(s) }.getOrNull()
/** The severity text, without the empty ones: volcanoes come with "", floods with "Magnitude 0 ". */
internal fun gdacsSeverity(o: JSONObject?): String? {
    if (o==null) return null
    val value=o.optDouble("severity",Double.NaN)
    val text=o.gdacsText("severitytext").split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    return text.takeIf { it.isNotEmpty() && value.isFinite() && value>0.0 }
}

/** Events of an answer and the number of its features (the page size tells when the answer was cut). */
internal class GdacsAnswer(val events: List<GdacsEvent>,val count: Int)
/**
 * Volcanoes, floods and tropical cyclones of a GDACS event list (GeoJSON); other types and events without an ID, a known
 * alert level, a position or a start are left out. The level is the one of the whole event (alertlevel).
 */
internal fun parseGdacs(json: String,latitude: Double,longitude: Double): GdacsAnswer {
    val features=JSONObject(json).optJSONArray("features") ?: return GdacsAnswer(emptyList(),0)
    val events=(0 until features.length()).mapNotNull { i ->
        val f=features.optJSONObject(i) ?: return@mapNotNull null
        val p=f.optJSONObject("properties") ?: return@mapNotNull null
        val type=GdacsType.of(p.gdacsText("eventtype")) ?: return@mapNotNull null
        val level=GdacsLevel.of(p.gdacsText("alertlevel")) ?: return@mapNotNull null
        val eventId=p.optLong("eventid",-1L).takeIf { it>=0 } ?: return@mapNotNull null
        val c=f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
        val lon=c.optDouble(0).takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        val lat=c.optDouble(1).takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val from=gdacsTime(p.gdacsText("fromdate")) ?: return@mapNotNull null
        val to=gdacsTime(p.gdacsText("todate"))?.takeIf { !it.isBefore(from) } ?: from
        val affected=p.optJSONArray("affectedcountries")
        val country=p.gdacsText("country").ifEmpty {
            if (affected==null) "" else (0 until affected.length()).mapNotNull { n -> affected.optJSONObject(n)?.gdacsText("countryname")?.takeIf { it.isNotEmpty() } }.distinct().joinToString(", ")
        }
        GdacsEvent(type,type.code+":"+eventId,p.optLong("episodeid",0L),level,p.gdacsText("eventname"),country,lat,lon,from,to,
            gdacsTime(p.gdacsText("datemodified")),gdacsSeverity(p.optJSONObject("severitydata")),p.gdacsText("iscurrent").equals("true",ignoreCase=true),
            p.optJSONObject("url")?.gdacsText("report")?.takeIf { it.startsWith(GdacsSite) },
            distanceKm(latitude,longitude,lat,lon),bearingDeg(latitude,longitude,lat,lon))
    }
    return GdacsAnswer(events,features.length())
}

/**
 * One item per event (the latest episode wins), of the chosen types, that lasted into the period; newest first. The
 * radius is not applied: the world view of the map shows distant events too, GdacsData.nearby is the list of the radius.
 */
internal fun selectGdacs(events: List<GdacsEvent>,s: GdacsSettings,now: Instant): List<GdacsEvent> {
    val start=now.minus(Duration.ofDays(s.days.toLong()))
    val byId=LinkedHashMap<String,GdacsEvent>()
    events.forEach { e ->
        val old=byId[e.id]
        if (old==null || e.episode>old.episode || (e.episode==old.episode && (e.modified ?: Instant.MIN)>=(old.modified ?: Instant.MIN))) byId[e.id]=e
    }
    return byId.values.filter { it.type in s.types && !it.to.isBefore(start) }.sortedWith(compareByDescending<GdacsEvent> { it.from }.thenBy { it.id })
}

/**
 * One load: all events of the chosen types and the period, wherever they are. missing: types whose list could not be
 * loaded. capped: an answer was full, so some events may be missing.
 */
internal class GdacsData(val all: List<GdacsEvent>,val settings: GdacsSettings,val fetched: Instant,val zone: ZoneId=ZoneId.systemDefault(),
    val missing: Set<GdacsType> = emptySet(),val capped: Boolean=false) {
    val nearby: List<GdacsEvent> by lazy { all.filter { it.distanceKm<=settings.radiusKm } }
    fun event(id: String): GdacsEvent? = all.firstOrNull { it.id==id }
}

private fun cachedGdacsText(url: String): String = String(NetCache.read(url,GdacsCacheSeconds,honourInvalidation=true) ?: fetchBytes(url),Charsets.UTF_8)

/** Network on a background thread, one request per chosen type side by side; cached for 30 minutes, a manual refresh skips the cache. Fails when no list loads. */
internal fun loadGdacs(l: Location,s: GdacsSettings): GdacsData {
    val now=Instant.now()
    val types=GdacsType.values().filter { it in s.types }
    val pending=types.map { t ->
        t to CompletableFuture.supplyAsync<GdacsAnswer?> {
            runCatching {
                val body=cachedGdacsText(gdacsUrl(t,now))
                if (body.isBlank()) GdacsAnswer(emptyList(),0) else parseGdacs(body,l.latitude,l.longitude)
            }.getOrNull()
        }
    }
    val answers=pending.map { it.first to it.second.join() }
    val missing=answers.filter { it.second==null }.map { it.first }.toSet()
    check(types.isEmpty() || missing.size<types.size) { "GDACS: no list loaded" }
    val zone=runCatching { ZoneId.of(l.timezone) }.getOrNull() ?: ZoneId.systemDefault()
    val events=answers.flatMap { a -> a.second?.events?.filter { it.type==a.first } ?: emptyList() }
    return GdacsData(selectGdacs(events,s,now),s,now,zone,missing,answers.any { (it.second?.count ?: 0)>=GdacsPageSize })
}
'''
KT_TEST=r'''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsTest {
    // Bratislava.
    private val lat=48.15; private val lon=17.11
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private fun ev(type: GdacsType,n: Long,level: GdacsLevel,from: String,to: String,episode: Long=1,km: Double=500.0)=
        GdacsEvent(type,type.code+":"+n,episode,level,"","",0.0,0.0,Instant.parse(from),Instant.parse(to),null,null,true,null,km,0.0)

    // Trimmed from real answers of geteventlist/SEARCH (11 December 2026), plus an earthquake, a wildfire and broken features.
    private val sample="""{"type":"FeatureCollection","features":[
{"type":"Feature","geometry":{"type":"Point","coordinates":[123.685,13.257]},"properties":{"eventtype":"VO","eventid":1000153,"episodeid":1,"eventname":"Mayon","name":"Eruption  Mayon","url":{"report":"https://www.gdacs.org/report.aspx?eventid=1000153&episodeid=1&eventtype=VO"},"alertlevel":"Green","episodealertlevel":"Green","iscurrent":"false","country":"Philippines","fromdate":"2026-10-30T18:05:00","todate":"2026-10-30T18:05:00","datemodified":"2026-11-03T06:45:43","affectedcountries":[{"iso2":"PH","iso3":"PHL","countryname":"Philippines"}],"severitydata":{"severity":0.0,"severitytext":"","severityunit":""}}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[103.925,-4.5702]},"properties":{"eventtype":"FL","eventid":1104310,"episodeid":1,"eventname":"","name":"Flood in Indonesia","url":{"report":"https://www.gdacs.org/report.aspx?eventid=1104310&episodeid=1&eventtype=FL"},"alertlevel":"Green","iscurrent":"true","country":"Indonesia","fromdate":"2026-12-07T01:00:00","todate":"2026-12-09T01:00:00","datemodified":"2026-12-02T07:31:12","affectedcountries":[{"iso2":"ID","iso3":"IDN","countryname":"Indonesia"}],"severitydata":{"severity":0.0,"severitytext":"Magnitude 0 ","severityunit":""}}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[75.19,-9.98]},"properties":{"eventtype":"TC","eventid":1001353,"episodeid":37,"eventname":"BERTRAND-27","name":"Tropical Cyclone BERTRAND-27","url":{"report":"https://www.gdacs.org/report.aspx?eventid=1001353&episodeid=37&eventtype=TC"},"alertlevel":"Green","iscurrent":"true","country":"","fromdate":"2026-12-03T06:00:00","todate":"2026-12-11T12:00:00","datemodified":"2026-12-11T13:51:21","countryonland":"","affectedcountries":[],"severitydata":{"severity":242.776224,"severitytext":"Intense Tropical Cyclone (maximum wind speed of 243 km/h)","severityunit":"km/h"}}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[93.7797,32.3805]},"properties":{"eventtype":"EQ","eventid":1573141,"episodeid":1741837,"eventname":"","alertlevel":"Orange","iscurrent":"false","country":"China","fromdate":"2026-10-22T14:33:40","todate":"2026-10-22T14:33:40","severitydata":{"severity":7.0,"severitytext":"Magnitude 7M, Depth:18km","severityunit":"M"}}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[10.0,10.0]},"properties":{"eventtype":"WF","eventid":5,"episodeid":1,"alertlevel":"Green","country":"Chad","fromdate":"2026-12-01T00:00:00","todate":"2026-12-02T00:00:00"}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[40.0,1.5]},"properties":{"eventtype":"FL","eventid":1104400,"episodeid":3,"eventname":null,"url":{"report":"http://example.org/x"},"alertlevel":"ORANGE","iscurrent":"true","country":"","fromdate":"2026-12-05T00:00:00","todate":"2026-12-01T00:00:00","affectedcountries":[{"countryname":"Kenya"},{"countryname":"Somalia"},{"countryname":"Kenya"}],"severitydata":{"severity":2.0,"severitytext":"Magnitude 2 ","severityunit":""}}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[40.0,1.5]},"properties":{"eventtype":"FL","eventid":6,"alertlevel":"Purple","fromdate":"2026-12-05T00:00:00","todate":"2026-12-06T00:00:00"}},
{"type":"Feature","properties":{"eventtype":"TC","eventid":7,"alertlevel":"Red","fromdate":"2026-12-05T00:00:00","todate":"2026-12-06T00:00:00"}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[40.0,1.5]},"properties":{"eventtype":"VO","eventid":8,"alertlevel":"Red","fromdate":"not a date","todate":"2026-12-06T00:00:00"}},
{"type":"Feature","geometry":{"type":"Point","coordinates":[40.0,1.5]},"properties":{"eventtype":"FL","alertlevel":"Red","fromdate":"2026-12-05T00:00:00","todate":"2026-12-06T00:00:00"}}
]}"""

    @Test fun parsesTheEventList() {
        val a=parseGdacs(sample,lat,lon)
        assertEquals(10,a.count)
        // Earthquakes, wildfires, an unknown level, no position, no start and no ID are left out.
        assertEquals(listOf("VO:1000153","FL:1104310","TC:1001353","FL:1104400"),a.events.map { it.id })
        val v=a.events[0]
        assertEquals(GdacsType.Volcano,v.type); assertEquals(GdacsLevel.Green,v.level); assertEquals("Mayon",v.name); assertEquals("Philippines",v.country)
        // Coordinates are longitude, latitude; times are UTC.
        assertEquals(13.257,v.latitude,1e-9); assertEquals(123.685,v.longitude,1e-9)
        assertEquals(Instant.parse("2026-10-30T18:05:00Z"),v.from); assertEquals(v.from,v.to)
        assertEquals(Instant.parse("2026-11-03T06:45:43Z"),v.modified)
        assertNull(v.severity); assertFalse(v.current)
        assertEquals("https://www.gdacs.org/report.aspx?eventid=1000153&episodeid=1&eventtype=VO",v.url)
        assertTrue(v.distanceKm>9000 && v.distanceKm<11000); assertTrue(v.bearing>=0 && v.bearing<360)
        val f=a.events[1]
        assertEquals("",f.name); assertEquals("Indonesia",f.country); assertNull(f.severity); assertTrue(f.current)
        assertEquals(Instant.parse("2026-12-09T01:00:00Z"),f.to)
        val c=a.events[2]
        assertEquals("BERTRAND-27",c.name); assertEquals("",c.country); assertEquals(37L,c.episode)
        assertEquals("Intense Tropical Cyclone (maximum wind speed of 243 km/h)",c.severity)
        assertEquals(Instant.parse("2026-12-11T12:00:00Z"),c.to)
        val k=a.events[3]
        // Level in any case, countries from affectedcountries, a null name, an end before the start, a foreign link.
        assertEquals(GdacsLevel.Orange,k.level); assertEquals("Kenya, Somalia",k.country); assertEquals("",k.name)
        assertEquals(k.from,k.to); assertNull(k.url); assertNull(k.modified); assertEquals("Magnitude 2",k.severity)
        assertEquals(0,parseGdacs("{\"type\":\"FeatureCollection\"}",lat,lon).count)
        assertEquals(0,parseGdacs("{\"type\":\"FeatureCollection\",\"features\":[]}",lat,lon).events.size)
    }

    @Test fun typesAndLevels() {
        assertEquals(GdacsType.Volcano,GdacsType.of("VO")); assertEquals(GdacsType.Flood,GdacsType.of(" fl ")); assertEquals(GdacsType.Cyclone,GdacsType.of("TC"))
        listOf("EQ","WF","DR","TS","").forEach { assertNull(it,GdacsType.of(it)) }
        assertEquals(GdacsLevel.Red,GdacsLevel.of("red")); assertNull(GdacsLevel.of(""))
        assertTrue(GdacsLevel.Red>GdacsLevel.Orange && GdacsLevel.Orange>GdacsLevel.Green)
    }

    @Test fun requestUrl() {
        assertEquals("https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH?eventlist=FL&alertlevel=green;orange;red&fromdate=2026-11-11&todate=2026-12-11",gdacsUrl(GdacsType.Flood,now))
        // The same day (UTC) gives the same URL (one cache entry).
        assertEquals(gdacsUrl(GdacsType.Volcano,now),gdacsUrl(GdacsType.Volcano,Instant.parse("2026-12-11T00:00:01Z")))
        assertTrue(gdacsUrl(GdacsType.Cyclone,Instant.parse("2026-12-11T23:59:59Z")).endsWith("eventlist=TC&alertlevel=green;orange;red&fromdate=2026-11-11&todate=2026-12-11"))
    }

    @Test fun selectsByPeriodAndTypes() {
        val events=parseGdacs(sample,lat,lon).events
        // 7 days: the volcano ended in October; the flood whose end was before its start counts from its start.
        assertEquals(listOf("FL:1104310","FL:1104400","TC:1001353"),selectGdacs(events,GdacsSettings(1000,7),now).map { it.id })
        assertEquals(listOf("FL:1104310","TC:1001353"),selectGdacs(events,GdacsSettings(1000,3),now).map { it.id })
        assertEquals(listOf("TC:1001353"),selectGdacs(events,GdacsSettings(1000,7,flood=false),now).map { it.id })
        assertEquals(0,selectGdacs(events,GdacsSettings(1000,14,volcano=false,flood=false,cyclone=false),now).size)
        // An event that began before the period and still lasts stays in.
        val long=ev(GdacsType.Cyclone,1,GdacsLevel.Red,"2026-11-20T00:00:00Z","2026-12-10T00:00:00Z")
        assertEquals(1,selectGdacs(listOf(long),GdacsSettings(1000,3),now).size)
    }

    @Test fun latestEpisodeWins() {
        val first=ev(GdacsType.Cyclone,9,GdacsLevel.Green,"2026-12-08T00:00:00Z","2026-12-09T00:00:00Z",episode=1)
        val second=ev(GdacsType.Cyclone,9,GdacsLevel.Orange,"2026-12-08T00:00:00Z","2026-12-10T00:00:00Z",episode=2)
        listOf(listOf(first,second),listOf(second,first)).forEach { order ->
            val e=selectGdacs(order,GdacsSettings(),now).single()
            assertEquals(GdacsLevel.Orange,e.level); assertEquals(2L,e.episode)
        }
    }

    @Test fun nearbyIsTheRadius() {
        val near=ev(GdacsType.Flood,1,GdacsLevel.Green,"2026-12-08T00:00:00Z","2026-12-09T00:00:00Z",km=400.0)
        val far=ev(GdacsType.Volcano,2,GdacsLevel.Red,"2026-12-08T00:00:00Z","2026-12-09T00:00:00Z",km=9000.0)
        val d=GdacsData(listOf(near,far),GdacsSettings(500),now)
        assertEquals(listOf("FL:1"),d.nearby.map { it.id })
        assertEquals(far,d.event("VO:2")); assertNull(d.event("TC:3"))
        assertFalse(d.capped); assertTrue(d.missing.isEmpty())
    }

    @Test fun settingsDefaults() {
        val p=FakePrefs()
        assertEquals(GdacsSettings(1000,7,true,true,true),GdacsSettings.read(p))
        assertEquals(setOf(GdacsType.Volcano,GdacsType.Flood,GdacsType.Cyclone),GdacsSettings.read(p).types)
        GdacsSettings.write(p,GdacsSettings(1000,14,volcano=false,flood=true,cyclone=false))
        assertEquals(GdacsSettings(1000,14,false,true,false),GdacsSettings.read(p))
        assertEquals(setOf(GdacsType.Flood),GdacsSettings.read(p).types)
        p.edit().putInt("gdacsDays",5).apply()
        assertEquals(7,GdacsSettings.read(p).days)
        assertEquals(listOf(3,7,14),GdacsSettings.Days)
    }
}
'''

for path,text in ((MAIN,KT),(TEST,KT_TEST)):
    assert not os.path.exists(path),path+' exists'
    with open(path,'w',encoding='utf-8',newline='\n') as f: f.write(text)
    print('wrote',path,len(text.splitlines()),'lines')

# Read-only checks of the requests as the app sends them (its User-Agent, no Accept header); they never fail the patch.
BASE='https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH'
today=datetime.datetime.now(datetime.timezone.utc).date()
def check(label,types,levels,days):
    url=f'{BASE}?eventlist={types}&alertlevel={levels}&fromdate={today-datetime.timedelta(days=days)}&todate={today}'
    try:
        req=urllib.request.Request(url,headers={'User-Agent':'PerunWeatherAndroid/0.1 (+https://github.com/tothpsk/perun-weather-android)'})
        with urllib.request.urlopen(req,timeout=40) as r:
            body=r.read(); n=None
            try: n=len(json.loads(body.decode('utf-8')).get('features',[]))
            except Exception: pass
            print(label,'HTTP',r.status,'bytes',len(body),'features',n)
    except Exception as e:
        print(label,'FAILED',repr(e))
check('VO 30 days','VO','green;orange;red',30)
check('FL 30 days','FL','green;orange;red',30)
check('TC 30 days','TC','green;orange;red',30)
check('VO red 2 days (probably empty)','VO','red',2)
check('VO;FL;TC 30 days','VO;FL;TC','green;orange;red',30)
