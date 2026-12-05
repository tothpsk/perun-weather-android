package sk.perun.weather.ui

import sk.perun.weather.R

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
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
)
internal data class NearbySettings(val radiusKm: Int=300, val minMagnitude: Double=2.5, val days: Int=7) {
    companion object {
        val Radii=listOf(100,300,500,1000); val Magnitudes=listOf(2.0,2.5,3.0,4.0); val Days=listOf(1,3,7)
        private const val Store="perun_events"
        fun prefs(c: Context): SharedPreferences = c.applicationContext.getSharedPreferences(Store,Context.MODE_PRIVATE)
        fun read(p: SharedPreferences)=NearbySettings(
            p.getInt("radius_km",300).takeIf { it in Radii } ?: 300,
            p.getFloat("min_magnitude",2.5f).toDouble().let { m -> Magnitudes.firstOrNull { abs(it-m)<.01 } } ?: 2.5,
            p.getInt("days",7).takeIf { it in Days } ?: 7,
        )
        fun write(p: SharedPreferences,s: NearbySettings) { p.edit().putInt("radius_km",s.radiusKm).putFloat("min_magnitude",s.minMagnitude.toFloat()).putInt("days",s.days).apply() }
    }
}

internal const val EmscSource="EMSC"
internal const val UsgsSource="USGS"
/** EMSC covers small European events well, USGS is thin there but global. */
internal fun quakeSourceFor(latitude: Double,longitude: Double)=if (latitude in 27.0..72.0 && longitude in -25.0..45.0) EmscSource else UsgsSource

private const val EarthKm=6371.0088
internal fun distanceKm(lat1: Double,lon1: Double,lat2: Double,lon2: Double): Double {
    val p1=Math.toRadians(lat1); val p2=Math.toRadians(lat2); val dp=p2-p1; val dl=Math.toRadians(lon2-lon1)
    val a=sin(dp/2).pow(2)+cos(p1)*cos(p2)*sin(dl/2).pow(2)
    return 2*EarthKm*asin(sqrt(a.coerceIn(0.0,1.0)))
}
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
            regionName(p.optString("flynn_region")),p.num("mag"),depth,EmscSource,parseTime(p.optString("lastupdate")))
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
            usgsPlace(p.optString("place")),p.num("mag"),c.optDouble(2).takeIf { it.isFinite() },UsgsSource,if (p.isNull("updated")) null else Instant.ofEpochMilli(p.optLong("updated")))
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

internal class NearbyData(val events: List<NearbyEvent>,val source: String,val settings: NearbySettings,val now: Instant)
private const val QuakeCacheSeconds=600L
/** Network on a background thread; a fresh copy (10 min) comes from the cache, pull-to-refresh skips it. */
internal fun loadNearby(l: Location,s: NearbySettings): NearbyData {
    val now=Instant.now(); val source=quakeSourceFor(l.latitude,l.longitude); val url=quakeUrl(source,l.latitude,l.longitude,s,now)
    val body=String(NetCache.read(url,QuakeCacheSeconds,honourInvalidation=true) ?: fetchBytes(url),Charsets.UTF_8)
    val raw=if (body.isBlank()) emptyList() else if (source==EmscSource) parseEmsc(body,l.latitude,l.longitude) else parseUsgs(body,l.latitude,l.longitude)
    return NearbyData(selectEvents(raw,s,now),source,s,now)
}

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
internal fun magnitudeText(m: Double?): String = if (m==null) "?" else String.format(appLocale(),"%.1f",m)
/** "Czech Republic · 112 km N · hĺbka 10 km · pred 10 h". */
internal fun eventLine(e: NearbyEvent,now: Instant): String = listOfNotNull(
    e.title.takeIf { it.isNotBlank() },
    uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+cardinal(e.bearing),
    e.depthKm?.let { uiText(R.string.events_depth,it.roundToInt()) },
    eventAgo(e.time,now),
).joinToString(" · ")
