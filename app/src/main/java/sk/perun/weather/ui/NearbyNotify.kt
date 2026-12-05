package sk.perun.weather.ui

import android.content.Context
import sk.perun.weather.R
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Notification rules of the group Nearby events, checked in the background refresh (RefreshWorker, at most every 15
 * minutes, no worker of their own). Earthquake: magnitude at least threshold within extra km, each earthquake once.
 * Lightning: a strike within threshold km, again at the earliest after extra minutes and only for a newer strike.
 */
internal object NearbyRules {
    const val Quake="nb_quake"
    const val Lightning="nb_lightning"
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
    /** Remembered announced earthquakes: a week, at most this many. */
    const val KeepNotifiedDays=7L
    const val KeepNotified=300
    fun isNearby(metric: String)=metric==Quake || metric==Lightning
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

/** What a lightning rule remembers for its place: when it last notified and the time of that strike. */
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
 * The strike to announce for a lightning rule, or null: the nearest strike within threshold km from the last
 * [NearbyRules.LightningWindowMinutes], newer than the strike announced last time, and only when the re-notify interval
 * (extra minutes) since the last notification has passed.
 */
internal fun lightningToNotify(strikes: List<Strike>,r: NotifyRule,latitude: Double,longitude: Double,state: LightningRuleState?,now: Instant): Strike? {
    if (state!=null && now.isBefore(state.notified.plusSeconds(r.extra.toLong()*60))) return null
    val from=now.minusSeconds(NearbyRules.LightningWindowMinutes*60L)
    return strikes.filter { !it.time.isBefore(from) && (state==null || it.time.isAfter(state.strike)) }
        .map { it to distanceKm(latitude,longitude,it.latitude,it.longitude) }
        .filter { it.second<=r.threshold }
        .minWithOrNull(compareBy<Pair<Strike,Double>> { it.second }.thenByDescending { it.first.time })?.first
}

/** Entries "place|id|epoch second" of announced earthquakes: older than a week dropped, at most the newest [NearbyRules.KeepNotified]. */
internal fun trimNotified(entries: Collection<String>,now: Instant): Set<String> {
    val from=now.minus(Duration.ofDays(NearbyRules.KeepNotifiedDays)).epochSecond
    return entries.mapNotNull { e -> e.substringAfterLast('|').toLongOrNull()?.let { e to it } }.filter { it.second>=from }
        .sortedByDescending { it.second }.take(NearbyRules.KeepNotified).map { it.first }.toSet()
}
internal fun notifiedEntry(placeKey: String,id: String,at: Instant)=placeKey+"|"+id+"|"+at.epochSecond
/** IDs of the earthquakes already announced for a place. */
internal fun notifiedIds(entries: Collection<String>,placeKey: String): Set<String> =
    entries.filter { it.startsWith("$placeKey|") }.map { it.removePrefix("$placeKey|").substringBeforeLast('|') }.toSet()

private val NotifyTime: DateTimeFormatter=DateTimeFormatter.ofPattern("HH:mm")
private fun km(d: Double)=uiText(R.string.ui_value_km_d66a9de4,d.roundToInt())

/** "Tucapy, Cesko": the locality and the country (as in the bubble, joined by a comma), the country left out when it is the title already. */
internal fun notifyEventPlace(title: String,country: String?): String = popupCountry(title,country).let { if (it.isEmpty()) title else "$title, $it" }

/** "Zemetrasenie M 3,1 · Tucapy, Cesko · 214 km SZ · 23:34". */
internal fun quakeNotifyText(e: NearbyEvent,place: QuakePlace?,zone: ZoneId,direction: (Double)->String=::cardinal): String = listOf(
    uiText(R.string.nt_nb_quake_title)+" M "+magnitudeText(e.magnitude),
    notifyEventPlace(quakeTitle(e,place),quakeCountry(e,place)),
    km(e.distanceKm)+" "+direction(e.bearing),
    e.time.atZone(zone).format(NotifyTime),
).joinToString(" · ")

/** "Blesk 18 km JV · Trnava · 16:02": distance and direction of the strike, the place (when known) and its time. */
internal fun lightningNotifyText(s: Strike,latitude: Double,longitude: Double,place: QuakePlace?,zone: ZoneId,direction: (Double)->String=::cardinal): String = listOfNotNull(
    uiText(R.string.nt_nb_lightning_title)+" "+km(distanceKm(latitude,longitude,s.latitude,s.longitude))+" "+direction(bearingDeg(latitude,longitude,s.latitude,s.longitude)),
    place?.let { stormTitle(it) }?.takeIf { it.isNotBlank() },
    s.time.atZone(zone).format(NotifyTime),
).joinToString(" · ")

/** Label of a rule in the list of rules: "Zemetrasenie · M >= 3,0 · do 300 km", "Blesk · do 25 km · znova najskor o 30 min". */
internal fun nearbyRuleLabel(r: NotifyRule): String = when (r.metric) {
    NearbyRules.Quake ->uiText(R.string.nt_nb_quake_title)+" · M ≥ "+magnitudeText(r.threshold)+" · "+uiText(R.string.nt_nb_within_km,r.extra.roundToInt())
    else ->uiText(R.string.nt_nb_lightning_title)+" · "+uiText(R.string.nt_nb_within_km,r.threshold.roundToInt())+" · "+uiText(R.string.nt_nb_renotify_short,r.extra.roundToInt())
}

/** The tap of a nearby notification: the Alerts screen on Nearby events with this event open (the alert extra of the intent). */
internal const val NearbyFocusPrefix="nearby:"
internal fun nearbyFocus(alert: String?): String? = alert?.takeIf { it.startsWith(NearbyFocusPrefix) }?.removePrefix(NearbyFocusPrefix)?.ifBlank { null }

/** One check of the nearby rules of a place; network errors leave everything for the next run. */
internal class NearbyFindings(val quakes: List<Pair<NearbyEvent,NotifyRule>>,val strikes: List<Pair<NotifyRule,Strike>>)
internal fun loadNearbyFindings(c: Context,l: Location,rules: List<NotifyRule>,notified: Set<String>,states: Map<String,LightningRuleState?>,now: Instant): NearbyFindings {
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
    }.getOrNull()?.let { all -> lightRules.mapNotNull { r -> lightningToNotify(all,r,l.latitude,l.longitude,states[r.id],now)?.let { r to it } } }.orEmpty()
    return NearbyFindings(quakes,strikes)
}
