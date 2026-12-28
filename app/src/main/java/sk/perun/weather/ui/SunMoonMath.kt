package sk.perun.weather.ui

import sk.perun.weather.R

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.*

internal data class SkyPoint(val time:Instant,val sun:Double,val moon:Double,val illumination:Double,val phase:Int)
// Low-precision geometric positions of the Sun and the Moon, the one place of these calculations. The Moon follows Meeus, Astronomical Algorithms, chapter 47.
internal object SunMoonMath {
    private fun rad(v:Double)=v*PI/180.0
    private fun deg(v:Double)=v*180.0/PI
    private fun norm(v:Double)=((v%360.0)+360.0)%360.0
    private fun altitude(ra:Double,dec:Double,jd:Double,lat:Double,lon:Double):Double {
        val t=(jd-2451545.0)/36525.0
        val sidereal=norm(280.46061837+360.98564736629*(jd-2451545.0)+.000387933*t*t-t*t*t/38710000.0+lon)
        val h=norm(sidereal-ra);val hour=rad(if(h>180) h-360 else h)
        return deg(asin((sin(rad(lat))*sin(rad(dec))+cos(rad(lat))*cos(rad(dec))*cos(hour)).coerceIn(-1.0,1.0)))
    }
    fun position(time:Instant,lat:Double,lon:Double):SkyPoint {
        require(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0)
        val (jd,sunRa,sunDec,moonRa,moonDec,elongation)=coordinates(time)
        return SkyPoint(time,altitude(sunRa,sunDec,jd,lat,lon),altitude(moonRa,moonDec,jd,lat,lon),(1-cos(rad(elongation)))/2*100,floor(elongation/45+.5).toInt()%8)
    }
    /**
     * Daylight between [from] and [to] (epoch seconds): the Sun above -0.833° (sunrise and sunset), checked every 5 minutes
     * with the crossing interpolated, the same calculation as the sunrise and sunset of the Sun and Moon screen. Every chart
     * draws its day bands from it.
     */
    fun daylight(from:Long,to:Long,lat:Double,lon:Double):List<Pair<Long,Long>> {
        if(to<=from || !lat.isFinite() || !lon.isFinite()) return emptyList()
        val out=ArrayList<Pair<Long,Long>>()
        var pt=from;var pv=position(Instant.ofEpochSecond(from),lat,lon).sun+0.833;var start=if(pv>=0) from else -1L
        var t=from
        while(t<to) {
            t=minOf(t+300,to);val v=position(Instant.ofEpochSecond(t),lat,lon).sun+0.833
            val cross={ pt+(-pv/(v-pv)*(t-pt)).toLong() }
            if(pv<0 && v>=0) start=cross() else if(pv>=0 && v<0) { if(start>=0) out+=start to cross();start=-1L }
            pv=v;pt=t
        }
        if(start>=0) out+=start to to
        return out
    }
    fun times(date:LocalDate,zone:ZoneId,days:Int,stepHours:Int):List<Instant> {
        require(days in 1..16 && stepHours in 1..6)
        val out=mutableListOf<Instant>();var t=date.atStartOfDay(zone).toInstant();val end=date.plusDays(days.toLong()).atStartOfDay(zone).toInstant()
        while(t<end) { out+=t;t=t.plusSeconds(stepHours*3600L) }
        return out
    }
    /** Moon altitude (geocentric) above its rise and set altitude 0.7275*HP-0.5667 degrees: the upper limb on the horizon with refraction (USNO). */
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
    fun phaseName(index:Int)=listOf(uiText(R.string.ui_nov_3e630d29),uiText(R.string.ui_dorastajuci_kosacik_8e90f090),uiText(R.string.ui_prva_stvrt_4ecd8721),uiText(R.string.ui_dorastajuci_mesiac_0d9af424),uiText(R.string.ui_spln_cc87a236),uiText(R.string.ui_cuvajuci_mesiac_4a6a004c),uiText(R.string.ui_posledna_stvrt_7a12e0f9),uiText(R.string.ui_cuvajuci_kosacik_03e67d5f))[index.mod(8)]

    private data class Coordinates(val jd:Double,val sunRa:Double,val sunDec:Double,val moonRa:Double,val moonDec:Double,val elongation:Double,val moonKm:Double)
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
    data class World(val sunLat:Double,val sunLon:Double,val moonLat:Double,val moonLon:Double,val waxing:Boolean) {
        private val dec=Math.toRadians(sunLat)
        private val vertical=sin(dec)
        private val horizontal=cos(dec)
        private val threshold=sin(Math.toRadians(-0.833))
        fun night(lat:Double,lon:Double):Boolean {
            val phi=Math.toRadians(lat)
            return sin(phi)*vertical+cos(phi)*horizontal*cos(Math.toRadians(lon-sunLon)) < threshold
        }
    }
    fun world(time:Instant):World {
        val (jd,sunRa,sunDec,moonRa,moonDec,elongation)=coordinates(time)
        val t=(jd-2451545.0)/36525.0
        val sidereal=norm(280.46061837+360.98564736629*(jd-2451545.0)+.000387933*t*t-t*t*t/38710000.0)
        fun longitude(ra:Double)=norm(ra-sidereal+180.0)-180.0
        return World(sunDec,longitude(sunRa),moonDec,longitude(moonRa),elongation<180.0)
    }
}
