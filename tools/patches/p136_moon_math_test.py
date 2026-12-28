import pathlib
P="app/src/test/java/sk/perun/weather/ui/SunMoonMathTest.kt"
pathlib.Path(P).write_text(r'''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class SunMoonMathTest {
    private fun angle(a:Double,b:Double)=((a-b+540.0)%360.0+360.0)%360.0-180.0

    @Test fun moonMatchesMeeusExample() {
        // Meeus, Astronomical Algorithms, example 47.a: 1992 April 12, 0h TD.
        val (lon,lat,km)=SunMoonMath.moonEcliptic(-0.077221081451)
        assertEquals(133.162655,lon,0.02)
        assertEquals(-3.229126,lat,0.02)
        assertEquals(368409.7,km,100.0)
    }

    @Test fun phasesMatchTheNavalObservatory() {
        listOf("2026-12-09T00:52:00Z" to 0.0,"2026-12-17T05:42:00Z" to 90.0,"2026-12-24T01:28:00Z" to 180.0,"2026-12-30T18:59:00Z" to 270.0).forEach { (time,expected)->
            assertEquals(time,0.0,angle(SunMoonMath.elongation(Instant.parse(time)),expected),0.1)
        }
        assertEquals(4,SunMoonMath.phaseIndex(Instant.parse("2026-12-24T01:28:00Z")))
        assertEquals(0,SunMoonMath.phaseIndex(Instant.parse("2026-12-09T00:52:00Z")))
    }

    @Test fun moonRiseAndSetOfBratislava() {
        val zone=ZoneId.of("Europe/Bratislava")
        val (rise,set)=SunMoonMath.moonEvents(LocalDate.of(2026,12,28),zone,48.15,17.11)
        fun minutes(i:Instant?)=i!!.atZone(zone).toLocalTime().let { it.hour*60+it.minute }
        // The tables of moonrise give 21:57 to 21:58 and 10:28 to 10:30.
        assertTrue("rise "+minutes(rise),abs(minutes(rise)-(21*60+57))<=5)
        assertTrue("set "+minutes(set),abs(minutes(set)-(10*60+29))<=5)
    }

    @Test fun moonDayUsesTheSameCalculation() {
        val start=Instant.parse("2026-12-27T23:00:00Z")
        val day=Astro.moonDay(start,Instant.parse("2026-12-28T12:00:00Z"),48.15,17.11)
        val events=SunMoonMath.moonRiseSet(start,start.plusSeconds(86400),48.15,17.11)
        assertEquals(events.first,day.rise)
        assertEquals(events.second,day.set)
        assertEquals(74.0,day.illumination.toDouble(),2.0)
        assertTrue(!day.waxing && !day.southern)
    }
}
''',encoding='utf-8')
print('p136 applied')
