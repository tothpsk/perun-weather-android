import os,sys
UI='app/src/main/java/sk/perun/weather/ui/'
RES='app/src/main/res/'
TESTS='app/src/test/java/sk/perun/weather/ui/'
files={}
errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,count=1):
    s=load(path); n=s.count(old)
    if n!=count: errors.append('%s: expected %d, found %d: %s'%(path,count,n,old[:90].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)
def after(path,anchor,add,count=1):
    edit(path,anchor,anchor+add,count)
def before(path,anchor,add,count=1):
    edit(path,anchor,add+anchor,count)

# Data: the wind speed of a cyclone as a number and its unit.
G=UI+'Gdacs.kt'
edit(G,'val url: String?,val distanceKm: Double,val bearing: Double,\n)','val url: String?,val distanceKm: Double,val bearing: Double,\n    val severityValue: Double?=null,val severityUnit: String?=null,\n)')
before(G,'        GdacsEvent(type,type.code+":"+eventId,p.optLong("episodeid",0L)','        val sev=p.optJSONObject("severitydata")\n')
edit(G,'            distanceKm(latitude,longitude,lat,lon),bearingDeg(latitude,longitude,lat,lon))','            distanceKm(latitude,longitude,lat,lon),bearingDeg(latitude,longitude,lat,lon),\n            severityValue=sev?.optDouble("severity",Double.NaN)?.takeIf { it.isFinite() && it>0.0 },severityUnit=sev?.gdacsText("severityunit")?.ifEmpty { null })')

# Texts with the place: a flood is named by its locality, a volcano keeps its name and gets the locality next to the country.
edit(G,'internal fun gdacsTitle(e: GdacsEvent): String = e.name.ifBlank { e.country.ifBlank { uiText(gdacsTypeName(e.type)) } }',
r"""/** The locality of a flood or a volcano from its position (Nominatim, as an earthquake); a cyclone is mostly over the sea and has its name. */
internal fun gdacsLocality(e: GdacsEvent,place: QuakePlace?): String? =
    if (e.type==GdacsType.Cyclone) null else place?.name?.takeIf { it.isNotBlank() }?.let { withoutCountry(it,place.country) }
/** Card title: a flood by its locality, a volcano and a cyclone by their name; then the other of the locality and the country, then the type. */
internal fun gdacsTitle(e: GdacsEvent,place: QuakePlace?=null): String {
    val locality=gdacsLocality(e,place)
    val type=uiText(gdacsTypeName(e.type))
    return if (e.type==GdacsType.Flood) locality ?: e.name.ifBlank { e.country.ifBlank { type } } else e.name.ifBlank { locality ?: e.country.ifBlank { type } }
}""")
edit(G,'internal fun gdacsCountry(e: GdacsEvent): String? = e.country.takeIf { it.isNotBlank() && it!=gdacsTitle(e) }',
r"""/** The country in the language of the app when the place is known, otherwise the one of GDACS (English); null when it is the title. */
internal fun gdacsCountry(e: GdacsEvent,place: QuakePlace?=null): String? =
    ((if (e.type==GdacsType.Cyclone) null else place?.country?.takeIf { it.isNotBlank() }) ?: e.country).takeIf { it.isNotBlank() && it!=gdacsTitle(e,place) }
/** What follows the distance on a card: the locality of a volcano (the title is its name) and the country. */
internal fun gdacsPlaceLine(e: GdacsEvent,place: QuakePlace?): String? =
    listOfNotNull(gdacsLocality(e,place)?.takeIf { e.type==GdacsType.Volcano && it!=gdacsTitle(e,place) },gdacsCountry(e,place)).joinToString(", ").ifBlank { null }
/** The note of a flood: GDACS gives one point for an area. */
internal fun gdacsDetailNote(e: GdacsEvent): String? = if (e.type==GdacsType.Flood) uiText(R.string.events_gdacs_flood_note) else null
/** Locality and region of a flood or a volcano; none for a cyclone or while the place is unknown. */
internal fun gdacsLocalityCell(e: GdacsEvent,place: QuakePlace?): EventCell? {
    if (e.type==GdacsType.Cyclone) return null
    val text=listOfNotNull(gdacsLocality(e,place),place?.region?.takeIf { it.isNotBlank() }).distinct().joinToString(", ")
    return if (text.isEmpty()) null else EventCell(EventIcon.Region,uiText(R.string.events_detail_locality),text)
}
/** The wind speed of a cyclone from the number and the unit of GDACS, in the language of the app; the English text of GDACS for the rest. */
internal fun gdacsSeverityCell(e: GdacsEvent): EventCell? {
    val wind=e.severityValue?.takeIf { e.type==GdacsType.Cyclone && e.severityUnit.equals("km/h",ignoreCase=true) }
    return if (wind!=null) EventCell(EventIcon.Level,uiText(R.string.events_detail_wind),wind.roundToInt().toString()+" km/h")
    else e.severity?.let { EventCell(EventIcon.Level,uiText(R.string.events_detail_severity),it) }
}""")
edit(G,'internal fun gdacsSubtitle(e: GdacsEvent,now: Instant,direction: (Double)->String=::cardinal): String = listOfNotNull(\n    uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e) },',
        'internal fun gdacsSubtitle(e: GdacsEvent,now: Instant,direction: (Double)->String=::cardinal,place: QuakePlace?=null): String = listOfNotNull(\n    uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e,place) },')
edit(G,'    gdacsCountry(e),\n    gdacsWhen(e,now),','    gdacsPlaceLine(e,place),\n    gdacsWhen(e,now),')
edit(G,'internal fun gdacsCells(e: GdacsEvent,time: (Instant)->String,direction: (Double)->String=::cardinal): Pair<List<EventCell>,List<EventCell>> {','internal fun gdacsCells(e: GdacsEvent,time: (Instant)->String,direction: (Double)->String=::cardinal,place: QuakePlace?=null): Pair<List<EventCell>,List<EventCell>> {')
edit(G,'EventCell(EventIcon.Region,uiText(R.string.events_detail_country),e.country.ifBlank { "\\u2013" }),',
        'EventCell(EventIcon.Region,uiText(R.string.events_detail_country),((if (e.type==GdacsType.Cyclone) null else place?.country?.takeIf { it.isNotBlank() }) ?: e.country).ifBlank { "\\u2013" }),\n        gdacsLocalityCell(e,place),')
edit(G,'        e.severity?.let { EventCell(EventIcon.Level,uiText(R.string.events_detail_severity),it) },','        gdacsSeverityCell(e),')

# The popup on the map.
M=UI+'EventsMap.kt'
edit(M,'internal fun gdacsPopupJson(e: GdacsEvent,time: String,tick: Int): String =','internal fun gdacsPopupJson(e: GdacsEvent,time: String,tick: Int,place: QuakePlace?=null): String =')
edit(M,'.put("title",gdacsTitle(e)).put("country",popupCountry(gdacsTitle(e),gdacsCountry(e)))','.put("title",gdacsTitle(e,place)).put("country",popupCountry(gdacsTitle(e,place),gdacsPlaceLine(e,place)))')
edit(M,'uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e) },time)','uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e,place) },time)')

# The list: the place of a flood or a volcano is looked up like that of an earthquake; a cyclone has its name.
A=UI+'AlertEvents.kt'
before(A,'private fun NearbyItem.target(): MapTarget = when (this) {\n','/** A cyclone is mostly over the sea and has its name, so it needs no place; the other items look theirs up. */\nprivate fun NearbyItem.needsPlace()=(this as? NearbyItem.Disaster)?.event?.type!=GdacsType.Cyclone\n')
edit(A,'if (item !is NearbyItem.Disaster) resolver.want(','if (item.needsPlace()) resolver.want(',3)
edit(A,'if (item !is NearbyItem.Disaster) resolver.seen(','if (item.needsPlace()) resolver.seen(')
edit(A,'        is NearbyItem.Disaster ->gdacsTitle(item.event)\n','        is NearbyItem.Disaster ->gdacsTitle(item.event,resolver.place(item.placePoint()))\n')
edit(A,'DisasterCard(item.event,d) {','DisasterCard(item.event,d,place) {')
edit(A,'DisasterDetail(item.event,it,onClose,onZoom)','DisasterDetail(item.event,it,place,onClose,onZoom)')
edit(A,'gdacsPopupJson(e,DetailTime.format(e.from.atZone(g.zone)),tapTick)','gdacsPopupJson(e,DetailTime.format(e.from.atZone(g.zone)),tapTick,resolver.place(e.latitude to e.longitude))')
edit(A,'@Composable private fun DisasterCard(e: GdacsEvent,d: GdacsData,onClick: ()->Unit) {','@Composable private fun DisasterCard(e: GdacsEvent,d: GdacsData,place: QuakePlace?,onClick: ()->Unit) {')
edit(A,'gdacsTitle(e),gdacsSubtitle(e,d.fetched),uiText(gdacsLevelName(e.level)),onClick,pill=true)','gdacsTitle(e,place),gdacsSubtitle(e,d.fetched,place=place),uiText(gdacsLevelName(e.level)),onClick,pill=true)')
edit(A,'@Composable private fun DisasterDetail(e: GdacsEvent,d: GdacsData,onClose: ()->Unit,onZoom: ()->Unit) {','@Composable private fun DisasterDetail(e: GdacsEvent,d: GdacsData,place: QuakePlace?,onClose: ()->Unit,onZoom: ()->Unit) {')
edit(A,'gdacsTitle(e),uiText(gdacsLevelName(e.level)),null,\n        gdacsCells(e,{ DetailTime.format(it.atZone(d.zone)) }),','gdacsTitle(e,place),uiText(gdacsLevelName(e.level)),gdacsDetailNote(e),\n        gdacsCells(e,{ DetailTime.format(it.atZone(d.zone)) },place=place),')

SK=[('events_detail_locality','Lokalita'),('events_detail_wind','Max. vietor'),('events_gdacs_flood_note','Poloha je pribli\u017en\u00e1: ide o okolie bodu, zaplaven\u00e9 \u00fazemie m\u00f4\u017ee by\u0165 v\u00e4\u010d\u0161ie.')]
EN=[('events_detail_locality','Locality'),('events_detail_wind','Max. wind'),('events_gdacs_flood_note','The position is approximate: it is the surroundings of a point, the flooded area may be larger.')]
def strings(path,rows):
    s=load(path); i=s.rfind('</resources>')
    if i<0: errors.append(path+': no resources end'); return
    if 'name="events_detail_locality"' in s or 'name="events_detail_wind"' in s: errors.append(path+': a new string exists'); return
    files[path]=s[:i]+''.join('    <string name="%s">%s</string>\n'%r for r in rows)+s[i:]
strings(RES+'values/strings_events.xml',SK)
strings(RES+'values-en/strings_events.xml',EN)

T=TESTS+'GdacsPlaceTest.kt'
if os.path.exists(T): errors.append(T+' exists')
else: files[T]=r"""package sk.perun.weather.ui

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
        assertEquals("BERTRAND-27",gdacsTitle(cyclone,legazpi)); assertNull(gdacsLocality(cyclone,legazpi)); assertNull(gdacsLocalityCell(cyclone,legazpi))
        assertEquals("Tropick\u00fd cykl\u00f3n \u00b7 500 km S \u00b7 pred 3 h",gdacsSubtitle(cyclone,now,letters,legazpi))
    }

    @Test fun theDetailGetsTheLocalityAndTheWind() {
        val (left,_)=gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters,legazpi)
        assertEquals(listOf("Typ","Krajina","Lokalita","Poloha"),left.map { it.label })
        assertEquals("Filip\u00edny",left[1].value); assertEquals("Legazpi, Bicol",left[2].value)
        // Not known yet: no locality row, the country of GDACS.
        assertEquals(listOf("Typ","Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters).first.map { it.label })
        val wind=gdacsCells(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h",severity="Intense Tropical Cyclone (maximum wind speed of 243 km/h)"),{ it.toString() },letters).first.last()
        assertEquals("Max. vietor",wind.label); assertEquals("243 km/h",wind.value)
        // Another unit: the text of GDACS as before.
        assertEquals("Sila",gdacsCells(ev(GdacsType.Cyclone,name="X",value=67.5,unit="m/s",severity="Storm"),{ it.toString() },letters).first.last().label)
        assertNull(gdacsSeverityCell(ev(GdacsType.Cyclone,name="X")))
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
"""
if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
