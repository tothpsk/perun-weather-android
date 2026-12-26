package sk.perun.weather.ui

import android.content.Context
import sk.perun.weather.R
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Notification rules of the group Nearby events, checked in the background refresh (RefreshWorker, at most every 15
 * minutes, no worker of their own). Earthquake: magnitude at least threshold within extra km, each earthquake once.
 * Lightning: a strike within threshold km, again with a sound at the earliest after extra minutes and only for a newer
 * strike; in between, newer strikes update the same notification silently. Fire: a detection within threshold km, one
 * notification per fire (see firesToNotify). Fire danger (kept here with its helpers, but a rule of the forecast
 * phenomena group since 1.6.0): class at least threshold (FireDangerClass ordinal) for today (extra 0) or tomorrow
 * (extra 1), once a day per place and rule.
 */
internal object NearbyRules {
    const val Quake="nb_quake"
    const val Lightning="nb_lightning"
    const val Fire="nb_fire"
    const val Danger="ev_fire_danger"
    /** The key of the fire danger rule while it was in the Nearby events group; read() maps it to [Danger]. */
    const val LegacyDanger="nb_fire_danger"
    val FireKm=listOf(10,25,50,100)
    const val DefaultFireKm=25
    /** Classes a fire danger rule can start from: high, very high, extreme (extreme includes very extreme). */
    val DangerClasses=listOf(FireDangerClass.High,FireDangerClass.VeryHigh,FireDangerClass.Extreme)
    val DefaultDangerClass=FireDangerClass.VeryHigh
    const val DefaultDangerDay=1
    /** Detections from this period count: GWIS is about 3 hours behind and the background interval can be long. */
    const val FireWindowHours=24L
    /** A fire already announced sounds again only for new detections at least this long after its last loud notification. */
    const val FireRenotifyHours=12L
    const val MaxFiresPerRun=3
    /** A fire notification goes away this long after its last detection. */
    const val FireKeepHours=12L
    /** Remembered announced detections: a week, at most this many (a big fire has hundreds). */
    const val KeepFireIds=3000
    /** Fire danger is not announced before this hour of the place (a rule for tomorrow would otherwise ring after midnight). */
    const val DangerFromHour=7
    val Magnitudes=listOf(2.0,2.5,3.0,3.5,4.0,4.5,5.0,5.5,6.0)
    val QuakeKm=listOf(50,100,300,500,1000)
    val LightningKm=listOf(10,25,50,100)
    val RenotifyMinutes=listOf(15,30,60,120)
    const val DefaultMagnitude=3.0
    const val DefaultQuakeKm=300
    const val DefaultLightningKm=25
    const val DefaultRenotify=30
    /** Earthquakes older than this are not announced (the background interval can be up to a day; each one only once anyway). */
    const val QuakeWindowHours=24L
    /** Strikes from this period count; LibreWXR may be up to about half an hour behind. */
    const val LightningWindowMinutes=30
    /** At most this many earthquake notifications in one run. */
    const val MaxQuakesPerRun=3
    /** A lightning notification goes away this long after the last strike in it, an earthquake one after a day. */
    const val LightningKeepMinutes=60L
    const val QuakeKeepHours=24L
    /** Remembered announced earthquakes: a week, at most this many. */
    const val KeepNotifiedDays=7L
    const val KeepNotified=300
    const val GdacsVolcano="nb_gdacs_vo"
    const val GdacsFlood="nb_gdacs_fl"
    const val GdacsCyclone="nb_gdacs_tc"
    const val GdacsTsunami="nb_gdacs_tw"
    val GdacsMetrics=listOf(GdacsVolcano,GdacsFlood,GdacsCyclone,GdacsTsunami)
    val GdacsKm=listOf(300,500,1000,2000)
    const val DefaultGdacsKm=1000
    const val DefaultGdacsCategory=3
    /** Events that ended longer ago than this are not announced. */
    const val GdacsWindowHours=48L
    const val MaxGdacsPerRun=3
    /** A GDACS notification goes away this long after the end of its event. */
    const val GdacsKeepHours=24L
    fun isNearby(metric: String)=metric==Quake || metric==Lightning || metric==Fire || metric in GdacsMetrics
}

