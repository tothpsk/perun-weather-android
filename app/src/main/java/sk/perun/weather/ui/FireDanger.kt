package sk.perun.weather.ui

import sk.perun.weather.R

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.CompletableFuture

/**
 * Fire danger of the Alerts tab (a model forecast, not a warning): the EFFIS forecast of the Canadian Fire Weather Index (ECMWF), read for the
 * selected place with WMS GetFeatureInfo of the layer ecmwf.query (one request per day, about 0.5 s each).
 */
internal data class FwiValues(val fwi: Double,val isi: Double?,val bui: Double?,val ffmc: Double?,val dmc: Double?,val dc: Double?)

/**
 * The six EFFIS danger classes of the FWI with their official colours (GWIS current situation legend). A value on a
 * boundary belongs to the higher class (lower bound inclusive): 11.2 is moderate, 70 very extreme.
 */
internal enum class FireDangerClass(val argb: Long,val from: Double,val label: Int,val short: Int) {
    Low(0xFF9CFFC0,Double.NEGATIVE_INFINITY,R.string.fire_class_low,R.string.fire_class_low_short),
    Moderate(0xFFCDE24E,11.2,R.string.fire_class_moderate,R.string.fire_class_moderate_short),
    High(0xFFE6AC00,21.3,R.string.fire_class_high,R.string.fire_class_high_short),
    VeryHigh(0xFFD97010,38.0,R.string.fire_class_very_high,R.string.fire_class_very_high_short),
    Extreme(0xFFAD060E,50.0,R.string.fire_class_extreme,R.string.fire_class_extreme_short),
    VeryExtreme(0xFF3A0015,70.0,R.string.fire_class_very_extreme,R.string.fire_class_very_extreme_short),
}
internal fun fireDangerClass(fwi: Double): FireDangerClass = FireDangerClass.entries.last { fwi>=it.from }

/**
 * The indices of the Canadian FWI system in the order of the grid, with the official EFFIS class thresholds of each
 * (the lower bounds of moderate .. very extreme; a value on a boundary belongs to the higher class), the decimals shown
 * and the one-line explanation.
 */
internal enum class FwiIndex(val code: String,val bounds: List<Double>,val decimals: Int,val explanation: Int) {
    FWI("FWI",listOf(11.2,21.3,38.0,50.0,70.0),1,R.string.fwi_explain_fwi),
    ISI("ISI",listOf(3.2,5.0,7.5,13.4,26.8),1,R.string.fwi_explain_isi),
    BUI("BUI",listOf(24.2,40.7,73.3,133.1,193.1),0,R.string.fwi_explain_bui),
    FFMC("FFMC",listOf(82.7,86.1,89.2,93.0,96.0),0,R.string.fwi_explain_ffmc),
    DMC("DMC",listOf(15.7,27.9,53.1,83.6,160.7),0,R.string.fwi_explain_dmc),
    DC("DC",listOf(256.1,334.1,450.6,600.0,749.4),0,R.string.fwi_explain_dc);
    fun classOf(value: Double): FireDangerClass = FireDangerClass.entries[bounds.count { value>=it }]
    fun of(v: FwiValues): Double? = when (this) { FWI ->v.fwi; ISI ->v.isi; BUI ->v.bui; FFMC ->v.ffmc; DMC ->v.dmc; DC ->v.dc }
    /** The value as shown: FWI and ISI with one decimal below 100, the others whole. */
    fun format(value: Double,locale: Locale=appLocale()): String = String.format(locale,if (decimals==1 && value<100) "%.1f" else "%.0f",value)
}

private const val GwisWms="https://maps.effis.emergency.copernicus.eu/gwis"
/** Days of the band: today and the next five. */
internal const val DangerDays=6
/** A day of a place is cached for 6 hours (the forecast is computed once a day). */
internal const val DangerCacheSeconds=6*3600L

/**
 * GetFeatureInfo of the FWI forecast for one day: a 3x3 image of 0.1° around the place, the centre pixel. The position
 * is rounded to 0.01° so the URL, and with it the cache entry, is the same for a place and a day.
 */
