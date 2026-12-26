package sk.perun.weather.ui

import sk.perun.weather.R

import android.content.SharedPreferences
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CompletableFuture
import kotlin.math.roundToInt

/**
 * Disasters of the Nearby events tab: volcanic eruptions, floods and tropical cyclones of GDACS (Global Disaster Alert
 * and Coordination System of the United Nations and the European Commission). Earthquakes and wildfires of GDACS are
 * left out, the app has them from EMSC / USGS and EFFIS. Tsunami is left out too: the event list has no tsunami field,
 * only the detail of a single earthquake has, and that request is slow. Indicative information, not official warnings,
 * so outside UnifiedAlert.
 */
internal enum class GdacsType(val code: String) {
    Volcano("VO"), Flood("FL"), Cyclone("TC"), Tsunami(TsunamiCode);
    companion object { fun of(code: String): GdacsType? = values().firstOrNull { it.code.equals(code.trim(),ignoreCase=true) } }
}
/** Alert levels of GDACS, weakest first, so they compare by their order. */
internal enum class GdacsLevel {
    Green, Orange, Red;
    companion object { fun of(name: String): GdacsLevel? = values().firstOrNull { it.name.equals(name.trim(),ignoreCase=true) } }
}

/**
 * One event of the list. id is the type code and the event ID of GDACS ("TC:1001353") and stays through the episodes
 * (updates) of the event. name is the proper name when GDACS gives one (a volcano, a cyclone), otherwise empty.
 * severity is the text of GDACS ("Intense Tropical Cyclone (maximum wind speed of 243 km/h)"), null when it says nothing.
 */
internal data class GdacsEvent(
    val type: GdacsType,val id: String,val episode: Long,val level: GdacsLevel,val name: String,val country: String,
    val latitude: Double,val longitude: Double,val from: Instant,val to: Instant,val modified: Instant?,
    val severity: String?,val current: Boolean,val url: String?,val distanceKm: Double,val bearing: Double,
    val severityValue: Double?=null,val severityUnit: String?=null,
    val tsunami: TsunamiInfo?=null,
)

/**
 * Period (key gdacsDays, 3/7/14 days, default 7), the types (keys gdacsVolcano, gdacsFlood, gdacsCyclone, default on) and
 * per type: the minimum level (gdacsVolcanoLevel, gdacsFloodLevel, gdacsCycloneLevel; 0 green, 1 orange, 2 red; default
 * 0), floods only ongoing ones (gdacsFloodCurrent, default off: a flood of GDACS can be a forecast), cyclones from a
 * category (gdacsCycloneCategory, 0 all, 1-5) and their track on the map (gdacsCycloneTrack, default on: the largest
 * request). The radius is the shared area.
 */
internal data class GdacsSettings(val radiusKm: Int=1000,val days: Int=7,val volcano: Boolean=true,val flood: Boolean=true,val cyclone: Boolean=true,
    val volcanoLevel: Int=0,val floodLevel: Int=0,val cycloneLevel: Int=0,val floodCurrent: Boolean=false,val cycloneCategory: Int=0,val track: Boolean=true,val tsunami: Boolean=true,val tsunamiLevel: Int=0) {
    val types: Set<GdacsType> get()=setOfNotNull(GdacsType.Volcano.takeIf { volcano },GdacsType.Flood.takeIf { flood },GdacsType.Cyclone.takeIf { cyclone },GdacsType.Tsunami.takeIf { tsunami })
    /** The filters of the type of the event. */
    fun shows(e: GdacsEvent,now: Instant): Boolean = when (e.type) {
        GdacsType.Volcano ->e.level.ordinal>=volcanoLevel
        GdacsType.Flood ->e.level.ordinal>=floodLevel && (!floodCurrent || !e.from.isAfter(now))
        GdacsType.Cyclone ->e.level.ordinal>=cycloneLevel && (cycloneCategory==0 || gdacsCategoryNumber(e)>=cycloneCategory)
        GdacsType.Tsunami ->e.level.ordinal>=tsunamiLevel
    }
    companion object {
        val Days=listOf(3,7,14)
        const val DaysKey="gdacsDays"
        const val VolcanoKey="gdacsVolcano"
        const val FloodKey="gdacsFlood"
        const val CycloneKey="gdacsCyclone"
        const val VolcanoLevelKey="gdacsVolcanoLevel"
        const val FloodLevelKey="gdacsFloodLevel"
        const val CycloneLevelKey="gdacsCycloneLevel"
        const val FloodCurrentKey="gdacsFloodCurrent"
        const val CycloneCategoryKey="gdacsCycloneCategory"
        const val TrackKey="gdacsCycloneTrack"
        const val TsunamiKey="gdacsTsunami"
        const val TsunamiLevelKey="gdacsTsunamiLevel"
        fun read(p: SharedPreferences)=GdacsSettings(
            NearbySettings.read(p).radiusKm,
            p.getInt(DaysKey,7).takeIf { it in Days } ?: 7,
            p.getBoolean(VolcanoKey,true),p.getBoolean(FloodKey,true),p.getBoolean(CycloneKey,true),
            p.getInt(VolcanoLevelKey,0).coerceIn(0,2),p.getInt(FloodLevelKey,0).coerceIn(0,2),p.getInt(CycloneLevelKey,0).coerceIn(0,2),
            p.getBoolean(FloodCurrentKey,false),p.getInt(CycloneCategoryKey,0).coerceIn(0,5),p.getBoolean(TrackKey,true),
            p.getBoolean(TsunamiKey,true),p.getInt(TsunamiLevelKey,0).coerceIn(0,2),
        )
        /** Only the GDACS keys: the radius is written by NearbySettings. */
        fun write(p: SharedPreferences,s: GdacsSettings) {
            p.edit().putInt(DaysKey,s.days).putBoolean(VolcanoKey,s.volcano).putBoolean(FloodKey,s.flood).putBoolean(CycloneKey,s.cyclone)
                .putInt(VolcanoLevelKey,s.volcanoLevel).putInt(FloodLevelKey,s.floodLevel).putInt(CycloneLevelKey,s.cycloneLevel)
                .putBoolean(FloodCurrentKey,s.floodCurrent).putInt(CycloneCategoryKey,s.cycloneCategory).putBoolean(TrackKey,s.track).putBoolean(TsunamiKey,s.tsunami).putInt(TsunamiLevelKey,s.tsunamiLevel).apply()
        }
    }
}

