package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ElevationTest {
    @Test fun theDepthOfTheSeaIsNotAnElevation() {
        val base="https://api.open-meteo.com/v1/forecast?latitude=-7.3&longitude=72.4"
        assertEquals(base+"&elevation=134.0&current=x",withSaneElevation(base+"&elevation=134.0&current=x"))
        assertEquals(base+"&elevation=-420&current=x",withSaneElevation(base+"&elevation=-420&current=x"))
        assertEquals(base+"&current=x",withSaneElevation(base+"&elevation=-4870.0&current=x"))
        assertEquals(base,withSaneElevation(base+"&elevation=-4870.0"))
        assertEquals(base+"&current=x",withSaneElevation(base+"&elevation=NaN&current=x"))
        assertEquals("https://x/?current=y",withSaneElevation("https://x/?elevation=12000&current=y"))
        assertEquals(base,withSaneElevation(base))
    }
}
