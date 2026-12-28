package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TsunamiTest {
    private val now=Instant.parse("2026-12-26T12:00:00Z")
    private fun feature(title: String)=
        """{"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[99.0,-2.0],[101.0,-2.0],[101.0,0.0],[99.0,0.0],[99.0,-2.0]]]},"properties":{"title":"TITLE","severity":"Extreme","time":1798200000,"expires":1798400000,"description":"Waves   of 1 m.   Move inland.","regions":["West Sumatra coast"],"uri":"https://example.org/cap/1.xml","language":"en"}}""".replace("TITLE",title)
    private fun collection(vararg titles: String): String = "{\"type\":\"FeatureCollection\",\"features\":["+titles.joinToString(",") { feature(it) }+"]}"

    @Test fun aTsunamiWarningBecomesAnEventOfTheDisasters() {
        val events=parseTsunami(collection("Tsunami Warning","Earthquake Warning"),-1.0,100.0,now)
        assertEquals(1,events.size)
        val e=events.single()
        assertEquals(GdacsType.Tsunami,e.type); assertEquals(GdacsLevel.Red,e.level); assertEquals("West Sumatra coast",e.name)
        assertTrue(e.id.startsWith("TW:")); assertTrue(e.distanceKm<5.0)
        assertEquals("Waves of 1 m. Move inland.",e.tsunami?.description); assertEquals("Tsunami Warning",e.tsunami?.event)
        assertEquals(Instant.ofEpochSecond(1798400000L),e.to)
    }

    @Test fun levelsFollowTheSeverity() {
        assertEquals(GdacsLevel.Red,tsunamiLevel(AlertLevel.Red)); assertEquals(GdacsLevel.Orange,tsunamiLevel(AlertLevel.Orange))
        assertEquals(GdacsLevel.Orange,tsunamiLevel(AlertLevel.Yellow)); assertEquals(GdacsLevel.Green,tsunamiLevel(AlertLevel.Neutral))
    }

    @Test fun theBoxOfTheRadiusAndTheCentreOfAnOutline() {
        assertEquals("99.0018,-0.9982,100.9982,0.9982",tsunamiBox(0.0,100.0,111))
        val c=ringCentroid(listOf(0.0 to 0.0,0.0 to 2.0,2.0 to 2.0,2.0 to 0.0,0.0 to 0.0))
        assertEquals(1.0,c.first,1e-9); assertEquals(1.0,c.second,1e-9)
    }

    @Test fun aLongTextIsShortened() {
        assertEquals(403,tsunamiText("a".repeat(500)).length)
        assertEquals("a b",tsunamiText("  a   b  "))
    }
}
