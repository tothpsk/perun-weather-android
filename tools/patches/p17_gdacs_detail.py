import os,sys
UI='app/src/main/java/sk/perun/weather/ui/'
RES='app/src/main/res/'
TESTS='app/src/test/java/sk/perun/weather/ui/'
PAGE='app/src/main/assets/map/events_map.html'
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
def some(path,old,new):
    s=load(path)
    if old not in s: errors.append('%s: not found: %s'%(path,old[:90])); return
    files[path]=s.replace(old,new)
def before(path,anchor,add): edit(path,anchor,add+anchor)
def after(path,anchor,add): edit(path,anchor,anchor+add)

G=UI+'Gdacs.kt'
# 1. The second line of a card: no type word.
edit(G,'/** "Tropicky cyklon - 500 km S - pred 3 h": type (unless it is the title), distance, country (unless it is the title), time. */',
    '/** "500 km S - Filipiny - pred 3 h": distance, place (unless it is the title), time; the type is the icon of the card. */')
edit(G,'    uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e,place) },\n    uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())','    uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())')

# 2. The slow detail of GDACS: VEI of a volcano, deaths and displaced of a flood (Sendai records), exposed population
#    (wind of 119 km/h and more, buffer74) and the track of a cyclone.
after(G,'internal const val GdacsIssuer="GDACS \\u2013 Global Disaster Alert and Coordination System"\n',r"""
private const val GdacsApi="https://www.gdacs.org/gdacsapi/api/"
/** What the detail of an event adds; null where GDACS says nothing. track: segments of the path of a cyclone, latitude to longitude. */
internal data class GdacsDetail(val vei: Int?=null,val deaths: Long?=null,val displaced: Long?=null,val exposed: Long?=null,
    val track: List<List<Pair<Double,Double>>> = emptyList())
internal class GdacsDetailAnswer(val detail: GdacsDetail,val buffer74: String?)
/** geteventdata: additionalinfos.vei; the Sendai records added up by their name; the URL of the population in the 119 km/h buffer. */
internal fun parseGdacsDetail(json: String): GdacsDetailAnswer {
    val p=JSONObject(json).optJSONObject("properties") ?: JSONObject()
    val vei=p.optJSONObject("additionalinfos")?.gdacsText("vei")?.toDoubleOrNull()?.roundToInt()?.takeIf { it in 0..8 }
    var deaths=0L; var displaced=0L; var hasDeaths=false; var hasDisplaced=false
    val s=p.optJSONArray("sendai")
    if (s!=null) for (i in 0 until s.length()) {
        val o=s.optJSONObject(i) ?: continue
        val name=o.gdacsText("sendainame").lowercase()
        val v=o.gdacsText("sendaivalue").toDoubleOrNull()?.toLong()?.takeIf { it>=0 } ?: continue
        if (listOf("dead","death","killed","fatal").any { it in name }) { deaths+=v; hasDeaths=true }
        else if ("displac" in name) { displaced+=v; hasDisplaced=true }
    }
    var buffer: String?=null
    val imp=p.optJSONArray("impacts")
    if (imp!=null) for (i in 0 until imp.length()) {
        val u=imp.optJSONObject(i)?.optJSONObject("resource")?.gdacsText("buffer74")
        if (!u.isNullOrEmpty()) { buffer=u; break }
    }
    return GdacsDetailAnswer(GdacsDetail(vei,deaths.takeIf { hasDeaths },displaced.takeIf { hasDisplaced }),buffer)
}
/** getimpact: the first SUMPOP scalar, the people inside the buffer. */
internal fun parseGdacsPopulation(json: String): Long? {
    val ds=JSONObject(json).optJSONArray("datums") ?: return null
    for (i in 0 until ds.length()) {
        val d=ds.optJSONObject(i)?.optJSONArray("datum") ?: continue
        for (j in 0 until d.length()) {
            val sc=d.optJSONObject(j)?.optJSONObject("scalars")?.optJSONArray("scalar") ?: continue
            for (k in 0 until sc.length()) {
                val o=sc.optJSONObject(k) ?: continue
                if (o.gdacsText("name").startsWith("SUMPOP")) o.gdacsText("value").toDoubleOrNull()?.let { return it.toLong() }
            }
        }
    }
    return null
}
/** getgeometry of a cyclone: the LineString features of the classes Line_Line_N, each a segment of the track. */
internal fun parseGdacsTrack(json: String): List<List<Pair<Double,Double>>> {
    val fs=JSONObject(json).optJSONArray("features") ?: return emptyList()
    return (0 until fs.length()).mapNotNull { i ->
        val f=fs.optJSONObject(i) ?: return@mapNotNull null
        if (!(f.optJSONObject("properties")?.gdacsText("Class") ?: "").startsWith("Line_Line")) return@mapNotNull null
        val c=f.optJSONObject("geometry")?.takeIf { it.gdacsText("type")=="LineString" }?.optJSONArray("coordinates") ?: return@mapNotNull null
        (0 until c.length()).mapNotNull { j -> c.optJSONArray(j)?.let { q ->
            val lon=q.optDouble(0); val lat=q.optDouble(1)
            if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
        } }.takeIf { it.size>=2 }
    }
}
/** The detail of an event, once per episode while the app runs; network, so on a background thread. null when it fails (asked again later). */
internal object GdacsDetails {
    private val memory=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    fun load(e: GdacsEvent): GdacsDetail? {
        val key=e.id+":"+e.episode
        memory[key]?.let { return it }
        val num=e.id.substringAfter(':')
        val answer=runCatching { parseGdacsDetail(String(fetchBytes(GdacsApi+"events/geteventdata?eventtype="+e.type.code+"&eventid="+num),Charsets.UTF_8)) }.getOrNull() ?: return null
        var d=answer.detail
        if (e.type==GdacsType.Cyclone) {
            answer.buffer74?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching { d=d.copy(exposed=parseGdacsPopulation(String(fetchBytes(u),Charsets.UTF_8))) } }
            runCatching { d=d.copy(track=parseGdacsTrack(String(fetchBytes(GdacsApi+"polygons/getgeometry?eventtype=TC&eventid="+num+"&episodeid="+e.episode),Charsets.UTF_8))) }
        }
        memory[key]=d
        return d
    }
}
/** A count with thin groups: 15632 -> "15 632". */
internal fun gdacsCount(n: Long): String = n.toString().reversed().chunked(3).joinToString("\u00A0").reversed()
/** The category of a cyclone from its maximum wind (Saffir-Simpson, km/h); TD and TB below the first category. */
internal fun gdacsCategory(e: GdacsEvent): String? =
    e.severityValue?.takeIf { e.type==GdacsType.Cyclone && e.severityUnit.equals("km/h",ignoreCase=true) }?.let { k -> when {
        k<63 ->uiText(R.string.events_tc_td); k<119 ->uiText(R.string.events_tc_ts)
        else ->uiText(R.string.events_tc_category,when { k<154 ->1; k<178 ->2; k<209 ->3; k<252 ->4; else ->5 })
    } }
/** The pill. List: a cyclone its category, a volcano its VEI, otherwise the level. Detail: a cyclone its category, the others their type. */
internal fun gdacsPill(e: GdacsEvent,detail: GdacsDetail?,list: Boolean): String = when (e.type) {
    GdacsType.Cyclone ->gdacsCategory(e) ?: uiText(if (list) gdacsLevelName(e.level) else gdacsTypeName(e.type))
    GdacsType.Volcano ->if (list) detail?.vei?.let { "VEI $it" } ?: uiText(gdacsLevelName(e.level)) else uiText(gdacsTypeName(e.type))
    GdacsType.Flood ->uiText(if (list) gdacsLevelName(e.level) else gdacsTypeName(e.type))
}
""")
edit(G,'internal fun gdacsCells(e: GdacsEvent,time: (Instant)->String,direction: (Double)->String=::cardinal,place: QuakePlace?=null): Pair',
    'internal fun gdacsCells(e: GdacsEvent,time: (Instant)->String,direction: (Double)->String=::cardinal,place: QuakePlace?=null,detail: GdacsDetail?=null): Pair')