internal const val GdacsSource="GDACS"
internal const val GdacsSite="https://www.gdacs.org/"
private const val GdacsList="https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH"
/** The request always asks for the last 30 days, the period of the settings is applied to the answer: an event that began earlier and still lasts stays in. */
internal const val GdacsQueryDays=30L
/** One answer carries at most 100 events. */
internal const val GdacsPageSize=100
internal const val GdacsCacheSeconds=30*60L
/** GDACS often answers slowly or not at all: an answer this old is shown rather than nothing. */
internal const val GdacsStaleSeconds=NetCache.StaleGdacs

/** The list of one type, all alert levels; whole days (UTC), so the URL and its cache entry stay the same within a day. */
internal fun gdacsUrl(type: GdacsType,now: Instant): String {
    val today=now.atOffset(ZoneOffset.UTC).toLocalDate()
    return "$GdacsList?eventlist=${type.code}&alertlevel=green;orange;red&fromdate=${today.minusDays(GdacsQueryDays)}&todate=$today"
}

private fun JSONObject.gdacsText(k: String): String = if (isNull(k)) "" else optString(k).trim()
/** "2026-12-03T06:00:00", taken as UTC. */
private fun gdacsTime(s: String): Instant? =
    runCatching { LocalDateTime.parse(s).toInstant(ZoneOffset.UTC) }.getOrNull() ?: runCatching { Instant.parse(s) }.getOrNull()
/** The severity text, without the empty ones: volcanoes come with "", floods with "Magnitude 0 ". */
internal fun gdacsSeverity(o: JSONObject?): String? {
    if (o==null) return null
    val value=o.optDouble("severity",Double.NaN)
    val text=o.gdacsText("severitytext").split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    return text.takeIf { it.isNotEmpty() && value.isFinite() && value>0.0 }
}

/** Events of an answer and the number of its features (the page size tells when the answer was cut). */
internal class GdacsAnswer(val events: List<GdacsEvent>,val count: Int)
/**
 * Volcanoes, floods and tropical cyclones of a GDACS event list (GeoJSON); other types and events without an ID, a known
 * alert level, a position or a start are left out. The level is the one of the whole event (alertlevel).
 */
internal fun parseGdacs(json: String,latitude: Double,longitude: Double): GdacsAnswer {
    val features=JSONObject(json).optJSONArray("features") ?: return GdacsAnswer(emptyList(),0)
    val events=(0 until features.length()).mapNotNull { i ->
        val f=features.optJSONObject(i) ?: return@mapNotNull null
        val p=f.optJSONObject("properties") ?: return@mapNotNull null
        val type=GdacsType.of(p.gdacsText("eventtype")) ?: return@mapNotNull null
        val level=GdacsLevel.of(p.gdacsText("alertlevel")) ?: return@mapNotNull null
        val eventId=p.optLong("eventid",-1L).takeIf { it>=0 } ?: return@mapNotNull null
        val c=f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
        val lon=c.optDouble(0).takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        val lat=c.optDouble(1).takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val from=gdacsTime(p.gdacsText("fromdate")) ?: return@mapNotNull null
        val to=gdacsTime(p.gdacsText("todate"))?.takeIf { !it.isBefore(from) } ?: from
        val affected=p.optJSONArray("affectedcountries")
        val country=p.gdacsText("country").ifEmpty {
            if (affected==null) "" else (0 until affected.length()).mapNotNull { n -> affected.optJSONObject(n)?.gdacsText("countryname")?.takeIf { it.isNotEmpty() } }.distinct().joinToString(", ")
        }
        val sev=p.optJSONObject("severitydata")
        GdacsEvent(type,type.code+":"+eventId,p.optLong("episodeid",0L),level,p.gdacsText("eventname"),country,lat,lon,from,to,
            gdacsTime(p.gdacsText("datemodified")),gdacsSeverity(p.optJSONObject("severitydata")),p.gdacsText("iscurrent").equals("true",ignoreCase=true),
            p.optJSONObject("url")?.gdacsText("report")?.takeIf { it.startsWith(GdacsSite) },
            distanceKm(latitude,longitude,lat,lon),bearingDeg(latitude,longitude,lat,lon),
            severityValue=sev?.optDouble("severity",Double.NaN)?.takeIf { it.isFinite() && it>0.0 },severityUnit=sev?.gdacsText("severityunit")?.ifEmpty { null })
    }
    return GdacsAnswer(events,features.length())
}

