package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import kotlin.math.cos

class NearbyNotifyTest : ResourceStringsTestBase() {
    // Bratislava.
    private val lat=48.15; private val lon=17.11
    private val now=Instant.parse("2026-12-05T15:04:00Z")
    private val zone=ZoneId.of("Europe/Bratislava")
    private fun min(m: Long)=now.minusSeconds(m*60)
    private fun quake(id: String,mag: Double?,km: Double,ago: Long)=
        NearbyEvent(NearbyKind.Earthquake,id,min(ago),49.0,15.0,km,315.0,"CZECH REPUBLIC",mag,5.0,EmscSource)
    /** A strike x km east and y km north of the location. */
    private fun at(x: Double,y: Double,ago: Long)=Strike(min(ago),lat+y/111.2,lon+x/(111.2*cos(Math.toRadians(lat))),"MTG-I1")
    private val quakeRule=NotifyRule("q",NearbyRules.Quake,true,3.0,"active",300.0)
    private val lightRule=NotifyRule("l",NearbyRules.Lightning,true,25.0,"active",30.0)

    @Test fun quakeRuleEvaluation() {
        assertTrue(quakeMatches(quake("a",3.0,300.0,10),quakeRule))
        // The magnitude as shown: 2,96 shows as 3,0 and counts.
        assertTrue(quakeMatches(quake("a",2.96,100.0,10),quakeRule))
        assertFalse(quakeMatches(quake("a",2.9,100.0,10),quakeRule))
        assertFalse(quakeMatches(quake("a",4.0,300.5,10),quakeRule))
        assertFalse(quakeMatches(quake("a",null,10.0,10),quakeRule))
        val events=listOf(quake("old",5.0,50.0,25*60),quake("weak",2.0,50.0,5),quake("far",5.0,900.0,5),quake("a",3.4,200.0,30),quake("b",4.1,80.0,10))
        // Newest first, only matching and recent ones.
        assertEquals(listOf("b","a"),quakesToNotify(events,listOf(quakeRule),emptySet(),now).map { it.first.id })
        // A second rule farther away catches "far"; each earthquake once even when two rules match.
        val wide=NotifyRule("w",NearbyRules.Quake,true,4.5,"active",1000.0)
        val both=quakesToNotify(events,listOf(quakeRule,wide),emptySet(),now)
        assertEquals(listOf("far","b","a"),both.map { it.first.id }); assertEquals("w",both[0].second.id); assertEquals("q",both[1].second.id)
        // Lightning rules do not notify earthquakes.
        assertTrue(quakesToNotify(events,listOf(lightRule),emptySet(),now).isEmpty())
        // At most three in one run.
        val many=(1..6).map { quake("m$it",3.5,100.0,it.toLong()) }
        assertEquals(NearbyRules.MaxQuakesPerRun,quakesToNotify(many,listOf(quakeRule),emptySet(),now).size)
    }

    @Test fun eachQuakeOnce() {
        val events=listOf(quake("a",3.4,200.0,30),quake("b",4.1,80.0,10))
        val first=quakesToNotify(events,listOf(quakeRule),emptySet(),now)
        var stored=trimNotified(first.map { notifiedEntry("home",it.first.id,now) },now)
        assertEquals(setOf("a","b"),notifiedIds(stored,"home"))
        // The next run: nothing again; another place has its own list.
        assertTrue(quakesToNotify(events,listOf(quakeRule),notifiedIds(stored,"home"),now.plusSeconds(900)).isEmpty())
        assertEquals(2,quakesToNotify(events,listOf(quakeRule),notifiedIds(stored,"cottage"),now).size)
        // A new one is announced alone.
        val next=quakesToNotify(events+quake("c",3.1,120.0,1),listOf(quakeRule),notifiedIds(stored,"home"),now)
        assertEquals(listOf("c"),next.map { it.first.id })
        // IDs with "|" inside stay whole.
        stored=trimNotified(stored+notifiedEntry("home","us|x",now),now)
        assertTrue("us|x" in notifiedIds(stored,"home"))
        // Trimmed: older than a week dropped, at most KeepNotified newest kept.
        val old=notifiedEntry("home","z",now.minusSeconds(8*24*3600L))
        assertFalse(old in trimNotified(stored+old,now))
        val lots=(0 until NearbyRules.KeepNotified+40).map { notifiedEntry("home","e$it",now.minusSeconds(it*60L)) }
        val kept=trimNotified(lots,now)
        assertEquals(NearbyRules.KeepNotified,kept.size); assertTrue(notifiedEntry("home","e0",now) in kept)
        assertFalse(notifiedEntry("home","e${NearbyRules.KeepNotified+39}",now.minusSeconds((NearbyRules.KeepNotified+39)*60L)) in kept)
    }

