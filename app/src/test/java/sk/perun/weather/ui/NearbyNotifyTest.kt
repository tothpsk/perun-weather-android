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

    @Test fun lightningNewEventAndSilentUpdates() {
        val near=at(10.0,10.0,5); val nearer=at(3.0,4.0,12); val far=at(40.0,0.0,1); val old=at(1.0,0.0,45)
        val strikes=listOf(near,nearer,far,old)
        // The first time: a new event with the nearest strike within 25 km from the last 30 minutes, the newest one and the count.
        val first=lightningCheck(strikes,lightRule,lat,lon,null,now)!!
        assertEquals(nearer,first.nearest); assertEquals(near.time,first.last); assertEquals(2,first.count); assertTrue(first.loud)
        assertNull(lightningCheck(listOf(far,old),lightRule,lat,lon,null,now))
        val state=first.state(null,now)
        assertEquals(LightningRuleState(now,near.time),state)
        // Nothing newer: nothing to show.
        assertNull(lightningCheck(strikes,lightRule,lat,lon,state,now.plusSeconds(10*60)))
        // A newer strike within the re-notify interval: the same notification is updated silently, the interval keeps running.
        val t1=now.plusSeconds(10*60); val fresh=Strike(t1.minusSeconds(60),lat+0.02,lon,"MTG-I1")
        val update=lightningCheck(strikes+fresh,lightRule,lat,lon,state,t1)!!
        assertFalse(update.loud); assertEquals(fresh,update.nearest); assertEquals(fresh.time,update.last); assertEquals(3,update.count)
        val state2=update.state(state,t1)
        assertEquals(now,state2.notified); assertEquals(fresh.time,state2.strike)
        // After the interval (30 min since the sound): a new event again, but only with a newer strike.
        val t2=now.plusSeconds(30*60)
        assertNull(lightningCheck(listOf(fresh),lightRule,lat,lon,state2,t2))
        val newer=Strike(t2.minusSeconds(120),lat+0.1,lon,"MTG-I1")
        assertTrue(lightningCheck(listOf(fresh,newer),lightRule,lat,lon,state2,t2)!!.loud)
        // A longer interval of the rule: silent at 30 min, a sound at 60 min.
        val hour=lightRule.copy(extra=60.0)
        assertFalse(lightningCheck(listOf(fresh,newer),hour,lat,lon,state2,t2)!!.loud)
        val t3=now.plusSeconds(60*60); val late=Strike(t3.minusSeconds(60),lat+0.1,lon,"MTG-I1")
        assertTrue(lightningCheck(listOf(late),hour,lat,lon,state2,t3)!!.loud)
        // The last notification has gone away (an hour after its last strike): a new storm is a new event even within the interval.
        val quiet=LightningRuleState(now,now.minusSeconds(61*60))
        val back=Strike(now.minusSeconds(60),lat,lon+0.05,"MTG-I1")
        assertTrue(lightningCheck(listOf(back),lightRule.copy(extra=120.0),lat,lon,quiet,now)!!.loud)
        // The state survives storing.
        assertEquals(state,LightningRuleState.decode(state.encode()))
        assertNull(LightningRuleState.decode(null)); assertNull(LightningRuleState.decode("x"))
        // Timeouts: lightning an hour after the last strike, an earthquake a day after it happened.
        assertEquals(55*60_000L,lightningTimeout(first,now))
        assertEquals((24*60-30)*60_000L,quakeTimeout(quake("a",3.0,10.0,30),now))
        assertEquals(60_000L,quakeTimeout(quake("a",3.0,10.0,25*60),now))
    }

    @Test fun notificationTexts() {
        val letters={ b: Double -> when { b<22.5 || b>=337.5 ->"S"; b<67.5 ->"SV"; b<112.5 ->"V"; b<157.5 ->"JV"; b<202.5 ->"J"; b<247.5 ->"JZ"; b<292.5 ->"Z"; else ->"SZ" } }
        val e=NearbyEvent(NearbyKind.Earthquake,"x",Instant.parse("2026-12-04T22:34:00Z"),49.3,14.8,214.0,315.0,"CZECH REPUBLIC",3.1,2.0,EmscSource,magType="ml")
        val q=quakeNotice(e,QuakePlace("Tučapy","Jihočeský kraj","Česko"),zone,letters)
        assertEquals("Zemetrasenie M 3,1 · Tučapy, Česko",q.title)
        assertEquals("4. 12. 23:34 · 214 km SZ · hĺbka 2 km\nSlabé zemetrasenie – mohli ho pocítiť niektorí ľudia",q.detail)
        // Without Nominatim: the EMSC region; without the depth: no depth.
        val noDepth=quakeNotice(e.copy(depthKm=null,magnitude=2.4),null,zone,letters)
        assertEquals("Zemetrasenie M 2,4 · CZECH REPUBLIC",noDepth.title)
        assertEquals("4. 12. 23:34 · 214 km SZ\nMikro až slabé zemetrasenie – väčšinou ho nebolo cítiť",noDepth.detail)
        val s=Strike(Instant.parse("2026-12-05T15:02:00Z"),lat-12.7/111.2,lon+12.7/(111.2*cos(Math.toRadians(lat))),"MTG-I1")
        val f=LightningFinding(s,s.time,24,true)
        val l=lightningNotice(f,lat,lon,QuakePlace("Trnava","Trnavský kraj","Slovensko"),zone,letters)
        assertEquals("Blesky 18 km JV · Trnava",l.title)
        assertEquals("Posledný blesk 16:02 · 24 bleskov za 30 min\nÚdaje môžu meškať až 30 min",l.detail)
        assertEquals("Blesky 18 km JV",lightningNotice(f,lat,lon,null,zone,letters).title)
        assertEquals("Posledný blesk 16:02 · 3 blesky za 30 min\nÚdaje môžu meškať až 30 min",lightningNotice(f.copy(count=3),lat,lon,null,zone,letters).detail)
        assertEquals("Udalosti v okolí · Petržalka",nearbyGroupTitle("Petržalka"))
        assertEquals("Tučapy, Česko",notifyEventPlace("Tučapy","Česko")); assertEquals("Česko",notifyEventPlace("Česko","Česko"))
        assertEquals("Zemetrasenie · M ≥ 3,0 · do 300 km",nearbyRuleLabel(quakeRule))
        assertEquals("Blesk · do 25 km · znova najskôr o 30 min",nearbyRuleLabel(lightRule))
        // The tap opens Nearby events with the event.
        assertEquals("x",nearbyFocus(NearbyFocusPrefix+"x")); assertNull(nearbyFocus("cap|123")); assertNull(nearbyFocus(null)); assertNull(nearbyFocus(NearbyFocusPrefix))
        assertTrue(NearbyRules.isNearby(NearbyRules.Quake)); assertFalse(NearbyRules.isNearby("ev_storm"))
    }
}