/**
 * One item per event (the latest episode wins), of the chosen types, that lasted into the period; newest first. The
 * radius is not applied: the world view of the map shows distant events too, GdacsData.nearby is the list of the radius.
 */
internal fun selectGdacs(events: List<GdacsEvent>,s: GdacsSettings,now: Instant): List<GdacsEvent> {
    val start=now.minus(Duration.ofDays(s.days.toLong()))
    val byId=LinkedHashMap<String,GdacsEvent>()
    events.forEach { e ->
        val old=byId[e.id]
        if (old==null || e.episode>old.episode || (e.episode==old.episode && (e.modified ?: Instant.MIN)>=(old.modified ?: Instant.MIN))) byId[e.id]=e
    }
    return byId.values.filter { it.type in s.types && !it.to.isBefore(start) && s.shows(it,now) }.sortedWith(compareByDescending<GdacsEvent> { it.from }.thenBy { it.id })
}

/**
 * One load: all events of the chosen types and the period, wherever they are. missing: types whose list could not be
 * loaded. capped: an answer was full, so some events may be missing.
 */
internal class GdacsData(val all: List<GdacsEvent>,val settings: GdacsSettings,val fetched: Instant,val zone: ZoneId=ZoneId.systemDefault(),
    val missing: Set<GdacsType> = emptySet(),val capped: Boolean=false) {
    val nearby: List<GdacsEvent> by lazy { all.filter { it.distanceKm<=settings.radiusKm } }
    fun event(id: String): GdacsEvent? = all.firstOrNull { it.id==id }
}

/** A list without events comes as HTTP 204 with no body, which fetchBytes reports as a failure ("HTTP 204"). */
internal fun gdacsNoContent(e: Throwable): Boolean = generateSequence(e) { it.cause }.take(5).any { it.message=="HTTP 204" }
/** The cached or fetched answer; empty for a list without events. */
private fun cachedGdacsText(url: String): String {
    NetCache.read(url,GdacsCacheSeconds,honourInvalidation=true)?.let { return String(it,Charsets.UTF_8) }
    return try { fetchBytes(url).also { NetCache.write(url,it) }.let { String(it,Charsets.UTF_8) } } catch (e: Exception) {
        if (gdacsNoContent(e)) "" else NetCache.read(url,GdacsStaleSeconds)?.let { String(it,Charsets.UTF_8) } ?: throw e
    }
}

/** Network on a background thread, one request per chosen type side by side; cached for 30 minutes, a manual refresh skips the cache. Fails when no list loads. */
internal fun loadGdacs(l: Location,s: GdacsSettings): GdacsData {
    val now=Instant.now()
    val types=GdacsType.values().filter { it in s.types && it!=GdacsType.Tsunami }
    val pending=types.map { t ->
        t to CompletableFuture.supplyAsync<GdacsAnswer?> {
            runCatching {
                val body=cachedGdacsText(gdacsUrl(t,now))
                if (body.isBlank()) GdacsAnswer(emptyList(),0) else parseGdacs(body,l.latitude,l.longitude)
            }.getOrNull()
        }
    }
    val answers=pending.map { it.first to it.second.join() }
    val missing=answers.filter { it.second==null }.map { it.first }.toSet()
    check(types.isEmpty() || missing.size<types.size) { "GDACS: no list loaded" }
    val zone=runCatching { ZoneId.of(l.timezone) }.getOrNull() ?: ZoneId.systemDefault()
    val events=answers.flatMap { a -> a.second?.events?.filter { it.type==a.first } ?: emptyList() }
    val tsunami=if (GdacsType.Tsunami in s.types) loadTsunami(l,s.radiusKm,now) else null
    val missingAll=missing+setOfNotNull(GdacsType.Tsunami.takeIf { it in s.types && tsunami==null })
    return GdacsData(selectGdacs(events+tsunami.orEmpty(),s,now),s,now,zone,missingAll,answers.any { (it.second?.count ?: 0)>=GdacsPageSize })
}

/** Names of the types and of the alert levels. */
internal fun gdacsTypeName(t: GdacsType): Int = when (t) {
    GdacsType.Volcano ->R.string.events_gdacs_volcano; GdacsType.Flood ->R.string.events_gdacs_flood; GdacsType.Cyclone ->R.string.events_gdacs_cyclone; GdacsType.Tsunami ->R.string.alert_hazard_tsunami }
internal fun gdacsLevelName(l: GdacsLevel): Int = when (l) {
    GdacsLevel.Green ->R.string.events_gdacs_level_green; GdacsLevel.Orange ->R.string.events_gdacs_level_orange; GdacsLevel.Red ->R.string.events_gdacs_level_red }
/** The colours of the GDACS levels on the dark panels: the card label, the detail and the ring on the map. */
internal fun gdacsLevelArgb(l: GdacsLevel): Long = when (l) { GdacsLevel.Green ->0xFF66BB6A; GdacsLevel.Orange ->0xFFFFA726; GdacsLevel.Red ->0xFFEF5350 }
internal fun gdacsIcon(t: GdacsType): EventIcon = when (t) { GdacsType.Volcano ->EventIcon.Volcano; GdacsType.Flood ->EventIcon.Flood; GdacsType.Cyclone ->EventIcon.Cyclone; GdacsType.Tsunami ->EventIcon.Tsunami }

