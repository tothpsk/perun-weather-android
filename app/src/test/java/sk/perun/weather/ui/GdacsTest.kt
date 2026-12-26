package sk.perun.weather.ui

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

    @Test fun noContentIsAnEmptyList() {
        // Seen on 11 December 2026: no volcano in 30 days, HTTP 204 and no body.
        assertTrue(gdacsNoContent(IllegalStateException("HTTP 204")))
        assertTrue(gdacsNoContent(RuntimeException("wrapped",IllegalStateException("HTTP 204"))))
        assertFalse(gdacsNoContent(IllegalStateException("HTTP 500")))
        assertFalse(gdacsNoContent(java.io.IOException("timeout")))
        assertFalse(gdacsNoContent(RuntimeException()))
    }

    @Test fun settingsDefaults() {
        val p=FakePrefs()
        assertEquals(GdacsSettings(1000,7,true,true,true),GdacsSettings.read(p))
        assertEquals(setOf(GdacsType.Volcano,GdacsType.Flood,GdacsType.Cyclone,GdacsType.Tsunami),GdacsSettings.read(p).types)
        GdacsSettings.write(p,GdacsSettings(1000,14,volcano=false,flood=true,cyclone=false,tsunami=false))
        assertEquals(GdacsSettings(1000,14,false,true,false,tsunami=false),GdacsSettings.read(p))
        assertEquals(setOf(GdacsType.Flood),GdacsSettings.read(p).types)
        p.edit().putInt("gdacsDays",5).apply()
        assertEquals(7,GdacsSettings.read(p).days)
        assertEquals(listOf(3,7,14),GdacsSettings.Days)
    }
}
