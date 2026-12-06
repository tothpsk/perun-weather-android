package sk.perun.weather.ui

import sk.perun.weather.R

import android.content.SharedPreferences
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.*

/**
 * Fires of the Nearby events tab: active fire detections (hotspots) of GWIS / EFFIS (Copernicus EMS), the satellite
 * detections of NASA FIRMS (VIIRS, MODIS) and Sentinel-3 SLSTR, through the WFS layer all.hs.query. Detections close to
 * each other are grouped into fires like strikes into storms. Observations, not warnings, so outside UnifiedAlert.
 */
internal data class FireDetection(val id: String,val time: Instant,val latitude: Double,val longitude: Double,val frp: Double?,
    val confidence: String,val satellite: String)

/** Period (key fireDays, 1/3/7 days, default 3) and the low confidence filter (key fireHideLow, default on); the radius is the shared area. */
internal data class FireSettings(val radiusKm: Int=1000,val days: Int=3,val hideLow: Boolean=true) {
    companion object {
        val Days=listOf(1,3,7)
        const val DaysKey="fireDays"
        const val HideLowKey="fireHideLow"
        fun read(p: SharedPreferences)=FireSettings(
            NearbySettings.read(p).radiusKm,
            p.getInt(DaysKey,3).takeIf { it in Days } ?: 3,
            p.getBoolean(HideLowKey,true),
        )
        /** Only the fire keys: the radius is written by NearbySettings. */
        fun write(p: SharedPreferences,s: FireSettings) { p.edit().putInt(DaysKey,s.days).putBoolean(HideLowKey,s.hideLow).apply() }
    }
}

internal const val EffisSource="EFFIS/GWIS"
internal const val FirmsSource="NASA FIRMS"
internal const val EffisSite="https://forest-fire.emergency.copernicus.eu/"
internal const val FirmsSite="https://firms.modaps.eosdis.nasa.gov/"
/** The publisher of the detections and of the fire danger forecast. */
internal const val EffisIssuer="Copernicus EMS – EFFIS/GWIS"
private const val GwisBase="https://maps.effis.emergency.copernicus.eu/gwis"
/** Cap of one request, newest detections first (sortBy acq_at DESC); numberMatched tells when it was reached. */
internal const val FireLimit=5000
/** Flames drawn on the map at most; those in the radius come first. */
internal const val MaxFlames=2000
/** The tab refreshes fires every 30 minutes while it is on the screen; the cache keeps a response as long. */
internal const val FireRefreshMs=30*60_000L
internal const val FireCacheSeconds=30*60L

private val AcqTime=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss",Locale.ROOT)
/** Start of the period in whole hours, so the URL (and its cache entry) stays the same within an hour. */
internal fun fireQueryStart(now: Instant,days: Int): Instant = now.minus(Duration.ofDays(days.toLong())).truncatedTo(ChronoUnit.HOURS)
internal fun fireQueryStartHours(now: Instant,hours: Long): Instant = now.minus(Duration.ofHours(hours)).truncatedTo(ChronoUnit.HOURS)

/** The box around the circle of [radiusKm]: latitude ± r/111.2, longitude ± r/(111.2·cos lat), clamped to the world. */
internal fun fireBox(latitude: Double,longitude: Double,radiusKm: Int): DoubleArray {
    val dLat=radiusKm/111.2
    val c=cos(Math.toRadians(latitude)).coerceAtLeast(0.01)
    val dLon=(radiusKm/(111.2*c)).coerceAtMost(180.0)
    return doubleArrayOf((latitude-dLat).coerceAtLeast(-90.0),(longitude-dLon).coerceAtLeast(-180.0),(latitude+dLat).coerceAtMost(90.0),(longitude+dLon).coerceAtMost(180.0))
}

/**
 * The FES 2.0 filter of the request: the box (EPSG:4326, latitude first), detections since [start] (acq_at is UTC,
 * "yyyy-MM-dd HH:mm:ss"), and without low confidence when [hideLow].
 */