/** The locality of a flood or a volcano from its position (Nominatim, as an earthquake); a cyclone is mostly over the sea and has its name. */
internal fun gdacsLocality(e: GdacsEvent,place: QuakePlace?): String? =
    if (e.type==GdacsType.Cyclone) null else place?.name?.takeIf { it.isNotBlank() }?.let { withoutCountry(it,place.country) }
/** Card title: a flood by its locality, a volcano and a cyclone by their name; then the other of the locality and the country, then the type. */
internal fun gdacsTitle(e: GdacsEvent,place: QuakePlace?=null): String {
    val locality=gdacsLocality(e,place)
    val type=uiText(gdacsTypeName(e.type))
    return if (e.type==GdacsType.Flood) locality ?: e.name.ifBlank { e.country.ifBlank { type } } else e.name.ifBlank { locality ?: e.country.ifBlank { type } }
}
/** The country in the language of the app when the place is known, otherwise the one of GDACS (English); null when it is the title. */
internal fun gdacsCountry(e: GdacsEvent,place: QuakePlace?=null): String? =
    ((if (e.type==GdacsType.Cyclone) null else place?.country?.takeIf { it.isNotBlank() }) ?: e.country).takeIf { it.isNotBlank() && it!=gdacsTitle(e,place) }
/** What follows the distance on a card: the locality of a volcano (the title is its name) and the country. */
internal fun gdacsPlaceLine(e: GdacsEvent,place: QuakePlace?): String? =
    listOfNotNull(gdacsLocality(e,place)?.takeIf { e.type==GdacsType.Volcano && it!=gdacsTitle(e,place) },gdacsCountry(e,place)).joinToString(", ").ifBlank { null }
/** The wind speed of a cyclone from the number and the unit of GDACS, in the language of the app; null without them. */
internal fun gdacsWindText(e: GdacsEvent): String? =
    e.severityValue?.takeIf { e.type==GdacsType.Cyclone && e.severityUnit.equals("km/h",ignoreCase=true) }?.let { uiText(R.string.events_detail_wind)+": "+it.roundToInt()+" km/h" }
/** A cyclone: the text of GDACS (English), the wind speed added only when the text does not have it. */
internal fun gdacsCycloneLine(e: GdacsEvent): String? {
    val text=e.severity
    val speed=e.severityValue?.roundToInt()?.toString()
    return listOfNotNull(text,gdacsWindText(e)?.takeIf { text==null || speed==null || !text.contains(speed) }).joinToString(" \u00B7 ").ifBlank { null }
}
/** The line under the title of the detail: a flood says its position is a point in an area, a cyclone gives its severity and wind. */
internal fun gdacsDetailNote(e: GdacsEvent): String? = when (e.type) {
    GdacsType.Flood ->uiText(R.string.events_gdacs_flood_note)
    GdacsType.Cyclone ->gdacsCycloneLine(e)
    GdacsType.Volcano ->null
    GdacsType.Tsunami ->e.tsunami?.description?.ifBlank { null }
}
/**
 * Where it is. A flood: region and country (its locality is the title); a volcano: locality, region and country; in the
 * language of the app once the place is known, before that the country of GDACS. A cyclone: the countries it reaches, as
 * GDACS names them (English).
 */
internal fun gdacsRegionCell(e: GdacsEvent,place: QuakePlace?): EventCell {
    e.tsunami?.let { return EventCell(EventIcon.Region,uiText(R.string.events_detail_region),it.regions.ifBlank { "-" }) }
    if (e.type==GdacsType.Cyclone) return EventCell(EventIcon.Region,uiText(R.string.events_detail_exposed_countries),e.country.ifBlank { "\u2013" })
    val country=place?.country?.takeIf { it.isNotBlank() } ?: e.country
    val parts=listOfNotNull(gdacsLocality(e,place)?.takeIf { it!=gdacsTitle(e,place) },place?.region?.takeIf { it.isNotBlank() },country.takeIf { it.isNotBlank() }).distinct()
    return EventCell(EventIcon.Region,uiText(R.string.events_detail_region),parts.joinToString(", ").ifEmpty { "\u2013" })
}
/** The severity text of GDACS (English) of a volcano; a cyclone has it under the title of the detail. */
internal fun gdacsSeverityCell(e: GdacsEvent): EventCell? {
    if (e.type==GdacsType.Cyclone) return null
    return e.severity?.let { EventCell(EventIcon.Level,uiText(R.string.events_detail_severity),it) }
}
/** Time since the start; a flood of GDACS can start in the future, then it is a forecast. */
internal fun gdacsWhen(e: GdacsEvent,now: Instant): String = if (e.from.isAfter(now)) uiText(R.string.events_gdacs_forecast) else eventAgo(e.from,now)
/** "500 km S - Filipiny - pred 3 h": distance, place (unless it is the title), time; the type is the icon of the card. */
internal fun gdacsSubtitle(e: GdacsEvent,now: Instant,direction: (Double)->String=::cardinal,place: QuakePlace?=null): String = listOfNotNull(
    uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+direction(e.bearing),
    gdacsPlaceLine(e,place),
    gdacsWhen(e,now),
).joinToString(" \u00B7 ")

