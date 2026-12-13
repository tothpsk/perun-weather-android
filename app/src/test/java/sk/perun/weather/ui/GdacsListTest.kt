package sk.perun.weather.ui

import sk.perun.weather.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

class GdacsListTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private fun ev(n: Long,level: GdacsLevel,hoursAgo: Long,km: Double=500.0)=
        GdacsEvent(GdacsType.Flood,"FL:$n",1,level,"","",0.0,0.0,now.minusSeconds(hoursAgo*3600),now.plusSeconds(3600),null,null,true,null,km,0.0)
    private val collator=titleCollator(Locale.ENGLISH)

    @Test fun disastersJoinTheListWhenSelected() {
        val list=listOf(ev(1,GdacsLevel.Green,5),ev(2,GdacsLevel.Red,2))
        assertEquals(listOf("FL:2","FL:1"),nearbyItems(null,null,setOf(NearbyType.Disaster),null,list).map { it.id })
        assertTrue(nearbyItems(null,null,setOf(NearbyType.Earthquake),null,list).isEmpty())
        assertEquals(NearbyType.Disaster,NearbyItem.Disaster(list[0]).itemType)
        assertEquals(list[0].from,NearbyItem.Disaster(list[0]).time)
    }

    @Test fun strengthIsTheLevelThenTheNewest() {
        val list=listOf(ev(1,GdacsLevel.Green,1),ev(2,GdacsLevel.Red,9),ev(3,GdacsLevel.Orange,3),ev(4,GdacsLevel.Red,4))
        val items=nearbyItems(null,null,setOf(NearbyType.Disaster),null,list)
        val strongest=sortNearby(items,EventOrder(EventSort.Strength),{ null },collator)
        assertEquals(listOf(NearbyType.Disaster),strongest.map { it.type })
        assertEquals(listOf("FL:4","FL:2","FL:3","FL:1"),strongest.single().items.map { it.id })
        val weakest=sortNearby(items,EventOrder(EventSort.Strength,reversed=true),{ null },collator)
        assertEquals(listOf("FL:1","FL:3","FL:4","FL:2"),weakest.single().items.map { it.id })
        val nearest=sortNearby(nearbyItems(null,null,setOf(NearbyType.Disaster),null,listOf(ev(5,GdacsLevel.Green,1,km=900.0),ev(6,GdacsLevel.Green,2,km=300.0))),EventOrder(EventSort.Nearest),{ null },collator)
        assertEquals(listOf("FL:6","FL:5"),nearest.single().items.map { it.id })
    }

    @Test fun typeSetting() {
        val p=FakePrefs()
        assertTrue(NearbyType.Disaster in readTypes(p)); assertTrue(NearbyType.Disaster in EnabledTypes)
        writeTypes(p,setOf(NearbyType.Earthquake)); assertEquals(setOf(NearbyType.Earthquake),readTypes(p))
        writeTypes(p,setOf(NearbyType.Disaster)); assertEquals(setOf(NearbyType.Disaster),readTypes(p))
        assertEquals(setOf(NearbyType.Earthquake,NearbyType.Disaster),toggleType(setOf(NearbyType.Earthquake),NearbyType.Disaster))
        assertEquals(setOf(NearbyType.Earthquake),toggleType(setOf(NearbyType.Earthquake,NearbyType.Disaster),NearbyType.Disaster))
        assertEquals(setOf(NearbyType.Disaster),toggleType(setOf(NearbyType.Disaster),NearbyType.Disaster))
    }

    @Test fun texts() {
        assertEquals("Katastrofy",uiText(R.string.events_type_disasters))
        assertEquals("Katastrofy: 3",typeDescription(uiText(R.string.events_type_disasters),3))
        assertEquals("14 dní",periodName(14)); assertEquals("7 dní",periodName(7)); assertEquals("3 dni",periodName(3))
        assertEquals("V okruhu 500 km nebola za zvolené obdobie (14 dní) zaznamenaná žiadna katastrofa.",uiText(R.string.events_empty_disasters,500,periodName(14)))
        assertEquals("Niektoré katastrofy sa nepodarilo načítať: Sopka.",uiText(R.string.events_gdacs_missing,"Sopka"))
    }
}
