import pathlib
def edit(path,pairs,strict=True):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        if n!=1:
            assert not strict,(path,n,old[:80])
            print('skipped',path,old[:50])
            continue
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
U='app/src/main/java/sk/perun/weather/ui/'
T='app/src/test/java/sk/perun/weather/ui/'
edit(U+'Gdacs.kt',[
(r'''    Volcano("VO"), Flood("FL"), Cyclone("TC");''',r'''    Volcano("VO"), Flood("FL"), Cyclone("TC"), Tsunami(TsunamiCode);'''),
(r'''    val severityValue: Double?=null,val severityUnit: String?=null,''',r'''    val severityValue: Double?=null,val severityUnit: String?=null,
    val tsunami: TsunamiInfo?=null,'''),
(r'''val cycloneCategory: Int=0,val track: Boolean=true) {''',r'''val cycloneCategory: Int=0,val track: Boolean=true,val tsunami: Boolean=true,val tsunamiLevel: Int=0) {'''),
(r'''GdacsType.Cyclone.takeIf { cyclone })''',r'''GdacsType.Cyclone.takeIf { cyclone },GdacsType.Tsunami.takeIf { tsunami })'''),
(r'''GdacsType.Cyclone ->e.level.ordinal>=cycloneLevel && (cycloneCategory==0 || gdacsCategoryNumber(e)>=cycloneCategory)''',r'''GdacsType.Cyclone ->e.level.ordinal>=cycloneLevel && (cycloneCategory==0 || gdacsCategoryNumber(e)>=cycloneCategory)
        GdacsType.Tsunami ->e.level.ordinal>=tsunamiLevel'''),
(r'''        const val TrackKey="gdacsCycloneTrack"''',r'''        const val TrackKey="gdacsCycloneTrack"
        const val TsunamiKey="gdacsTsunami"
        const val TsunamiLevelKey="gdacsTsunamiLevel"'''),
(r'''p.getBoolean(FloodCurrentKey,false),p.getInt(CycloneCategoryKey,0).coerceIn(0,5),p.getBoolean(TrackKey,true),''',r'''p.getBoolean(FloodCurrentKey,false),p.getInt(CycloneCategoryKey,0).coerceIn(0,5),p.getBoolean(TrackKey,true),
            p.getBoolean(TsunamiKey,true),p.getInt(TsunamiLevelKey,0).coerceIn(0,2),'''),
(r'''.putInt(CycloneCategoryKey,s.cycloneCategory).putBoolean(TrackKey,s.track).apply()''',r'''.putInt(CycloneCategoryKey,s.cycloneCategory).putBoolean(TrackKey,s.track).putBoolean(TsunamiKey,s.tsunami).putInt(TsunamiLevelKey,s.tsunamiLevel).apply()'''),
(r'''    val types=GdacsType.values().filter { it in s.types }''',r'''    val types=GdacsType.values().filter { it in s.types && it!=GdacsType.Tsunami }'''),
(r'''    return GdacsData(selectGdacs(events,s,now),s,now,zone,missing,answers.any { (it.second?.count ?: 0)>=GdacsPageSize })''',r'''    val tsunami=if (GdacsType.Tsunami in s.types) loadTsunami(l,s.radiusKm,now) else null
    val missingAll=missing+setOfNotNull(GdacsType.Tsunami.takeIf { it in s.types && tsunami==null })
    return GdacsData(selectGdacs(events+tsunami.orEmpty(),s,now),s,now,zone,missingAll,answers.any { (it.second?.count ?: 0)>=GdacsPageSize })'''),
(r'''GdacsType.Cyclone ->R.string.events_gdacs_cyclone }''',r'''GdacsType.Cyclone ->R.string.events_gdacs_cyclone; GdacsType.Tsunami ->R.string.alert_hazard_tsunami }'''),
(r'''GdacsType.Cyclone ->EventIcon.Cyclone }''',r'''GdacsType.Cyclone ->EventIcon.Cyclone; GdacsType.Tsunami ->EventIcon.Tsunami }'''),
(r'''    GdacsType.Volcano ->null''',r'''    GdacsType.Volcano ->null
    GdacsType.Tsunami ->e.tsunami?.description?.ifBlank { null }'''),
(r'''    GdacsType.Flood ->uiText(gdacsTypeName(e.type))''',r'''    GdacsType.Flood ->uiText(gdacsTypeName(e.type))
    GdacsType.Tsunami ->uiText(gdacsLevelName(e.level))'''),
(r'''internal fun gdacsRegionCell(e: GdacsEvent,place: QuakePlace?): EventCell {''',r'''internal fun gdacsRegionCell(e: GdacsEvent,place: QuakePlace?): EventCell {
    e.tsunami?.let { return EventCell(EventIcon.Region,uiText(R.string.events_detail_region),it.regions.ifBlank { "-" }) }'''),
])
edit(U+'EventsMap.kt',[
(r'''GdacsType.Cyclone ->CycloneGlyphD }''',r'''GdacsType.Cyclone ->CycloneGlyphD; GdacsType.Tsunami ->TsunamiGlyphD }'''),
(r'''.also { o -> areas[e.id]?.takeIf { it.isNotEmpty() }?.let { a ->''',r'''.also { o -> (areas[e.id] ?: e.tsunami?.rings)?.takeIf { it.isNotEmpty() }?.let { a ->'''),
(r'''    val type=uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e,place) }''',r'''    val type=e.tsunami?.event?.takeIf { it.isNotBlank() } ?: uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e,place) }'''),
])
edit(U+'AlertEvents.kt',[
(r'''id.startsWith("TC:") ->disasters?.event(id)''',r'''id.startsWith("TC:") || id.startsWith("TW:") ->disasters?.event(id)'''),
(r'''id.startsWith("TC:")) disasters?.let { g ->''',r'''id.startsWith("TC:") || id.startsWith("TW:")) disasters?.let { g ->'''),
(r'''val opened=listOfNotNull(selected?.let { disasters?.event(it) },(outside as? NearbyItem.Disaster)?.event)''',r'''val opened=listOfNotNull(selected?.let { disasters?.event(it) },(outside as? NearbyItem.Disaster)?.event).filter { it.type!=GdacsType.Tsunami }'''),
(r'''EventCard({ GlyphIcon(gdacsIcon(e.type).glyph,color,24.dp) },color,gdacsTitle(e,place)''',r'''EventCard({ if (e.type==GdacsType.Tsunami) AlertGlyph(AlertHazard.Tsunami,color,24.dp) else GlyphIcon(gdacsIcon(e.type).glyph,color,24.dp) },color,gdacsTitle(e,place)'''),
(r'''kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsDetails.reload(e) }''',r'''if (e.type!=GdacsType.Tsunami) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsDetails.reload(e) }'''),
(r'''EventDetail(e.id,c,{ GlyphIcon(gdacsIcon(e.type).glyph,c,22.dp) },gdacsTitle(e,place)''',r'''EventDetail(e.id,c,{ if (e.type==GdacsType.Tsunami) AlertGlyph(AlertHazard.Tsunami,c,22.dp) else GlyphIcon(gdacsIcon(e.type).glyph,c,22.dp) },gdacsTitle(e,place)'''),
(r'''e.url?.let { GdacsSource+''',r'''(e.tsunami?.web ?: e.url)?.let { (if (e.tsunami!=null) tsunamiLinkLabel(it) else GdacsSource)+'''),
(r'''        GdacsIssuer,GdacsSite,listOf(GdacsSource),e.modified?.let {''',r'''        if (e.tsunami!=null) e.tsunami.issuer.ifBlank { LibreWxrSource } else GdacsIssuer,if (e.tsunami!=null) e.tsunami.web?.let { tsunamiSite(it) } else GdacsSite,if (e.tsunami!=null) listOf(LibreWxrSource) else listOf(GdacsSource),e.modified?.let {'''),
(r'''LibreWxrSource.takeIf { storms!=null }''',r'''LibreWxrSource.takeIf { storms!=null || disasters?.all?.any { it.type==GdacsType.Tsunami }==true }'''),
])
edit(U+'NearbyNotify.kt',[
(r'''GdacsType.Cyclone in types)).all''',r'''GdacsType.Cyclone in types,tsunami=false)).all'''),
(r'''GdacsType.Cyclone ->Glyph.Cyclone }''',r'''GdacsType.Cyclone ->Glyph.Cyclone; GdacsType.Tsunami ->Glyph.Wave }'''),
])
edit(T+'GdacsTextTest.kt',[
(r'''listOf("Sopka","Povodeň","Tropický cyklón")''',r'''listOf("Sopka","Povodeň","Tropický cyklón","Cunami")'''),
])
edit(T+'GdacsMapTest.kt',[
(r'''assertEquals(3,d.getJSONArray("types").length())''',r'''assertEquals(4,d.getJSONArray("types").length())'''),
])
edit('CHANGELOG.md',[
(r'''and the help explains that cells need a radar.
''',r'''and the help explains that cells need a radar.
- Nearby events: tsunami warnings of LibreWXR are among the disasters (card, bubble, detail, the outline of the area on the map); the Cunami type of Settings > Nearby events follows with the notifications.
'''),
],strict=False)
pathlib.Path(U+'Tsunami.kt').write_text(r'''package sk.perun.weather.ui

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos

/**
 * Tsunami warnings of LibreWXR (the official CAP alerts of the WMO and the NWS) as events of the disasters of the Nearby
 * events tab. A warning is an area, not a point: its position is the centre of its largest outline, its distance the one
 * to that centre, and the outline is drawn on the map. event: the name of the warning ("Tsunami Warning"), regions: its
 * areas, issuer and web: from its CAP message, uri: the message itself.
 */
internal data class TsunamiInfo(
    val event: String,val regions: String,val rings: List<List<Pair<Double,Double>>>,
    val description: String="",val issuer: String="",val web: String?=null,val uri: String="",
)

/** The code of the type in the IDs ("TW:1a2b3c"); GDACS does not know it. */
internal const val TsunamiCode="TW"
/** The icon of the warnings (AlertHazard.Tsunami) for the page of the map. */
internal const val TsunamiGlyphD="M 4.7,17.47 c 0,-6.57 4.38,-10.95 9.49,-10.95 c 2.19,0 4.01,0.73 5.11,1.82 c -2.55,-0.73 -5.47,0.36 -5.47,3.28 c 0,2.19 2.19,3.28 5.47,3.28 M 4.7,17.47 l 14.6,0"
private const val TsunamiApi="https://api.librewxr.net/v2/alerts"
/** A warning is urgent: the answer is kept 5 minutes. */
private const val TsunamiCacheSeconds=300L
private const val TsunamiTextLimit=400
private const val TsunamiRings=12

/** The box of the radius around a place, "west,south,east,north"; the longitude is not wrapped over the antimeridian. */
internal fun tsunamiBox(latitude: Double,longitude: Double,radiusKm: Int): String {
    val dLat=radiusKm/111.2
    val south=(latitude-dLat).coerceAtLeast(-90.0); val north=(latitude+dLat).coerceAtMost(90.0)
    val dLon=if (abs(latitude)+dLat>=89.0) 180.0 else (dLat/cos(Math.toRadians(latitude))).coerceAtMost(180.0)
    val west=(longitude-dLon).coerceAtLeast(-180.0); val east=(longitude+dLon).coerceAtMost(180.0)
    return String.format(Locale.ROOT,"%.4f,%.4f,%.4f,%.4f",west,south,east,north)
}
internal fun tsunamiUrl(latitude: Double,longitude: Double,radiusKm: Int,language: String): String =
    TsunamiApi+"?bbox="+tsunamiBox(latitude,longitude,radiusKm)+"&lang="+language

private fun JSONObject.tsText(k: String): String = if (isNull(k)) "" else optString(k).trim()

/** GDACS has three levels: red and orange stay, yellow (an advisory) is orange, the rest (information) green. */
internal fun tsunamiLevel(l: AlertLevel): GdacsLevel = when (l) {
    AlertLevel.Red ->GdacsLevel.Red
    AlertLevel.Orange,AlertLevel.Yellow ->GdacsLevel.Orange
    else ->GdacsLevel.Green
}

/** The centre of an outline (latitude to longitude) by its area; the mean of the points for a flat one. */
internal fun ringCentroid(r: List<Pair<Double,Double>>): Pair<Double,Double> {
    var a=0.0; var cx=0.0; var cy=0.0
    for (i in r.indices) {
        val (y0,x0)=r[i]; val (y1,x1)=r[(i+1)%r.size]
        val f=x0*y1-x1*y0
        a+=f; cx+=(x0+x1)*f; cy+=(y0+y1)*f
    }
    if (abs(a)<1e-12) return r.map { it.first }.average() to r.map { it.second }.average()
    return cy/(3*a) to cx/(3*a)
}

/** The outlines of a Polygon or a MultiPolygon, the biggest first, at most [TsunamiRings], each simplified. */
private fun tsunamiRings(g: JSONObject?): List<List<Pair<Double,Double>>> {
    if (g==null) return emptyList()
    val c=g.optJSONArray("coordinates") ?: return emptyList()
    val polygons: List<JSONArray> = when (g.optString("type")) {
        "Polygon" -> listOf(c)
        "MultiPolygon" -> (0 until c.length()).mapNotNull { c.optJSONArray(it) }
        else -> return emptyList()
    }
    return polygons.mapNotNull { it.optJSONArray(0) }.map { r ->
        (0 until r.length()).mapNotNull { j -> r.optJSONArray(j)?.let { q ->
            val lon=q.optDouble(0); val lat=q.optDouble(1)
            if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
        } }
    }.filter { it.size>=4 }.sortedByDescending { it.size }.take(TsunamiRings).map { simplifyGdacsRing(it) }
}

/** One line of text: white space collapsed, at most [TsunamiTextLimit] characters. */
internal fun tsunamiText(s: String): String {
    var t=s.map { if (it.isWhitespace()) ' ' else it }.joinToString("").trim()
    while ("  " in t) t=t.replace("  "," ")
    return if (t.length<=TsunamiTextLimit) t else t.substring(0,TsunamiTextLimit).trimEnd()+"..."
}

/**
 * The tsunami warnings of a LibreWXR /v2/alerts answer (GeoJSON): only those named as a tsunami, with an outline and an end.
 * The level follows the CAP severity as for the other warnings; the position is the centre of the outline.
 */
internal fun parseTsunami(json: String,latitude: Double,longitude: Double,now: Instant): List<GdacsEvent> {
    val features=JSONObject(json).optJSONArray("features") ?: return emptyList()
    return (0 until features.length()).mapNotNull { i ->
        val f=features.optJSONObject(i) ?: return@mapNotNull null
        val p=f.optJSONObject("properties") ?: return@mapNotNull null
        val title=p.tsText("title")
        if (title.isEmpty() || alertHazard(title)!=AlertHazard.Tsunami) return@mapNotNull null
        val end=parseAlertTimestamp(p.tsText("expires")) ?: return@mapNotNull null
        val start=(parseAlertTimestamp(p.tsText("time")) ?: now).let { if (it.isAfter(end)) end else it }
        val rings=tsunamiRings(f.optJSONObject("geometry"))
        if (rings.isEmpty()) return@mapNotNull null
        val severity=p.tsText("severity").lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }
        val level=classifyLevel(null,severity,"",listOf(title)).first
        val centre=ringCentroid(rings.first())
        val uri=p.tsText("uri")
        val regionList=p.optJSONArray("regions")?.let { a -> (0 until a.length()).mapNotNull { k -> a.optString(k).trim().takeIf { it.isNotEmpty() } } }.orEmpty()
        val regions=regionList.joinToString("; ")
        val name=regionList.firstOrNull()?.substringBefore(';')?.trim().orEmpty()
        GdacsEvent(type=GdacsType.Tsunami,id=TsunamiCode+":"+Integer.toHexString(uri.ifEmpty { title+regions }.hashCode()),episode=0L,
            level=tsunamiLevel(level),name=name,country="",latitude=centre.first,longitude=centre.second,from=start,to=end,modified=null,
            severity=null,current=true,url=null,distanceKm=distanceKm(latitude,longitude,centre.first,centre.second),
            bearing=bearingDeg(latitude,longitude,centre.first,centre.second),
            tsunami=TsunamiInfo(title,regions,rings,tsunamiText(p.tsText("description")),"",null,uri))
    }
}

/** The warning with what its CAP message adds: the issuer, the page of the warning, the text in the language of the app, the time it was sent. */
internal fun tsunamiWithCap(e: GdacsEvent,message: CapMessage?): GdacsEvent {
    val t=e.tsunami ?: return e
    if (message==null) return e
    val info=message.infos.minByOrNull { textRank(it.language,appLocale().toLanguageTag()) } ?: return e
    val text=listOf(info.description,info.headline).firstOrNull { it.isNotBlank() }?.let { tsunamiText(it) } ?: t.description
    return e.copy(modified=message.sent,tsunami=t.copy(issuer=info.senderName.trim(),web=info.web.takeIf { it.startsWith("https://") },description=text))
}

/** The warnings in the radius, each with its CAP message (the same server and cache as the Warnings); null when the list does not load. Network, so on a background thread. */
internal fun loadTsunami(l: Location,radiusKm: Int,now: Instant): List<GdacsEvent>? = runCatching {
    val url=tsunamiUrl(l.latitude,l.longitude,radiusKm,appLocale().language.ifBlank { "en" })
    val bytes=NetCache.read(url,TsunamiCacheSeconds,honourInvalidation=true) ?: fetchBytes(url).also { NetCache.write(url,it) }
    val budget=CapBudget()
    inParallel(parseTsunami(String(bytes,Charsets.UTF_8),l.latitude,l.longitude,now)) { e ->
        val uri=e.tsunami?.uri.orEmpty()
        val cap=if (uri.startsWith("https://")) fetchCap(uri,budget) else CapFetch.Failed
        tsunamiWithCap(e,(cap as? CapFetch.Read)?.message)
    }
}.getOrNull()

/** "tsunami.gov" from a link: the label of the button to the page of the warning. */
internal fun tsunamiHost(url: String): String = url.substringAfter("://").substringBefore('/').removePrefix("www.")
internal fun tsunamiLinkLabel(url: String): String = tsunamiHost(url).ifBlank { LibreWxrSource }
/** The site of the issuer: the address of its warning page cut to the host. */
internal fun tsunamiSite(url: String): String = url.substringBefore("://")+"://"+url.substringAfter("://").substringBefore('/')+"/"
''',encoding='utf-8')
pathlib.Path(T+'TsunamiTest.kt').write_text(r'''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TsunamiTest {
    private val now=Instant.parse("2026-12-26T12:00:00Z")
    private fun feature(title: String)=
        """{"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[99.0,-2.0],[101.0,-2.0],[101.0,0.0],[99.0,0.0],[99.0,-2.0]]]},"properties":{"title":"TITLE","severity":"Extreme","time":1798200000,"expires":1798400000,"description":"Waves   of 1 m.   Move inland.","regions":["West Sumatra coast"],"uri":"https://example.org/cap/1.xml","language":"en"}}""".replace("TITLE",title)
    private fun collection(vararg titles: String): String = "{\"type\":\"FeatureCollection\",\"features\":["+titles.joinToString(",") { feature(it) }+"]}"

    @Test fun aTsunamiWarningBecomesAnEventOfTheDisasters() {
        val events=parseTsunami(collection("Tsunami Warning","Earthquake Warning"),-1.0,100.0,now)
        assertEquals(1,events.size)
        val e=events.single()
        assertEquals(GdacsType.Tsunami,e.type); assertEquals(GdacsLevel.Red,e.level); assertEquals("West Sumatra coast",e.name)
        assertTrue(e.id.startsWith("TW:")); assertTrue(e.distanceKm<5.0)
        assertEquals("Waves of 1 m. Move inland.",e.tsunami?.description); assertEquals("Tsunami Warning",e.tsunami?.event)
        assertEquals(Instant.ofEpochSecond(1798400000L),e.to)
    }

    @Test fun levelsFollowTheSeverity() {
        assertEquals(GdacsLevel.Red,tsunamiLevel(AlertLevel.Red)); assertEquals(GdacsLevel.Orange,tsunamiLevel(AlertLevel.Orange))
        assertEquals(GdacsLevel.Orange,tsunamiLevel(AlertLevel.Yellow)); assertEquals(GdacsLevel.Green,tsunamiLevel(AlertLevel.Neutral))
    }

    @Test fun theBoxOfTheRadiusAndTheCentreOfAnOutline() {
        assertEquals("99.0018,-0.9982,100.9982,0.9982",tsunamiBox(0.0,100.0,111))
        val c=ringCentroid(listOf(0.0 to 0.0,0.0 to 2.0,2.0 to 2.0,2.0 to 0.0,0.0 to 0.0))
        assertEquals(1.0,c.first,1e-9); assertEquals(1.0,c.second,1e-9)
    }

    @Test fun aLongTextIsShortened() {
        assertEquals(403,tsunamiText("a".repeat(500)).length)
        assertEquals("a b",tsunamiText("  a   b  "))
    }
}
''',encoding='utf-8')
print('p123 applied')