/** Magnitude as shown (one decimal), so that "M 3,0" on the screen also fulfils "M at least 3,0". */
private fun shown(m: Double?)=if (m==null) Double.NaN else Math.round(m*10)/10.0

/** An earthquake fulfils the rule: magnitude at least threshold, distance at most extra km. */
internal fun quakeMatches(e: NearbyEvent,r: NotifyRule): Boolean = shown(e.magnitude).let { it.isFinite() && it>=r.threshold-1e-9 } && e.distanceKm<=r.extra

/**
 * The earthquakes to announce now with the rule that matched first: recent ones ([NearbyRules.QuakeWindowHours]), not
 * announced before ([notified] holds their IDs), each once even if several rules match, newest first, at most [NearbyRules.MaxQuakesPerRun].
 */
internal fun quakesToNotify(events: List<NearbyEvent>,rules: List<NotifyRule>,notified: Set<String>,now: Instant): List<Pair<NearbyEvent,NotifyRule>> {
    val from=now.minus(Duration.ofHours(NearbyRules.QuakeWindowHours))
    val quakeRules=rules.filter { it.metric==NearbyRules.Quake }
    return events.distinctBy { it.id }.filter { it.id !in notified && !it.time.isBefore(from) && !it.time.isAfter(now.plusSeconds(600)) }
        .sortedByDescending { it.time }
        .mapNotNull { e -> quakeRules.firstOrNull { quakeMatches(e,it) }?.let { e to it } }
        .take(NearbyRules.MaxQuakesPerRun)
}

/** What a lightning rule remembers for its place: when it last notified with a sound and the newest strike shown. */
internal data class LightningRuleState(val notified: Instant,val strike: Instant) {
    fun encode()=notified.epochSecond.toString()+","+strike.epochSecond
    companion object {
        fun decode(s: String?): LightningRuleState? = s?.split(",")?.takeIf { it.size==2 }?.let { p ->
            val a=p[0].toLongOrNull(); val b=p[1].toLongOrNull()
            if (a==null || b==null) null else LightningRuleState(Instant.ofEpochSecond(a),Instant.ofEpochSecond(b))
        }
    }
}

/**
 * What a lightning rule shows now: the nearest strike within threshold km from the last
 * [NearbyRules.LightningWindowMinutes], the newest strike, their count and whether it is a new event (with a sound).
 */
internal data class LightningFinding(val nearest: Strike,val last: Instant,val count: Int,val loud: Boolean) {
    /** The state to store after showing it: a new event restarts the re-notify interval. */
    fun state(previous: LightningRuleState?,now: Instant)=LightningRuleState(if (loud || previous==null) now else previous.notified,last)
}

/**
 * The lightning to show for a rule, or null when there is no strike newer than the one shown last time. It is a new
 * event (sound) the first time, after the re-notify interval (extra minutes) and when the last notification has
 * already gone away ([NearbyRules.LightningKeepMinutes] after its last strike); otherwise it silently updates the same
 * notification (closer, more strikes).
 */
internal fun lightningCheck(strikes: List<Strike>,r: NotifyRule,latitude: Double,longitude: Double,state: LightningRuleState?,now: Instant): LightningFinding? {
    val from=now.minusSeconds(NearbyRules.LightningWindowMinutes*60L)
    val inside=strikes.filter { !it.time.isBefore(from) && !it.time.isAfter(now.plusSeconds(600)) }
        .map { it to distanceKm(latitude,longitude,it.latitude,it.longitude) }.filter { it.second<=r.threshold }
    if (inside.isEmpty()) return null
    val last=inside.maxOf { it.first.time }
    if (state!=null && !last.isAfter(state.strike)) return null
    val loud=state==null || !now.isBefore(state.notified.plusSeconds(r.extra.toLong()*60)) ||
        !now.isBefore(state.strike.plusSeconds(NearbyRules.LightningKeepMinutes*60))
    val nearest=inside.minWithOrNull(compareBy<Pair<Strike,Double>> { it.second }.thenByDescending { it.first.time })!!.first
    return LightningFinding(nearest,last,inside.size,loud)
}

