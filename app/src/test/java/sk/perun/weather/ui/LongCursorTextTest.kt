package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LongCursorTextTest : ResourceStringsTestBase() {
    private val metric=WeatherUnits()
    private val imperial=WeatherUnits(precipitation=PrecipitationUnit.Imperial)

    @Test fun snowPartAfterTheWaterEquivalent() {
        assertEquals("1,6 mm · sneh 1,2 cm",longCursorText(LongMetric.Rain,1.6,1.2,metric))
        // Imperial: inches for both, as in the Forecast screen.
        assertEquals("0,1 in · sneh 0,5 in",longCursorText(LongMetric.Rain,2.54,1.27,imperial))
    }

    @Test fun rainOnlyOrMissingSnowKeepsTheValue() {
        assertEquals("1,6 mm",longCursorText(LongMetric.Rain,1.6,0.0,metric))
        assertEquals("1,6 mm",longCursorText(LongMetric.Rain,1.6,Double.NaN,metric))
    }

    @Test fun otherQuantitiesNeverShowSnow() {
        assertEquals("40 %",longCursorText(LongMetric.Prob,40.0,1.2,metric).replace(",0",""))
    }
}
