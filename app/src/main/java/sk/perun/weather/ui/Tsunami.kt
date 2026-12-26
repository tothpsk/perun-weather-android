package sk.perun.weather.ui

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