internal fun fwiUrl(latitude: Double,longitude: Double,date: LocalDate): String {
    val lat=Math.round(latitude*100)/100.0; val lon=Math.round(longitude*100)/100.0
    fun n(x: Double)=String.format(Locale.ROOT,"%.2f",x)
    return "$GwisWms?service=WMS&version=1.1.1&request=GetFeatureInfo&layers=ecmwf.query&query_layers=ecmwf.query&styles=&srs=EPSG:4326"+
        "&bbox=${n(lon-0.05)},${n(lat-0.05)},${n(lon+0.05)},${n(lat+0.05)}&width=3&height=3&x=1&y=1&info_format=text/html&time=$date&feature_count=1"
}

private val FwiRow=Regex("<td>\\s*([^<]*?)\\s*</td>\\s*<td>\\s*([^<]*?)\\s*</td>",RegexOption.IGNORE_CASE)
/**
 * The values of the GetFeatureInfo table ("Fire Weather Index (FWI)" | 0.39...). Null when there is no table (a day
 * beyond the forecast gives an empty answer) or no FWI (-9999 over the sea or outside the model).
 */
internal fun parseFwi(html: String): FwiValues? {
    val values=FwiRow.findAll(html).associate { m ->
        val name=m.groupValues[1]
        val key=Regex("\\(([A-Z]+)\\)").find(name)?.groupValues?.get(1) ?: name
        key to m.groupValues[2].toDoubleOrNull()?.takeIf { it.isFinite() && it>-9000 }
    }
    val fwi=values["FWI"] ?: return null
    return FwiValues(fwi.coerceAtLeast(0.0),values["ISI"],values["BUI"],values["FFMC"],values["DMC"],values["DC"])
}

internal data class FireDangerDay(val date: LocalDate,val values: FwiValues?) {
    val dangerClass: FireDangerClass? get()=values?.let { fireDangerClass(it.fwi) }
}
/** The band of a place: [DangerDays] days from today in the place's time zone. */
internal class FireDangerBand(val latitude: Double,val longitude: Double,val today: LocalDate,val days: List<FireDangerDay>,val fetched: Instant) {
    val failed: Boolean get()=days.all { it.values==null }
}

/** The days of the band: today and the next five. */
internal fun dangerDates(today: LocalDate,count: Int=DangerDays): List<LocalDate> = (0 until count).map { today.plusDays(it.toLong()) }

/** One day, from the cache when it is there; null when the request or the parsing fails. */
internal fun loadDangerDay(latitude: Double,longitude: Double,date: LocalDate): FwiValues? = runCatching {
    val url=fwiUrl(latitude,longitude,date)
    parseFwi(String(NetCache.read(url,DangerCacheSeconds,honourInvalidation=true) ?: fetchBytes(url),Charsets.UTF_8))
}.getOrNull()

/** The band of a place: the days in parallel, on a background thread. */
internal fun loadDanger(l: Location,now: Instant=Instant.now(),count: Int=DangerDays): FireDangerBand {
    val zone=runCatching { ZoneId.of(l.timezone) }.getOrNull() ?: ZoneId.systemDefault()
    val today=now.atZone(zone).toLocalDate()
    val jobs=dangerDates(today,count).map { d -> d to CompletableFuture.supplyAsync { loadDangerDay(l.latitude,l.longitude,d) } }
    return FireDangerBand(l.latitude,l.longitude,today,jobs.map { (d,f) -> FireDangerDay(d,f.join()) },now)
}

/** "Dnes" for today, otherwise the short weekday of the app language with a capital letter ("Po", "Mon"). */
internal fun dangerDayLabel(date: LocalDate,today: LocalDate,locale: Locale=appLocale()): String =
    if (date==today) uiText(R.string.fire_danger_today)
    else DateTimeFormatter.ofPattern("EEE",locale).format(date).removeSuffix(".").replaceFirstChar { it.titlecase(locale) }
/** "Po 7. 12." in the title of the opened day. */
internal fun dangerDayTitle(date: LocalDate,today: LocalDate,locale: Locale=appLocale()): String =
    uiText(R.string.fire_danger_day_title,dangerDayLabel(date,today,locale)+" "+DateTimeFormatter.ofPattern(appPattern("d. M."),locale).format(date))