edit(G,'        gdacsRegionCell(e,place),\n        gdacsSeverityCell(e),\n',r"""        gdacsRegionCell(e,place),
        detail?.vei?.takeIf { e.type==GdacsType.Volcano }?.let { EventCell(EventIcon.Explosivity,uiText(R.string.events_detail_vei),"VEI $it") },
        detail?.deaths?.takeIf { e.type==GdacsType.Flood }?.let { EventCell(EventIcon.Deaths,uiText(R.string.events_detail_deaths),gdacsCount(it)) },
        detail?.displaced?.takeIf { e.type==GdacsType.Flood }?.let { EventCell(EventIcon.Displaced,uiText(R.string.events_detail_displaced),gdacsCount(it)) },
        detail?.exposed?.takeIf { e.type==GdacsType.Cyclone }?.let { EventCell(EventIcon.Population,uiText(R.string.events_detail_exposed_population),gdacsCount(it)) },
        gdacsSeverityCell(e),
""")

# 3. Icons of the new cells: a burst (explosivity), a memorial cross (deaths), a person leaving (displaced), two people (population).
GL=UI+'PerunGlyphs.kt'
after(GL,'    Disaster(1f,{ listOf(L(DisasterGlyphD,fill=true)) }),\n',r"""    Burst(1f,{ listOf(L("M 12,2.9 L 12,6.6 M 12,17.4 L 12,21.1 M 2.9,12 L 6.6,12 M 17.4,12 L 21.1,12 M 5.6,5.6 L 8.2,8.2 M 15.8,15.8 L 18.4,18.4 M 18.4,5.6 L 15.8,8.2 M 8.2,15.8 L 5.6,18.4"),L("M 9.7,12 A 2.3,2.3 0 1,0 14.3,12 A 2.3,2.3 0 1,0 9.7,12 Z",fill=true)) }),
    Memorial(1f,{ listOf(L("M 12,3 L 12,21 M 6.8,8.4 L 17.2,8.4")) }),
    Leaving(1f,{ listOf(L("M 6.6,6.8 A 2.6,2.6 0 1,0 11.8,6.8 A 2.6,2.6 0 1,0 6.6,6.8 Z M 3.4,20 C 3.4,15.8 5.9,12.9 9.2,12.9 C 12.5,12.9 15,15.8 15,20"),L("M 15.2,11.4 L 21,11.4 M 18.4,8.8 L 21,11.4 L 18.4,14")) }),
    People(1f,{ listOf(L("M 5.9,8.3 A 2.6,2.6 0 1,0 11.1,8.3 A 2.6,2.6 0 1,0 5.9,8.3 Z M 2.9,19.6 C 2.9,15.9 5.3,13.6 8.5,13.6 C 11.7,13.6 14.1,15.9 14.1,19.6 M 13.6,6.4 A 2.4,2.4 0 1,0 18.4,6.4 A 2.4,2.4 0 1,0 13.6,6.4 Z M 16.6,11.4 C 19.3,11.6 21.1,13.6 21.1,16.9")) }),
""")
A=UI+'AlertEvents.kt'
edit(A,'internal enum class EventIcon { Position, Region, Time, Distance, Depth, Magnitude, Felt, Tsunami, Strikes, Fire, Volcano, Flood, Cyclone, Level }',
    'internal enum class EventIcon { Position, Region, Time, Distance, Depth, Magnitude, Felt, Tsunami, Strikes, Fire, Volcano, Flood, Cyclone, Level, Explosivity, Deaths, Displaced, Population }')
