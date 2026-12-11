package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class GdacsTextTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private val letters={ b: Double -> if (b<22.5 || b>=337.5) "S" else "V" }
    private fun ev(type: GdacsType,level: GdacsLevel=GdacsLevel.Green,name: String="",country: String="",hoursAgo: Long=3,severity: String?=null)=
        GdacsEvent(type,type.code+":1",1,level,name,country,13.257,123.685,now.minusSeconds(hoursAgo*3600),now.plusSeconds(3600),null,severity,true,null,500.4,0.0)

    @Test fun namesOfTypesAndLevels() {
        assertEquals(listOf("Sopka","Povodeň","Tropický cyklón"),GdacsType.values().map { uiText(gdacsTypeName(it)) })
        assertEquals(listOf("Zelená","Oranžová","Červená"),GdacsLevel.values().map { uiText(gdacsLevelName(it)) })
        assertEquals(listOf("#66BB6A","#FFA726","#EF5350"),GdacsLevel.values().map { cssColor(gdacsLevelArgb(it)) })
        assertEquals(listOf(EventIcon.Volcano,EventIcon.Flood,EventIcon.Cyclone),GdacsType.values().map { gdacsIcon(it) })
    }

    @Test fun titleAndSubtitle() {
        val cyclone=ev(GdacsType.Cyclone,name="BERTRAND-27")
        assertEquals("BERTRAND-27",gdacsTitle(cyclone)); assertNull(gdacsCountry(cyclone))
        assertEquals("Tropický cyklón · 500 km S · pred 3 h",gdacsSubtitle(cyclone,now,letters))
        val volcano=ev(GdacsType.Volcano,name="Mayon",country="Philippines")
        assertEquals("Mayon",gdacsTitle(volcano))
        assertEquals("Sopka · 500 km S · Philippines · pred 3 h",gdacsSubtitle(volcano,now,letters))
        // Without a name the country is the title and is not repeated.
        val flood=ev(GdacsType.Flood,country="Indonesia")
        assertEquals("Indonesia",gdacsTitle(flood)); assertNull(gdacsCountry(flood))
        assertEquals("Povodeň · 500 km S · pred 3 h",gdacsSubtitle(flood,now,letters))
        // Without a name and a country the type is the title and is not repeated.
        val bare=ev(GdacsType.Flood)
        assertEquals("Povodeň",gdacsTitle(bare))
        assertEquals("500 km S · pred 3 h",gdacsSubtitle(bare,now,letters))
        // A flood that starts in the future is a forecast.
        assertEquals("Povodeň · 500 km S · predpoveď",gdacsSubtitle(ev(GdacsType.Flood,country="Indonesia",hoursAgo=-20),now,letters))
    }

    @Test fun detailCells() {
        val (left,right)=gdacsCells(ev(GdacsType.Cyclone,name="BERTRAND-27",severity="Intense Tropical Cyclone (maximum wind speed of 243 km/h)"),{ it.toString() },letters)
        // The type is the label of the detail; a cyclone has its severity text under the title and its countries in a cell.
        assertEquals(listOf("Poloha","Zasiahnuté krajiny"),left.map { it.label })
        assertEquals(listOf(EventIcon.Position,EventIcon.Region),left.map { it.icon })
        assertEquals("–",left[1].value)
        assertEquals("Intense Tropical Cyclone (maximum wind speed of 243 km/h)",gdacsDetailNote(ev(GdacsType.Cyclone,name="BERTRAND-27",severity="Intense Tropical Cyclone (maximum wind speed of 243 km/h)")))
        assertEquals(listOf("Vzdialenosť","Od","Do"),right.map { it.label })
        assertEquals("500 km S",right[0].value)
        assertEquals("2026-12-11T11:00:00Z",right[1].value); assertEquals("2026-12-11T15:00:00Z",right[2].value)
        // A flood: the position and the region.
        assertEquals(listOf("Poloha","Región"),gdacsCells(ev(GdacsType.Flood,country="Indonesia"),{ it.toString() },letters).first.map { it.label })
    }
}
