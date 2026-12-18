package sk.perun.weather.ui

import sk.perun.weather.R

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.PI
import kotlin.math.sin

/** The Kp of NOAA now and whether the aurora can be seen at the place now. */
internal class AuroraNow(val kp:Int,val chance:Boolean)

/** The Aurora value of the widgets: it is prepared for the data of a place before the widget is drawn and read by them (the drawing functions do not know the place). */
internal object WidgetAurora {
    private val byData:MutableMap<OverviewData,AuroraNow> = Collections.synchronizedMap(WeakHashMap<OverviewData,AuroraNow>())
    suspend fun prepare(l:Location,enabled:Boolean,d:OverviewData) {
        val info=if(!enabled) null else try { withContext(Dispatchers.IO) { compute(l,d) } } catch(e:CancellationException) { throw e } catch(e:Exception) { null }
        if(info!=null) byData[d]=info else byData.remove(d)
    }
    private fun compute(l:Location,d:OverviewData):AuroraNow? {
        val now=Instant.now()
        val point=loadKp(now)?.at(now) ?: return null
        val kp=kpInt(point.kp)
        val sun=runCatching { SunMoonMath.position(now,l.latitude,l.longitude).sun }.getOrDefault(0.0)
        return AuroraNow(kp,auroraBlock(kp,neededKp(l.latitude,l.longitude),sun,d.cloud)==null)
    }
    fun chance(d:OverviewData):Boolean = byData[d]?.chance ?: false
    fun text(d:OverviewData):String = byData[d]?.let { it.kp.toString()+" Kp" } ?: "-"
}

internal fun widgetParamLabel(key:String):String = if(key=="aurora") uiText(R.string.tile_aurora) else Notifier.paramLabel(key)

/** The key of the icon of a value in a cell: snow for the rain while it snows, the aurora in its colours while there is a chance to see it. */
internal fun widgetCellKey(key:String,d:OverviewData):String =
    if(key=="rain" && WidgetRender.snowing(d)) "snow" else if(key=="aurora" && WidgetAurora.chance(d)) "aurora_on" else key

/** The aurora of the tile as a picture: in its colours when there is a chance, otherwise in [color]. */
internal fun auroraIconBitmap(chance:Boolean,color:Int,size:Int):Bitmap {
    val px=size.coerceAtLeast(1)
    val image=ImageBitmap(px,px)
    CanvasDrawScope().draw(Density(1f),LayoutDirection.Ltr,androidx.compose.ui.graphics.Canvas(image),Size(px.toFloat(),px.toFloat())) {
        val k=px/24f
        val line=GlyphLine*k
        val brush=if(chance) Brush.verticalGradient(AuroraGlow) else SolidColor(Color(color))
        val ribbon=Path()
        fun y(x:Float)=17f-2.2f*sin(((x-3f)/18f)*1.6f*PI.toFloat())
        var x=3f
        ribbon.moveTo(x*k,y(x)*k)
        while(x<21f) { x=minOf(21f,x+0.5f);ribbon.lineTo(x*k,y(x)*k) }
        drawPath(ribbon,brush,style=Stroke(line,cap=StrokeCap.Round,join=StrokeJoin.Round))
        val rays=listOf(4.4f to 9f,7.6f to 7f,10.8f to 10f,13.9f to 6f,17f to 8f,19.9f to 5f)
        for((rx,len) in rays) drawLine(brush,Offset(rx*k,(y(rx)-line/k/2f)*k),Offset(rx*k,(y(rx)-len)*k),line,StrokeCap.Round)
    }
    return image.asAndroidBitmap()
}