/** Cells of the detail: position, region (a cyclone: exposed countries), the severity text of a volcano / distance, from, to. The type is the label of the detail. */
internal fun gdacsCells(e: GdacsEvent,time: (Instant)->String,direction: (Double)->String=::cardinal,place: QuakePlace?=null,detail: GdacsDetail?=null): Pair<List<EventCell>,List<EventCell>> {
    val left=listOfNotNull(
        EventCell(EventIcon.Position,uiText(R.string.events_detail_position),positionText(e.latitude,e.longitude,direction)),
        gdacsRegionCell(e,place),
        detail?.vei?.takeIf { e.type==GdacsType.Volcano }?.let { EventCell(EventIcon.Explosivity,uiText(R.string.events_detail_vei),"VEI $it") },
        detail?.deaths?.takeIf { e.type==GdacsType.Flood }?.let { EventCell(EventIcon.Deaths,uiText(R.string.events_detail_deaths),gdacsCount(it)) },
        detail?.displaced?.takeIf { e.type==GdacsType.Flood }?.let { EventCell(EventIcon.Displaced,uiText(R.string.events_detail_displaced),gdacsCount(it)) },
        detail?.exposed?.takeIf { e.type==GdacsType.Cyclone }?.let { EventCell(EventIcon.Population,uiText(R.string.events_detail_exposed_population),gdacsCount(it)) },
    )
    val right=listOf(
        EventCell(EventIcon.Distance,uiText(R.string.events_detail_distance),uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+direction(e.bearing)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_from),time(e.from)),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_to),time(e.to)),
    )
    return left to right
}

/** The tab refreshes disasters every 30 minutes while it is on the screen; the cache keeps a response as long. */
internal const val GdacsRefreshMs=30*60_000L
/** The publisher shown in the detail, in English as its owners word it. */
internal const val GdacsIssuer="GDACS \u2013 Global Disaster Alert and Coordination System"

private const val GdacsApi="https://www.gdacs.org/gdacsapi/api/"
/** What the detail of an event adds; null where GDACS says nothing. track: segments of the path of a cyclone, latitude to longitude. */
internal data class GdacsDetail(val vei: Int?=null,val deaths: Long?=null,val displaced: Long?=null,val exposed: Long?=null,
    val track: List<List<Pair<Double,Double>>> = emptyList(),val points: List<GdacsTrackPoint> = emptyList())
/**
 * One point of the track of a cyclone from the timeline of GDACS (gettimeline): a bulletin (actual) or a forecast of the
 * latest bulletin. Wind and gusts in km/h (GDACS gives m/s), pressure in hPa (GDACS gives 0 for a forecast), people in
 * the area of the bulletin; null where GDACS says nothing.
 */
internal data class GdacsTrackPoint(val latitude: Double,val longitude: Double,val time: Instant,val actual: Boolean,val current: Boolean,
    val windKmh: Double?=null,val gustKmh: Double?=null,val pressure: Int?=null,val weakening: Boolean=false,val people: Long?=null)
internal class GdacsDetailAnswer(val detail: GdacsDetail,val buffer74: String?,val timeline: String?=null)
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
    var buffer: String?=null; var timeline: String?=null
    val imp=p.optJSONArray("impacts")
    if (imp!=null) for (i in 0 until imp.length()) {
        val r=imp.optJSONObject(i)?.optJSONObject("resource") ?: continue
        if (buffer==null) r.gdacsText("buffer74").takeIf { it.isNotEmpty() }?.let { buffer=it }
        if (timeline==null) r.gdacsText("timeline").takeIf { it.isNotEmpty() }?.let { timeline=it }
    }
    return GdacsDetailAnswer(GdacsDetail(vei,deaths.takeIf { hasDeaths },displaced.takeIf { hasDisplaced }),buffer,timeline)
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
/** "13 Dec 2026 00:00", UTC. */
private val GdacsAdvisoryTime=java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy HH:mm",java.util.Locale.ENGLISH)
/**
 * gettimeline of a cyclone: one item per bulletin plus the forecast points of the latest one (actual False), oldest
 * first. The outlines of the wind areas (wind39coordinates, most of the 1 MB) are not read. Sorted by time, one per time.
 */
internal fun parseGdacsTimeline(json: String): List<GdacsTrackPoint> {
    val items=JSONObject(json).optJSONObject("channel")?.optJSONArray("item") ?: return emptyList()
    val points=(0 until items.length()).mapNotNull { i ->
        val o=items.optJSONObject(i) ?: return@mapNotNull null
        val lat=o.gdacsText("latitude").toDoubleOrNull()?.takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val lon=o.gdacsText("longitude").toDoubleOrNull()?.takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        val time=runCatching { LocalDateTime.parse(o.gdacsText("advisory_datetime"),GdacsAdvisoryTime).toInstant(ZoneOffset.UTC) }.getOrNull() ?: return@mapNotNull null
        fun num(k: String)=o.gdacsText(k).toDoubleOrNull()?.takeIf { it.isFinite() && it>0.0 }
        GdacsTrackPoint(lat,lon,time,o.gdacsText("actual").equals("true",ignoreCase=true),o.gdacsText("current").equals("true",ignoreCase=true),
            num("wind_speed")?.times(3.6),num("wind_gusts")?.times(3.6),num("pressure")?.roundToInt(),
            o.gdacsText("alertdecreased").equals("true",ignoreCase=true),num("pop")?.toLong())
    }
    return points.sortedBy { it.time }.distinctBy { it.time }
}
/** The points on disk: [lat,lon,epoch s,actual,current,wind,gust,pressure,weakening,people], -1 for nothing. */
internal fun encodeGdacsPoints(points: List<GdacsTrackPoint>): org.json.JSONArray = org.json.JSONArray(points.map { p ->
    org.json.JSONArray().put(p.latitude).put(p.longitude).put(p.time.epochSecond).put(if (p.actual) 1 else 0).put(if (p.current) 1 else 0)
        .put(p.windKmh ?: -1.0).put(p.gustKmh ?: -1.0).put(p.pressure ?: -1).put(if (p.weakening) 1 else 0).put(p.people ?: -1L) })
