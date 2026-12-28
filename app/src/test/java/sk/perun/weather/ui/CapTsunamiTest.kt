package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CapTsunamiTest {
    private val source = AlertSourceRef("test", "x", "")

    private fun message(category: String, event: String): CapMessage {
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
<alert xmlns="urn:oasis:names:tc:emergency:cap:1.2">
<identifier>tsunami-test-1</identifier><sender>test@example.org</sender><sent>2030-01-01T00:00:00+00:00</sent>
<status>Actual</status><msgType>Alert</msgType><scope>Public</scope>
<info><language>en</language><category>CATEGORY</category><event>EVENT</event><urgency>Immediate</urgency><severity>Extreme</severity><certainty>Observed</certainty>
<expires>2030-01-02T00:00:00+00:00</expires>
<area><areaDesc>Coast</areaDesc></area></info>
</alert>"""
        return parseCap(xml.replace("CATEGORY", category).replace("EVENT", event).toByteArray())!!
    }

    @Test fun aTsunamiWarningOfTheGeophysicalCategoryIsKept() {
        assertEquals(1, message("Geo", "Tsunami Warning").toUnified(source).size)
    }

    @Test fun anEarthquakeOfTheGeophysicalCategoryStaysOut() {
        assertEquals(0, message("Geo", "Earthquake").toUnified(source).size)
    }
}