internal fun fireFilter(box: DoubleArray,start: Instant,hideLow: Boolean): String {
    fun n(x: Double)=String.format(Locale.ROOT,"%.4f",x)
    val low=if (hideLow) "<fes:PropertyIsNotEqualTo><fes:ValueReference>confidence</fes:ValueReference><fes:Literal>Low</fes:Literal></fes:PropertyIsNotEqualTo>" else ""
    return "<fes:Filter xmlns:fes=\"http://www.opengis.net/fes/2.0\" xmlns:gml=\"http://www.opengis.net/gml/3.2\"><fes:And>"+
        "<fes:BBOX><fes:ValueReference>msGeometry</fes:ValueReference><gml:Envelope srsName=\"urn:ogc:def:crs:EPSG::4326\">"+
        "<gml:lowerCorner>${n(box[0])} ${n(box[1])}</gml:lowerCorner><gml:upperCorner>${n(box[2])} ${n(box[3])}</gml:upperCorner></gml:Envelope></fes:BBOX>"+
        "<fes:PropertyIsGreaterThanOrEqualTo><fes:ValueReference>acq_at</fes:ValueReference><fes:Literal>"+AcqTime.format(start.atOffset(ZoneOffset.UTC))+
        "</fes:Literal></fes:PropertyIsGreaterThanOrEqualTo>"+low+"</fes:And></fes:Filter>"
}

/** GetFeature of GWIS: GeoJSON, only the fields the app uses (propertyName keeps the answer about 3 times smaller), newest first. */
internal fun fireUrl(latitude: Double,longitude: Double,radiusKm: Int,start: Instant,hideLow: Boolean,limit: Int=FireLimit): String =
    "$GwisBase?service=WFS&version=2.0.0&request=GetFeature&typeNames=ms:all.hs.query&count=$limit&outputFormat=geojson"+
        "&propertyName=id,acq_at,frp,confidence,satellite&sortBy=acq_at%20DESC&filter="+
        URLEncoder.encode(fireFilter(fireBox(latitude,longitude,radiusKm),start,hideLow),"UTF-8").replace("+","%20")

private fun parseAcq(s: String): Instant? = runCatching { LocalDateTime.parse(s.trim(),AcqTime).toInstant(ZoneOffset.UTC) }.getOrNull()

/** Detections of a GWIS GeoJSON answer and numberMatched (null when absent); points without an ID, time or position are left out. */
internal class FireAnswer(val detections: List<FireDetection>,val matched: Int?)
internal fun parseFires(json: String): FireAnswer {
    val o=JSONObject(json)
    val features=o.optJSONArray("features")
    val list=if (features==null) emptyList() else (0 until features.length()).mapNotNull { i ->
        val f=features.optJSONObject(i) ?: return@mapNotNull null
        val c=f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
        val lon=c.optDouble(0).takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        val lat=c.optDouble(1).takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val p=f.optJSONObject("properties") ?: return@mapNotNull null
        val id=p.optString("id").trim().ifEmpty { return@mapNotNull null }
        val time=parseAcq(p.optString("acq_at")) ?: return@mapNotNull null
        FireDetection("D:$id",time,lat,lon,p.optString("frp").trim().toDoubleOrNull()?.takeIf { it.isFinite() && it>=0 },
            p.optString("confidence").trim(),p.optString("satellite").trim())
    }
    return FireAnswer(list,if (o.has("numberMatched")) o.optInt("numberMatched",-1).takeIf { it>=0 } else null)
}

