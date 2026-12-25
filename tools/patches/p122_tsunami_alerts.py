import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
edit('app/src/main/java/sk/perun/weather/ui/CapParser.kt',[
    ('        if (info.categories.none { it == "Met" }) continue\n','        if (info.categories.none { it == "Met" } && !info.isTsunami()) continue\n'),
    ('private val ActiveTypes = setOf("Alert", "Update", "Cancel")\n','private val ActiveTypes = setOf("Alert", "Update", "Cancel")\n\n/** A tsunami warning by the name of its event: it is geophysical rather than meteorological, but it is a warning of the app all the same. */\ninternal fun CapInfo.isTsunami(): Boolean = event.isNotBlank() && alertHazard(event) == AlertHazard.Tsunami\n'),
])
edit('CHANGELOG.md',[
    ('and the help explains that cells need a radar.\n','and the help explains that cells need a radar.\n- Warnings: a tsunami warning of LibreWXR is shown although its message is geophysical, not meteorological; other geophysical alerts, earthquakes among them, stay out.\n'),
])
TEST=r'''package sk.perun.weather.ui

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
'''
pathlib.Path('app/src/test/java/sk/perun/weather/ui/CapTsunamiTest.kt').write_text(TEST,encoding='utf-8')
print('patched CapParser.kt, CHANGELOG.md; added CapTsunamiTest.kt')
