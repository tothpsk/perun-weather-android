package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SunPathTest {
    private val rise=Instant.parse("2026-12-13T06:00:00Z")
    private val set=Instant.parse("2026-12-13T18:00:00Z")
    private val noon=Instant.parse("2026-12-13T12:00:00Z")
    private val arc=20.0
    private fun at(t:Instant)=SunPath.position(t,rise,set,arc)

    @Test fun keyMomentsFollowOpenMeteo() {
        // The sunrise: the upper edge of the disc touches the horizon, the centre is one radius below it.
        assertEquals(-1.0,at(rise)!!,1e-9)
        // The solar noon, the middle of the sunrise and the sunset: the top of the arc.
        assertEquals(arc/2,at(noon)!!,1e-9)
        // The sunset mirrors the sunrise.
        assertEquals(arc+1.0,at(set)!!,1e-9)
        // The disc is fully above the horizon after the ramp, before the sunset the same time earlier.
        assertEquals(1.0,at(rise.plusMillis((SunPath.RampSeconds*1000).toLong()))!!,1e-3)
        assertEquals(arc-1.0,at(set.minusMillis((SunPath.RampSeconds*1000).toLong()))!!,1e-3)
    }

    @Test fun glowShowsFirst() {
        // Five minutes before the sunrise the top of the glow (1.9 radii) is at the horizon: the centre is 1.9 radii below it.
        assertEquals(-SunPath.Glow,at(rise.minusSeconds(300))!!,1e-9)
        assertNull(at(rise.minusSeconds(301)))
        assertNotNull(at(rise.minusSeconds(299)))
        // The disc (one radius) is still below the horizon while the glow already shows.
        assertTrue(at(rise.minusSeconds(120))!!<-1.0)
        assertNotNull(at(set.plusSeconds(299)));assertNull(at(set.plusSeconds(301)))
    }

    @Test fun movesOnlyForward() {
        var last=-100.0;var t=rise.minusSeconds(300)
        while(!t.isAfter(set.plusSeconds(300))) {
            val v=at(t)!!
            assertTrue("went back at $t",v>=last-1e-9);last=v;t=t.plusSeconds(30)
        }
    }

    @Test fun noDataNoSun() {
        assertNull(SunPath.position(noon,null,set,arc));assertNull(SunPath.position(noon,rise,null,arc))
        assertNull(SunPath.position(noon,set,rise,arc))
    }

    @Test fun veryShortDayMovesPlainly() {
        val r=Instant.parse("2026-12-13T12:00:00Z");val s=Instant.parse("2026-12-13T12:10:00Z")
        assertEquals(arc/2,SunPath.position(Instant.parse("2026-12-13T12:05:00Z"),r,s,arc)!!,1e-9)
        assertNull(SunPath.position(Instant.parse("2026-12-13T11:59:00Z"),r,s,arc))
    }

    @Test fun ticksOftenAtTheHorizonAndRarelyOtherwise() {
        assertEquals(5L,SunPath.tickSeconds(rise,set,rise))
        assertEquals(5L,SunPath.tickSeconds(rise,set,rise.minusSeconds(200)))
        assertEquals(5L,SunPath.tickSeconds(rise,set,set))
        assertEquals(60L,SunPath.tickSeconds(rise,set,noon))
        // Shortly before a window begins the tick waits only for it.
        assertEquals(20L,SunPath.tickSeconds(rise,set,rise.minusSeconds(320)))
        assertEquals(60L,SunPath.tickSeconds(null,set,noon))
    }

    @Test fun debugMoments() {
        assertTrue(sunTestMoments(null,set).isEmpty())
        val m=sunTestMoments(rise,set)
        assertEquals(10,m.size);assertEquals(noon,m[4].time)
        assertEquals(m.map { it.time },m.map { it.time }.sorted())
    }
}
