package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

class EventSortTest {
    private val t0=Instant.parse("2026-12-06T12:00:00Z")
    private fun ago(m: Long)=t0.minusSeconds(m*60)
    private fun quake(id: String,m: Long,km: Double,mag: Double?)=
        NearbyItem.Quake(NearbyEvent(NearbyKind.Earthquake,id,ago(m),48.0,17.0,km,0.0,id,mag,5.0,EmscSource))
    private fun storm(id: String,m: Long,km: Double,strikes: Int)=NearbyItem.Lightning(
        Storm(id,List(strikes) { Strike(ago(m),48.0,17.0+it*.001,"G") },48.0,17.0,ago(m),ago(m),km+5,0.0,km,0.0,listOf("G")))
    private fun fire(id: String,m: Long,km: Double,detections: Int)=NearbyItem.Fire(
        Fire(id,List(detections) { FireDetection("D:$id$it",ago(m),48.0,17.0,null,"n","N") },48.0,17.0,ago(m),ago(m),km,0.0,null,listOf("N")))
    private val sk=titleCollator(Locale.forLanguageTag("sk"))
    private fun ids(g: List<NearbyGroup>)=g.flatMap { it.items }.map { it.id }
    private fun sorted(items: List<NearbyItem>,o: EventOrder,titles: Map<String,String?> = emptyMap())=sortNearby(items,o,{ titles[it.id] },sk)

    private val q1=quake("q1",10,50.0,3.1); private val q2=quake("q2",30,20.0,4.5); private val qx=quake("qx",5,80.0,null)
    private val s1=storm("s1",2,40.0,12); private val s2=storm("s2",20,10.0,3)
    private val f1=fire("f1",60,5.0,7); private val f2=fire("f2",1,90.0,2)
    private val all=listOf(q1,q2,qx,s1,s2,f1,f2)

    @Test fun newestIsTheDefaultAndTheOldOrder() {
        assertEquals(EventOrder(EventSort.Newest,false,false),readEventOrder(FakePrefs()))
        val g=sorted(all,EventOrder())
        assertEquals(1,g.size); assertEquals(null,g[0].type)
        assertEquals(listOf("f2","s1","qx","q1","s2","q2","f1"),ids(g))
    }

    @Test fun nearestUsesTheNearestStrikeAndDetection() {
        // A storm by its nearest strike (10), not its centroid (15).
        assertEquals(listOf("f1","s2","q2","s1","q1","qx","f2"),ids(sorted(all,EventOrder(EventSort.Nearest))))
    }

    @Test fun strengthGroupsAndPutsAQuakeWithoutMagnitudeLast() {
        val g=sorted(all,EventOrder(EventSort.Strength,false))
        assertEquals(listOf(NearbyType.Earthquake,NearbyType.Lightning,NearbyType.Fire),g.map { it.type })
        assertEquals(listOf("q2","q1","qx"),g[0].items.map { it.id })
        assertEquals(listOf("s1","s2"),g[1].items.map { it.id })
        assertEquals(listOf("f1","f2"),g[2].items.map { it.id })
    }

    @Test fun alphabeticalFollowsTheLanguageAndUnknownTitlesGoLast() {
        val titles=mapOf("q1" to "Žilina","q2" to "čadca","qx" to "Brezno","s1" to null,"s2" to "Čierna Voda","f1" to "Detva","f2" to "  ")
        // Slovak: c < č < d, case ignored; the two without a title (null, blank) last, newest first.
        assertEquals(listOf("qx","q2","s2","f1","q1","f2","s1"),ids(sorted(all,EventOrder(EventSort.Alphabetical),titles)))
        assertTrue(sk.compare("cesta","čas")<0)
        assertTrue(sk.compare("Čas","dom")<0)
    }

    @Test fun theOppositeDirectionReversesTheValuesOnly() {
        assertEquals(listOf("f1","q2","s2","q1","qx","s1","f2"),ids(sorted(all,EventOrder(EventSort.Newest,reversed=true))))
        assertEquals(listOf("f2","qx","q1","s1","q2","s2","f1"),ids(sorted(all,EventOrder(EventSort.Nearest,reversed=true))))
        // Weakest first, the earthquake without a magnitude still last.
        val g=sorted(all,EventOrder(EventSort.Strength,reversed=true))
        assertEquals(listOf(listOf("q1","q2","qx"),listOf("s2","s1"),listOf("f2","f1")),g.map { grp -> grp.items.map { it.id } })
        // Z-A; without a title still last and newest first.
        val titles=mapOf("q1" to "Žilina","q2" to "čadca","qx" to "Brezno","s1" to null,"s2" to "Čierna Voda","f1" to "Detva","f2" to "  ")
        assertEquals(listOf("q1","f1","s2","q2","qx","f2","s1"),ids(sorted(all,EventOrder(EventSort.Alphabetical,reversed=true),titles)))
    }