after(A,'    EventIcon.Volcano ->Glyph.Volcano; EventIcon.Flood ->Glyph.Flood; EventIcon.Cyclone ->Glyph.Cyclone; EventIcon.Level ->Glyph.Disaster\n',
    '    EventIcon.Explosivity ->Glyph.Burst; EventIcon.Deaths ->Glyph.Memorial; EventIcon.Displaced ->Glyph.Leaving; EventIcon.Population ->Glyph.People\n')

# 4. The list: the detail of the volcanoes in the radius (for their VEI) and of the opened disaster, in the background.
after(A,'    val resolver=remember { PlaceResolver() }\n','    val gdacsDetails=remember { mutableStateMapOf<String,GdacsDetail>() }\n')
before(A,'    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {\n',r"""    // The detail of GDACS is slow: the volcanoes of the radius (their VEI is the pill) and the opened disaster, one after another.
    LaunchedEffect(disasters,selected,outside) {
        val opened=listOfNotNull(selected?.let { disasters?.event(it) },(outside as? NearbyItem.Disaster)?.event)
        val wanted=(opened+disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano }).distinctBy { it.id }
        for (e in wanted) if (e.id !in gdacsDetails) withContext(Dispatchers.IO) { GdacsDetails.load(e) }?.let { gdacsDetails[e.id]=it }
    }
""")
edit(A,'val model=remember(quakes,storms,fires,disasters) {','val model=remember(quakes,storms,fires,disasters,gdacsDetails.toMap()) {')
edit(A,'disasters?.let { gdacsMapItems(it.all,it.nearby.map { e -> e.id }.toSet()) }','disasters?.let { gdacsMapItems(it.all,it.nearby.map { e -> e.id }.toSet(),gdacsDetails) }')
edit(A,'DisasterCard(item.event,d,place) {','DisasterCard(item.event,d,place,gdacsDetails[item.event.id]) {')
edit(A,'disasters,onClose={ open(null,null) },onZoom={ zoomTo(item) })','disasters,onClose={ open(null,null) },onZoom={ zoomTo(item) },gdacsDetail=gdacsDetails[item.id])',2)
edit(A,'fires: FireData?,disasters: GdacsData?,onClose: ()->Unit,onZoom: ()->Unit) {','fires: FireData?,disasters: GdacsData?,onClose: ()->Unit,onZoom: ()->Unit,gdacsDetail: GdacsDetail?=null) {')
edit(A,'DisasterDetail(item.event,it,place,onClose,onZoom)','DisasterDetail(item.event,it,place,gdacsDetail,onClose,onZoom)')
edit(A,'@Composable private fun DisasterCard(e: GdacsEvent,d: GdacsData,place: QuakePlace?,onClick: ()->Unit) {','@Composable private fun DisasterCard(e: GdacsEvent,d: GdacsData,place: QuakePlace?,detail: GdacsDetail?,onClick: ()->Unit) {')
edit(A,'gdacsTitle(e,place),gdacsSubtitle(e,d.fetched,place=place),uiText(gdacsLevelName(e.level)),onClick,pill=true)','gdacsTitle(e,place),gdacsSubtitle(e,d.fetched,place=place),gdacsPill(e,detail,list=true),onClick,pill=true)')
edit(A,'@Composable private fun DisasterDetail(e: GdacsEvent,d: GdacsData,place: QuakePlace?,onClose: ()->Unit,onZoom: ()->Unit) {','@Composable private fun DisasterDetail(e: GdacsEvent,d: GdacsData,place: QuakePlace?,detail: GdacsDetail?,onClose: ()->Unit,onZoom: ()->Unit) {')
edit(A,'gdacsTitle(e,place),uiText(gdacsTypeName(e.type)),gdacsDetailNote(e),','gdacsTitle(e,place),gdacsPill(e,detail,list=false),gdacsDetailNote(e),')
edit(A,'gdacsCells(e,{ DetailTime.format(it.atZone(d.zone)) },place=place),','gdacsCells(e,{ DetailTime.format(it.atZone(d.zone)) },place=place,detail=detail),')

