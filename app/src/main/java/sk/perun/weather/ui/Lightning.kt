package sk.perun.weather.ui

import sk.perun.weather.R

import android.content.SharedPreferences
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.CompletableFuture
import kotlin.math.*

/**
 * Lightning of the Nearby events tab: strikes from LibreWXR (/v2/lightning, satellite detections: EUMETSAT MTG LI over
 * Europe and Africa, NOAA GOES GLM over the Americas), grouped into storms. Like earthquakes they are observations,
 * not warnings, so they stay out of UnifiedAlert.
 */
internal data class Strike(val time: Instant,val latitude: Double,val longitude: Double,val satellite: String,val energy: Double?=null) {
    /** Stable between refreshes: time and position; the map and the popup use it. */
    val id: String="L:"+time.toEpochMilli()+":"+String.format(Locale.ROOT,"%.4f,%.4f",latitude,longitude)
}

/**
 * Radius and period of lightning. The radius is the shared area of Settings > Nearby events (NearbySettings.radiusKm),
 * there is no lightning radius of its own; the period has the key lightningMinutes in perun_events.
 */
internal data class LightningSettings(val radiusKm: Int=1000,val minutes: Int=30) {
    companion object {
        val Minutes=listOf(15,30,60,120)
        const val MinutesKey="lightningMinutes"
        fun read(p: SharedPreferences)=LightningSettings(
            NearbySettings.read(p).radiusKm.coerceAtMost(LightningMaxKm),
            p.getInt(MinutesKey,30).takeIf { it in Minutes } ?: 30,
        )
        /** Only the period: the radius is written by NearbySettings. */
        fun write(p: SharedPreferences,s: LightningSettings) { p.edit().putInt(MinutesKey,s.minutes).apply() }
    }
}

internal const val LibreWxrSource="LibreWXR"
internal const val LibreWxrSite="https://librewxr.net/"
private const val LightningBase="https://api.librewxr.net/v2/lightning"
/** LibreWXR limits: radius_km at most 2000; minutes are clamped by the server to its retention (2 h). */
internal const val LightningMaxKm=2000
/** Caps of the two requests (newest strikes first): the radius list and the wider view of the map. */
internal const val LightningRadiusLimit=5000
internal const val LightningWideLimit=3000
/** Bolts drawn on the map at most; those in the radius come first. */
internal const val MaxBolts=2000
/** Refresh of the lightning list while the tab is on the screen. */
internal const val LightningRefreshMs=120_000L

internal fun lightningUrl(latitude: Double,longitude: Double,radiusKm: Int,minutes: Int,limit: Int): String =
    LightningBase+"?lat="+String.format(Locale.ROOT,"%.4f",latitude)+"&lon="+String.format(Locale.ROOT,"%.4f",longitude)+
        "&radius_km="+radiusKm.coerceIn(1,LightningMaxKm)+"&minutes="+minutes.coerceIn(1,120)+"&limit="+limit
/** The wider view of the map: twice the radius, at most 2000 km (the LibreWXR limit); none when that is the radius itself. */
internal fun lightningWideKm(s: LightningSettings): Int? = (s.radiusKm*2).coerceAtMost(LightningMaxKm).takeIf { it>s.radiusKm }

private fun parseUtc(s: String): Instant? = runCatching { OffsetDateTime.parse(s).toInstant() }.getOrNull() ?: runCatching { Instant.parse(s) }.getOrNull()
/** Strikes of a LibreWXR GeoJSON answer; points without a valid time or position are left out. */
internal fun parseLightning(json: String): List<Strike> {
    val features=JSONObject(json).optJSONArray("features") ?: return emptyList()
    return (0 until features.length()).mapNotNull { i ->
        val f=features.optJSONObject(i) ?: return@mapNotNull null
        val c=f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
        val lon=c.optDouble(0).takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        val lat=c.optDouble(1).takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val p=f.optJSONObject("properties") ?: JSONObject()
        val time=parseUtc(p.optString("utc")) ?: return@mapNotNull null
        Strike(time,lat,lon,p.optString("satellite").trim(),p.optDouble("energy").takeIf { it.isFinite() })
    }
}