/** Entries "place|id|epoch second" of announced earthquakes: older than a week dropped, at most the newest [NearbyRules.KeepNotified]. */
internal fun trimNotified(entries: Collection<String>,now: Instant,keep: Int=NearbyRules.KeepNotified): Set<String> {
    val from=now.minus(Duration.ofDays(NearbyRules.KeepNotifiedDays)).epochSecond
    return entries.mapNotNull { e -> e.substringAfterLast('|').toLongOrNull()?.let { e to it } }.filter { it.second>=from }
        .sortedByDescending { it.second }.take(keep).map { it.first }.toSet()
}
internal fun notifiedEntry(placeKey: String,id: String,at: Instant)=placeKey+"|"+id+"|"+at.epochSecond
/** IDs of the earthquakes already announced for a place. */
internal fun notifiedIds(entries: Collection<String>,placeKey: String): Set<String> =
    entries.filter { it.startsWith("$placeKey|") }.map { it.removePrefix("$placeKey|").substringBeforeLast('|') }.toSet()

/** Detections already announced for a place with the time of the loud notification they count for. */
internal fun announcedDetections(entries: Collection<String>,placeKey: String): Map<String,Instant> =
    entries.filter { it.startsWith("$placeKey|") }.mapNotNull { e ->
        val rest=e.removePrefix("$placeKey|"); val at=rest.substringAfterLast('|').toLongOrNull() ?: return@mapNotNull null
        rest.substringBeforeLast('|') to Instant.ofEpochSecond(at)
    }.groupBy({ it.first },{ it.second }).mapValues { (_,v) -> v.max() }

/**
 * A fire to show for a rule. anchor: the detection whose ID names the notification (the first one announced, so a fire
 * keeps its notification while it grows); fresh: its detections not announced before, stored with [stamp] (now when
 * loud, otherwise the time of the last loud notification, so silent updates never push the re-notify time ahead).
 */
internal data class FireFinding(val fire: Fire,val rule: NotifyRule,val loud: Boolean,val anchor: String,val fresh: List<String>,val stamp: Instant)

/**
 * Fires to show now: detections of the last [NearbyRules.FireWindowHours] grouped into fires, the nearest detection
 * within a rule's km, at least one detection not announced before. A fire none of whose detections was announced is
 * new (sound). One with announced detections sounds again only when the last loud notification is at least
 * [NearbyRules.FireRenotifyHours] old (it flared up again on a later pass); otherwise it silently updates the
 * notification still shown. Newest first, at most [NearbyRules.MaxFiresPerRun].
 */
internal fun firesToNotify(detections: List<FireDetection>,rules: List<NotifyRule>,latitude: Double,longitude: Double,announced: Map<String,Instant>,now: Instant): List<FireFinding> {
    val fireRules=rules.filter { it.metric==NearbyRules.Fire }.sortedBy { it.threshold }
    if (fireRules.isEmpty()) return emptyList()
    val from=now.minus(Duration.ofHours(NearbyRules.FireWindowHours))
    val recent=detections.filter { !it.time.isBefore(from) && !it.time.isAfter(now.plusSeconds(3600)) }
    return firesOf(recent,latitude,longitude).mapNotNull { f ->
        val rule=fireRules.firstOrNull { f.nearestKm<=it.threshold } ?: return@mapNotNull null
        val ids=f.detections.map { it.id }
        val fresh=ids.filter { it !in announced }
        if (fresh.isEmpty()) return@mapNotNull null
        val known=ids.mapNotNull { id -> announced[id]?.let { id to it } }
        val last=known.maxOfOrNull { it.second }
        val loud=last==null || !now.isBefore(last.plus(Duration.ofHours(NearbyRules.FireRenotifyHours)))
        val anchor=known.minWithOrNull(compareBy<Pair<String,Instant>>({ it.second },{ it.first }))?.first ?: ids.first()
        FireFinding(f,rule,loud,anchor,fresh,if (loud) now else last!!)
    }.sortedWith(compareByDescending<FireFinding> { it.fire.last }.thenBy { it.anchor }).take(NearbyRules.MaxFiresPerRun)
}

