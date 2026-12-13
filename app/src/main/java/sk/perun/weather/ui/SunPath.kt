package sk.perun.weather.ui

import java.time.Instant

/**
 * The Sun of the Sun tile on Now: where it stands at a given time, from the sunrise and the sunset of Open-Meteo.
 * The position is a length along the day arc in disc radii. 0 is the left end of the arc, on the horizon; a negative length
 * is below the horizon straight under that end; a length over arc is below the horizon under the right end.
 * The sunrise is the moment the upper edge of the disc touches the horizon (the centre is one radius below), the solar noon is
 * the middle between the sunrise and the sunset and the Sun stands at the top of the arc then; the sunset mirrors the sunrise.
 * The glow (1.9 radii) shows first, the disc follows, and the disc is fully above the horizon after RampSeconds.
 */
internal object SunPath {
    const val Glow=1.9
    const val LeadSeconds=300.0
    private const val Speed=(Glow-1.0)/LeadSeconds
    const val RampSeconds=2.0/Speed
    private fun Instant.sec()=epochSecond+nano/1e9
    private fun valid(rise:Instant?,set:Instant?)=rise!=null && set!=null && set.isAfter(rise)

    /** Length along the arc in disc radii, or null when neither the glow nor the disc is above the horizon. arc is the length of the whole arc. */
    fun position(now:Instant,rise:Instant?,set:Instant?,arc:Double):Double? {
        if(!valid(rise,set)) return null
        val t=now.sec();val r=rise!!.sec();val s=set!!.sec();val noon=(r+s)/2
        // A day shorter than the two ramps (polar edge): the plain movement from the sunrise to the sunset.
        if(noon-r<=RampSeconds) return if(t in r..s) arc*(t-r)/(s-r) else null
        return when {
            t<r-LeadSeconds || t>s+LeadSeconds -> null
            t<r+RampSeconds -> -1.0+(t-r)*Speed
            t<noon -> 1.0+(arc/2-1.0)*(t-(r+RampSeconds))/(noon-(r+RampSeconds))
            t<s-RampSeconds -> arc/2+(arc/2-1.0)*(t-noon)/((s-RampSeconds)-noon)
            else -> arc+1.0-(s-t)*Speed
        }
    }

    /** Seconds to the next redraw: often while the glow or the disc is at the horizon, otherwise once a minute (sooner when that begins). */
    fun tickSeconds(rise:Instant?,set:Instant?,now:Instant):Long {
        if(!valid(rise,set)) return 60
        val t=now.sec();val r=rise!!.sec();val s=set!!.sec()
        val windows=listOf((r-LeadSeconds) to (r+RampSeconds),(s-RampSeconds) to (s+LeadSeconds))
        if(windows.any { t>=it.first && t<=it.second }) return 5
        val next=windows.map { it.first-t }.filter { it>0 }.minOrNull() ?: return 60
        return Math.ceil(next.coerceIn(1.0,60.0)).toLong()
    }
}

/** A moment of the test switch of the debug build: a label and the time. */
internal class SunTestMoment(val label:String,val time:Instant)

/** Moments around the sunrise, the noon and the sunset for the long press on the Sun of the tile in the debug build. */
internal fun sunTestMoments(rise:Instant?,set:Instant?):List<SunTestMoment> {
    if(rise==null || set==null || !set.isAfter(rise)) return emptyList()
    val noon=rise.plusSeconds((set.epochSecond-rise.epochSecond)/2)
    return listOf(
        SunTestMoment("rise -4 min",rise.minusSeconds(240)),SunTestMoment("rise +1 min",rise.plusSeconds(60)),
        SunTestMoment("rise +4 min",rise.plusSeconds(240)),SunTestMoment("rise +9 min",rise.plusSeconds(540)),
        SunTestMoment("noon",noon),
        SunTestMoment("set -9 min",set.minusSeconds(540)),SunTestMoment("set -4 min",set.minusSeconds(240)),
        SunTestMoment("set -1 min",set.minusSeconds(60)),SunTestMoment("set +1 min",set.plusSeconds(60)),
        SunTestMoment("set +4 min",set.plusSeconds(240)),
    )
}
