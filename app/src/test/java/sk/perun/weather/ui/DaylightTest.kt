package sk.perun.weather.ui

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DaylightTest {
    private val zone=ZoneId.of("Europe/Bratislava")
    private fun day(y:Int,m:Int,d:Int)=LocalDate.of(y,m,d).atStartOfDay(zone).toEpochSecond()

    @Test fun bratislavaInDecember() {
        // About 8 h 30 min of daylight; sunrise about 7:25 and sunset about 15:57 (CET).
        val s=day(2026,12,5);val bands=SunMoonMath.daylight(s,s+86400,48.11,17.11)
        assertEquals(1,bands.size)
        val (a,b)=bands.single()
        assertEquals(7.4,(a-s)/3600.0,0.25);assertEquals(15.95,(b-s)/3600.0,0.25)
    }
    @Test fun edgesAreNotWholeHours() {
        val s=day(2026,12,5);val (a,b)=SunMoonMath.daylight(s,s+86400,48.11,17.11).single()
        assertNotEquals(0L,(a-s)%3600);assertNotEquals(0L,(b-s)%3600)
    }
    @Test fun severalDaysGiveOneBandEach() {
        val s=day(2026,6,21);assertEquals(3,SunMoonMath.daylight(s,s+3*86400,45.51,13.59).size)
    }
    @Test fun polarNightHasNoBand() {
        val s=day(2026,12,21);assertTrue(SunMoonMath.daylight(s,s+86400,78.22,15.65).isEmpty())
    }
    @Test fun midnightSunIsOneBand() {
        val s=day(2026,6,21);assertEquals(listOf(s to s+86400),SunMoonMath.daylight(s,s+86400,78.22,15.65))
    }
}