/** "EUMETSAT MTG LI" for Meteosat (12 is the first MTG imager), "NOAA GOES GLM" for GOES-18/19. */
internal fun satelliteName(s: String): String = when {
    s.startsWith("meteosat",ignoreCase=true) ->"EUMETSAT MTG LI"
    s.startsWith("goes",ignoreCase=true) ->"NOAA GOES GLM"
    else ->s.uppercase(Locale.ROOT)
}

/**
 * Meteosat (MTG LI) lightning is CC BY 4.0; redistribution needs this attribution with the current year. Null when
 * none of the strikes comes from Meteosat. Kept in English: it is the wording EUMETSAT asks for.
 */
internal fun eumetsatCredit(strikes: Collection<Strike>,now: Instant,zone: ZoneId): String? =
    if (strikes.any { it.satellite.startsWith("meteosat",ignoreCase=true) }) "Contains modified EUMETSAT Meteosat data ${now.atZone(zone).year}" else null

/** Strikes within this distance of each other belong to one storm (single linkage). */
internal const val StormLinkKm=15.0
private const val EarthKm=6371.0
internal fun xyz(lat: Double,lon: Double): DoubleArray {
    val p=Math.toRadians(lat); val l=Math.toRadians(lon)
    return doubleArrayOf(EarthKm*cos(p)*cos(l),EarthKm*cos(p)*sin(l),EarthKm*sin(p))
}

/**
 * Single-linkage groups of points (indices into [lat]/[lon]): two points closer than their link distance join one group,
 * and so do their groups. Positions are points on the sphere in km, bucketed in cubes of [maxLinkKm], so each point is
 * compared only with the 27 neighbouring cubes (a straight line is never longer than the arc). [linkKm] gives the
 * distance of a pair (at most maxLinkKm); groups keep the input order and come in the order of their first point.
 * Shared by storms (strikes) and fires (satellite detections).
 */
internal fun singleLinkage(lat: DoubleArray,lon: DoubleArray,maxLinkKm: Double,linkKm: (Int,Int)->Double={ _,_ -> maxLinkKm }): List<List<Int>> {
    val n=lat.size
    if (n==0) return emptyList()
    val v=Array(n) { xyz(lat[it],lon[it]) }
    val parent=IntArray(n) { it }
    fun find(i: Int): Int { var r=i; while (parent[r]!=r) r=parent[r]; var j=i; while (parent[j]!=r) { val next=parent[j]; parent[j]=r; j=next }; return r }
    val grid=HashMap<Long,MutableList<Int>>()
    fun cell(x: Double)=floor(x/maxLinkKm).toLong()
    fun key(x: Long,y: Long,z: Long)=((x+4096L) shl 26) or ((y+4096L) shl 13) or (z+4096L)
    for (i in 0 until n) {
        val cx=cell(v[i][0]); val cy=cell(v[i][1]); val cz=cell(v[i][2])
        for (dx in -1L..1L) for (dy in -1L..1L) for (dz in -1L..1L) grid[key(cx+dx,cy+dy,cz+dz)]?.forEach { j ->
            val ri=find(i); val rj=find(j)
            if (ri!=rj) {
                val a=v[i]; val b=v[j]
                val d=(a[0]-b[0])*(a[0]-b[0])+(a[1]-b[1])*(a[1]-b[1])+(a[2]-b[2])*(a[2]-b[2])
                val limit=linkKm(i,j).coerceAtMost(maxLinkKm)
                if (d<=limit*limit) { if (ri<rj) parent[rj]=ri else parent[ri]=rj }
            }
        }
        grid.getOrPut(key(cx,cy,cz)) { ArrayList() }.add(i)
    }
    val groups=LinkedHashMap<Int,MutableList<Int>>()
    for (i in 0 until n) groups.getOrPut(find(i)) { ArrayList() }.add(i)
    return groups.values.toList()
}

/**
 * Storm clusters of strikes (single linkage within [linkKm]). Input order does not matter: strikes are sorted first,
 * each group is sorted by time and the groups by their oldest strike.
 */
internal fun clusterStrikes(strikes: List<Strike>,linkKm: Double=StormLinkKm): List<List<Strike>> {
    val pts=strikes.distinctBy { it.id }.sortedWith(compareBy<Strike>({ it.time },{ it.latitude },{ it.longitude },{ it.satellite }))
    return singleLinkage(DoubleArray(pts.size) { pts[it].latitude },DoubleArray(pts.size) { pts[it].longitude },linkKm).map { g -> g.map { pts[it] } }
}