/** A fire danger rule to announce: the day it is about and the values of that day. */
internal data class DangerFinding(val rule: NotifyRule,val date: LocalDate,val values: FwiValues)
internal fun dangerDate(r: NotifyRule,today: LocalDate): LocalDate = today.plusDays(if (r.extra>=0.5) 1 else 0)
/**
 * A fire danger rule fires when the class of its day (today or tomorrow) is at least its threshold, from
 * [NearbyRules.DangerFromHour] of the place, and not yet for that day ([lastDate]: the day announced last, ISO).
 */
internal fun dangerCheck(r: NotifyRule,days: Map<LocalDate,FwiValues?>,today: LocalDate,hour: Int,lastDate: String?): DangerFinding? {
    if (hour<NearbyRules.DangerFromHour) return null
    val date=dangerDate(r,today)
    if (lastDate==date.toString()) return null
    val v=days[date] ?: return null
    if (fireDangerClass(v.fwi).ordinal<r.threshold.roundToInt()) return null
    return DangerFinding(r,date,v)
}

private val NotifyTime: DateTimeFormatter=DateTimeFormatter.ofPattern("HH:mm")
private fun dayTime()=DateTimeFormatter.ofPattern(appPattern("d. M. HH:mm"),appLocale())
private fun km(d: Double)=uiText(R.string.ui_value_km_d66a9de4,d.roundToInt())

/** "Tucapy, Cesko": the locality and the country (as in the bubble, joined by a comma), the country left out when it is the title already. */
internal fun notifyEventPlace(title: String,country: String?): String = popupCountry(title,country).let { if (it.isEmpty()) title else "$title, $it" }

/** A nearby notification in the layout of the warnings: one bold line, and when expanded the lines under it. */
internal data class NearbyNotice(val title: String,val detail: String)

/**
 * "Zemetrasenie M 3,1 · Tucapy, Cesko"; expanded "4. 12. 23:34 · 214 km SZ · hlbka 2 km" and the class of the
 * earthquake as in its detail.
 */
internal fun quakeNotice(e: NearbyEvent,place: QuakePlace?,zone: ZoneId,direction: (Double)->String=::cardinal): NearbyNotice {
    val title=uiText(R.string.nt_nb_quake_title)+" M "+magnitudeText(e.magnitude)+" · "+notifyEventPlace(quakeTitle(e,place),quakeCountry(e,place))
    val facts=listOfNotNull(e.time.atZone(zone).format(dayTime()),km(e.distanceKm)+" "+direction(e.bearing),
        e.depthKm?.takeIf { it.isFinite() }?.let { uiText(R.string.nt_nb_depth,km(it)) }).joinToString(" · ")
    return NearbyNotice(title,listOfNotNull(facts,magnitudeClass(e.magnitude)?.let { uiText(it) }).joinToString("\n"))
}

/**
 * "Blesky 18 km JV · Trnava": distance and direction of the nearest strike and the place of the storm (when known);
 * expanded "Posledny blesk 16:02 · 24 bleskov za 30 min" and that the data can be up to 30 minutes behind.
 */
