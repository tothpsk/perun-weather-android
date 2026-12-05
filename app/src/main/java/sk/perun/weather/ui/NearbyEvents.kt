package sk.perun.weather.ui

import sk.perun.weather.R

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.CompletableFuture
import kotlin.math.*

/**
 * Events that have already happened near the location (Alerts screen, "Nearby events" tab). They are observations with
 * a time, not warnings with validity, so they stay out of UnifiedAlert. Earthquakes now; lightning, fire detections and
 * fire danger are later kinds of the same list.
 */
internal enum class NearbyKind { Earthquake }
internal data class NearbyEvent(
    val kind: NearbyKind, val id: String, val time: Instant, val latitude: Double, val longitude: Double,
    val distanceKm: Double, val bearing: Double, val title: String, val magnitude: Double?, val depthKm: Double?,
    val source: String, val updated: Instant?=null,
    // Detail only, when the source gives them: magnitude type ("ml", "mww"), USGS felt reports and tsunami flag, event page.
    val magType: String?=null, val felt: Int?=null, val tsunami: Boolean=false, val url: String?=null,
)
/**
 * Settings > Nearby events. The radius (key "radius_km", the earthquake radius of 1.6.0 builds, so an earlier choice
 * carries over) is the one area of all event types: earthquakes, lightning and later fires. 2000 km is the LibreWXR limit.
 */
internal data class NearbySettings(val radiusKm: Int=1000, val minMagnitude: Double=2.5, val days: Int=7) {
    companion object {
        val Radii=listOf(100,300,500,1000,2000); val Magnitudes=listOf(2.0,2.5,3.0,3.5,4.0,5.0); val Days=listOf(1,3,7)
        private const val Store="perun_events"
        fun prefs(c: Context): SharedPreferences = c.applicationContext.getSharedPreferences(Store,Context.MODE_PRIVATE)
        fun read(p: SharedPreferences)=NearbySettings(
            p.getInt("radius_km",1000).takeIf { it in Radii } ?: 1000,
            p.getFloat("min_magnitude",2.5f).toDouble().let { m -> Magnitudes.firstOrNull { abs(it-m)<.01 } } ?: 2.5,
            p.getInt("days",7).takeIf { it in Days } ?: 7,
        )
        fun write(p: SharedPreferences,s: NearbySettings) { p.edit().putInt("radius_km",s.radiusKm).putFloat("min_magnitude",s.minMagnitude.toFloat()).putInt("days",s.days).apply() }
    }
}

internal const val EmscSource="EMSC"
internal const val UsgsSource="USGS"
/** EMSC covers small European events well, USGS is thin there but global. */
internal fun inEurope(latitude: Double,longitude: Double)=latitude in 27.0..72.0 && longitude in -25.0..45.0
internal fun quakeSourceFor(latitude: Double,longitude: Double)=if (inEurope(latitude,longitude)) EmscSource else UsgsSource
internal fun emscEventUrl(unid: String)="https://www.seismicportal.eu/eventdetails.html?unid="+java.net.URLEncoder.encode(unid,"UTF-8")

// Distance: distanceKm in CurrentLocation.kt (haversine).
/** Initial bearing from the location to the event, degrees clockwise from north. */
internal fun bearingDeg(lat1: Double,lon1: Double,lat2: Double,lon2: Double): Double {
    val p1=Math.toRadians(lat1); val p2=Math.toRadians(lat2); val dl=Math.toRadians(lon2-lon1)
    val y=sin(dl)*cos(p2); val x=cos(p1)*sin(p2)-sin(p1)*cos(p2)*cos(dl)
    return (Math.toDegrees(atan2(y,x))+360)%360
}