/** "Velmi vysoke · FWI 41,2". */
internal fun dangerMainLine(v: FwiValues,locale: Locale=appLocale()): String =
    uiText(fireDangerClass(v.fwi).label).replaceFirstChar { it.titlecase(locale) }+" · FWI "+String.format(locale,"%.1f",v.fwi)
/** "ISI 14,1 · BUI 72,0 · FFMC 91 · DMC 48 · DC 310": the components of the index, the codes without decimals. */
internal fun dangerComponents(v: FwiValues,locale: Locale=appLocale()): String = listOfNotNull(
    v.isi?.let { "ISI "+String.format(locale,"%.1f",it) },
    v.bui?.let { "BUI "+String.format(locale,"%.1f",it) },
    v.ffmc?.let { "FFMC "+String.format(locale,"%.0f",it) },
    v.dmc?.let { "DMC "+String.format(locale,"%.0f",it) },
    v.dc?.let { "DC "+String.format(locale,"%.0f",it) },
).joinToString(" · ")

/** A day of the fire danger row: its share of the timeline (0..1 from the first midnight to the last) and its class. */
internal data class DangerSegment(val date: LocalDate,val start: Float,val end: Float,val dangerClass: FireDangerClass?)

/** The timeline of the band: from the midnight of its first day to the midnight after its last, in [zone]. */
internal fun dangerRange(band: FireDangerBand,zone: ZoneId): Pair<Instant,Instant> {
    val first=band.days.firstOrNull()?.date ?: band.today
    val last=band.days.lastOrNull()?.date ?: band.today
    return first.atStartOfDay(zone).toInstant() to last.plusDays(1).atStartOfDay(zone).toInstant()
}

/** One segment per day, from midnight to midnight (a day of a clock change is an hour shorter or longer). */
internal fun dangerSegments(band: FireDangerBand,zone: ZoneId): List<DangerSegment> {
    val (from,to)=dangerRange(band,zone)
    val total=java.time.Duration.between(from,to).toMillis().coerceAtLeast(1).toDouble()
    fun frac(t: Instant)=(java.time.Duration.between(from,t).toMillis()/total).coerceIn(0.0,1.0).toFloat()
    return band.days.map { d -> DangerSegment(d.date,frac(d.date.atStartOfDay(zone).toInstant()),frac(d.date.plusDays(1).atStartOfDay(zone).toInstant()),d.dangerClass) }
}

/** The day under a tap at [fraction] of the row, or null outside the days. */
internal fun dangerDayAt(segments: List<DangerSegment>,fraction: Float): DangerSegment? =
    segments.firstOrNull { fraction>=it.start && fraction<it.end } ?: segments.lastOrNull()?.takeIf { fraction>=it.end && fraction<=1f }

/** The day under the cursor of the fire danger row at [t], the row spanning [from] to [to] (null outside it). */
internal fun dangerDayAtTime(segments: List<DangerSegment>,from: java.time.Instant,to: java.time.Instant,t: java.time.Instant): DangerSegment? {
    if (t.isBefore(from) || t.isAfter(to)) return null
    val total=java.time.Duration.between(from,to).toMillis().coerceAtLeast(1).toDouble()
    return dangerDayAt(segments,(java.time.Duration.between(from,t).toMillis()/total).toFloat())
}

/**
 * The capsule of a day on a row [width] px wide, as a bar of the alerts chart: its segment less half of [gap] at each
 * side (at least 1 px wide). The row uses no gap: each day is its own rounded bar and the rounded ends meet.
 */
internal fun dangerCapsule(s: DangerSegment,width: Float,gap: Float): Pair<Float,Float> {
    val x0=s.start*width+gap/2
    return x0 to maxOf(x0+1f,s.end*width-gap/2)
}

