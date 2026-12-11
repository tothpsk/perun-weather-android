package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import java.time.Instant

class GdacsPlaceTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private val letters={ b: Double -> if (b<22.5 || b>=337.5) "S" else "V" }
    private val legazpi=QuakePlace("Legazpi","Bicol","Filip\u00edny")
    private fun ev(type: GdacsType,name: String="",country: String="",value: Double?=null,unit: String?=null,severity: String?=null)=
        GdacsEvent(type,type.code+":1",1,GdacsLevel.Orange,name,country,13.1,123.7,now.minusSeconds(3*3600),now.plusSeconds(3600),null,severity,true,null,500.4,0.0,value,unit)

    @Test fun aFloodIsNamedByItsLocality() {
        val flood=ev(GdacsType.Flood,country="Philippines")
        assertEquals("Philippines",gdacsTitle(flood)); assertEquals("Legazpi",gdacsTitle(flood,legazpi))
        assertEquals("Filip\u00edny",gdacsCountry(flood,legazpi)); assertNull(gdacsCountry(flood))
        assertEquals("Povode\u0148 \u00b7 500 km S \u00b7 Filip\u00edny \u00b7 pred 3 h",gdacsSubtitle(flood,now,letters,legazpi))
        assertEquals("Povode\u0148 \u00b7 500 km S \u00b7 pred 3 h",gdacsSubtitle(flood,now,letters))
    }

    @Test fun aVolcanoKeepsItsNameAndGetsTheLocality() {
        val volcano=ev(GdacsType.Volcano,name="Mayon",country="Philippines")
        assertEquals("Mayon",gdacsTitle(volcano,legazpi))
        assertEquals("Sopka \u00b7 500 km S \u00b7 Legazpi, Filip\u00edny \u00b7 pred 3 h",gdacsSubtitle(volcano,now,letters,legazpi))
        assertEquals("Sopka \u00b7 500 km S \u00b7 Philippines \u00b7 pred 3 h",gdacsSubtitle(volcano,now,letters))
        // Without a name the locality is the title.
        assertEquals("Legazpi",gdacsTitle(ev(GdacsType.Volcano,country="Philippines"),legazpi))
    }

    @Test fun aCycloneIgnoresThePlace() {
        val cyclone=ev(GdacsType.Cyclone,name="BERTRAND-27")
        assertEquals("BERTRAND-27",gdacsTitle(cyclone,legazpi)); assertNull(gdacsLocality(cyclone,legazpi))
        val exposed=gdacsRegionCell(ev(GdacsType.Cyclone,name="X",country="Madagascar, Mozambique"),legazpi)
        assertEquals("Zasiahnut\u00e9 krajiny",exposed.label); assertEquals("Madagascar, Mozambique",exposed.value)
        assertEquals("Tropick\u00fd cykl\u00f3n \u00b7 500 km S \u00b7 pred 3 h",gdacsSubtitle(cyclone,now,letters,legazpi))
    }

    @Test fun theDetailGetsTheLocalityAndTheWind() {
        val (left,_)=gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters,legazpi)
        assertEquals(listOf("Poloha","Regi\u00f3n"),left.map { it.label })
        // The locality is the title of a flood, so the region is the region and the country, in the language of the app.
        assertEquals("Bicol, Filip\u00edny",left[1].value)
        // Not known yet: the country of GDACS.
        val bare=gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters).first
        assertEquals(listOf("Poloha","Regi\u00f3n"),bare.map { it.label }); assertEquals("Philippines",bare[1].value)
        // A cyclone: the text of GDACS is the line under the title, the wind speed is added only when the text does not have it.
        val text="Intense Tropical Cyclone (maximum wind speed of 243 km/h)"
        assertEquals(text,gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h",severity=text)))
        assertEquals("Storm \u00b7 Max. vietor: 243 km/h",gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h",severity="Storm")))
        assertEquals("Max. vietor: 243 km/h",gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h")))
        assertEquals("Storm",gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=67.5,unit="m/s",severity="Storm")))
        assertNull(gdacsDetailNote(ev(GdacsType.Cyclone,name="X"))); assertNull(gdacsSeverityCell(ev(GdacsType.Cyclone,name="X",severity="Storm")))
        // A volcano: its name is the title, so the region starts with the locality; its severity text stays a cell.
        val volcano=gdacsCells(ev(GdacsType.Volcano,name="Mayon",country="Philippines",severity="Eruption"),{ it.toString() },letters,legazpi).first
        assertEquals(listOf("Poloha","Regi\u00f3n","Sila"),volcano.map { it.label }); assertEquals("Legazpi, Bicol, Filip\u00edny",volcano[1].value)
    }

    @Test fun theNumberAndTheUnitAreRead() {
        val json="{\"features\":[{\"geometry\":{\"type\":\"Point\",\"coordinates\":[123.7,13.1]},\"properties\":{\"eventtype\":\"TC\",\"eventid\":1001353,\"episodeid\":3,\"alertlevel\":\"Orange\",\"eventname\":\"BERTRAND-27\",\"country\":\"\",\"fromdate\":\"2026-12-10T06:00:00\",\"todate\":\"2026-12-12T06:00:00\",\"iscurrent\":\"true\",\"severitydata\":{\"severity\":243.4,\"severitytext\":\"Intense Tropical Cyclone (maximum wind speed of 243 km/h)\",\"severityunit\":\"km/h\"}}}]}"
        val e=parseGdacs(json,48.15,17.11).events.single()
        assertEquals(243.4,e.severityValue!!,1e-9); assertEquals("km/h",e.severityUnit)
        assertTrue(e.severity!!.startsWith("Intense"))
    }

    @Test fun theNoteAndThePopup() {
        assertEquals("Poloha je pribli\u017en\u00e1: ide o okolie bodu, zaplaven\u00e9 \u00fazemie m\u00f4\u017ee by\u0165 v\u00e4\u010d\u0161ie.",gdacsDetailNote(ev(GdacsType.Flood)))
        assertNull(gdacsDetailNote(ev(GdacsType.Volcano))); assertNull(gdacsDetailNote(ev(GdacsType.Cyclone)))
        val p=JSONObject(gdacsPopupJson(ev(GdacsType.Volcano,name="Mayon",country="Philippines"),"t",1,legazpi))
        assertEquals("Mayon",p.getString("title")); assertEquals("Legazpi, Filip\u00edny",p.getString("country"))
        assertEquals("Mayon",JSONObject(gdacsPopupJson(ev(GdacsType.Volcano,name="Mayon",country="Philippines"),"t",1)).getString("title"))
    }
}
