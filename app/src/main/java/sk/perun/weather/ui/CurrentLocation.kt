package sk.perun.weather.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.LocationManager
import android.location.LocationRequest
import android.os.CancellationSignal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resume
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/** A position of the device and the time it was taken. */
internal class DeviceFix(val latitude: Double, val longitude: Double, val time: Long)

/** Distance in kilometres between two positions (haversine). */
internal fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = Math.toRadians(1.0)
    val a = sin((lat2 - lat1) * r / 2).pow(2) + cos(lat1 * r) * cos(lat2 * r) * sin((lon2 - lon1) * r / 2).pow(2)
    return 2 * 6371.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

/** Coordinates sent to the services: three decimals, about 100 m. */
internal fun roundPosition(x: Double): Double = round(x * 1000) / 1000

/**
 * What the Current location card does with a new position: the coordinates move after at least [MoveKm], so small
 * jitter of the position does not reload the screens; the name of the place is looked up again after more than
 * [NameKm] from the place where it was looked up last, or when the card has no country yet.
 */
internal class CurrentMove(val move: Boolean, val rename: Boolean)
internal const val MoveKm = 0.3
internal const val NameKm = 2.0
internal fun currentMove(card: Location, namedLat: Double?, namedLon: Double?, lat: Double, lon: Double): CurrentMove {
    val move = distanceKm(card.latitude, card.longitude, lat, lon) >= MoveKm
    val rename = card.countryCode.isBlank() || namedLat == null || namedLon == null || distanceKm(namedLat, namedLon, lat, lon) > NameKm
    return CurrentMove(move, rename)
}

/**
 * The Current location: one saved place whose position follows the device. A precise position (GPS) is taken when it
 * is added, when the app opens and when a widget is refreshed with its button; background refreshes take the
 * power-saving one (network and Wi-Fi). Only the last position is kept, without any history.
 */
internal object CurrentLocation {
    const val Key = "gps"
    private const val PrefsName = "perun_current_location"
    private val lock = Mutex()