// Colours of the fire danger classes as text and lines on the dark panels (the Now tiles and the Alerts panels are
// 0xFF202833, the empty track of a timeline 0xFF2A3446). Contrast as WCAG 2: relative luminance of sRGB.
internal const val FirePanelArgb=0xFF202833L
internal const val FireTrackArgb=0xFF2A3446L
private const val InkLight=0xFFFFFFFFL
private const val InkDark=0xFF10131AL

internal fun luminanceOf(argb: Long): Double {
    fun ch(shift: Int): Double { val c=((argb shr shift) and 0xFF)/255.0; return if (c<=0.03928) c/12.92 else Math.pow((c+0.055)/1.055,2.4) }
    return 0.2126*ch(16)+0.7152*ch(8)+0.0722*ch(0)
}
internal fun contrastOf(a: Long,b: Long): Double {
    val x=luminanceOf(a); val y=luminanceOf(b)
    return (maxOf(x,y)+0.05)/(minOf(x,y)+0.05)
}

/**
 * The colour with its HSL lightness raised until it has [min] contrast on [background]: the same hue and saturation,
 * so a dark class stays recognisable (very extreme 0xFF3A0015 becomes a light crimson, extreme a light red).
 */
internal fun liftedFor(argb: Long,background: Long,min: Double): Long {
    if (contrastOf(argb,background)>=min) return argb
    val r=((argb shr 16) and 0xFF)/255.0; val g=((argb shr 8) and 0xFF)/255.0; val b=(argb and 0xFF)/255.0
    val hi=maxOf(r,g,b); val lo=minOf(r,g,b); val l0=(hi+lo)/2; val d=hi-lo
    val s=if (d==0.0) 0.0 else d/(1-Math.abs(2*l0-1))
    val h=when { d==0.0 ->0.0; hi==r ->60*(((g-b)/d).mod(6.0)); hi==g ->60*((b-r)/d+2); else ->60*((r-g)/d+4) }
    fun rgb(l: Double): Long {
        val c=(1-Math.abs(2*l-1))*s; val x=c*(1-Math.abs((h/60).mod(2.0)-1)); val m=l-c/2
        val (r1,g1,b1)=when ((h/60).toInt().coerceIn(0,5)) { 0 ->Triple(c,x,0.0); 1 ->Triple(x,c,0.0); 2 ->Triple(0.0,c,x); 3 ->Triple(0.0,x,c); 4 ->Triple(x,0.0,c); else ->Triple(c,0.0,x) }
        fun q(v: Double)=Math.round(((v+m)*255).coerceIn(0.0,255.0))
        return (0xFFL shl 24) or (q(r1) shl 16) or (q(g1) shl 8) or q(b1)
    }
    var l=l0
    while (l<1.0) { l=minOf(1.0,l+0.01); val c=rgb(l); if (contrastOf(c,background)>=min) return c }
    return InkLight
}

/** The class as text on the dark panels: its colour, lightened to 4.5:1 where it is too dark (extreme, very extreme). */
internal fun FireDangerClass.textArgb(): Long = liftedFor(argb,FirePanelArgb,4.5)
/** A light outline around a drawing in the class colour when the colour itself has less than 3:1 on [background]. */
internal fun FireDangerClass.outlineArgb(background: Long=FirePanelArgb): Long? = if (contrastOf(argb,background)<3.0) textArgb() else null
/** Text on a fill of the class colour: white or near black, whichever has more contrast. */
internal fun FireDangerClass.inkArgb(): Long = if (contrastOf(argb,InkLight)>=contrastOf(argb,InkDark)) InkLight else InkDark

/**
 * What the Now tile shows, in the layout of the other tiles: the number ("0,4") as the value, "FWI" as its unit, the
 * class name under it in the readable class colour, and the class colour for the fill of the flame.
 */
internal data class FireTileLook(val number: String,val unit: String,val dangerClass: FireDangerClass,val text: Long,val fill: Long)
internal fun fireTileLook(band: FireDangerBand?,locale: Locale=appLocale()): FireTileLook? {
    val v=band?.days?.firstOrNull { it.date==band.today }?.values ?: return null
    val c=fireDangerClass(v.fwi)
    return FireTileLook(FwiIndex.FWI.format(v.fwi,locale),"FWI",c,c.textArgb(),c.argb)
}