# 5. The track of a cyclone on the map, under its marker, in the colour of the marker.
M=UI+'EventsMap.kt'
edit(M,'internal fun gdacsMapItems(all: List<GdacsEvent>,inside: Set<String>): List<JSONObject> =','internal fun gdacsMapItems(all: List<GdacsEvent>,inside: Set<String>,details: Map<String,GdacsDetail> = emptyMap()): List<JSONObject> =')
edit(M,'.put("g",glyphOn(argb)).put("d",gdacsGlyphD(e.type))\n','.put("g",glyphOn(argb)).put("d",gdacsGlyphD(e.type))\n            .also { o -> details[e.id]?.track?.takeIf { it.isNotEmpty() }?.let { t -> o.put("trk",JSONArray(t.map { s -> JSONArray(s.map { (la,lo) -> JSONArray().put(la).put(lo) }) })) } }\n')
edit(PAGE,"  S.data.forEach(q=>{\n    const m=q.k==='l'&&Bolt","  S.data.forEach(q=>{\n    // The track of a cyclone (segments from GDACS) goes under its marker, in the colour of the marker.\n    if(q.k==='g'&&Array.isArray(q.trk))q.trk.forEach(s=>{if(Array.isArray(s)&&s.length>1)S.dots.addLayer(L.polyline(s,{color:q.c,weight:2.5,opacity:q.in?.9:.6,interactive:false}))});\n    const m=q.k==='l'&&Bolt")