/** One storm: a cluster of strikes. Distances from the location: centroid and the nearest strike. */
internal data class Storm(
    val id: String,val strikes: List<Strike>,val latitude: Double,val longitude: Double,val first: Instant,val last: Instant,
    val distanceKm: Double,val bearing: Double,val nearestKm: Double,val nearestBearing: Double,val satellites: List<String>,
) { val count: Int get()=strikes.size }

/** The storm of a cluster (strikes sorted by time); its ID is the one of the oldest strike, so it stays while that one is loaded. */
internal fun buildStorm(group: List<Strike>,latitude: Double,longitude: Double): Storm {
    var x=0.0; var y=0.0; var z=0.0
    group.forEach { s -> val p=xyz(s.latitude,s.longitude); x+=p[0]; y+=p[1]; z+=p[2] }
    val lat=Math.toDegrees(atan2(z,hypot(x,y))); val lon=Math.toDegrees(atan2(y,x))
    val nearest=group.minWith(compareBy<Strike>({ distanceKm(latitude,longitude,it.latitude,it.longitude) },{ it.id }))
    return Storm("S:"+group.first().id.removePrefix("L:"),group,lat,lon,group.minOf { it.time },group.maxOf { it.time },
        distanceKm(latitude,longitude,lat,lon),bearingDeg(latitude,longitude,lat,lon),
        distanceKm(latitude,longitude,nearest.latitude,nearest.longitude),bearingDeg(latitude,longitude,nearest.latitude,nearest.longitude),
        group.map { satelliteName(it.satellite) }.filter { it.isNotBlank() }.distinct().sorted())
}
/** Storms of the strikes, the most recent first (by the last strike). */
internal fun stormsOf(strikes: List<Strike>,latitude: Double,longitude: Double): List<Storm> =
    clusterStrikes(strikes).map { buildStorm(it,latitude,longitude) }.sortedWith(compareByDescending<Storm> { it.last }.thenBy { it.id })

/** Age of a strike or of a storm (by its last strike): red under 15 min, yellow 15 to 30 min, grey older. */
internal enum class StrikeAge(val argb: Long) { Fresh(0xFFFF5252), Recent(0xFFFFD54F), Old(0xFF9AA6B7) }
/** The legend of the storm detail, in the order of the colours. */
internal fun ageLegend(): List<Pair<StrikeAge,Int>> = listOf(StrikeAge.Fresh to R.string.events_age_fresh,StrikeAge.Recent to R.string.events_age_recent,StrikeAge.Old to R.string.events_age_old)
internal fun strikeAge(time: Instant,now: Instant): StrikeAge = Duration.between(time,now).toSeconds().let { s -> when {
    s<15*60 ->StrikeAge.Fresh; s<30*60 ->StrikeAge.Recent; else ->StrikeAge.Old } }

/**
 * One load of lightning: the strikes in the radius (the list and the counts) and the wider view of the map (null when
 * it failed). Strikes outside the radius get their storm from all loaded strikes.
 */
internal class LightningData(val strikes: List<Strike>,val wide: List<Strike>?,val settings: LightningSettings,val fetched: Instant,
    val latitude: Double,val longitude: Double,val zone: ZoneId=ZoneId.systemDefault()) {
    val storms: List<Storm> by lazy { stormsOf(strikes,latitude,longitude) }
    val all: List<Strike> by lazy { (strikes+wide.orEmpty()).distinctBy { it.id } }
    private val allStorms: List<Storm> by lazy { stormsOf(all,latitude,longitude) }
    val inside: Set<String> by lazy { strikes.map { it.id }.toSet() }
    fun strike(id: String)=all.firstOrNull { it.id==id }
    /** The storm of a strike: the radius storm when the strike is in the radius, otherwise the one of all loaded strikes. */
    fun stormOf(strikeId: String): Storm? = (if (strikeId in inside) storms else allStorms).firstOrNull { s -> s.strikes.any { it.id==strikeId } }
    fun storm(id: String): Storm? = storms.firstOrNull { it.id==id } ?: allStorms.firstOrNull { it.id==id }
}