private val QueryTime=DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss",Locale.ROOT).withZone(ZoneOffset.UTC)
/** Start of the period, whole hours, so the URL (and its cache entry) stays the same within an hour. */
internal fun quakeQueryStart(now: Instant,days: Int): Instant = now.minus(Duration.ofDays(days.toLong())).truncatedTo(ChronoUnit.HOURS)
internal fun quakeUrl(source: String,latitude: Double,longitude: Double,s: NearbySettings,now: Instant): String {
    val start=QueryTime.format(quakeQueryStart(now,s.days)); val mag=String.format(Locale.ROOT,"%.1f",s.minMagnitude)
    val lat=String.format(Locale.ROOT,"%.4f",latitude); val lon=String.format(Locale.ROOT,"%.4f",longitude)
    return if (source==EmscSource) "https://www.seismicportal.eu/fdsnws/event/1/query?format=json&lat=$lat&lon=$lon&maxradius="+String.format(Locale.ROOT,"%.3f",s.radiusKm/111.2)+"&minmag=$mag&starttime=$start&limit=200"
    else "https://earthquake.usgs.gov/fdsnws/event/1/query?format=geojson&latitude=$lat&longitude=$lon&maxradiuskm=${s.radiusKm}&minmagnitude=$mag&starttime=$start&orderby=time&limit=200"
}
/** The Europe list: the EMSC catalogue for the box of inEurope, with the minimum magnitude and the period of the settings. */
internal fun europeUrl(s: NearbySettings,now: Instant): String =
    "https://www.seismicportal.eu/fdsnws/event/1/query?format=json&minlat=27&maxlat=72&minlon=-25&maxlon=45&minmag="+String.format(Locale.ROOT,"%.1f",s.minMagnitude)+"&starttime="+QueryTime.format(quakeQueryStart(now,s.days))+"&orderby=time&limit=1000"
/** The World list and the world view of the map: USGS, M 4.5 and more, the last 7 days. */
internal const val WorldUrl="https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/4.5_week.geojson"
internal const val WorldMinMagnitude=4.5

private fun parseTime(s: String): Instant? = runCatching { Instant.parse(if (s.endsWith("Z") || s.contains('+')) s else s+"Z") }.getOrNull()
private fun JSONObject.num(k: String): Double? = if (isNull(k)) null else optDouble(k,Double.NaN).takeIf { it.isFinite() }
/** "CZECH REPUBLIC" → "Czech Republic": EMSC names Flynn regions in English capitals. */
internal fun regionName(s: String): String = s.trim().lowercase(Locale.ROOT).replace(Regex("\\p{L}+")) { m -> when (m.value) { "of","and","the" -> m.value; "rg" -> "Region"; else -> m.value.replaceFirstChar { it.titlecase(Locale.ROOT) } } }
/** "75 km SE of Iwaki, Japan" → "Iwaki, Japan": the distance shown is the one from the location. */
internal fun usgsPlace(s: String): String = s.trim().replace(Regex("^\\d+(\\.\\d+)?\\s*km\\s+[NSEW]{1,3}\\s+of\\s+"),"")

/** Earthquakes from an EMSC FDSN GeoJSON answer; quarry blasts and other non-earthquake types are left out. */
internal fun parseEmsc(json: String,latitude: Double,longitude: Double): List<NearbyEvent> {
    val features=JSONObject(json).optJSONArray("features") ?: return emptyList()
    return (0 until features.length()).mapNotNull { i ->
        val f=features.optJSONObject(i) ?: return@mapNotNull null; val p=f.optJSONObject("properties") ?: return@mapNotNull null
        if (p.optString("evtype") !in setOf("ke","se")) return@mapNotNull null
        val c=f.optJSONObject("geometry")?.optJSONArray("coordinates")
        val lat=p.num("lat") ?: c?.optDouble(1)?.takeIf { it.isFinite() } ?: return@mapNotNull null
        val lon=p.num("lon") ?: c?.optDouble(0)?.takeIf { it.isFinite() } ?: return@mapNotNull null
        val time=parseTime(p.optString("time")) ?: return@mapNotNull null
        val id=p.optString("unid").ifBlank { f.optString("id") }.ifBlank { return@mapNotNull null }
        val depth=p.num("depth") ?: c?.optDouble(2)?.takeIf { it.isFinite() }?.let { abs(it) }
        NearbyEvent(NearbyKind.Earthquake,id,time,lat,lon,distanceKm(latitude,longitude,lat,lon),bearingDeg(latitude,longitude,lat,lon),
            regionName(p.optString("flynn_region")),p.num("mag"),depth,EmscSource,parseTime(p.optString("lastupdate")),
            magType=p.optString("magtype").ifBlank { null },url=emscEventUrl(id))
    }
}
/** Earthquakes from a USGS FDSN GeoJSON answer; explosions, quarry blasts and the like are left out. */
internal fun parseUsgs(json: String,latitude: Double,longitude: Double): List<NearbyEvent> {
    val features=JSONObject(json).optJSONArray("features") ?: return emptyList()
    return (0 until features.length()).mapNotNull { i ->
        val f=features.optJSONObject(i) ?: return@mapNotNull null; val p=f.optJSONObject("properties") ?: return@mapNotNull null
        if (p.optString("type")!="earthquake") return@mapNotNull null
        val c=f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
        val lon=c.optDouble(0).takeIf { it.isFinite() } ?: return@mapNotNull null; val lat=c.optDouble(1).takeIf { it.isFinite() } ?: return@mapNotNull null
        if (p.isNull("time")) return@mapNotNull null
        val id=f.optString("id").ifBlank { return@mapNotNull null }
        NearbyEvent(NearbyKind.Earthquake,id,Instant.ofEpochMilli(p.getLong("time")),lat,lon,distanceKm(latitude,longitude,lat,lon),bearingDeg(latitude,longitude,lat,lon),
            usgsPlace(p.optString("place")),p.num("mag"),c.optDouble(2).takeIf { it.isFinite() },UsgsSource,if (p.isNull("updated")) null else Instant.ofEpochMilli(p.optLong("updated")),
            magType=p.optString("magType").ifBlank { null },felt=if (p.isNull("felt")) null else p.optInt("felt"),tsunami=p.optInt("tsunami")==1,
            url=p.optString("url").takeIf { it.startsWith("https://") })
    }
}
/**
 * One item per event ID (a later update of the same event, e.g. a new magnitude, replaces the earlier one), inside the
 * radius, at least the minimum magnitude, within the period; newest first.
 */
