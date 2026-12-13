package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GdacsDetailCacheTest {
    @Test fun theDetailSurvivesTheDisk() {
        val d=GdacsDetail(vei=4,deaths=12L,displaced=null,exposed=1528757L,track=listOf(listOf(-10.2 to -166.0,-10.9 to -166.5),listOf(-11.0 to -167.0,-11.5 to -168.0)))
        assertEquals(d,decodeGdacsDetail(encodeGdacsDetail(d)))
        assertEquals(GdacsDetail(),decodeGdacsDetail(encodeGdacsDetail(GdacsDetail())))
        assertEquals(null,decodeGdacsDetail("not json"))
    }
}
