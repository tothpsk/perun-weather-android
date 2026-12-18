import sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,n=1):
    s=load(path); k=s.count(old)
    if k!=n: errors.append('%s: expected %d, found %d: %s'%(path,n,k,old[:100])); return
    files[path]=s.replace(old,new)
U='app/src/main/java/sk/perun/weather/ui/'
W=U+'Widgets.kt'; S=U+'SixDayWidget.kt'; I=U+'WidgetIcons.kt'
edit(W,r'''val MeteoOptions=listOf(''',r'''val ParamOptions=Notifier.CurrentOptions+"aurora"
    val MeteoOptions=listOf(''')
edit(W,r'''.filter { it in Notifier.CurrentOptions }.distinct().take(4)''',r'''.filter { it in ParamOptions }.distinct().take(4)''')
edit(W,r'''val extraKey=w.extra.takeIf { it!="none" && it in Notifier.CurrentOptions }''',r'''val extraKey=w.extra.takeIf { it!="none" && it in PerunWidgets.ParamOptions }''')
edit(W,r'''fit(Notifier.paramLabel(extraKey),10f,false,room)''',r'''fit(widgetParamLabel(extraKey),10f,false,room)''')
edit(W,r'''"feels"->t(u,d.apparent)
        else->"-"''',r'''"feels"->t(u,d.apparent)
        "aurora"->WidgetAurora.text(d)
        else->"-"''')
edit(W,r'''if(key=="rain" && snowing(d)) "snow" else key''',r'''widgetCellKey(key,d)''',2)
edit(W,r'''fun glyph(key:String,x:Float,y:Float,size:Float) = pic(widgetParamIcon(key,pal.fg,''',r'''fun glyph(key:String,x:Float,y:Float,size:Float) = pic(widgetParamIcon(if(key=="aurora" && WidgetAurora.chance(d)) "aurora_on" else key,pal.fg,''')
edit(W,r'''if(data==null) { failed=true;continue }''',r'''if(data==null) { failed=true;continue }
                if("aurora" in cfg.params || cfg.extra=="aurora") WidgetAurora.prepare(l,auroraEnabled(l,sources.read(l)),data.first)''')
edit(W,r'''val options=Notifier.CurrentOptions
    val labels=options.map { Notifier.paramLabel(it) }''',r'''val options=PerunWidgets.ParamOptions
    val labels=options.map { widgetParamLabel(it) }''')
edit(W,r'''val extras=listOf("none")+options''',r'''val extras=listOf("none")+(if(kind.endsWith(".ClockWidget")) Notifier.CurrentOptions else options)''')
edit(W,r'''PerunChips(listOf(uiText(R.string.wg_none))+labels,''',r'''PerunChips(listOf(uiText(R.string.wg_none))+extras.drop(1).map { widgetParamLabel(it) },''')
edit(S,r'''"feels"->t(u,d.apparent)
        else->"-"''',r'''"feels"->t(u,d.apparent)
        "aurora"->WidgetAurora.text(d)
        else->"-"''')
edit(S,r'''if(key=="rain" && snowing) "snow" else key''',r'''if(key=="aurora") (if(WidgetAurora.chance(d)) "aurora_on" else "aurora") else if(key=="rain" && snowing) "snow" else key''')
edit(S,r'''val ex:OverviewExtra?=loadOverviewExtra(l,src.weatherModel)''',r'''val ex:OverviewExtra?=loadOverviewExtra(l,src.weatherModel)
        if("aurora" in cfg.params) WidgetAurora.prepare(l,auroraEnabled(l,src),d)''')
edit(I,r'''internal fun widgetIconBitmap(key:String,color:Int,size:Int,dp:Float=18f):Bitmap = glyphPicture(widgetGlyph(key),color,size,dp)''',r'''internal fun widgetIconBitmap(key:String,color:Int,size:Int,dp:Float=18f):Bitmap = if(key=="aurora" || key=="aurora_on") auroraIconBitmap(key=="aurora_on",color,size) else glyphPicture(widgetGlyph(key),color,size,dp)''')
files[U+'WidgetAurora.kt']=r'''package sk.perun.weather.ui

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
    fun text(d:OverviewData):String = byData[d]?.let { "Kp "+it.kp } ?: "-"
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
'''
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
