package sk.perun.weather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
private const val KpStaleSeconds=6*3600L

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

/** The aurora of the tile, variant A: a wavy ribbon in the 24 grid with rays of different lengths rising from it. */
@Composable internal fun AuroraGlyph(color:Color,size:Dp) {
    Canvas(Modifier.size(size)) {
        val k=this.size.minDimension/24f
        val line=GlyphLine*k
        val ribbon=Path()
        fun y(x:Float)=17f-2.2f*sin(((x-3f)/18f)*1.6f*PI.toFloat())
        var x=3f
        ribbon.moveTo(x*k,y(x)*k)
        while(x<21f) { x=minOf(21f,x+0.5f);ribbon.lineTo(x*k,y(x)*k) }
        val stroke=Stroke(line,cap=StrokeCap.Round,join=StrokeJoin.Round)
        drawPath(ribbon,color,style=stroke)
        val rays=listOf(4.4f to 9f,7.6f to 7f,10.8f to 10f,13.9f to 6f,17f to 8f,19.9f to 5f)
        for((rx,len) in rays) drawLine(color,Offset(rx*k,(y(rx)-line/k/2f)*k),Offset(rx*k,(y(rx)-len)*k),line,StrokeCap.Round)
    }
}

/** 64 x 40 dp: the aurora 26 dp high, 4 dp, the Kp scale 0 to 9 in the NOAA colours with a mark at the Kp the place needs and the dot at the Kp now. */
@Composable internal fun TkAuroraGraphic(kp:Int,needed:Int,tint:Color) {
    Column(Modifier.width(64.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        AuroraGlyph(tint,26.dp)
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val r=size.height/2f;val cell=(size.width-2*r)/9f
            for(i in 0..9) {
                val left=if(i==0) 0f else r+(i-0.5f)*cell;val right=if(i==9) size.width else r+(i+0.5f)*cell
                drawRect(kpColor(i),Offset(left,1.5.dp.toPx()),Size(right-left,size.height-3.dp.toPx()))
            }
            if(needed<=9) { val nx=r+needed*cell;drawLine(Color.White,Offset(nx,0f),Offset(nx,size.height),1.5.dp.toPx(),StrokeCap.Round) }
            val x=r+kp*cell
            drawCircle(Color.White,r,Offset(x,size.height/2f))
            drawCircle(kpColor(kp),r-1.5.dp.toPx(),Offset(x,size.height/2f))
        }
    }
}