internal fun isModis(satellite: String)=satellite.contains("MODIS",ignoreCase=true)
internal fun isLowConfidence(d: FireDetection)=d.confidence.equals("Low",ignoreCase=true) || d.confidence.equals("l",ignoreCase=true)
/** The source pill of a detection: NASA FIRMS (VIIRS) / (MODIS), Sentinel-3 (SLSTR, Copernicus). */
internal fun fireSourceName(satellite: String): String = when {
    satellite.contains("VIIRS",ignoreCase=true) ->"$FirmsSource (VIIRS)"
    isModis(satellite) ->"$FirmsSource (MODIS)"
    satellite.contains("SENTINEL-3",ignoreCase=true) || satellite.startsWith("S3",ignoreCase=true) ->"Sentinel-3"
    else ->satellite
}

/** Detections closer than this belong to one fire: about 3 pixels of VIIRS (375 m) or SLSTR (1 km) apart; 5 km with MODIS (1 km pixels, coarser positions). */
internal const val FireLinkKm=3.0
internal const val FireLinkModisKm=5.0

/** Fires of the detections: single linkage (3 km, 5 km when one of the pair is MODIS); sorted like storms, groups by their oldest detection. */
internal fun clusterFires(detections: List<FireDetection>): List<List<FireDetection>> {
    val pts=detections.distinctBy { it.id }.sortedWith(compareBy<FireDetection>({ it.time },{ it.id }))
    val modis=BooleanArray(pts.size) { isModis(pts[it].satellite) }
    return singleLinkage(DoubleArray(pts.size) { pts[it].latitude },DoubleArray(pts.size) { pts[it].longitude },FireLinkModisKm) { i,j ->
        if (modis[i] || modis[j]) FireLinkModisKm else FireLinkKm
    }.map { g -> g.map { pts[it] } }
}

/** One fire: a cluster of detections. Distances from the location to the nearest detection; the centroid is the position. */
internal data class Fire(
    val id: String,val detections: List<FireDetection>,val latitude: Double,val longitude: Double,val first: Instant,val last: Instant,
    val nearestKm: Double,val nearestBearing: Double,val maxFrp: Double?,val sources: List<String>,
) { val count: Int get()=detections.size }

/** The fire of a cluster; its ID is the one of the oldest detection, so it stays while that one is loaded. */
internal fun buildFire(group: List<FireDetection>,latitude: Double,longitude: Double): Fire {
    var x=0.0; var y=0.0; var z=0.0
    group.forEach { d -> val p=xyz(d.latitude,d.longitude); x+=p[0]; y+=p[1]; z+=p[2] }
    val lat=Math.toDegrees(atan2(z,hypot(x,y))); val lon=Math.toDegrees(atan2(y,x))
    val nearest=group.minWith(compareBy<FireDetection>({ distanceKm(latitude,longitude,it.latitude,it.longitude) },{ it.id }))
    return Fire("F:"+group.first().id.removePrefix("D:"),group,lat,lon,group.minOf { it.time },group.maxOf { it.time },
        distanceKm(latitude,longitude,nearest.latitude,nearest.longitude),bearingDeg(latitude,longitude,nearest.latitude,nearest.longitude),
        group.mapNotNull { it.frp }.maxOrNull(),group.map { fireSourceName(it.satellite) }.filter { it.isNotBlank() }.distinct().sorted())
}
/** Fires of the detections, the most recent first (by the last detection). */
internal fun firesOf(detections: List<FireDetection>,latitude: Double,longitude: Double): List<Fire> =
    clusterFires(detections).map { buildFire(it,latitude,longitude) }.sortedWith(compareByDescending<Fire> { it.last }.thenBy { it.id })

/**
 * Age of a detection or of a fire (by its last detection): deep orange under 6 h, amber 6 to 24 h, grey older. Not the
 * red and yellow of lightning, and not the exact oranges of the magnitude scale (#FF7043, #FFB74D), so a flame and an
 * earthquake of M 4 never share a colour.
 */
internal enum class FireAge(val argb: Long) { Fresh(0xFFFF6D00), Recent(0xFFFFA000), Old(0xFF9AA6B7) }
internal fun fireAge(time: Instant,now: Instant): FireAge = Duration.between(time,now).toMinutes().let { m -> when {
    m<6*60 ->FireAge.Fresh; m<24*60 ->FireAge.Recent; else ->FireAge.Old } }