/** Strikes in the radius and the period; the server filters too, this keeps the list exact at the edge. */
internal fun selectStrikes(strikes: List<Strike>,latitude: Double,longitude: Double,s: LightningSettings,now: Instant): List<Strike> {
    val from=now.minusSeconds(s.minutes*60L)
    return strikes.distinctBy { it.id }.filter { !it.time.isBefore(from) && distanceKm(latitude,longitude,it.latitude,it.longitude)<=s.radiusKm }
}

/** Network on a background thread, never cached (it refreshes every 2 minutes). The wider view loads alongside. */
internal fun loadLightning(l: Location,s: LightningSettings): LightningData {
    val now=Instant.now()
    val wideKm=lightningWideKm(s)
    val wide=wideKm?.let { km -> CompletableFuture.supplyAsync { runCatching { parseLightning(String(fetchBytes(lightningUrl(l.latitude,l.longitude,km,s.minutes,LightningWideLimit)),Charsets.UTF_8)) }.getOrNull() } }
    val body=String(fetchBytes(lightningUrl(l.latitude,l.longitude,s.radiusKm,s.minutes,LightningRadiusLimit)),Charsets.UTF_8)
    val zone=runCatching { ZoneId.of(l.timezone) }.getOrNull() ?: ZoneId.systemDefault()
    val from=now.minusSeconds(s.minutes*60L)
    return LightningData(selectStrikes(parseLightning(body),l.latitude,l.longitude,s,now),wide?.join()?.filter { !it.time.isBefore(from) },s,now,l.latitude,l.longitude,zone)
}

/** Place lookups of a storm use its centroid on a 0.1° grid (about 10 km): the centroid moves a little with every refresh. */
internal fun stormPlacePoint(s: Storm): Pair<Double,Double> = Math.round(s.latitude*10)/10.0 to Math.round(s.longitude*10)/10.0

/** Card title: the locality of the centroid, otherwise its region or country, otherwise "Storm". */
internal fun stormTitle(place: QuakePlace?): String =
    listOfNotNull(place?.name?.let { withoutCountry(it,place.country) },place?.region,place?.country).firstOrNull { it.isNotBlank() } ?: uiText(R.string.events_storm)
internal fun stormCountry(place: QuakePlace?): String? = place?.country?.takeIf { it.isNotBlank() && it!=stormTitle(place) }
/** "38 km SV · Slovensko · pred 2 min": nearest strike, country, time since the last strike. */
internal fun stormSubtitle(s: Storm,place: QuakePlace?,now: Instant,direction: (Double)->String=::cardinal): String = listOfNotNull(
    uiText(R.string.ui_value_km_d66a9de4,s.nearestKm.roundToInt())+" "+direction(s.nearestBearing),
    stormCountry(place),
    eventAgo(s.last,now),
).joinToString(" · ")
/** "24 bleskov" / "24 strikes". */
internal fun stormPill(s: Storm): String = uiQuantityText(R.plurals.events_strikes,s.count,s.count)
/** "Búrka s bleskami – posledný blesk pred 2 min". */
internal fun stormClass(s: Storm,now: Instant): String = uiText(R.string.events_storm_class,eventAgo(s.last,now))

/**
 * Cells of the storm detail: position, region, strikes / distance, first and last strike. The distance is the one of
 * the card (the nearest strike, no extra note); the centroid is the position.
 */
internal fun stormCells(s: Storm,place: QuakePlace?,time: (Instant)->String,minutes: Int,direction: (Double)->String=::cardinal): Pair<List<EventCell>,List<EventCell>> {
    val left=listOf(
        EventCell(EventIcon.Position,uiText(R.string.events_detail_position),positionText(s.latitude,s.longitude,direction)),
        EventCell(EventIcon.Region,uiText(R.string.events_detail_region),placeArea(place) ?: "–"),
        EventCell(EventIcon.Strikes,uiText(R.string.events_detail_strikes),uiText(R.string.events_strikes_in,s.count,minutes)),
    )
    val right=listOf(
        EventCell(EventIcon.Distance,uiText(R.string.events_detail_distance),uiText(R.string.ui_value_km_d66a9de4,s.nearestKm.roundToInt())+" "+direction(s.nearestBearing)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_first),time(s.first)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_last),time(s.last)),
    )
    return left to right
}

