package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AuroraTest {
    private val json="""[{"time_tag":"2026-12-14T12:00:00","kp":2.67,"observed":"observed","noaa_scale":null},
        {"time_tag":"2026-12-14T15:00:00","kp":4.67,"observed":"estimated","noaa_scale":null},
        {"time_tag":"2026-12-14T18:00:00","kp":5.33,"observed":"predicted","noaa_scale":"G1"},
        {"time_tag":"bad","kp":3,"observed":"predicted"},{"time_tag":"2026-12-14T21:00:00","kp":null,"observed":"predicted"}]"""

    @Test fun parsesTheNoaaList() {
        val p=parseKp(json)
        assertEquals(3,p.size)
        assertEquals(Instant.parse("2026-12-14T15:00:00Z"),p[1].time)
        assertTrue(p[1].observed);assertTrue(!p[2].observed)
        val k=AuroraKp(p,Instant.parse("2026-12-14T16:00:00Z"))
        assertEquals(4.67,k.at(Instant.parse("2026-12-14T16:30:00Z"))!!.kp,1e-9)
        assertEquals(5.33,k.at(Instant.parse("2026-12-14T20:59:00Z"))!!.kp,1e-9)
        assertNull(k.at(Instant.parse("2026-12-14T21:00:00Z")))
        assertNull(k.at(Instant.parse("2026-12-14T11:00:00Z")))
    }

    @Test fun neededKpOfKnownPlaces() {
        assertEquals(4,neededKp(55.95,-3.19))
        assertEquals(6,neededKp(51.5,-0.12))
        assertEquals(9,neededKp(48.15,17.11))
        assertEquals(0,neededKp(69.65,18.96))
        assertEquals(10,neededKp(-0.2,-78.5))
        assertTrue(neededKp(-42.9,147.3) in 7..9)
    }

    @Test fun integerKpAndNoaaColours() {
        assertEquals(5,kpInt(4.67));assertEquals(2,kpInt(2.33));assertEquals(9,kpInt(9.0))
        assertEquals(kpColor(0),kpColor(4))
        assertTrue(listOf(5,6,7,8,9).map { kpColor(it) }.toSet().size==5)
    }

    @Test fun whatBlocksTheView() {
        assertEquals(AuroraBlock.Weak,auroraBlock(3,4,-20.0,0.0))
        assertEquals(AuroraBlock.Day,auroraBlock(5,4,10.0,0.0))
        assertEquals(AuroraBlock.Day,auroraBlock(5,4,-3.0,0.0))
        assertEquals(AuroraBlock.Clouds,auroraBlock(5,4,-20.0,90.0))
        assertNull(auroraBlock(5,4,-20.0,20.0))
        assertNull(auroraBlock(4,4,-20.0,Double.NaN))
    }
    @Test fun parsesTheOutlook() {
        val text=":Product: 27-day Space Weather Outlook Table\n#   UTC      Radio Flux   Planetary   Largest\n#  Date       10.7 cm      A Index    Kp Index\n2026 Dec 15     155          8          3\n2026 Dec 16     150         18          5\n"
        val o=parseKpOutlook(text)
        assertEquals(2,o.size)
        assertEquals(3,o[java.time.LocalDate.of(2026,12,15)])
        assertEquals(5,o[java.time.LocalDate.of(2026,12,16)])
    }
}
