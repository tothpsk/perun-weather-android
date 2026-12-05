package sk.perun.weather.ui

import sk.perun.weather.R

import android.content.Context
import org.json.JSONObject
import java.time.Instant
import java.util.Locale
import kotlin.math.roundToInt

/** Place of an earthquake from Nominatim: locality (empty when there is none), region and country, in the app language. */
internal data class QuakePlace(val name: String,val region: String,val country: String)

/** Cache key: position rounded to 2 decimals (about 1 km), so nearby events share one lookup. */
internal fun placeKey(lat: Double,lon: Double): String =
    String.format(Locale.ROOT,"%.2f,%.2f",Math.round(lat*100)/100.0+0.0,Math.round(lon*100)/100.0+0.0)
internal fun placeUrl(lat: Double,lon: Double,language: String): String =
    "https://nominatim.openstreetmap.org/reverse?lat="+String.format(Locale.ROOT,"%.4f",lat)+"&lon="+String.format(Locale.ROOT,"%.4f",lon)+"&format=jsonv2&zoom=10&addressdetails=1&accept-language="+language

private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key,"").trim()
/** Locality as reversePlace picks it, region from the state down to the county; null when Nominatim has no place (open sea). */
internal fun parsePlace(json: String): QuakePlace? {
    val data=JSONObject(json)
    if (data.has("error")) return null
    val a=data.optJSONObject("address") ?: return null
    val name=listOf("city","town","village","municipality","hamlet").map { a.text(it) }.firstOrNull { it.isNotEmpty() } ?: ""
    val region=listOf("state","state_district","county","region").map { a.text(it) }.firstOrNull { it.isNotEmpty() } ?: ""
    val country=a.text("country")
    return if (name.isEmpty() && region.isEmpty() && country.isEmpty()) null else QuakePlace(name,region,country)
}

/** Nominatim usage policy: at most one request per second for the whole app. */
internal object NominatimGate {
    private var last=0L
    @Synchronized fun await() {
        val wait=last+1100-System.currentTimeMillis()
        if (wait>0) Thread.sleep(wait)
        last=System.currentTimeMillis()
    }
}

/**
 * Places of the earthquakes in the list, looked up one by one and only for the cards on the screen. Results (also "no
 * place") stay in a preference store, so each position is asked once per language.
 */
internal object QuakePlaces {
    private const val Store="perun_quake_places"
    private const val None="-"
    private const val MaxEntries=3000
    private val memory=HashMap<String,QuakePlace?>()
    private fun id(lat: Double,lon: Double,language: String)=language+":"+placeKey(lat,lon)
    private fun decode(v: String): QuakePlace? = if (v==None) null else v.split('\u001F').let { QuakePlace(it.getOrElse(0) { "" },it.getOrElse(1) { "" },it.getOrElse(2) { "" }) }
    /** Known: Pair(true, place or null for none); unknown: Pair(false, null). */
    @Synchronized fun cached(c: Context,lat: Double,lon: Double,language: String): Pair<Boolean,QuakePlace?> {
        val k=id(lat,lon,language)
        if (k in memory) return true to memory[k]
        val v=c.applicationContext.getSharedPreferences(Store,Context.MODE_PRIVATE).getString(k,null) ?: return false to null
        return true to decode(v).also { memory[k]=it }
    }
    /** Network on a background thread; null on failure (not cached, tried again another time). */
    fun resolve(c: Context,lat: Double,lon: Double,language: String): Pair<Boolean,QuakePlace?> {
        cached(c,lat,lon,language).let { if (it.first) return it }
        val place=try { NominatimGate.await(); parsePlace(String(fetchBytes(placeUrl(lat,lon,language)),Charsets.UTF_8)) } catch (e: Exception) { return false to null }
        synchronized(this) {
            val k=id(lat,lon,language); memory[k]=place
            val prefs=c.applicationContext.getSharedPreferences(Store,Context.MODE_PRIVATE)
            if (prefs.all.size>MaxEntries) prefs.edit().clear().apply()
            prefs.edit().putString(k,place?.let { listOf(it.name,it.region,it.country).joinToString("\u001F") } ?: None).apply()
        }
        return true to place
    }
}

/**
 * A source place split into locality and country: "5 km SW of Bagado, Colombia" → Bagado / Colombia, "Tonosi, Panama"
 * → Tonosi / Panama, "Palora" and "Northern Italy" stay whole with no country. Titles show only the locality.
 */
internal fun splitPlace(raw: String): Pair<String,String?> {
    val s=usgsPlace(raw).trim()
    val i=s.lastIndexOf(", ")
    if (i<=0 || i>=s.length-2) return s to null
    return s.substring(0,i).trim() to s.substring(i+2).trim()
}
/** The locality without a trailing ", country" (Nominatim names have none, this only guards). */
internal fun withoutCountry(name: String,country: String?): String =
    if (!country.isNullOrBlank() && name.endsWith(", $country")) name.removeSuffix(", $country").trim() else name
/** Title of a card, the detail and the bubble: the locality, otherwise the source place without its country. */
internal fun quakeTitle(e: NearbyEvent,place: QuakePlace?): String =
    place?.name?.takeIf { it.isNotBlank() }?.let { withoutCountry(it,place.country) } ?: splitPlace(e.title).first.ifBlank { uiText(R.string.events_note_title) }
/** "region, country" of the place, or null. */
internal fun placeArea(place: QuakePlace?): String? = place?.let { listOf(it.region,it.country).filter { s -> s.isNotBlank() }.distinct().joinToString(", ") }?.ifBlank { null }
/** The country from Nominatim; without it the source region, unless that is the title already. */
internal fun quakeCountry(e: NearbyEvent,place: QuakePlace?): String? = place?.country?.takeIf { it.isNotBlank() }
    ?: splitPlace(e.title).second ?: e.title.takeIf { it.isNotBlank() && it!=quakeTitle(e,place) }
/** First line of a map bubble: "Bagado · Colombia", the country left out when it is missing or the title already. */
internal fun popupPlace(title: String,country: String?): String =
    if (country.isNullOrBlank() || country==title || title.endsWith(country)) title else "$title · $country"
/** The muted country after the place in a map bubble: empty when it is missing or the title already. */
internal fun popupCountry(title: String,country: String?): String =
    if (country.isNullOrBlank() || country==title || title.endsWith(country)) "" else country
/** "214 km SZ · Česko · pred 15 h": the second line of a card; the region stays in the detail. Without a country the source region, unless it is the title already. */
internal fun quakeSubtitle(e: NearbyEvent,place: QuakePlace?,now: Instant,direction: (Double)->String=::cardinal): String = listOfNotNull(
    uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+direction(e.bearing),
    quakeCountry(e,place),
    eventAgo(e.time,now),
).joinToString(" · ")