# 6. Texts.
SK=[('events_tc_category','Kat. %1$d'),('events_tc_ts','TB'),('events_tc_td','TD'),('events_detail_vei','Max. explozivita'),('events_detail_deaths','Obete'),('events_detail_displaced','Vys\u00eddlen\u00ed'),('events_detail_exposed_population','Zasiahnut\u00e9 obyvate\u013estvo')]
EN=[('events_tc_category','Cat. %1$d'),('events_tc_ts','TS'),('events_tc_td','TD'),('events_detail_vei','Max. explosivity'),('events_detail_deaths','Deaths'),('events_detail_displaced','Displaced'),('events_detail_exposed_population','Exposed population')]
for path,rows in ((RES+'values/strings_events.xml',SK),(RES+'values-en/strings_events.xml',EN)):
    s=load(path); i=s.rfind('</resources>')
    if i<0 or 'name="events_tc_category"' in s: errors.append(path+': cannot add the strings')
    else: files[path]=s[:i]+''.join('    <string name="%s">%s</string>\n'%r for r in rows)+s[i:]

# 7. Tests: the subtitles without the type word, the new parts.
X=TESTS+'GdacsTextTest.kt'
for t in ('"Tropick\u00fd cykl\u00f3n \u00b7 500','"Sopka \u00b7 500','"Povode\u0148 \u00b7 500'): some(X,t,'"500')
P=TESTS+'GdacsPlaceTest.kt'
for t in (r'"Tropick\u00fd cykl\u00f3n \u00b7 500',r'"Sopka \u00b7 500',r'"Povode\u0148 \u00b7 500'): some(P,t,'"500')
T=TESTS+'GdacsDetailTest.kt'
if os.path.exists(T): errors.append(T+' exists')
else: files[T]='package sk.perun.weather.ui\n\nimport org.junit.Assert.assertEquals\nimport org.junit.Assert.assertNull\nimport org.junit.Assert.assertTrue\nimport org.junit.Test\nimport org.json.JSONObject\nimport java.time.Instant\n\nclass GdacsDetailTest : ResourceStringsTestBase() {\n    private val now=Instant.parse("2026-12-11T14:00:00Z")\n    private val letters={ b: Double -> if (b<22.5 || b>=337.5) "S" else "V" }\n    private fun ev(type: GdacsType,kmh: Double?=null)=\n        GdacsEvent(type,type.code+":1",3,GdacsLevel.Orange,"X","Brazil",10.0,20.0,now.minusSeconds(3600),now,null,null,true,null,500.0,0.0,kmh,kmh?.let { "km/h" })\n\n    @Test fun theDetailIsRead() {\n        val json="{\\"properties\\":{\\"additionalinfos\\":{\\"vei\\":\\"6\\"},\\"sendai\\":[{\\"sendainame\\":\\"dead\\",\\"sendaivalue\\":\\"90\\"},{\\"sendainame\\":\\"deaths\\",\\"sendaivalue\\":\\"6\\"},{\\"sendainame\\":\\"displaced\\",\\"sendaivalue\\":\\"15632\\"},{\\"sendainame\\":\\"affected\\",\\"sendaivalue\\":\\"48\\"}],\\"impacts\\":[{\\"resource\\":{\\"buffer74\\":\\"https://www.gdacs.org/gdacsapi/api/export/getimpact?id=1\\"}}]}}"\n        val a=parseGdacsDetail(json)\n        assertEquals(6,a.detail.vei); assertEquals(96L,a.detail.deaths); assertEquals(15632L,a.detail.displaced)\n        assertEquals("https://www.gdacs.org/gdacsapi/api/export/getimpact?id=1",a.buffer74)\n        val none=parseGdacsDetail("{\\"properties\\":{\\"additionalinfos\\":{},\\"sendai\\":[{\\"sendainame\\":\\"affected\\",\\"sendaivalue\\":\\"1\\"}]}}").detail\n        assertNull(none.vei); assertNull(none.deaths); assertNull(none.displaced)\n    }\n\n    @Test fun populationAndTrack() {\n        assertEquals(1528757L,parseGdacsPopulation("{\\"datums\\":[{\\"datum\\":[{\\"scalars\\":{\\"scalar\\":[{\\"name\\":\\"SUMPOP50.0\\",\\"value\\":\\"1528757\\"}]}}]}]}"))\n        assertNull(parseGdacsPopulation("{}"))\n        val g="{\\"features\\":[{\\"geometry\\":{\\"type\\":\\"Point\\",\\"coordinates\\":[1,2]},\\"properties\\":{\\"Class\\":\\"Point_Centroid\\"}},{\\"geometry\\":{\\"type\\":\\"LineString\\",\\"coordinates\\":[[-166.0,-10.2],[-166.0,-10.9]]},\\"properties\\":{\\"Class\\":\\"Line_Line_0\\"}}]}"\n        assertEquals(listOf(listOf(-10.2 to -166.0,-10.9 to -166.0)),parseGdacsTrack(g))\n    }\n\n    @Test fun pillsAndCells() {\n        assertEquals("Kat. 1",gdacsPill(ev(GdacsType.Cyclone,148.1),null,true)); assertEquals("Kat. 4",gdacsPill(ev(GdacsType.Cyclone,211.1),null,false))\n        assertEquals("TB",gdacsPill(ev(GdacsType.Cyclone,90.0),null,true)); assertEquals("TD",gdacsPill(ev(GdacsType.Cyclone,50.0),null,true))\n        assertEquals("VEI 6",gdacsPill(ev(GdacsType.Volcano),GdacsDetail(vei=6),true)); assertEquals("Sopka",gdacsPill(ev(GdacsType.Volcano),GdacsDetail(vei=6),false))\n        assertEquals("Oran\\u017eov\\u00e1",gdacsPill(ev(GdacsType.Volcano),null,true)); assertEquals("Povode\\u0148",gdacsPill(ev(GdacsType.Flood),null,false))\n        val flood=gdacsCells(ev(GdacsType.Flood),{ it.toString() },letters,null,GdacsDetail(deaths=96,displaced=15632)).first\n        assertEquals(listOf("Poloha","Regi\\u00f3n","Obete","Vys\\u00eddlen\\u00ed"),flood.map { it.label }); assertEquals("15\\u00A0632",flood[3].value)\n        assertEquals(listOf("Poloha","Zasiahnut\\u00e9 krajiny","Zasiahnut\\u00e9 obyvate\\u013estvo"),gdacsCells(ev(GdacsType.Cyclone,148.0),{ it.toString() },letters,null,GdacsDetail(exposed=1528757)).first.map { it.label })\n        assertEquals(listOf("Poloha","Regi\\u00f3n","Max. explozivita"),gdacsCells(ev(GdacsType.Volcano),{ it.toString() },letters,null,GdacsDetail(vei=6)).first.map { it.label })\n        assertEquals("500 km S \\u00b7 Brazil \\u00b7 pred 1 h",gdacsSubtitle(ev(GdacsType.Cyclone,148.0),now,letters))\n    }\n\n    @Test fun theTrackGoesToTheMap() {\n        val e=ev(GdacsType.Cyclone,148.0)\n        val o=gdacsMapItems(listOf(e),setOf(e.id),mapOf(e.id to GdacsDetail(track=listOf(listOf(1.0 to 2.0,3.0 to 4.0))))).single()\n        assertEquals(1,o.getJSONArray("trk").length()); assertEquals(3.0,o.getJSONArray("trk").getJSONArray(0).getJSONArray(1).getDouble(0),0.0)\n        assertTrue(!gdacsMapItems(listOf(e),setOf(e.id)).single().has("trk"))\n    }\n}\n'
if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)