internal fun selectEvents(events: List<NearbyEvent>,s: NearbySettings,now: Instant): List<NearbyEvent> {
    val from=now.minus(Duration.ofDays(s.days.toLong()))
    val byId=LinkedHashMap<String,NearbyEvent>()
    events.forEach { e ->
        val key=e.kind.name+":"+e.id; val old=byId[key]
        if (old==null || (e.updated ?: Instant.MIN)>=(old.updated ?: Instant.MIN)) byId[key]=e
    }
    return byId.values.filter { it.distanceKm<=s.radiusKm && !it.time.isBefore(from) && !it.time.isAfter(now.plusSeconds(300)) && (it.magnitude ?: 0.0)>=s.minMagnitude-1e-9 }
        .sortedByDescending { it.time }
}

internal enum class QuakeScope { Radius, Europe, World }
/** The list of one scope chip: the radius of the settings, Europe (box, settings' magnitude and period) or the world feed as it comes. */
internal fun selectScope(events: List<NearbyEvent>,scope: QuakeScope,s: NearbySettings,now: Instant): List<NearbyEvent> = when (scope) {
    QuakeScope.Radius ->selectEvents(events,s,now)
    QuakeScope.Europe ->selectEvents(events.filter { inEurope(it.latitude,it.longitude) },s.copy(radiusKm=Int.MAX_VALUE),now)
    QuakeScope.World ->selectEvents(events,NearbySettings(Int.MAX_VALUE,WorldMinMagnitude,7),now)
}
/**
 * All loaded earthquakes once for the map: the first list wins for an ID, and a USGS event that is the same earthquake
 * as an EMSC one (within 90 s and 100 km) is left out, so a strong European earthquake is not drawn twice.
 */
internal fun mergeQuakes(lists: List<List<NearbyEvent>>): List<NearbyEvent> {
    val out=LinkedHashMap<String,NearbyEvent>()
    lists.flatten().forEach { e ->
        if (e.id in out) return@forEach
        if (out.values.any { o -> o.source!=e.source && abs(Duration.between(o.time,e.time).seconds)<=90 && distanceKm(o.latitude,o.longitude,e.latitude,e.longitude)<100 }) return@forEach
        out[e.id]=e
    }
    return out.values.toList()
}

/** europe and world are null when they could not be loaded; the radius list (events) fails the whole load. */
internal class NearbyData(val events: List<NearbyEvent>,val source: String,val settings: NearbySettings,val now: Instant,
    val europe: List<NearbyEvent>?=null,val world: List<NearbyEvent>?=null,val zone: ZoneId=ZoneId.systemDefault()) {
    val sources: List<String> get()=listOf(EmscSource,UsgsSource).filter { it==source || (it==EmscSource && europe!=null) || (it==UsgsSource && world!=null) }
    val mapEvents: List<NearbyEvent> by lazy { mergeQuakes(listOfNotNull(events,europe,world)) }
}
private const val QuakeCacheSeconds=600L
private fun cachedText(url: String): String = String(NetCache.read(url,QuakeCacheSeconds,honourInvalidation=true) ?: fetchBytes(url),Charsets.UTF_8)
/** Network on a background thread; a fresh copy (10 min) comes from the cache, pull-to-refresh skips it. Europe and world load alongside. */
internal fun loadNearby(l: Location,s: NearbySettings): NearbyData {
    val now=Instant.now(); val source=quakeSourceFor(l.latitude,l.longitude); val url=quakeUrl(source,l.latitude,l.longitude,s,now)
    val europe=CompletableFuture.supplyAsync { runCatching { selectScope(parseEmsc(cachedText(europeUrl(s,now)),l.latitude,l.longitude),QuakeScope.Europe,s,now) }.getOrNull() }
    val world=CompletableFuture.supplyAsync { runCatching { selectScope(parseUsgs(cachedText(WorldUrl),l.latitude,l.longitude),QuakeScope.World,s,now) }.getOrNull() }
    val body=cachedText(url)
    val raw=if (body.isBlank()) emptyList() else if (source==EmscSource) parseEmsc(body,l.latitude,l.longitude) else parseUsgs(body,l.latitude,l.longitude)
    val zone=runCatching { ZoneId.of(l.timezone) }.getOrNull() ?: ZoneId.systemDefault()
    return NearbyData(selectEvents(raw,s,now),source,s,now,europe.join(),world.join(),zone)
}