    @Test fun arrowsFollowTheValues() {
        // Up is ascending: the defaults are newest down, nearest up, strongest down, A-Z up.
        assertEquals(listOf(false,true,false,true),EventSort.entries.map { EventOrder(it).ascending })
        assertEquals(listOf(true,false,true,false),EventSort.entries.map { EventOrder(it,reversed=true).ascending })
        // The direction icon: each tap turns the current sort around, two taps back to its default.
        val n=EventOrder(EventSort.Strength,true)
        assertTrue(n.direction(!n.reversed).ascending); assertEquals(n,n.direction(!n.reversed).let { it.direction(!it.reversed) })
        // Another sort starts in its default direction; the same one keeps it.
        val r=EventOrder(EventSort.Nearest).direction(true)
        assertTrue(r.choose(EventSort.Nearest).reversed); assertFalse(r.choose(EventSort.Alphabetical).reversed)
    }

    @Test fun tiesGoNewestFirst() {
        val a=quake("a",50,30.0,3.0); val b=quake("b",5,30.0,3.0); val c=quake("c",20,30.0,3.0)
        assertEquals(listOf("b","c","a"),ids(sorted(listOf(a,b,c),EventOrder(EventSort.Nearest))))
        assertEquals(listOf("b","c","a"),ids(sorted(listOf(a,b,c),EventOrder(EventSort.Strength))))
        assertEquals(listOf("b","c","a"),ids(sorted(listOf(a,b,c),EventOrder(EventSort.Alphabetical),mapOf("a" to "Nitra","b" to "nitra","c" to "NITRA"))))
        // Not reversed with the direction.
        for (sort in listOf(EventSort.Nearest,EventSort.Strength)) assertEquals(listOf("b","c","a"),ids(sorted(listOf(a,b,c),EventOrder(sort,reversed=true))))
        assertEquals(listOf("b","c","a"),ids(sorted(listOf(a,b,c),EventOrder(EventSort.Alphabetical,reversed=true),mapOf("a" to "Nitra","b" to "nitra","c" to "NITRA"))))
    }

    @Test fun groupingKeepsTheOrderInsideAndHidesEmptyGroups() {
        val g=sorted(listOf(f1,q1,f2,q2),EventOrder(EventSort.Nearest,true))
        assertEquals(listOf(NearbyType.Earthquake,NearbyType.Fire),g.map { it.type })
        assertEquals(listOf("q2","q1"),g[0].items.map { it.id })
        assertEquals(listOf("f1","f2"),g[1].items.map { it.id })
        assertEquals(emptyList<NearbyGroup>(),sorted(emptyList(),EventOrder(EventSort.Newest,true)))
        assertEquals(emptyList<NearbyGroup>(),sorted(emptyList(),EventOrder()))
    }

    @Test fun strengthTurnsGroupingOnAndLocksIt() {
        val o=EventOrder(EventSort.Newest,false).choose(EventSort.Strength)
        assertTrue(o.grouped); assertTrue(o.groups)
        // The switch is disabled while Strength is selected: a toggle changes nothing.
        assertEquals(o,o.toggleGroup())
        // Grouping stays on after leaving Strength, and can then be turned off.
        val n=o.choose(EventSort.Nearest)
        assertTrue(n.groups); assertFalse(n.toggleGroup().groups)
        // An old saved value without grouping still groups under Strength.
        assertTrue(EventOrder(EventSort.Strength,false).groups)
    }

    @Test fun orderIsSavedInPerunEventsAndBackedUp() {
        val p=FakePrefs()
        writeEventOrder(p,EventOrder(EventSort.Alphabetical,true,true))
        assertEquals(EventOrder(EventSort.Alphabetical,true,true),readEventOrder(p))
        p.edit().putString(EventSortKey,"unknown").apply()
        assertEquals(EventSort.Newest,readEventOrder(p).sort)
        assertTrue(backupKeeps("perun_events",EventSortKey))
        assertTrue(backupKeeps("perun_events",EventGroupKey))
        assertTrue(backupKeeps("perun_events",EventReversedKey))
    }
}