    fun prefs(c: Context): SharedPreferences = c.applicationContext.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
    private fun granted(c: Context, permission: String) = ContextCompat.checkSelfPermission(c, permission) == PackageManager.PERMISSION_GRANTED
    fun foreground(c: Context) = granted(c, Manifest.permission.ACCESS_COARSE_LOCATION) || granted(c, Manifest.permission.ACCESS_FINE_LOCATION)
    fun precise(c: Context) = granted(c, Manifest.permission.ACCESS_FINE_LOCATION)
    fun background(c: Context) = foreground(c) && granted(c, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    /** Time of the last position of the card, in milliseconds; 0 when unknown. */
    fun fixTime(c: Context): Long = prefs(c).getLong("fixTime", 0L)

    /** How long a precise position (GPS) may take, and the balanced one (network and Wi-Fi). */
    private const val PreciseWaitMs = 15_000L
    private const val BalancedWaitMs = 10_000L
    /** The last known position of the system stands in for a new one only when it is at most this old. */
    internal const val LastKnownMaxAgeMs = 15 * 60_000L
    /** While the app is open, a new position after this movement (as the card moves after [MoveKm]). */
    internal const val FollowMetres = 300f

    /**
     * The position of the device: up to 15 s (GPS) or 10 s (network) for a new one, otherwise the last known one of the
     * system when it is at most 15 minutes old. Null without permission, with location off or without a recent position.
     */
    @SuppressLint("MissingPermission")
    suspend fun fix(c: Context, precise: Boolean): DeviceFix? {
        if (!foreground(c)) return null
        val manager = c.getSystemService(LocationManager::class.java) ?: return null
        if (!manager.isLocationEnabled) return null
        val quality = if (precise && precise(c)) LocationRequest.QUALITY_HIGH_ACCURACY else LocationRequest.QUALITY_BALANCED_POWER_ACCURACY
        val wait = if (quality == LocationRequest.QUALITY_HIGH_ACCURACY) PreciseWaitMs else BalancedWaitMs
        val request = LocationRequest.Builder(0L).setQuality(quality).setDurationMillis(wait).build()
        val fresh = withTimeoutOrNull(wait + 1_000L) {
            suspendCancellableCoroutine<android.location.Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                try {
                    manager.getCurrentLocation(LocationManager.FUSED_PROVIDER, request, signal, c.mainExecutor) { if (cont.isActive) cont.resume(it) }
                } catch (e: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        val known = fresh ?: try { manager.getLastKnownLocation(LocationManager.FUSED_PROVIDER) } catch (e: Exception) { null }
            ?.takeIf { System.currentTimeMillis() - it.time <= LastKnownMaxAgeMs }
        return known?.let { DeviceFix(it.latitude, it.longitude, it.time) }
    }

    /** A new Current location card at the device position, or null when the position is not available. */
    suspend fun create(c: Context): Location? {
        val fix = fix(c, precise = true) ?: return null
        val lat = roundPosition(fix.latitude); val lon = roundPosition(fix.longitude)
        val place = withContext(Dispatchers.IO) { try { reversePlace(lat, lon) } catch (e: Exception) { null } }
        val card = (place ?: Location(coordinateLabel(lat, lon), "", lat, lon)).copy(latitude = lat, longitude = lon, elevation = null, current = true)
        val edit = prefs(c).edit().putLong("fixTime", fix.time)
        if (place != null) edit.putFloat("namedLat", lat.toFloat()).putFloat("namedLon", lon.toFloat()) else edit.remove("namedLat").remove("namedLon")
        edit.apply()
        return card
    }

    /**
     * Moves the saved Current location card to the device position. [fromBackground] runs need the permission to use the
     * position in the background. A new position is not taken when the last one is younger than [minAgeMs].
     * Returns true when the saved card changed.
     */
    suspend fun update(c: Context, precise: Boolean, fromBackground: Boolean, minAgeMs: Long = if (precise) 60_000L else 5 * 60_000L): Boolean = lock.withLock {
        try {
            val store = LocationStore(c)
            val card = store.load().firstOrNull { it.current } ?: return@withLock false
            if (if (fromBackground) !background(c) else !foreground(c)) return@withLock false
            if (System.currentTimeMillis() - fixTime(c) < minAgeMs) return@withLock false
            val fix = fix(c, precise) ?: return@withLock false
            apply(c, store, card, fix)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    /** Moves the saved card to [fix]; true when the saved card changed. Called under [lock]. */
    private suspend fun apply(c: Context, store: LocationStore, card: Location, fix: DeviceFix): Boolean {
        // A position older than the one of the card (a last known one) would move the card back along the way.
        if (fix.time <= fixTime(c)) return false
        val p = prefs(c)
        p.edit().putLong("fixTime", maxOf(fix.time, fixTime(c))).apply()
        val lat = roundPosition(fix.latitude); val lon = roundPosition(fix.longitude)
        val namedLat = if (p.contains("namedLat")) p.getFloat("namedLat", 0f).toDouble() else null
        val namedLon = if (p.contains("namedLon")) p.getFloat("namedLon", 0f).toDouble() else null
        val step = currentMove(card, namedLat, namedLon, lat, lon)
        var next = card
        if (step.move) next = next.copy(latitude = lat, longitude = lon, elevation = null)
        if (step.rename) {
            val place = withContext(Dispatchers.IO) { try { reversePlace(lat, lon) } catch (e: Exception) { null } }
            if (place != null) {
                next = next.copy(name = place.name, country = place.country, countryCode = place.countryCode, region = place.region,
                    admin = place.admin, admin3 = place.admin3, latitude = lat, longitude = lon, elevation = null, timezone = "auto")
                p.edit().putFloat("namedLat", lat.toFloat()).putFloat("namedLon", lon.toFloat()).apply()
            }
        }
        if (next == card) return false
        // The list is read again, so that a change made meanwhile in the app is kept.
        val latest = store.load()
        val at = latest.indexOfFirst { it.current }
        if (at < 0) return false
        store.save(latest.toMutableList().also { it[at] = next }, store.loadSelected())
        return true
    }

    /**
     * While the app is on the screen: the precise position at once, then the system reports a new one after every
     * [FollowMetres] of movement, at most once a minute. Android tells from the motion sensors whether the device moves,
     * so the GPS rests while it stands still: on foot a new position comes about every four minutes, by train or car every
     * minute. Runs until the calling coroutine is cancelled.
     */
    @SuppressLint("MissingPermission")
    suspend fun follow(c: Context) {
        update(c, precise = true, fromBackground = false, minAgeMs = 50_000L)
        if (!foreground(c)) return
        val manager = c.getSystemService(LocationManager::class.java) ?: return
        val quality = if (precise(c)) LocationRequest.QUALITY_HIGH_ACCURACY else LocationRequest.QUALITY_BALANCED_POWER_ACCURACY
        val request = LocationRequest.Builder(60_000L).setQuality(quality).setMinUpdateIntervalMillis(60_000L).setMinUpdateDistanceMeters(FollowMetres).build()
        val fixes = kotlinx.coroutines.channels.Channel<android.location.Location>(kotlinx.coroutines.channels.Channel.CONFLATED)
        val listener = android.location.LocationListener { fixes.trySend(it) }
        try {
            manager.requestLocationUpdates(LocationManager.FUSED_PROVIDER, request, c.mainExecutor, listener)
        } catch (e: Exception) {
            return
        }
        try {
            for (l in fixes) lock.withLock {
                try {
                    val store = LocationStore(c)
                    val card = store.load().firstOrNull { it.current }
                    if (card != null) apply(c, store, card, DeviceFix(l.latitude, l.longitude, l.time))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                }
            }
        } finally {
            manager.removeUpdates(listener)
        }
    }

    /**
     * The position at a widget refresh: precise right after the refresh button of the widget; otherwise power-saving and
     * at most as often as the background refresh of the app (its interval in Settings).
     */
    suspend fun updateForWidget(c: Context, force: Boolean): Boolean =
        if (force) update(c, precise = true, fromBackground = true)
        else update(c, precise = false, fromBackground = true, minAgeMs = widgetMinAgeMs(BackgroundRefresh.effectiveMinutes(c)))
}

/** The shortest age of the last position before a widget refresh takes a new one: the interval of the background refresh, a minute less for the slack of the work. */
internal fun widgetMinAgeMs(intervalMinutes: Int): Long = if (intervalMinutes <= 0) 30 * 60_000L else maxOf(5, intervalMinutes - 1) * 60_000L

/** Time of the last position of the Current location, following background updates. */
@Composable internal fun rememberCurrentFixTime(): Long {
    val context = LocalContext.current
    val p = remember(context) { CurrentLocation.prefs(context) }
    var value by remember(p) { mutableLongStateOf(p.getLong("fixTime", 0L)) }
    DisposableEffect(p) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> value = p.getLong("fixTime", 0L) }
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}

/** "Current location · 14:20", or only "Current location" before the first position. */
internal fun currentLocationLabel(fixTime: Long): String {
    if (fixTime <= 0L) return uiText(sk.perun.weather.R.string.loc_current)
    val at = Instant.ofEpochMilli(fixTime).atZone(ZoneId.systemDefault())
    val today = at.toLocalDate() == java.time.LocalDate.now(ZoneId.systemDefault())
    val pattern = if (today) "HH:mm" else appPattern("d. M. HH:mm")
    return uiText(sk.perun.weather.R.string.loc_current_at, at.format(DateTimeFormatter.ofPattern(pattern, appLocale())))
}

/** Places in the pickers of widgets, notifications and refreshes: the Current location first, then the others in their order. */
internal fun pickerLocations(locations: List<Location>): List<Location> = locations.filter { it.current } + locations.filter { !it.current }

/** "Current location (Bratislava)" for the Current location, otherwise the name of the place. */
internal fun pickerName(l: Location): String = if (l.current) uiText(sk.perun.weather.R.string.loc_current_named, l.name) else l.name

/** A place in a list of check boxes: the Current location with the location mark of the app. */
@Composable internal fun PickerPlace(l: Location, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.material3.Text(pickerName(l))
        if (l.current) androidx.compose.material3.Icon(PerunIcons.Gps, null, androidx.compose.ui.Modifier.padding(start = 6.dp).size(16.dp), tint = androidx.compose.ui.graphics.Color(0xFF4FC3F7))
    }
}