internal fun decodeGdacsPoints(a: org.json.JSONArray?): List<GdacsTrackPoint> = if (a==null) emptyList() else (0 until a.length()).map { i ->
    val p=a.getJSONArray(i)
    GdacsTrackPoint(p.getDouble(0),p.getDouble(1),Instant.ofEpochSecond(p.getLong(2)),p.getInt(3)==1,p.getInt(4)==1,
        p.getDouble(5).takeIf { it>=0 },p.getDouble(6).takeIf { it>=0 },p.getInt(7).takeIf { it>=0 },p.getInt(8)==1,p.getLong(9).takeIf { it>=0 })
}
/** The detail as stored on disk: the numbers and the track as [[lat,lon],...] per segment. */
internal fun encodeGdacsDetail(d: GdacsDetail): String = JSONObject().apply {
    d.vei?.let { put("vei",it) }; d.deaths?.let { put("deaths",it) }; d.displaced?.let { put("displaced",it) }; d.exposed?.let { put("exposed",it) }
    put("track",org.json.JSONArray().apply { d.track.forEach { s -> put(org.json.JSONArray().apply { s.forEach { (lat,lon) -> put(org.json.JSONArray().put(lat).put(lon)) } }) } })
    if (d.points.isNotEmpty()) put("pts",encodeGdacsPoints(d.points))
}.toString()
internal fun decodeGdacsDetail(text: String): GdacsDetail? = runCatching {
    val o=JSONObject(text)
    fun long(k: String): Long? = if (o.has(k)) o.getLong(k) else null
    val t=o.optJSONArray("track")
    GdacsDetail(if (o.has("vei")) o.getInt("vei") else null,long("deaths"),long("displaced"),long("exposed"),
        if (t==null) emptyList() else (0 until t.length()).map { i -> val s=t.getJSONArray(i); (0 until s.length()).map { j -> val p=s.getJSONArray(j); p.getDouble(0) to p.getDouble(1) } },decodeGdacsPoints(o.optJSONArray("pts")))
}.getOrNull()
/** GDACS answers the detail requests slowly: they wait this long for data; the lists keep the 15 s of the app. */
internal const val GdacsDetailReadMs=60_000
/**
 * The detail of an event, once per episode: in memory while the app runs and on disk for 2 days, so a restart does not
 * fetch it again (a new episode does). A cyclone is complete with its track (getgeometry) and its points (gettimeline).
 * An incomplete one is not kept as the answer of the episode: it is asked again on the next refresh of the list, and
 * meanwhile the last complete detail of that cyclone (an earlier episode, at most 2 days old) fills what is missing.
 * Network, so on a background thread.
 */
