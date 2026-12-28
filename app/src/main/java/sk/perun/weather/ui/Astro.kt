package sk.perun.weather.ui

import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class MoonDay(val rise: Instant?, val set: Instant?, val illumination: Int, val waxing: Boolean, val southern: Boolean)

// The positions of the Sun and the Moon come from SunMoonMath, the one place of these calculations.
internal object Astro {
    fun moonDay(dayStart: Instant, noon: Instant, lat: Double, lon: Double): MoonDay {
        val (rise, set) = SunMoonMath.moonRiseSet(dayStart, dayStart.plusSeconds(86400), lat, lon)
        val elongation = SunMoonMath.elongation(noon)
        val illumination = (((1 - cos(elongation * PI / 180.0)) / 2) * 100).roundToInt()
        return MoonDay(rise, set, illumination, elongation < 180, lat < 0)
    }

    // Port of pwSunVerticalPosition: +1 at solar noon, 0 at sunrise/sunset, -1 at midnight.
    fun sunVerticalPosition(rise: Instant?, set: Instant?, now: Instant, zone: ZoneId): Double? {
        if (rise == null || set == null || !set.isAfter(rise)) return null
        val day = now.atZone(zone).toLocalDate()
        val midnight = day.atStartOfDay(zone).toInstant()
        val nextMidnight = day.plusDays(1).atStartOfDay(zone).toInstant()
        if (rise.isBefore(midnight) || set.isAfter(nextMidnight)) return null
        fun span(a: Instant, b: Instant) = (b.toEpochMilli() - a.toEpochMilli()).toDouble()
        fun clamp(x: Double) = max(0.0, min(1.0, x))
        return when {
            !now.isBefore(rise) && !now.isAfter(set) -> sin(PI * clamp(span(rise, now) / span(rise, set)))
            now.isBefore(rise) ->
                if (!rise.isAfter(midnight)) null else -cos(PI * clamp(span(midnight, now) / span(midnight, rise)) / 2)
            else ->
                if (!nextMidnight.isAfter(set)) null else -sin(PI * clamp(span(set, now) / span(set, nextMidnight)) / 2)
        }
    }
}