/** One decimal, as shown, so that the colour and the class match the number on the card. */
private fun shownMagnitude(m: Double?)=if (m==null) 0.0 else Math.round(m*10)/10.0
/** Magnitude colours of the map dots, the card icon and the number. */
internal fun magnitudeArgb(m: Double?): Long = shownMagnitude(m).let { when {
    it<2.0 ->0xFF9CCC65; it<3.0 ->0xFFD4E157; it<4.0 ->0xFFFFB74D; it<5.0 ->0xFFFF7043; it<6.0 ->0xFFE53935; else ->0xFFAD1457 } }
/** Earthquakes loaded but outside the chosen radius, on the map. */
internal const val QuakeOutsideArgb=0xFF9AA6B7
/** USGS magnitude classes, one line under the title of the detail. */
internal fun magnitudeClass(m: Double?): Int? = if (m==null) null else shownMagnitude(m).let { when {
    it<3.0 ->R.string.events_class_minor; it<4.0 ->R.string.events_class_weak; it<5.0 ->R.string.events_class_light; it<6.0 ->R.string.events_class_moderate
    it<7.0 ->R.string.events_class_strong; it<8.0 ->R.string.events_class_major; else ->R.string.events_class_great } }

/** "pred 10 h" / "10 h ago". */
internal fun eventAgo(time: Instant,now: Instant): String {
    val m=Duration.between(time,now).toMinutes()
    return when {
        m<1 ->uiText(R.string.events_ago_now)
        m<60 ->uiText(R.string.events_ago_min,m)
        m<48*60 ->uiText(R.string.events_ago_hours,m/60)
        else ->uiText(R.string.events_ago_days,m/(24*60))
    }
}
/** The magnitude type as seismologists write it: ML, mb, Ms, Mw, Mww, Md; others with a capital M. */
internal fun magnitudeTypeLabel(t: String): String { val l=t.trim().lowercase(Locale.ROOT); return when {
    l.startsWith("ml") ->"ML"+l.removePrefix("ml"); l.startsWith("mb") ->l; else ->l.replaceFirstChar { it.titlecase(Locale.ROOT) } } }
/** Short name of the method: local (Richter), body-wave, surface-wave, moment magnitude, duration; null for others. */
internal fun magnitudeTypeName(t: String): Int? { val l=t.trim().lowercase(Locale.ROOT); return when {
    l.startsWith("ml") ->R.string.events_magtype_local; l.startsWith("mb") ->R.string.events_magtype_body; l.startsWith("ms") ->R.string.events_magtype_surface
    l.startsWith("mw") ->R.string.events_magtype_moment; l.startsWith("md") ->R.string.events_magtype_duration; else ->null } }
/** The Magnitude cell of the detail: "4,6 (mb, objemove vlny)", "4,6 (Mh)" for an unknown type, "4,6" without one. */
internal fun magnitudeDetail(m: Double?,type: String?): String {
    val t=type?.trim()?.takeIf { it.isNotEmpty() } ?: return magnitudeText(m)
    return magnitudeText(m)+" ("+listOfNotNull(magnitudeTypeLabel(t),magnitudeTypeName(t)?.let { uiText(it) }).joinToString(", ")+")"
}
internal fun magnitudeText(m: Double?): String = if (m==null) "?" else String.format(appLocale(),"%.1f",m)
/** "49,309° S, 14,835° V" with the compass letters of the app. */
internal fun positionText(lat: Double,lon: Double,letter: (Double)->String=::cardinal): String =
    String.format(appLocale(),"%.3f° %s, %.3f° %s",abs(lat),letter(if (lat>=0) 0.0 else 180.0),abs(lon),letter(if (lon>=0) 90.0 else 270.0))
