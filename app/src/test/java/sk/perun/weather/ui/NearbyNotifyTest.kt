package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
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

    // Fires: a detection x km east and y km north of the location.
    private fun fd(id: String,x: Double,y: Double,ago: Long,frp: Double?=2.0)=
        FireDetection("D:$id",min(ago),lat+y/111.195,lon+x/(111.195*cos(Math.toRadians(lat))),frp,"Nominal","NOAA-20/VIIRS")
    private val fireRule=NotifyRule("f",NearbyRules.Fire,true,25.0)
    private val compass={ b: Double -> if (b<45 || b>=315) "S" else if (b<135) "V" else if (b<225) "J" else "Z" }

    @Test fun firesNotifyOncePerFire() {
        val a=listOf(fd("1",10.0,0.0,200),fd("2",11.0,0.0,190))
        val first=firesToNotify(a,listOf(fireRule),lat,lon,emptyMap(),now).single()
        assertTrue(first.loud); assertEquals("D:1",first.anchor); assertEquals(listOf("D:1","D:2"),first.fresh); assertEquals(now,first.stamp)
        // Too far, too old, or no fire rule: nothing.
        assertTrue(firesToNotify(listOf(fd("x",30.0,0.0,60)),listOf(fireRule),lat,lon,emptyMap(),now).isEmpty())
        assertTrue(firesToNotify(listOf(fd("x",5.0,0.0,25*60)),listOf(fireRule),lat,lon,emptyMap(),now).isEmpty())
        assertTrue(firesToNotify(a,listOf(lightRule),lat,lon,emptyMap(),now).isEmpty())
        // The same detections again: nothing.
        val announced=first.fresh.associateWith { now }
        assertTrue(firesToNotify(a,listOf(fireRule),lat,lon,announced,now).isEmpty())
        // A new detection of that fire 2 h later: a silent update of the same notification, the old stamp kept.
        val later=now.plusSeconds(2*3600)
        val grown=a+FireDetection("D:3",later.minusSeconds(600),a[1].latitude,a[1].longitude+0.01,5.0,"High","S-NPP/VIIRS")
        val silent=firesToNotify(grown,listOf(fireRule),lat,lon,announced,later).single()
        assertFalse(silent.loud); assertEquals("D:1",silent.anchor); assertEquals(listOf("D:3"),silent.fresh); assertEquals(now,silent.stamp)
        // New detections 12 h after the loud notification sound again, still under the same anchor.
        val next=now.plusSeconds(12*3600)
        val flare=listOf(fd("1",10.0,0.0,200),FireDetection("D:4",next.minusSeconds(600),a[0].latitude,a[0].longitude,1.0,"High","NOAA-21/VIIRS"))
        val loud=firesToNotify(flare,listOf(fireRule),lat,lon,announced,next).single()
        assertTrue(loud.loud); assertEquals("D:1",loud.anchor); assertEquals(next,loud.stamp)
        // The nearest rule decides; at most three fires, newest first.
        val many=(1..5).map { fd("m$it",3.0*it*2,0.0,60L*it) }
        val wide=NotifyRule("w",NearbyRules.Fire,true,100.0)
        val got=firesToNotify(many,listOf(wide,NotifyRule("n",NearbyRules.Fire,true,10.0)),lat,lon,emptyMap(),now)
        assertEquals(listOf("D:m1","D:m2","D:m3"),got.map { it.anchor }); assertEquals(listOf("n","w","w"),got.map { it.rule.id })
    }

    @Test fun announcedDetectionsPerPlace() {
        val e=setOf(notifiedEntry("p","D:1",now),notifiedEntry("p","D:1",now.minusSeconds(60)),notifiedEntry("q","D:2",now),"p|broken")
        assertEquals(mapOf("D:1" to now),announcedDetections(e,"p"))
        val many=(1..10).map { notifiedEntry("p","D:$it",now.minusSeconds(it*60L)) }
        assertEquals(3,trimNotified(many,now,3).size)
    }

    @Test fun fireNoticeText() {
        val f=firesOf(listOf(fd("1",0.0,28.0,180,3.2),fd("2",0.5,28.5,170,12.4)),lat,lon).single()
        val n=fireNotice(f,QuakePlace("Senec","Bratislavský kraj","Slovensko"),ZoneOffset.UTC,compass)
        assertEquals("Požiar 28 km S · Senec · 12:14",n.title)
        assertEquals("2 detekcie · najvyššia 12,4 MW\nSatelitná detekcia, meškanie asi 3 h",n.detail)
        assertEquals("Požiar 28 km S · 12:14",fireNotice(f,null,ZoneOffset.UTC,compass).title)
    }

    @Test fun dangerRules() {
        val today=LocalDate.of(2026,12,5)
        val tomorrowRule=NotifyRule("d",NearbyRules.Danger,true,FireDangerClass.VeryHigh.ordinal.toDouble(),"active",1.0)
        val todayRule=tomorrowRule.copy(id="t",threshold=FireDangerClass.High.ordinal.toDouble(),extra=0.0)
        val days=mapOf(today to FwiValues(21.3,null,null,null,null,null),today.plusDays(1) to FwiValues(41.2,null,null,null,null,null))
        assertNull(dangerCheck(tomorrowRule,days,today,6,null))
        val f=dangerCheck(tomorrowRule,days,today,7,null)!!
        assertEquals(today.plusDays(1),f.date)
        // Once per day it is about.
        assertNull(dangerCheck(tomorrowRule,days,today,15,"2026-12-06"))
        assertEquals(today,dangerCheck(todayRule,days,today,9,"2026-12-04")!!.date)
        // Below the class: nothing; missing data: nothing.
        assertNull(dangerCheck(tomorrowRule.copy(threshold=FireDangerClass.Extreme.ordinal.toDouble()),days,today,9,null))
        assertNull(dangerCheck(todayRule.copy(threshold=FireDangerClass.VeryHigh.ordinal.toDouble()),days,today,9,null))
        assertNull(dangerCheck(tomorrowRule,mapOf(today to null),today,9,null))
        val n=dangerNotice(f,"Petržalka",today)
        assertEquals("Požiarne nebezpečenstvo zajtra: veľmi vysoké · Petržalka",n.title)
        assertEquals("FWI 41,2 · Ne 6. 12.\nPredpoveď EFFIS (Copernicus, ECMWF), nie výstraha",n.detail)
        assertEquals("Požiarne nebezpečenstvo · od triedy veľmi vysoké · zajtra",nearbyRuleLabel(tomorrowRule))
        assertEquals("Požiar · do 25 km",nearbyRuleLabel(fireRule))
        assertTrue(NearbyRules.isNearby(fireRule.metric))
        // Since 1.6.0 a rule of the forecast phenomena group, not of Nearby events.
        assertFalse(NearbyRules.isNearby(tomorrowRule.metric)); assertTrue(Notifier.isEvent(tomorrowRule.metric).not())
        assertEquals(Notifier.spec("ev_storm").group,Notifier.spec(NearbyRules.Danger).group)
    }

    @Test fun legacyDangerRuleMigrates() {
        assertEquals(NearbyRules.Danger,migratedRuleMetric("nb_fire_danger"))
        assertEquals("nb_fire",migratedRuleMetric("nb_fire")); assertEquals("ev_storm",migratedRuleMetric("ev_storm"))
        val p=FakePrefs()
        p.map["rules"]="""[{"id":"d","metric":"nb_fire_danger","above":true,"threshold":3.0,"loc":"active","extra":1.0},{"id":"q","metric":"nb_quake","above":true,"threshold":4.0,"loc":"active","extra":100.0}]"""
        val rules=Notifier.read(p).rules
        assertEquals(listOf(NearbyRules.Danger,NearbyRules.Quake),rules.map { it.metric })
        // Class, day and id (and with it the once-a-day state) stay.
        assertEquals(NotifyRule("d",NearbyRules.Danger,true,3.0,"active",1.0),rules[0])
    }
}