internal fun fireAgeLegend(): List<Pair<FireAge,Int>> = listOf(FireAge.Fresh to R.string.events_age_fire_fresh,FireAge.Recent to R.string.events_age_fire_recent,FireAge.Old to R.string.events_age_fire_old)

/**
 * One load of fires: all detections of the box (the map shows those outside the circle grey), those in the circle and
 * the period make the list. capped: the server had more than [FireLimit], so the oldest ones are missing.
 */
internal class FireData(val all: List<FireDetection>,val settings: FireSettings,val fetched: Instant,val latitude: Double,val longitude: Double,
    val zone: ZoneId=ZoneId.systemDefault(),val capped: Boolean=false) {
    val inside: Set<String> by lazy { all.filter { distanceKm(latitude,longitude,it.latitude,it.longitude)<=settings.radiusKm }.map { it.id }.toSet() }
    val fires: List<Fire> by lazy { firesOf(all.filter { it.id in inside },latitude,longitude) }
    private val allFires: List<Fire> by lazy { firesOf(all,latitude,longitude) }
    fun detection(id: String)=all.firstOrNull { it.id==id }
    /** The fire of a detection: the radius fire when the detection is in the radius, otherwise the one of all loaded detections. */
    fun fireOf(detectionId: String): Fire? = (if (detectionId in inside) fires else allFires).firstOrNull { f -> f.detections.any { it.id==detectionId } }
    fun fire(id: String): Fire? = fires.firstOrNull { it.id==id } ?: allFires.firstOrNull { it.id==id }
}

/** Detections of the period (and without low confidence when asked; the server filters too, the cache may be older than a change). */
internal fun selectDetections(all: List<FireDetection>,s: FireSettings,now: Instant): List<FireDetection> {
    val from=now.minus(Duration.ofDays(s.days.toLong()))
    return all.distinctBy { it.id }.filter { !it.time.isBefore(from) && !it.time.isAfter(now.plusSeconds(3600)) && !(s.hideLow && isLowConfidence(it)) }
}

private fun cachedFireText(url: String,seconds: Long): String = String(NetCache.read(url,seconds,honourInvalidation=true) ?: fetchBytes(url),Charsets.UTF_8)

/** Network on a background thread; the answer is cached for 30 minutes (the URL changes every hour), a manual refresh skips it. */
internal fun loadFires(l: Location,s: FireSettings): FireData {
    val now=Instant.now()
    val answer=parseFires(cachedFireText(fireUrl(l.latitude,l.longitude,s.radiusKm,fireQueryStart(now,s.days),s.hideLow),FireCacheSeconds))
    val zone=runCatching { ZoneId.of(l.timezone) }.getOrNull() ?: ZoneId.systemDefault()
    val capped=(answer.matched ?: 0)>answer.detections.size || answer.detections.size>=FireLimit
    return FireData(selectDetections(answer.detections,s,now),s,now,l.latitude,l.longitude,zone,capped)
}

/** Place lookups of a fire use its centroid (fires hardly move, the 0.01° grid of placeKey is enough). */
internal fun firePlacePoint(f: Fire): Pair<Double,Double> = f.latitude to f.longitude

/** Card title: the locality of the centroid, otherwise its region or country, otherwise "Fire". */
internal fun fireTitle(place: QuakePlace?): String =
    listOfNotNull(place?.name?.let { withoutCountry(it,place.country) },place?.region,place?.country).firstOrNull { it.isNotBlank() } ?: uiText(R.string.events_fire)
