import pathlib
U='app/src/main/java/sk/perun/weather/ui/'
NL=chr(10)
def rd(p): return pathlib.Path(p).read_text(encoding='utf-8')
def wr(p,s): pathlib.Path(p).write_text(s,encoding='utf-8')
def cut(s,start,end,new):
    assert s.count(start)==1 and s.count(end)==1,(start,end)
    a=s.index(start);b=s.index(end);assert a<b
    return s[:a]+new+s[b:]
P=U+'SunMoonMath.kt'
s=rd(P)
old='// Direct port of chart.html astronomical helpers. Low-precision geometric positions.'
assert s.count(old)==1
s=s.replace(old,'// Low-precision geometric positions of the Sun and the Moon, the one place of these calculations. The Moon follows Meeus, Astronomical Algorithms, chapter 47.')
s=cut(s,'    fun moonEvents(','    fun phaseName(index:Int)',"""    /** Moon altitude (geocentric) above its rise and set altitude 0.7275*HP-0.5667 degrees: the upper limb on the horizon with refraction (USNO). */
    private fun moonAboveHorizon(time:Instant,lat:Double,lon:Double):Double {
        val c=coordinates(time)
        return altitude(c.moonRa,c.moonDec,c.jd,lat,lon)-(0.7275*deg(asin(6378.14/c.moonKm))-0.5667)
    }
    /** The first Moon rise and set between [start] and [end]: scanned every 10 minutes, the crossing interpolated. */
    fun moonRiseSet(start:Instant,end:Instant,lat:Double,lon:Double):Pair<Instant?,Instant?> {
        var previous=moonAboveHorizon(start,lat,lon);var t=start;var rise:Instant?=null;var set:Instant?=null
        while(t<end && (rise==null || set==null)) {
            val next=minOf(t.plusSeconds(600),end);val value=moonAboveHorizon(next,lat,lon)
            val crossing=if(value!=previous) t.plusMillis((-previous/(value-previous)*(next.toEpochMilli()-t.toEpochMilli())).toLong()) else next
            if(previous<0 && value>=0 && rise==null) rise=crossing
            if(previous>=0 && value<0 && set==null) set=crossing
            previous=value;t=next
        }
        return rise to set
    }
    fun moonEvents(date:LocalDate,zone:ZoneId,lat:Double,lon:Double):Pair<Instant?,Instant?> =
        moonRiseSet(date.atStartOfDay(zone).toInstant(),date.plusDays(1).atStartOfDay(zone).toInstant(),lat,lon)
    /** Angle Moon - Sun along the ecliptic in degrees, 0 at the new Moon and 180 at the full one. */
    fun elongation(time:Instant):Double=coordinates(time).elongation
    fun phaseIndex(time:Instant):Int=floor(elongation(time)/45+.5).toInt()%8
""")
s=cut(s,'    private data class Coordinates(','    data class World(',"""    private data class Coordinates(val jd:Double,val sunRa:Double,val sunDec:Double,val moonRa:Double,val moonDec:Double,val elongation:Double,val moonKm:Double)
    /** Ecliptic longitude and latitude of the Moon in degrees and its distance in km; t in Julian centuries from J2000. The main terms of Meeus, chapter 47 (example 47.a is a test), good to about 0.01 degree. */
    internal fun moonEcliptic(t:Double):Triple<Double,Double,Double> {
        val lp=norm(218.3164477+481267.88123421*t)
        val d=rad(norm(297.8501921+445267.1114034*t));val m=rad(norm(357.5291092+35999.0502909*t))
        val p=rad(norm(134.9633964+477198.8675055*t));val f=rad(norm(93.2720950+483202.0175233*t))
        val lon=lp+6.288774*sin(p)+1.274027*sin(2*d-p)+.658314*sin(2*d)+.213618*sin(2*p)-.185116*sin(m)-.114332*sin(2*f)+.058793*sin(2*d-2*p)+.057066*sin(2*d-p-m)+.053322*sin(2*d+p)+.045758*sin(2*d-m)-.040923*sin(m-p)-.034720*sin(d)-.030383*sin(m+p)+.015327*sin(2*d-2*f)-.012528*sin(p+2*f)+.010980*sin(p-2*f)+.010675*sin(4*d-p)+.010034*sin(3*p)+.008548*sin(4*d-2*p)
        val lat=5.128122*sin(f)+.280602*sin(p+f)+.277693*sin(p-f)+.173237*sin(2*d-f)+.055413*sin(2*d-p+f)+.046271*sin(2*d-p-f)+.032573*sin(2*d+f)+.017198*sin(2*p+f)+.009266*sin(2*d+p-f)+.008822*sin(2*p-f)
        val km=385000.56-20905.355*cos(p)-3699.111*cos(2*d-p)-2955.968*cos(2*d)-569.925*cos(2*p)+48.888*cos(m)-3.149*cos(2*f)+246.158*cos(2*d-2*p)-152.138*cos(2*d-m-p)-170.733*cos(2*d+p)-204.586*cos(2*d-m)-129.620*cos(p-m)+108.743*cos(d)+104.755*cos(p+m)
        return Triple(norm(lon),lat,km)
    }
    private fun coordinates(time:Instant):Coordinates {
        val jd=time.epochSecond/86400.0+2440587.5;val t=(jd-2451545.0)/36525.0;val eps=rad(23.439281)
        val mean=rad(norm(357.52911+35999.05029*t))
        val sunLon=norm(280.46646+36000.76983*t+(1.914602-.004817*t)*sin(mean)+.019993*sin(2*mean))
        val solarLon=rad(sunLon)
        val sunRa=norm(deg(atan2(cos(eps)*sin(solarLon),cos(solarLon))))
        val sunDec=deg(asin(sin(eps)*sin(solarLon)))
        val (moonLon,moonLat,moonKm)=moonEcliptic(t)
        val lr=rad(moonLon);val mb=rad(moonLat)
        val moonRa=norm(deg(atan2(sin(lr)*cos(eps)-tan(mb)*sin(eps),cos(lr))))
        val moonDec=deg(asin(sin(mb)*cos(eps)+cos(mb)*sin(eps)*sin(lr)))
        return Coordinates(jd,sunRa,sunDec,moonRa,moonDec,norm(moonLon-sunLon),moonKm)
    }
""")
wr(P,s)
wr(U+'Astro.kt',"""package sk.perun.weather.ui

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
""")
P=U+'Overview.kt'
s=rd(P)
start='private fun moonPhase(date:Instant):String {'
assert s.count(start)==1
a=s.index(start);b=s.index(NL+'}'+NL,a)+3
s=s[:a]+'private fun moonPhase(date:Instant):String = SunMoonMath.phaseName(SunMoonMath.phaseIndex(date))'+NL+s[b:]
wr(P,s)
print('p135 applied')
