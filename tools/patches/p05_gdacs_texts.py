import os
UI='app/src/main/java/sk/perun/weather/ui/'
RES='app/src/main/res/'
def read(p):
    with open(p,encoding='utf-8') as f: return f.read()
def write(p,s):
    with open(p,'w',encoding='utf-8',newline='\n') as f: f.write(s)
def edit(path,old,new):
    s=read(path); assert s.count(old)==1,(path,old[:60],s.count(old))
    write(path,s.replace(old,new)); print('edited',path)
def strings(path,rows):
    s=read(path); i=s.rfind('</resources>'); assert i>0,path
    for name in ('events_gdacs_volcano','events_detail_type'): assert 'name="'+name+'"' not in s,(path,name)
    write(path,s[:i]+rows+s[i:]); print('edited',path)
GLYPHS=r'''// GDACS disasters: a volcano, a flooded house, a tropical cyclone; the triangle is the pill of the type.
internal const val VolcanoGlyphD="M 2.9,20 L 9,10 L 15,10 L 21.1,20 Z M 12,6.8 L 12,3.6 M 8.4,6.9 L 7,4.6 M 15.6,6.9 L 17,4.6"
internal const val FloodGlyphD="M 4.6,11.6 L 12,4.6 L 19.4,11.6 M 6.9,9.6 L 6.9,14 M 17.1,9.6 L 17.1,14 M 2.9,17 C 4.7,17 5.6,16.1 7.45,16.1 C 9.3,16.1 10.15,17 12,17 C 13.85,17 14.7,16.1 16.55,16.1 C 18.4,16.1 19.3,17 21.1,17 M 2.9,20.6 C 4.7,20.6 5.6,19.7 7.45,19.7 C 9.3,19.7 10.15,20.6 12,20.6 C 13.85,20.6 14.7,19.7 16.55,19.7 C 18.4,19.7 19.3,20.6 21.1,20.6"
internal const val CycloneGlyphD="M 9.4,12 C 9.4,10.56 10.56,9.4 12,9.4 C 13.44,9.4 14.6,10.56 14.6,12 C 14.6,13.44 13.44,14.6 12,14.6 C 10.56,14.6 9.4,13.44 9.4,12 Z M 14.6,12 C 14.6,7.2 10.6,3.6 5.2,4.4 M 9.4,12 C 9.4,16.8 13.4,20.4 18.8,19.6"
internal const val DisasterGlyphD="M 12,3.6 L 21.2,19.6 L 2.8,19.6 Z M 12,9.6 L 12,14.2 M 12,16.9 L 12,17"
'''
edit(UI+'PerunGlyphs.kt',"\ninternal enum class Glyph(","\n"+GLYPHS+"\ninternal enum class Glyph(")
edit(UI+'PerunGlyphs.kt',"    Fire(1f,{ listOf(L(FireGlyphD)) }),\n","    Fire(1f,{ listOf(L(FireGlyphD)) }),\n    Volcano(1f,{ listOf(L(VolcanoGlyphD)) }),\n    Flood(1f,{ listOf(L(FloodGlyphD)) }),\n    Cyclone(1f,{ listOf(L(CycloneGlyphD)) }),\n    Disaster(1f,{ listOf(L(DisasterGlyphD)) }),\n")
edit(UI+'AlertEvents.kt',"Felt, Tsunami, Strikes, Fire }","Felt, Tsunami, Strikes, Fire, Volcano, Flood, Cyclone, Level }")
edit(UI+'AlertEvents.kt',"EventIcon.Strikes ->Glyph.Bolt; EventIcon.Fire ->Glyph.Fire\n}","EventIcon.Strikes ->Glyph.Bolt; EventIcon.Fire ->Glyph.Fire\n    EventIcon.Volcano ->Glyph.Volcano; EventIcon.Flood ->Glyph.Flood; EventIcon.Cyclone ->Glyph.Cyclone; EventIcon.Level ->Glyph.Disaster\n}")
edit(UI+'Gdacs.kt',"import android.content.SharedPreferences\n","import sk.perun.weather.R\n\nimport android.content.SharedPreferences\n")
edit(UI+'Gdacs.kt',"import java.util.concurrent.CompletableFuture\n","import java.util.concurrent.CompletableFuture\nimport kotlin.math.roundToInt\n")
KT=r'''
/** Names of the types and of the alert levels. */
internal fun gdacsTypeName(t: GdacsType): Int = when (t) {
    GdacsType.Volcano ->R.string.events_gdacs_volcano; GdacsType.Flood ->R.string.events_gdacs_flood; GdacsType.Cyclone ->R.string.events_gdacs_cyclone }
internal fun gdacsLevelName(l: GdacsLevel): Int = when (l) {
    GdacsLevel.Green ->R.string.events_gdacs_level_green; GdacsLevel.Orange ->R.string.events_gdacs_level_orange; GdacsLevel.Red ->R.string.events_gdacs_level_red }
/** The colours of the GDACS levels on the dark panels: the card label, the detail and the ring on the map. */
internal fun gdacsLevelArgb(l: GdacsLevel): Long = when (l) { GdacsLevel.Green ->0xFF66BB6A; GdacsLevel.Orange ->0xFFFFA726; GdacsLevel.Red ->0xFFEF5350 }
internal fun gdacsIcon(t: GdacsType): EventIcon = when (t) { GdacsType.Volcano ->EventIcon.Volcano; GdacsType.Flood ->EventIcon.Flood; GdacsType.Cyclone ->EventIcon.Cyclone }

/** Card title: the proper name (a volcano, a cyclone), otherwise the country, otherwise the type. */
internal fun gdacsTitle(e: GdacsEvent): String = e.name.ifBlank { e.country.ifBlank { uiText(gdacsTypeName(e.type)) } }
internal fun gdacsCountry(e: GdacsEvent): String? = e.country.takeIf { it.isNotBlank() && it!=gdacsTitle(e) }
/** Time since the start; a flood of GDACS can start in the future, then it is a forecast. */
internal fun gdacsWhen(e: GdacsEvent,now: Instant): String = if (e.from.isAfter(now)) uiText(R.string.events_gdacs_forecast) else eventAgo(e.from,now)
/** "Tropicky cyklon - 500 km S - pred 3 h": type (unless it is the title), distance, country (unless it is the title), time. */
internal fun gdacsSubtitle(e: GdacsEvent,now: Instant,direction: (Double)->String=::cardinal): String = listOfNotNull(
    uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e) },
    uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+direction(e.bearing),
    gdacsCountry(e),
    gdacsWhen(e,now),
).joinToString(" \u00B7 ")

/** Cells of the detail: type, country, position, severity when GDACS gives one / distance, from, to. The severity text comes from GDACS in English. */
internal fun gdacsCells(e: GdacsEvent,time: (Instant)->String,direction: (Double)->String=::cardinal): Pair<List<EventCell>,List<EventCell>> {
    val left=listOfNotNull(
        EventCell(gdacsIcon(e.type),uiText(R.string.events_detail_type),uiText(gdacsTypeName(e.type))),
        EventCell(EventIcon.Region,uiText(R.string.events_detail_country),e.country.ifBlank { "\u2013" }),
        EventCell(EventIcon.Position,uiText(R.string.events_detail_position),positionText(e.latitude,e.longitude,direction)),
        e.severity?.let { EventCell(EventIcon.Level,uiText(R.string.events_detail_severity),it) },
    )
    val right=listOf(
        EventCell(EventIcon.Distance,uiText(R.string.events_detail_distance),uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+direction(e.bearing)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_from),time(e.from)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_to),time(e.to)),
    )
    return left to right
}
'''
write(UI+'Gdacs.kt',read(UI+'Gdacs.kt').rstrip('\n')+'\n'+KT); print('appended',UI+'Gdacs.kt')
strings(RES+'values/strings_events.xml',r'''    <string name="events_gdacs_volcano">Sopka</string>
    <string name="events_gdacs_flood">Povodeň</string>
    <string name="events_gdacs_cyclone">Tropický cyklón</string>
    <string name="events_gdacs_level_green">Zelená</string>
    <string name="events_gdacs_level_orange">Oranžová</string>
    <string name="events_gdacs_level_red">Červená</string>
    <string name="events_gdacs_forecast">predpoveď</string>
    <string name="events_detail_type">Typ</string>
    <string name="events_detail_country">Krajina</string>
    <string name="events_detail_from">Od</string>
    <string name="events_detail_to">Do</string>
    <string name="events_detail_severity">Sila</string>
''')
strings(RES+'values-en/strings_events.xml',r'''    <string name="events_gdacs_volcano">Volcano</string>
    <string name="events_gdacs_flood">Flood</string>
    <string name="events_gdacs_cyclone">Tropical cyclone</string>
    <string name="events_gdacs_level_green">Green</string>
    <string name="events_gdacs_level_orange">Orange</string>
    <string name="events_gdacs_level_red">Red</string>
    <string name="events_gdacs_forecast">forecast</string>
    <string name="events_detail_type">Type</string>
    <string name="events_detail_country">Country</string>
    <string name="events_detail_from">From</string>
    <string name="events_detail_to">To</string>
    <string name="events_detail_severity">Severity</string>
''')
TEST='app/src/test/java/sk/perun/weather/ui/GdacsTextTest.kt'
assert not os.path.exists(TEST)
write(TEST,r'''package sk.perun.weather.ui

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
        assertEquals(listOf("Typ","Krajina","Poloha","Sila"),left.map { it.label })
        assertEquals(listOf(EventIcon.Cyclone,EventIcon.Region,EventIcon.Position,EventIcon.Level),left.map { it.icon })
        assertEquals("Tropický cyklón",left[0].value); assertEquals("–",left[1].value)
        assertEquals("Intense Tropical Cyclone (maximum wind speed of 243 km/h)",left[3].value)
        assertEquals(listOf("Vzdialenosť","Od","Do"),right.map { it.label })
        assertEquals("500 km S",right[0].value)
        assertEquals("2026-12-11T11:00:00Z",right[1].value); assertEquals("2026-12-11T15:00:00Z",right[2].value)
        // Without a severity text there is no severity cell.
        assertEquals(listOf("Typ","Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood,country="Indonesia"),{ it.toString() },letters).first.map { it.label })
    }
}
''')
print('wrote',TEST)