internal fun fireCountry(place: QuakePlace?): String? = place?.country?.takeIf { it.isNotBlank() && it!=fireTitle(place) }
/** "28 km SV · Slovensko · pred 3 h": nearest detection, country, time since the last detection. */
internal fun fireSubtitle(f: Fire,place: QuakePlace?,now: Instant,direction: (Double)->String=::cardinal): String = listOfNotNull(
    uiText(R.string.ui_value_km_d66a9de4,f.nearestKm.roundToInt())+" "+direction(f.nearestBearing),
    fireCountry(place),
    eventAgo(f.last,now),
).joinToString(" · ")
/** "6 detekcii" / "6 detections". */
internal fun firePill(f: Fire): String = uiQuantityText(R.plurals.events_detections,f.count,f.count)
/** "Aktivny poziar zachyteny satelitom - posledna detekcia pred 3 h". */
internal fun fireClass(f: Fire,now: Instant): String = uiText(R.string.events_fire_class,eventAgo(f.last,now))
/** Fire radiative power: "12,4". */
internal fun frpText(mw: Double): String = String.format(appLocale(),"%.1f",mw)
/** "6 (najvyssia 12,4 MW)", only the count without any FRP. */
internal fun fireDetectionsText(f: Fire): String = f.maxFrp?.let { uiText(R.string.events_detections_max,f.count,frpText(it)) } ?: f.count.toString()

/** Cells of the fire detail: position, region, detections / distance, first and last detection. */
internal fun fireCells(f: Fire,place: QuakePlace?,time: (Instant)->String,direction: (Double)->String=::cardinal): Pair<List<EventCell>,List<EventCell>> {
    val left=listOf(
        EventCell(EventIcon.Position,uiText(R.string.events_detail_position),positionText(f.latitude,f.longitude,direction)),
        EventCell(EventIcon.Region,uiText(R.string.events_detail_region),placeArea(place) ?: "–"),
        EventCell(EventIcon.Fire,uiText(R.string.events_detail_detections),fireDetectionsText(f)),
    )
    val right=listOf(
        EventCell(EventIcon.Distance,uiText(R.string.events_detail_distance),uiText(R.string.ui_value_km_d66a9de4,f.nearestKm.roundToInt())+" "+direction(f.nearestBearing)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_first_detection),time(f.first)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_last_detection),time(f.last)),
    )
    return left to right
}

/** Licence credits, in English as the licensors word them: EFFIS (CC BY 4.0) always, Copernicus Sentinel with Sentinel-3 detections. */
internal const val EffisCredit="© European Union, Copernicus EMS – EFFIS/GWIS"
internal fun sentinelCredit(detections: Collection<FireDetection>,now: Instant,zone: ZoneId): String? =
    if (detections.any { fireSourceName(it.satellite)=="Sentinel-3" }) "Contains modified Copernicus Sentinel data ${now.atZone(zone).year}" else null
/**
 * The short line of the fire detail under its sources: the Sentinel and FIRMS credits of its detections, null without
 * them. The EFFIS credit is not repeated here: it is in the (i) note of the tab, in the footer and in the More sheet.
 */
internal fun fireCredit(f: Fire,now: Instant,zone: ZoneId): String? =
    listOfNotNull(sentinelCredit(f.detections,now,zone),"NASA FIRMS (LANCE)".takeIf { f.sources.any { it.startsWith(FirmsSource) } }).joinToString(" · ").ifEmpty { null }
/** NASA FIRMS acknowledgement and the LANCE disclaimer, for the (i) note of the tab. */
internal const val FirmsAcknowledgement="We acknowledge the use of data and/or imagery from NASA's Fire Information for Resource Management System (FIRMS) "+
    "(https://earthdata.nasa.gov/firms), part of NASA's Land, Atmosphere Near real-time Capability for Earth observations (LANCE) "+
    "(https://earthdata.nasa.gov/lance) and NASA's Earth Science Data and Information System (ESDIS). The information presented through LANCE, "+
    "GIBS, Worldview, and FIRMS are provided \"as is\" and users bear all responsibility and liability for their use of data."