/** The types of the Nearby events tab, all on by default. */
internal enum class NearbyType { Earthquake, Lightning, Fire, Disaster }
internal val EnabledTypes=setOf(NearbyType.Earthquake,NearbyType.Lightning,NearbyType.Fire,NearbyType.Disaster)
private const val QuakesKey="showEarthquakes"
private const val LightningKey="showLightning"
private const val FiresKey="showFires"
private const val DisastersKey="showDisasters"
internal fun readTypes(p: SharedPreferences): Set<NearbyType> {
    val t=buildSet {
        if (p.getBoolean(QuakesKey,true)) add(NearbyType.Earthquake); if (p.getBoolean(LightningKey,true)) add(NearbyType.Lightning)
        if (p.getBoolean(FiresKey,true)) add(NearbyType.Fire)
        if (p.getBoolean(DisastersKey,true)) add(NearbyType.Disaster)
    }
    return t.ifEmpty { setOf(NearbyType.Earthquake) }
}
internal fun writeTypes(p: SharedPreferences,t: Set<NearbyType>) {
    p.edit().putBoolean(QuakesKey,NearbyType.Earthquake in t).putBoolean(LightningKey,NearbyType.Lightning in t).putBoolean(FiresKey,NearbyType.Fire in t).putBoolean(DisastersKey,NearbyType.Disaster in t).apply()
}
/** Spoken name of a type pill: "Zemetrasenia: 6", only the name before the count is known. */
internal fun typeDescription(name: String,count: Int?): String = if (count==null) name else uiText(R.string.events_type_count,name,count)
/** A tap on a type pill: on or off, but one of the enabled types always stays on; a disabled type changes nothing. */
internal fun toggleType(types: Set<NearbyType>,t: NearbyType): Set<NearbyType> {
    if (t !in EnabledTypes) return types
    val next=if (t in types) types-t else types+t
    return if (next.none { it in EnabledTypes }) types else next
}

/** The tab of the Alerts screen (0 alerts, 1 nearby events), kept in perun_events so it survives a new location and a restart. */
internal const val AlertsTabKey="alertsTab"
internal fun readAlertsTab(p: SharedPreferences): Int = if (p.getInt(AlertsTabKey,0)==1) 1 else 0
internal fun writeAlertsTab(p: SharedPreferences,tab: Int) { p.edit().putInt(AlertsTabKey,if (tab==1) 1 else 0).apply() }
/** A tap on Alerts in the bottom bar: on the Alerts screen it switches the tab, from elsewhere it opens the remembered one. */
internal fun alertsTabAfterNavTap(tab: Int,alertsShown: Boolean): Int = if (alertsShown) 1-tab.coerceIn(0,1) else tab.coerceIn(0,1)

/** One row of the combined list: an earthquake, a storm or a fire, by time (a storm by its last strike, a fire by its last detection). */
internal sealed class NearbyItem {
    abstract val id: String; abstract val time: Instant
    data class Quake(val event: NearbyEvent) : NearbyItem() { override val id get()=event.id; override val time get()=event.time }
    data class Lightning(val storm: Storm) : NearbyItem() { override val id get()=storm.id; override val time get()=storm.last }
    data class Fire(val fire: sk.perun.weather.ui.Fire) : NearbyItem() { override val id get()=fire.id; override val time get()=fire.last }
    data class Disaster(val event: GdacsEvent) : NearbyItem() { override val id get()=event.id; override val time get()=event.from }
}
/** The list of the selected types, newest first. Also the number on the tab. */
internal fun nearbyItems(quakes: List<NearbyEvent>?,storms: List<Storm>?,types: Set<NearbyType>,fires: List<Fire>?=null,disasters: List<GdacsEvent>?=null): List<NearbyItem> =
    ((if (NearbyType.Earthquake in types) quakes.orEmpty().map { NearbyItem.Quake(it) } else emptyList())+
        (if (NearbyType.Lightning in types) storms.orEmpty().map { NearbyItem.Lightning(it) } else emptyList())+
        (if (NearbyType.Fire in types) fires.orEmpty().map { NearbyItem.Fire(it) } else emptyList())+
        (if (NearbyType.Disaster in types) disasters.orEmpty().map { NearbyItem.Disaster(it) } else emptyList()))
        .sortedWith(compareByDescending<NearbyItem> { it.time }.thenBy { it.id })