internal fun lightningNotice(f: LightningFinding,latitude: Double,longitude: Double,place: QuakePlace?,zone: ZoneId,direction: (Double)->String=::cardinal): NearbyNotice {
    val s=f.nearest
    val title=listOfNotNull(
        uiText(R.string.nt_nb_lightning_notify)+" "+km(distanceKm(latitude,longitude,s.latitude,s.longitude))+" "+direction(bearingDeg(latitude,longitude,s.latitude,s.longitude)),
        place?.let { stormTitle(it) }?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    val minutes=NearbyRules.LightningWindowMinutes
    val facts=uiText(R.string.nt_nb_last_strike,f.last.atZone(zone).format(NotifyTime))+" · "+
        uiText(R.string.events_strikes_in,uiQuantityText(R.plurals.events_strikes,f.count,f.count),minutes)
    return NearbyNotice(title,facts+"\n"+uiText(R.string.nt_nb_delay,minutes))
}

/**
 * "Pozar 28 km SV · Senec · 13:12": distance and direction of the nearest detection, the place of the fire (when known)
 * and the time of the last detection; expanded "6 detekcii · najvyssia 12,4 MW" and the satellite delay.
 */
internal fun fireNotice(f: Fire,place: QuakePlace?,zone: ZoneId,direction: (Double)->String=::cardinal): NearbyNotice {
    val title=listOfNotNull(
        uiText(R.string.nt_nb_fire_notify)+" "+km(f.nearestKm)+" "+direction(f.nearestBearing),
        place?.let { fireTitle(it) }?.takeIf { it.isNotBlank() },
        f.last.atZone(zone).format(NotifyTime),
    ).joinToString(" · ")
    val facts=listOfNotNull(firePill(f),f.maxFrp?.let { uiText(R.string.nt_nb_fire_max,frpText(it)) }).joinToString(" · ")
    return NearbyNotice(title,facts+"\n"+uiText(R.string.nt_nb_fire_delay))
}

/** "Poziarne nebezpecenstvo zajtra: velmi vysoke · Petrzalka"; expanded "FWI 41,2 · Po 7. 12." and the source. */
internal fun dangerNotice(f: DangerFinding,placeName: String,today: LocalDate): NearbyNotice {
    val cls=uiText(fireDangerClass(f.values.fwi).label)
    val head=uiText(if (f.date==today) R.string.nt_nb_danger_notify_today else R.string.nt_nb_danger_notify_tomorrow,cls)
    val title=listOf(head,placeName).filter { it.isNotBlank() }.joinToString(" · ")
    val facts="FWI "+String.format(appLocale(),"%.1f",f.values.fwi)+" · "+dangerDayLabel(f.date,today)+" "+f.date.format(DateTimeFormatter.ofPattern(appPattern("d. M."),appLocale()))
    return NearbyNotice(title,facts+"\n"+uiText(R.string.nt_nb_danger_source))
}

/** How long a nearby notification stays: an earthquake a day after it happened, lightning an hour after the last strike (at least a minute). */
internal fun quakeTimeout(e: NearbyEvent,now: Instant): Long =
    Duration.between(now,e.time.plusSeconds(NearbyRules.QuakeKeepHours*3600)).toMillis().coerceAtLeast(60_000L)
internal fun lightningTimeout(f: LightningFinding,now: Instant): Long =
    Duration.between(now,f.last.plusSeconds(NearbyRules.LightningKeepMinutes*60)).toMillis().coerceAtLeast(60_000L)

internal fun fireTimeout(f: Fire,now: Instant): Long =
    Duration.between(now,f.last.plusSeconds(NearbyRules.FireKeepHours*3600)).toMillis().coerceAtLeast(60_000L)
/** A fire danger notification stays until the end of its day. */
internal fun dangerTimeout(date: LocalDate,zone: ZoneId,now: Instant): Long =
    Duration.between(now,date.plusDays(1).atStartOfDay(zone).toInstant()).toMillis().coerceAtLeast(60_000L)

/** The header of the nearby notifications of a place when there are two or more: "Udalosti v okoli · Petrzalka". */
internal fun nearbyGroupTitle(placeName: String)=uiText(R.string.nt_group_nearby)+" · "+placeName

/** Label of a rule in the list of rules: "Zemetrasenie · M >= 3,0 · do 300 km", "Blesk · do 25 km · znova najskor o 30 min". */
internal fun nearbyRuleLabel(r: NotifyRule): String = when (r.metric) {
    NearbyRules.Quake ->uiText(R.string.nt_nb_quake_title)+" · M ≥ "+magnitudeText(r.threshold)+" · "+uiText(R.string.nt_nb_within_km,r.extra.roundToInt())
    NearbyRules.Fire ->uiText(R.string.nt_nb_fire_title)+" · "+uiText(R.string.nt_nb_within_km,r.threshold.roundToInt())
    NearbyRules.GdacsVolcano,NearbyRules.GdacsFlood,NearbyRules.GdacsCyclone,NearbyRules.GdacsTsunami ->gdacsRuleLabel(r)
    NearbyRules.Danger ->uiText(R.string.nt_nb_danger_title)+" · "+
        uiText(R.string.nt_nb_from_class,uiText(FireDangerClass.entries[r.threshold.roundToInt().coerceIn(0,FireDangerClass.entries.lastIndex)].label))+" · "+
        uiText(if (r.extra>=0.5) R.string.nt_nb_day_tomorrow else R.string.nt_nb_day_today)
    else ->uiText(R.string.nt_nb_lightning_title)+" · "+uiText(R.string.nt_nb_within_km,r.threshold.roundToInt())+" · "+uiText(R.string.nt_nb_renotify_short,r.extra.roundToInt())
}

/** The tap of a nearby notification: the Alerts screen on Nearby events with this event open (the alert extra of the intent). */
internal const val NearbyFocusPrefix="nearby:"
/** Rule keys of earlier versions: the fire danger rule moved from the Nearby events group to the forecast phenomena. */
internal fun migratedRuleMetric(metric: String): String = if (metric==NearbyRules.LegacyDanger) NearbyRules.Danger else metric
internal fun nearbyFocus(alert: String?): String? = alert?.takeIf { it.startsWith(NearbyFocusPrefix) }?.removePrefix(NearbyFocusPrefix)?.ifBlank { null }

/** One check of the nearby rules of a place; network errors leave everything for the next run. */
internal class NearbyFindings(val quakes: List<Pair<NearbyEvent,NotifyRule>>,val strikes: List<Pair<NotifyRule,LightningFinding>>,
    val fires: List<FireFinding> = emptyList(),val gdacs: List<GdacsFinding> = emptyList())
internal fun loadNearbyFindings(c: Context,l: Location,rules: List<NotifyRule>,notified: Set<String>,states: Map<String,LightningRuleState?>,now: Instant,
    fireAnnounced: Map<String,Instant> = emptyMap(),hideLow: Boolean=true,gdacsAnnounced: Map<String,Pair<Int,Int>> = emptyMap()): NearbyFindings {
    val quakeRules=rules.filter { it.metric==NearbyRules.Quake }
    val lightRules=rules.filter { it.metric==NearbyRules.Lightning }
    val quakes=if (quakeRules.isEmpty()) emptyList() else runCatching {
        val s=NearbySettings(quakeRules.maxOf { it.extra.roundToInt() }.coerceAtLeast(1),quakeRules.minOf { it.threshold },1)
        val source=quakeSourceFor(l.latitude,l.longitude)
        val body=String(fetchBytes(quakeUrl(source,l.latitude,l.longitude,s,now)),Charsets.UTF_8)
        if (body.isBlank()) emptyList() else if (source==EmscSource) parseEmsc(body,l.latitude,l.longitude) else parseUsgs(body,l.latitude,l.longitude)
    }.getOrNull()?.let { quakesToNotify(it,quakeRules,notified,now) }.orEmpty()
    val strikes=if (lightRules.isEmpty()) emptyList() else runCatching {
        val km=lightRules.maxOf { it.threshold.roundToInt() }.coerceAtLeast(1)
        parseLightning(String(fetchBytes(lightningUrl(l.latitude,l.longitude,km,NearbyRules.LightningWindowMinutes,LightningRadiusLimit)),Charsets.UTF_8))
    }.getOrNull()?.let { all -> lightRules.mapNotNull { r -> lightningCheck(all,r,l.latitude,l.longitude,states[r.id],now)?.let { r to it } } }.orEmpty()
    val fireRules=rules.filter { it.metric==NearbyRules.Fire }
    val fires=if (fireRules.isEmpty()) emptyList() else runCatching {
        // A few km more than the largest rule, so a fire at the edge is clustered whole.
        val km=fireRules.maxOf { it.threshold.roundToInt() }.coerceAtLeast(1)+5
        parseFires(String(fetchBytes(fireUrl(l.latitude,l.longitude,km,fireQueryStartHours(now,NearbyRules.FireWindowHours),hideLow)),Charsets.UTF_8)).detections
            .filter { !(hideLow && isLowConfidence(it)) }
    }.getOrNull()?.let { firesToNotify(it,fireRules,l.latitude,l.longitude,fireAnnounced,now) }.orEmpty()
    val gdacsRules=rules.filter { it.metric in NearbyRules.GdacsMetrics }
    val gdacs=if (gdacsRules.isEmpty()) emptyList() else runCatching {
        val types=gdacsRules.mapNotNull { gdacsRuleType(it.metric) }.toSet()
        val km=gdacsRules.maxOf { it.extra.roundToInt() }.coerceAtLeast(1)
        loadGdacs(l,GdacsSettings(km,3,GdacsType.Volcano in types,GdacsType.Flood in types,GdacsType.Cyclone in types,tsunami=GdacsType.Tsunami in types)).all
    }.getOrNull()?.let { gdacsToNotify(it,gdacsRules,gdacsAnnounced,now) }.orEmpty()
    return NearbyFindings(quakes,strikes,fires,gdacs)
}

/** The type of a GDACS rule. */
internal fun gdacsRuleType(metric: String): GdacsType? = when (metric) {
    NearbyRules.GdacsVolcano ->GdacsType.Volcano; NearbyRules.GdacsFlood ->GdacsType.Flood; NearbyRules.GdacsCyclone ->GdacsType.Cyclone; NearbyRules.GdacsTsunami ->GdacsType.Tsunami; else ->null }
internal fun gdacsThreshold(level: Int,category: Int): Double = (level.coerceIn(0,2)+10*category.coerceIn(0,5)).toDouble()
/** Minimum level of a rule: 0 green, 1 orange, 2 red. */
internal fun gdacsRuleLevel(r: NotifyRule): Int = (r.threshold.roundToInt()%10).coerceIn(0,2)
/** Category of a cyclone rule, 0 when off. */
internal fun gdacsRuleCategory(r: NotifyRule): Int = (r.threshold.roundToInt()/10).coerceIn(0,5)
/** The category of a cyclone as a number (Saffir-Simpson from km/h), 0 below the first one or without the wind. */
internal fun gdacsCategoryNumber(e: GdacsEvent): Int =
    e.severityValue?.takeIf { e.type==GdacsType.Cyclone && e.severityUnit.equals("km/h",ignoreCase=true) }?.let { k ->
        when { k<119 ->0; k<154 ->1; k<178 ->2; k<209 ->3; k<252 ->4; else ->5 } } ?: 0
/** An event fulfils a rule: its type, within extra km, the level at least the minimum, OR (a cyclone) the category at least the one of the rule. */
internal fun gdacsMatches(e: GdacsEvent,r: NotifyRule): Boolean {
    if (gdacsRuleType(r.metric)!=e.type || e.distanceKm>r.extra) return false
    if (e.level.ordinal>=gdacsRuleLevel(r)) return true
    val cat=gdacsRuleCategory(r)
    return e.type==GdacsType.Cyclone && cat>0 && gdacsCategoryNumber(e)>=cat
}
/** A GDACS event to announce: its level and category now, raised when it was announced before at a lower one. */
internal data class GdacsFinding(val event: GdacsEvent,val rule: NotifyRule,val level: Int,val category: Int,val raised: Boolean)
/**
 * Events to announce: lasting into the last [NearbyRules.GdacsWindowHours], matching a rule, new or with a level or a
 * category higher than announced before ([announced]: the highest announced level and category per event); newest first,
 * at most [NearbyRules.MaxGdacsPerRun].
 */
internal fun gdacsToNotify(events: List<GdacsEvent>,rules: List<NotifyRule>,announced: Map<String,Pair<Int,Int>>,now: Instant): List<GdacsFinding> {
    val gr=rules.filter { it.metric in NearbyRules.GdacsMetrics }
    if (gr.isEmpty()) return emptyList()
    val from=now.minus(Duration.ofHours(NearbyRules.GdacsWindowHours))
    return events.distinctBy { it.id }.filter { !it.to.isBefore(from) }.mapNotNull { e ->
        val rule=gr.firstOrNull { gdacsMatches(e,it) } ?: return@mapNotNull null
        val level=e.level.ordinal; val cat=gdacsCategoryNumber(e)
        val prev=announced[e.id]
        if (prev!=null && level<=prev.first && cat<=prev.second) return@mapNotNull null
        GdacsFinding(e,rule,level,cat,prev!=null)
    }.sortedByDescending { it.event.from }.take(NearbyRules.MaxGdacsPerRun)
}
/** Entries "place|TC:123|level|category|epoch": the highest announced level and category per event of a place. */
internal fun gdacsAnnounced(entries: Collection<String>,placeKey: String): Map<String,Pair<Int,Int>> =
    notifiedIds(entries,placeKey).mapNotNull { s ->
        val p=s.split('|'); if (p.size<3) return@mapNotNull null
        val lv=p[p.size-2].toIntOrNull() ?: return@mapNotNull null; val ct=p.last().toIntOrNull() ?: return@mapNotNull null
        p.dropLast(2).joinToString("|") to (lv to ct)
    }.groupBy({ it.first },{ it.second }).mapValues { (_,v) -> v.maxOf { it.first } to v.maxOf { it.second } }
internal fun gdacsEntry(placeKey: String,g: GdacsFinding,previous: Pair<Int,Int>?,now: Instant): String =
    notifiedEntry(placeKey,g.event.id+"|"+maxOf(g.level,previous?.first ?: 0)+"|"+maxOf(g.category,previous?.second ?: 0),now)
/** "Tropicky cyklon · od oranzovej alebo Kat. 3 · do 1000 km". */
internal fun gdacsRuleLabel(r: NotifyRule): String {
    val t=gdacsRuleType(r.metric) ?: return ""
    val level=uiText(when (gdacsRuleLevel(r)) { 0 ->R.string.nt_nb_gdacs_green; 1 ->R.string.nt_nb_gdacs_orange; else ->R.string.nt_nb_gdacs_red })
    val cat=gdacsRuleCategory(r).takeIf { it>0 && t==GdacsType.Cyclone }?.let { " "+uiText(R.string.nt_nb_gdacs_or_category,it) }.orEmpty()
    return uiText(gdacsTypeName(t))+" · "+level+cat+" · "+uiText(R.string.nt_nb_within_km,r.extra.roundToInt())
}
/** "Tropicky cyklon Kat. 1 · KAANI-26"; expanded "1082 km JZ · Uroven GDACS: Oranzova · 8. 12. 06:00", raised, the source. */
internal fun gdacsNotice(g: GdacsFinding,place: QuakePlace?,zone: ZoneId,direction: (Double)->String=::cardinal): NearbyNotice {
    val e=g.event
    val head=listOfNotNull(uiText(gdacsTypeName(e.type)),gdacsCategory(e)).joinToString(" ")
    val title=head+" · "+notifyEventPlace(gdacsTitle(e,place),gdacsCountry(e,place))
    val facts=listOf(km(e.distanceKm)+" "+direction(e.bearing),(e.tsunami?.event?.ifBlank { null } ?: uiText(R.string.nt_nb_gdacs_level_line,uiText(gdacsLevelName(e.level)))),e.from.atZone(zone).format(dayTime())).joinToString(" · ")
    return NearbyNotice(title,listOfNotNull(facts,uiText(R.string.nt_nb_gdacs_raised).takeIf { g.raised },(e.tsunami?.issuer?.ifBlank { null } ?: if (e.tsunami!=null) LibreWxrSource else uiText(R.string.nt_nb_gdacs_source))).joinToString("\n"))
}
internal fun gdacsTimeout(e: GdacsEvent,now: Instant): Long =
    Duration.between(now,maxOf(e.to,now).plusSeconds(NearbyRules.GdacsKeepHours*3600)).toMillis().coerceAtLeast(60_000L)
internal fun gdacsGlyph(t: GdacsType): Glyph = when (t) { GdacsType.Volcano ->Glyph.Volcano; GdacsType.Flood ->Glyph.Flood; GdacsType.Cyclone ->Glyph.Cyclone; GdacsType.Tsunami ->Glyph.Wave }