internal object GdacsDetails {
    /** Complete details by event and episode. */
    private val memory=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    /** The best of an episode that did not load whole: what came, the rest from the last complete detail. */
    private val partial=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    /** The last complete detail of a cyclone, whatever its episode. */
    private val last=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    private val locks=java.util.concurrent.ConcurrentHashMap<String,Any>()
    private val tried=java.util.concurrent.ConcurrentHashMap<String,Long>()
    private const val KeepSeconds=2*86400L
    /** After a load that did not give a complete detail, an unforced one (a tap) waits this long. */
    private const val RetryMs=30_000L
    private fun diskKey(key: String)="gdacs-detail3://"+key
    private fun lastKey(id: String)="gdacs-last://"+id
    private fun text(u: String)=String(fetchSlow(u,GdacsDetailReadMs),Charsets.UTF_8)
    fun complete(e: GdacsEvent,d: GdacsDetail): Boolean = e.type!=GdacsType.Cyclone || (d.track.isNotEmpty() && d.points.isNotEmpty())
    /** The detail of an opened event from the network, unless it was stored less than 10 minutes ago. A flood or a volcano is complete once stored, so it is dropped first; a failed load keeps what the memory had. */
    fun reload(e: GdacsEvent): GdacsDetail? {
        val key=e.id+":"+e.episode
        if (NetCache.read(diskKey(key),600L)?.isNotEmpty()==true) cached(e)?.let { return it }
        if (e.type==GdacsType.Cyclone) return load(e,true)
        val old=memory.remove(key)
        NetCache.write(diskKey(key),ByteArray(0))
        return load(e,true) ?: old?.also { memory[key]=it }
    }
    /** What is known without the network: this episode, else the last complete detail of the cyclone. Reads the disk. */
    fun cached(e: GdacsEvent): GdacsDetail? {
        val key=e.id+":"+e.episode
        memory[key]?.let { return it }
        NetCache.read(diskKey(key),KeepSeconds)?.let { b -> decodeGdacsDetail(String(b,Charsets.UTF_8))?.takeIf { complete(e,it) }?.let { memory[key]=it; return it } }
        partial[key]?.let { return it }
        if (e.type!=GdacsType.Cyclone) return null
        last[e.id]?.let { return it }
        return NetCache.read(lastKey(e.id),KeepSeconds)?.let { b -> decodeGdacsDetail(String(b,Charsets.UTF_8)) }?.also { last[e.id]=it }
    }
    /**
     * The detail, from the network unless the episode is complete. force: a new load of the list (refresh), which asks
     * again at once; otherwise a failed load is not repeated for RetryMs. null only when nothing is known at all.
     */
    fun load(e: GdacsEvent,force: Boolean=false): GdacsDetail? = synchronized(locks.getOrPut(e.id+":"+e.episode) { Any() }) { loadLocked(e,force) }
    private fun loadLocked(e: GdacsEvent,force: Boolean): GdacsDetail? {
        val key=e.id+":"+e.episode
        val have=cached(e)
        if (memory.containsKey(key)) return have
        if (!force && System.currentTimeMillis()-(tried[key] ?: 0L)<RetryMs) return have
        val got=fetch(e)
        tried[key]=System.currentTimeMillis()
        if (got==null) return have
        if (complete(e,got)) {
            memory[key]=got; partial.remove(key)
            val bytes=encodeGdacsDetail(got).toByteArray(Charsets.UTF_8)
            NetCache.write(diskKey(key),bytes)
            if (e.type==GdacsType.Cyclone) { last[e.id]=got; NetCache.write(lastKey(e.id),bytes) }
            return got
        }
        val merged=got.copy(exposed=got.exposed ?: have?.exposed,track=got.track.ifEmpty { have?.track.orEmpty() },points=got.points.ifEmpty { have?.points.orEmpty() })
        partial[key]=merged
        return merged
    }
    /** The requests of one event: eventdata, and for a cyclone side by side its track, its timeline and the population. */
    private fun fetch(e: GdacsEvent): GdacsDetail? {
        val num=e.id.substringAfter(':')
        val track=if (e.type==GdacsType.Cyclone) CompletableFuture.supplyAsync<List<List<Pair<Double,Double>>>?> {
            runCatching { parseGdacsTrack(text(GdacsApi+"polygons/getgeometry?eventtype=TC&eventid="+num+"&episodeid="+e.episode)) }.getOrNull()
        } else null
        val answer=runCatching { parseGdacsDetail(text(GdacsApi+"events/geteventdata?eventtype="+e.type.code+"&eventid="+num)) }.getOrNull()
        var d=answer?.detail
        if (e.type==GdacsType.Cyclone) {
            // The timeline (up to 1 MB, the outlines of the wind areas) for the times and the winds of the track points.
            val timeline=answer?.timeline?.takeIf { it.startsWith(GdacsSite) }?.let { u -> CompletableFuture.supplyAsync<List<GdacsTrackPoint>?> {
                runCatching { parseGdacsTimeline(text(u)) }.getOrNull()
            } }
            answer?.buffer74?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching { d=d?.copy(exposed=parseGdacsPopulation(text(u))) } }
            runCatching { timeline?.join() }.getOrNull()?.takeIf { it.size>=2 }?.let { p -> d=(d ?: GdacsDetail()).copy(points=p) }
            val path=runCatching { track?.join() }.getOrNull()
            if (!path.isNullOrEmpty()) d=(d ?: GdacsDetail()).copy(track=path)
        }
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
/** The pill. A cyclone its category, a volcano its VEI in the list; otherwise (and while it is not known) the type. */
internal fun gdacsPill(e: GdacsEvent,detail: GdacsDetail?,list: Boolean): String = when (e.type) {
    GdacsType.Cyclone ->gdacsCategory(e) ?: uiText(gdacsTypeName(e.type))
    GdacsType.Volcano ->(if (list) detail?.vei?.let { "VEI $it" } else null) ?: uiText(gdacsTypeName(e.type))
    GdacsType.Flood ->uiText(gdacsTypeName(e.type))
    GdacsType.Tsunami ->uiText(gdacsLevelName(e.level))
}

private const val GdacsAreaRings=12
private const val GdacsAreaPoints=250

private fun gdacsPerpDist(p: Pair<Double,Double>,a: Pair<Double,Double>,b: Pair<Double,Double>): Double {
    val dx=b.second-a.second; val dy=b.first-a.first
    val l=dx*dx+dy*dy
    if (l==0.0) return Math.hypot(p.second-a.second,p.first-a.first)
    val t=(((p.second-a.second)*dx+(p.first-a.first)*dy)/l).coerceIn(0.0,1.0)
    return Math.hypot(p.second-(a.second+t*dx),p.first-(a.first+t*dy))
}
private fun gdacsDouglasPeucker(r: List<Pair<Double,Double>>,tol: Double): List<Pair<Double,Double>> {
    val keep=BooleanArray(r.size)
    keep[0]=true; keep[r.size-1]=true
    val stack=ArrayList<IntArray>()
    stack.add(intArrayOf(0,r.size-1))
    while (stack.isNotEmpty()) {
        val seg=stack.removeAt(stack.size-1)
        val s=seg[0]; val e=seg[1]
        var far=-1.0; var at=-1
        for (k in s+1 until e) { val d=gdacsPerpDist(r[k],r[s],r[e]); if (d>far) { far=d; at=k } }
        if (at>=0 && far>tol) { keep[at]=true; stack.add(intArrayOf(s,at)); stack.add(intArrayOf(at,e)) }
    }
    return r.filterIndexed { i,_ -> keep[i] }
}
/** A ring with at most maxPoints points: the tolerance (degrees) grows until it fits. */
internal fun simplifyGdacsRing(r: List<Pair<Double,Double>>,maxPoints: Int=GdacsAreaPoints): List<Pair<Double,Double>> {
    if (r.size<=maxPoints) return r
    var tol=0.0005
    var out=r
    while (out.size>maxPoints && tol<5.0) { out=gdacsDouglasPeucker(r,tol); tol*=1.6 }
    return out
}
/** getgeometry of a flood or a volcano: the rings of Poly_Affected (flood) or Poly_Circle (volcano), as latitude to longitude. */
internal fun parseGdacsArea(json: String): List<List<Pair<Double,Double>>> {
    val fs=JSONObject(json).optJSONArray("features") ?: return emptyList()
    for (i in 0 until fs.length()) {
        val f=fs.optJSONObject(i) ?: continue
        val cls=f.optJSONObject("properties")?.gdacsText("Class") ?: ""
        if (cls!="Poly_Affected" && cls!="Poly_Circle") continue
        val g=f.optJSONObject("geometry") ?: continue
        val c=g.optJSONArray("coordinates") ?: continue
        val parts: List<org.json.JSONArray> = when (g.gdacsText("type")) {
            "Polygon" -> listOf(c)
            "MultiPolygon" -> (0 until c.length()).mapNotNull { c.optJSONArray(it) }
            else -> continue
        }
        val rings=parts.mapNotNull { it.optJSONArray(0) }.map { r ->
            (0 until r.length()).mapNotNull { j -> r.optJSONArray(j)?.let { q ->
                val lon=q.optDouble(0); val lat=q.optDouble(1)
                if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
            } }
        }.filter { it.size>=4 }.sortedByDescending { it.size }.take(GdacsAreaRings).map { simplifyGdacsRing(it) }
        if (rings.isNotEmpty()) return rings
    }
    return emptyList()
}
/** The rings on disk: [[lat,lon],...] per ring, rounded to about 10 m. */
internal fun encodeGdacsRings(a: List<List<Pair<Double,Double>>>): org.json.JSONArray = org.json.JSONArray().apply {
    a.forEach { r -> put(org.json.JSONArray().apply { r.forEach { (la,lo) -> put(org.json.JSONArray().put(Math.round(la*1e4)/1e4).put(Math.round(lo*1e4)/1e4)) } }) }
}
internal fun decodeGdacsRings(a: org.json.JSONArray?): List<List<Pair<Double,Double>>> = if (a==null) emptyList() else (0 until a.length()).map { i ->
    val r=a.getJSONArray(i)
    (0 until r.length()).map { j -> val p=r.getJSONArray(j); p.getDouble(0) to p.getDouble(1) }
}

/** The area of a flood or a volcano, asked for when its detail opens: it is big, so it does not come with the details of the whole list. Network, so on a background thread. */
internal object GdacsAreas {
    /** What was loaded in this run, for the map. */
    val shown=androidx.compose.runtime.mutableStateMapOf<String,List<List<Pair<Double,Double>>>>()
    /** The details loaded afresh when an event was opened. */
    val details=androidx.compose.runtime.mutableStateMapOf<String,GdacsDetail>()
    private val memory=java.util.concurrent.ConcurrentHashMap<String,List<List<Pair<Double,Double>>>>()
    private val tried=java.util.concurrent.ConcurrentHashMap<String,Long>()
    private const val KeepSeconds=2*86400L
    private const val RetryMs=30_000L
    private fun key(e: GdacsEvent)=e.id+":"+e.episode
    private fun diskKey(k: String)="gdacs-area1://"+k
    private fun code(e: GdacsEvent): String? = when (e.type) { GdacsType.Flood -> "FL"; GdacsType.Volcano -> "VO"; else -> null }
    fun load(e: GdacsEvent): List<List<Pair<Double,Double>>>? {
        val code=code(e) ?: return null
        val k=key(e)
        memory[k]?.let { return it }
        NetCache.read(diskKey(k),KeepSeconds)?.let { b -> runCatching { decodeGdacsRings(org.json.JSONArray(String(b,Charsets.UTF_8))) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { memory[k]=it; return it } }
        val now=System.currentTimeMillis()
        if (now-(tried[k] ?: 0L)<RetryMs) return null
        tried[k]=now
        val rings=runCatching { parseGdacsArea(String(fetchSlow(GdacsApi+"polygons/getgeometry?eventtype="+code+"&eventid="+e.id.substringAfter(':')+"&episodeid="+e.episode,GdacsDetailReadMs),Charsets.UTF_8)) }.getOrNull()
        if (rings.isNullOrEmpty()) return null
        memory[k]=rings
        NetCache.write(diskKey(k),encodeGdacsRings(rings).toString().toByteArray(Charsets.UTF_8))
        return rings
    }
}
