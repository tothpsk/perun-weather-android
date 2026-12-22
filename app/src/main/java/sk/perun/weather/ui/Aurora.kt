package sk.perun.weather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** One 3-hour block of the planetary K index of NOAA SWPC: its start (UTC), the value and whether it was measured. */
internal class KpPoint(val time:Instant,val kp:Double,val observed:Boolean)

internal class AuroraKp(val points:List<KpPoint>,val loaded:Instant) {
    /** The block that contains the moment, or null when the list does not reach it. */
    fun at(now:Instant):KpPoint? = points.lastOrNull { !it.time.isAfter(now) }?.takeIf { now.epochSecond-it.time.epochSecond<3*3600 }
}

internal const val KpUrl="https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json"
private const val KpFreshSeconds=15*60L
private const val KpStaleSeconds=NetCache.StaleSpace

/** The JSON of NOAA: objects with time_tag (UTC, without a zone), kp and observed ("observed", "estimated", "predicted"). */
internal fun parseKp(text:String):List<KpPoint> {
    val a=JSONArray(text);val out=ArrayList<KpPoint>()
    for(i in 0 until a.length()) {
        val o=a.optJSONObject(i) ?: continue
        val kp=o.optDouble("kp",Double.NaN);if(!kp.isFinite()) continue
        val t=runCatching { LocalDateTime.parse(o.getString("time_tag")).toInstant(ZoneOffset.UTC) }.getOrNull() ?: continue
        out.add(KpPoint(t,kp.coerceIn(0.0,9.0),o.optString("observed")!="predicted"))
    }
    return out.sortedBy { it.time }
}

private fun kpFrom(bytes:ByteArray?,now:Instant):AuroraKp? =
    bytes?.let { b -> runCatching { AuroraKp(parseKp(String(b,Charsets.UTF_8)),now) }.getOrNull() }?.takeIf { it.points.isNotEmpty() }

/** The Kp list: 15 minutes from the cache, otherwise from NOAA; when NOAA fails, a list up to 6 hours old. Blocking. */
internal fun loadKp(now:Instant=Instant.now()):AuroraKp? {
    kpFrom(NetCache.read(KpUrl,KpFreshSeconds,honourInvalidation=true),now)?.let { return it }
    return try {
        val b=fetchBytes(KpUrl);val k=kpFrom(b,now)
        if(k!=null) NetCache.write(KpUrl,b)
        k ?: kpFrom(NetCache.read(KpUrl,KpStaleSeconds),now)
    } catch(e:Exception) { kpFrom(NetCache.read(KpUrl,KpStaleSeconds),now) }
}

// The geomagnetic north pole of the dipole (IGRF, about 2025).
private const val PoleLat=80.8
private const val PoleLon=-72.7
private fun rad(d:Double)=d*PI/180.0

/** Geomagnetic latitude of the dipole field, negative in the south. */
internal fun geomagneticLatitude(lat:Double,lon:Double):Double {
    val s=sin(rad(lat))*sin(rad(PoleLat))+cos(rad(lat))*cos(rad(PoleLat))*cos(rad(lon-PoleLon))
    return asin(s.coerceIn(-1.0,1.0))*180.0/PI
}

/** The Kp at which the aurora can be seen over the horizon of the place: about (66 - geomagnetic latitude) / 2; 10 means practically never. */
internal fun neededKp(lat:Double,lon:Double):Int = ((66.0-abs(geomagneticLatitude(lat,lon)))/2.0).roundToInt().coerceIn(0,10)

internal fun kpInt(kp:Double):Int = kp.roundToInt().coerceIn(0,9)

/** The colours of the NOAA scale of geomagnetic storms: Kp under 5, then G1 to G5. */
internal fun kpColor(kp:Int):Color = when {
    kp<5 -> Color(0xFF92D050)
    kp==5 -> Color(0xFFF6EB14)
    kp==6 -> Color(0xFFFFC800)
    kp==7 -> Color(0xFFFF9600)
    kp==8 -> Color(0xFFFF0000)
    else -> Color(0xFFC80000)
}

/** What keeps the aurora out of sight; null when it can be seen. */
internal enum class AuroraBlock { Weak, Day, Clouds }
internal fun auroraBlock(kp:Int,needed:Int,sunAltitude:Double,cloud:Double):AuroraBlock? = when {
    kp<needed -> AuroraBlock.Weak
    sunAltitude>-6.0 -> AuroraBlock.Day
    cloud.isFinite() && cloud>=75.0 -> AuroraBlock.Clouds
    else -> null
}

/** The aurora colours of the glyph when there is a chance: green at the ribbon, through teal to violet at the tips of the rays. */
internal val AuroraGlow=listOf(Color(0xFFB47CFF),Color(0xFF3FD8D0),Color(0xFF5CF2A0))
internal val AuroraOff=Color(0xFF8A94A6)
private val AuroraScaleOff=Color(0xFF4B586C)

/** The aurora of the tile, variant A: a wavy ribbon in the 24 grid with rays of different lengths rising from it; in one brush. */
@Composable internal fun AuroraGlyph(brush:Brush,size:Dp) {
    Canvas(Modifier.size(size)) {
        val k=this.size.minDimension/24f
        val line=GlyphLine*k
        val ribbon=Path()
        fun y(x:Float)=17f-2.2f*sin(((x-3f)/18f)*1.6f*PI.toFloat())
        var x=3f
        ribbon.moveTo(x*k,y(x)*k)
        while(x<21f) { x=minOf(21f,x+0.5f);ribbon.lineTo(x*k,y(x)*k) }
        drawPath(ribbon,brush,style=Stroke(line,cap=StrokeCap.Round,join=StrokeJoin.Round))
        val rays=listOf(4.4f to 9f,7.6f to 7f,10.8f to 10f,13.9f to 6f,17f to 8f,19.9f to 5f)
        for((rx,len) in rays) drawLine(brush,Offset(rx*k,(y(rx)-line/k/2f)*k),Offset(rx*k,(y(rx)-len)*k),line,StrokeCap.Round)
    }
}

