package sk.perun.weather.ui

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsTimelineTest {
    private val json="""{"channel":{"item":[
      {"latitude":"-13.84","longitude":"69.55","actual":"True","current":"true","wind_speed":"61.57368","wind_gusts":"77.16","pressure":"944","alertdecreased":"false","pop":"0","advisory_datetime":"13 Dec 2026 00:00","wind39coordinates":"1,2,3"},
      {"latitude":"-4.2","longitude":"94.2","actual":"True","current":"false","wind_speed":"17.59248","wind_gusts":"20.576","pressure":"1009","alertdecreased":"false","pop":"36278","advisory_datetime":"02 Dec 2026 12:00"},
      {"latitude":"-24.37","longitude":"72.36","actual":"False","current":"false","wind_speed":"26.38872","wind_gusts":"33.436","pressure":"0","alertdecreased":"true","pop":"0","advisory_datetime":"16 Dec 2026 12:00"},
      {"latitude":"x","longitude":"72.36","advisory_datetime":"16 Dec 2026 18:00"}]}}"""
    @Test fun pointsInTimeOrderWithKmh() {
        val p=parseGdacsTimeline(json)
        assertEquals(3,p.size)
        assertEquals(Instant.parse("2026-12-02T12:00:00Z"),p[0].time)
        assertEquals(63.3,p[0].windKmh!!,0.1)
        assertEquals(36278L,p[0].people)
        assertTrue(p[1].actual && p[1].current)
        assertEquals(221.7,p[1].windKmh!!,0.1)
        assertEquals(944,p[1].pressure)
        assertTrue(!p[2].actual && p[2].weakening)
        assertEquals(null,p[2].pressure)
    }
    @Test fun theDiskKeepsThePoints() {
        val d=GdacsDetail(exposed=5,track=listOf(listOf(1.0 to 2.0,3.0 to 4.0)),points=parseGdacsTimeline(json))
        assertEquals(d,decodeGdacsDetail(encodeGdacsDetail(d)))
        assertEquals(GdacsDetail(vei=3),decodeGdacsDetail(encodeGdacsDetail(GdacsDetail(vei=3))))
    }
    @Test fun theDetailNamesTheTimeline() {
        val a=parseGdacsDetail(JSONObject().put("properties",JSONObject().put("impacts",org.json.JSONArray()
            .put(JSONObject().put("resource",JSONObject().put("timeline","https://www.gdacs.org/t?id=1").put("buffer74","https://www.gdacs.org/b?id=2"))))).toString())
        assertEquals("https://www.gdacs.org/t?id=1",a.timeline)
        assertEquals("https://www.gdacs.org/b?id=2",a.buffer74)
    }
}