    @Test fun lightningRenotifyInterval() {
        val near=at(10.0,10.0,5); val nearer=at(3.0,4.0,12); val far=at(40.0,0.0,1); val old=at(1.0,0.0,45)
        val strikes=listOf(near,nearer,far,old)
        // The nearest strike within 25 km from the last 30 minutes.
        assertEquals(nearer,lightningToNotify(strikes,lightRule,lat,lon,null,now))
        assertNull(lightningToNotify(listOf(far,old),lightRule,lat,lon,null,now))
        val state=LightningRuleState(now,nearer.time)
        // Within the 30 minutes after a notification: nothing, even with a new strike.
        val fresh=at(2.0,2.0,0)
        assertNull(lightningToNotify(strikes+fresh,lightRule,lat,lon,state,now.plusSeconds(29*60)))
        // After the interval: only a strike newer than the one announced.
        val later=now.plusSeconds(30*60)
        assertNull(lightningToNotify(listOf(nearer,near.copy(time=nearer.time.minusSeconds(60))),lightRule,lat,lon,state,later))
        val newer=Strike(now.plusSeconds(20*60),lat+0.1,lon,"MTG-I1")
        assertEquals(newer,lightningToNotify(listOf(nearer,newer),lightRule,lat,lon,state,later))
        // A longer interval of the rule.
        val hour=lightRule.copy(extra=60.0)
        assertNull(lightningToNotify(listOf(newer),hour,lat,lon,state,later))
        // Strikes older than 30 minutes no longer count.
        assertNull(lightningToNotify(listOf(newer),hour,lat,lon,state,now.plusSeconds(60*60)))
        val recent=Strike(now.plusSeconds(50*60),lat+0.1,lon,"MTG-I1")
        assertEquals(recent,lightningToNotify(listOf(newer,recent),hour,lat,lon,state,now.plusSeconds(60*60)))
        // The state survives storing.
        assertEquals(state,LightningRuleState.decode(state.encode()))
        assertNull(LightningRuleState.decode(null)); assertNull(LightningRuleState.decode("x"))
    }

    @Test fun notificationTexts() {
        val letters={ b: Double -> when { b<22.5 || b>=337.5 ->"S"; b<67.5 ->"SV"; b<112.5 ->"V"; b<157.5 ->"JV"; b<202.5 ->"J"; b<247.5 ->"JZ"; b<292.5 ->"Z"; else ->"SZ" } }
        val e=NearbyEvent(NearbyKind.Earthquake,"x",Instant.parse("2026-12-04T22:34:00Z"),49.3,14.8,214.0,315.0,"CZECH REPUBLIC",3.1,5.0,EmscSource,magType="ml")
        assertEquals("Zemetrasenie M 3,1 · Tučapy, Česko · 214 km SZ · 23:34",quakeNotifyText(e,QuakePlace("Tučapy","Jihočeský kraj","Česko"),zone,letters))
        // Without Nominatim: the EMSC region.
        assertEquals("Zemetrasenie M 3,1 · CZECH REPUBLIC · 214 km SZ · 23:34",quakeNotifyText(e,null,zone,letters))
        val s=Strike(Instant.parse("2026-12-05T15:02:00Z"),lat-12.7/111.2,lon+12.7/(111.2*cos(Math.toRadians(lat))),"MTG-I1")
        assertEquals("Blesk 18 km JV · Trnava · 16:02",lightningNotifyText(s,lat,lon,QuakePlace("Trnava","Trnavský kraj","Slovensko"),zone,letters))
        assertEquals("Blesk 18 km JV · 16:02",lightningNotifyText(s,lat,lon,null,zone,letters))
        assertEquals("Tučapy, Česko",notifyEventPlace("Tučapy","Česko")); assertEquals("Česko",notifyEventPlace("Česko","Česko"))
        assertEquals("Zemetrasenie · M ≥ 3,0 · do 300 km",nearbyRuleLabel(quakeRule))
        assertEquals("Blesk · do 25 km · znova najskôr o 30 min",nearbyRuleLabel(lightRule))
        // The tap opens Nearby events with the event.
        assertEquals("x",nearbyFocus(NearbyFocusPrefix+"x")); assertNull(nearbyFocus("cap|123")); assertNull(nearbyFocus(null)); assertNull(nearbyFocus(NearbyFocusPrefix))
        assertTrue(NearbyRules.isNearby(NearbyRules.Quake)); assertFalse(NearbyRules.isNearby("ev_storm"))
    }
}