/**
 * 64 x 40 dp as the UV and air quality tiles: the aurora 26 dp high, 4 dp, the Kp scale 0 to 9, 10 dp high with round ends, in the NOAA colours.
 * The white mark is the Kp the place needs, the dot the Kp now. Without a chance the glyph and the Kp 0 to 4 part of the scale are grey; G1 to G5 keep their colours.
 */
@Composable internal fun TkAuroraGraphic(kp:Int,needed:Int,chance:Boolean) {
    Column(Modifier.width(64.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        AuroraGlyph(if(chance) Brush.verticalGradient(AuroraGlow) else SolidColor(AuroraOff),26.dp)
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val r=size.height/2f
            val stops=(0..9).flatMap { i -> val c=if(chance || i>=5) kpColor(i) else AuroraScaleOff;listOf(i/10f to c,(i+1)/10f-0.0001f to c) }.toTypedArray()
            drawRoundRect(brush=Brush.horizontalGradient(*stops),cornerRadius=CornerRadius(r,r))
            val x=(r+(size.width-2*r)*kp/9f)
            if(needed<=9) { val nx=r+(size.width-2*r)*needed/9f;drawLine(Color.White,Offset(nx,-1.dp.toPx()),Offset(nx,size.height+1.dp.toPx()),1.5.dp.toPx(),StrokeCap.Round) }
            drawCircle(Color.White,r,Offset(x,size.height/2f))
            drawCircle(if(chance) kpColor(kp) else AuroraOff,r-1.5.dp.toPx(),Offset(x,size.height/2f))
        }
    }
}

/** The 27-day outlook of NOAA, weekly: the largest Kp of each day, in UTC days. */
internal const val KpOutlookUrl="https://services.swpc.noaa.gov/text/27-day-outlook.txt"
private const val OutlookFreshSeconds=6*3600L
private const val OutlookStaleSeconds=8*86400L
private val OutlookLine=Regex("""^\s*(\d{4})\s+([A-Za-z]{3})\s+(\d{1,2})\s+\d+\s+\d+\s+(\d)\s*$""")

/** Lines such as "2026 Dec 15     155          8          3": the date, the radio flux, the Ap index and the largest Kp. */
internal fun parseKpOutlook(text:String):Map<java.time.LocalDate,Int> {
    val f=java.time.format.DateTimeFormatter.ofPattern("yyyy MMM d",java.util.Locale.ENGLISH)
    return text.lineSequence().mapNotNull { line -> OutlookLine.find(line)?.let { m ->
        runCatching { java.time.LocalDate.parse(m.groupValues[1]+" "+m.groupValues[2]+" "+m.groupValues[3].toInt(),f) to m.groupValues[4].toInt().coerceIn(0,9) }.getOrNull()
    } }.toMap()
}

/** The outlook from the cache for 6 hours, otherwise from NOAA; when NOAA fails, one up to 8 days old. Blocking. */
internal fun loadKpOutlook():Map<java.time.LocalDate,Int> {
    fun from(b:ByteArray?)=b?.let { runCatching { parseKpOutlook(String(it,Charsets.UTF_8)) }.getOrNull() }?.takeIf { it.isNotEmpty() }
    from(NetCache.read(KpOutlookUrl,OutlookFreshSeconds,honourInvalidation=true))?.let { return it }
    return try { val b=fetchBytes(KpOutlookUrl);val o=from(b);if(o!=null) NetCache.write(KpOutlookUrl,b);o ?: from(NetCache.read(KpOutlookUrl,OutlookStaleSeconds)) ?: emptyMap() }
    catch(e:Exception) { from(NetCache.read(KpOutlookUrl,OutlookStaleSeconds)) ?: emptyMap() }
}

/** The Kp scale 0 to 9 of the tile, as high as the modifier: the white mark at the Kp the place needs, the dot at [kp]. */
@Composable internal fun AuroraKpScale(kp:Int,needed:Int,chance:Boolean,modifier:Modifier,alpha:Float=1f) {
    Canvas(modifier) {
        val r=size.height/2f
        val stops=(0..9).flatMap { i -> val c=(if(chance || i>=5) kpColor(i) else AuroraScaleOff).copy(alpha=alpha);listOf(i/10f to c,(i+1)/10f-0.0001f to c) }.toTypedArray()
        drawRoundRect(brush=Brush.horizontalGradient(*stops),cornerRadius=CornerRadius(r,r))
        val w=size.width-2*r
        if(needed<=9) { val nx=r+w*needed/9f;drawLine(Color.White,Offset(nx,-1.dp.toPx()),Offset(nx,size.height+1.dp.toPx()),1.5.dp.toPx(),StrokeCap.Round) }
        val x=r+w*kp/9f
        drawCircle(Color.White.copy(alpha=alpha),r+1.dp.toPx(),Offset(x,r))
        drawCircle((if(chance) kpColor(kp) else AuroraOff).copy(alpha=alpha),r-.5.dp.toPx(),Offset(x,r))
    }
}
