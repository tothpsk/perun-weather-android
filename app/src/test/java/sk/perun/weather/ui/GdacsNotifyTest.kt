package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsNotifyTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-12T12:00:00Z")
    private fun ev(type: GdacsType,level: GdacsLevel,km: Double=500.0,kmh: Double?=null)=
        GdacsEvent(type,type.code+":1",1,level,"X","Brazil",10.0,20.0,now.minusSeconds(3600),now,null,null,true,null,km,0.0,kmh,kmh?.let { "km/h" })
    private val tc=NotifyRule("t",NearbyRules.GdacsCyclone,true,gdacsThreshold(1,3),"active",1000.0)
    private val fl=NotifyRule("f",NearbyRules.GdacsFlood,true,gdacsThreshold(2,0),"active",500.0)

    @Test fun rules() {
        assertEquals(1,gdacsRuleLevel(tc)); assertEquals(3,gdacsRuleCategory(tc)); assertEquals(2,gdacsRuleLevel(fl)); assertEquals(0,gdacsRuleCategory(fl))
        // A cyclone: the level OR the category.
        assertTrue(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=200.0),tc))
        assertTrue(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Orange,kmh=130.0),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=130.0),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Red,km=1200.0,kmh=130.0),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Flood,GdacsLevel.Red),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Flood,GdacsLevel.Orange),fl)); assertTrue(gdacsMatches(ev(GdacsType.Flood,GdacsLevel.Red),fl))
        assertTrue(NearbyRules.isNearby(NearbyRules.GdacsVolcano))
        assertEquals("Tropick\u00fd cykl\u00f3n \u00b7 od oran\u017eovej alebo Kat. 3 \u00b7 do 1000 km",nearbyRuleLabel(tc))
        assertEquals("Povode\u0148 \u00b7 len \u010derven\u00e1 \u00b7 do 500 km",nearbyRuleLabel(fl))
    }

    @Test fun newAndRaised() {
        val e=ev(GdacsType.Cyclone,GdacsLevel.Orange,kmh=130.0)
        val first=gdacsToNotify(listOf(e),listOf(tc),emptyMap(),now).single()
        assertFalse(first.raised); assertEquals(1,first.level); assertEquals(1,first.category)
        val stored=setOf(gdacsEntry("home",first,null,now))
        val prev=gdacsAnnounced(stored,"home"); assertEquals(mapOf(e.id to (1 to 1)),prev)
        // The same again: nothing; a higher category or level: again, as raised.
        assertTrue(gdacsToNotify(listOf(e),listOf(tc),prev,now).isEmpty())
        assertTrue(gdacsToNotify(listOf(e.copy(severityValue=200.0)),listOf(tc),prev,now).single().raised)
        assertTrue(gdacsToNotify(listOf(e.copy(level=GdacsLevel.Red)),listOf(tc),prev,now).single().raised)
        // Ended more than two days ago: nothing; another place has its own entries.
        assertTrue(gdacsToNotify(listOf(e.copy(to=now.minusSeconds(3*86400))),listOf(tc),emptyMap(),now).isEmpty())
        assertTrue(gdacsAnnounced(stored,"other").isEmpty())
    }
}
