package sk.perun.weather.ui

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MarineSmoothingTest {
    private val t0=1_767_225_600L
    private fun hours(n:Int)=List(n) { t0+it*3600L }

    @Test fun stepsBecomeAStraightLine() {
        // 15.0 for 2 h, 14.9 for 2 h, 14.8 for 2 h: the middles are at 0.5, 2.5 and 4.5 h.
        val out=seaDequantize(hours(6),listOf(15.0,15.0,14.9,14.9,14.8,14.8))
        assertEquals(15.0,out[0],1e-9)
        assertEquals(14.975,out[1],1e-9)
        assertEquals(14.925,out[2],1e-9)
        assertEquals(14.8,out[5],1e-9)
        out.zipWithNext().forEach { (a,b) -> assertTrue(b<=a) }
    }
    @Test fun neverLeavesTheRangeOfTheData() {
        val v=listOf(13.0,13.0,12.9,12.9,12.8,12.8,12.8,12.9,13.0,13.0)
        seaDequantize(hours(v.size),v).forEach { assertTrue(it in 12.8..13.0) }
    }
    @Test fun gapsStayGaps() {
        val out=seaDequantize(hours(4),listOf(14.0,Double.NaN,14.2,14.2))
        assertEquals(14.0,out[0],1e-9);assertTrue(out[1].isNaN());assertEquals(14.2,out[2],1e-9)
    }
    @Test fun daylightCoversNoonNotMidnight() {
        // Portorož, 21 June: about 15 h of daylight, noon inside, midnight outside.
        val zone=ZoneId.of("Europe/Ljubljana");val start=LocalDate.of(2026,6,21).atStartOfDay(zone).toEpochSecond()
        val d=MarineData(List(24) { start+it*3600L },zone,45.51,13.59,1.0,emptyMap())
        val bands=seaDaylight(d)
        assertEquals(1,bands.size)
        val (a,b)=bands.single();val noon=start+13*3600L
        assertTrue(noon in a..b);assertTrue(start !in a..b)
        assertEquals(15.4,(b-a)/3600.0,0.5)
    }
}
