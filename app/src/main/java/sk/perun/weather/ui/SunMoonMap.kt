package sk.perun.weather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import java.io.DataInputStream
import java.time.Instant
import kotlin.math.*
import kotlinx.coroutines.*

private fun landPath(input:DataInputStream):Path = with(input) {
    require(readInt()==0x4e454c31)
    val p=Path().apply { fillType=PathFillType.EvenOdd }
    repeat(readInt()) { repeat(readInt()) {
        repeat(readInt()) { i ->
            val x=180f+readFloat(); val y=90f-readFloat()
            if(i==0) p.moveTo(x,y) else p.lineTo(x,y)
        }
        p.close()
    } }
    p
}

@Composable internal fun SkyWorld(l:Location,time:Instant,modifier:Modifier,sun:@Composable (Modifier)->Unit,info:@Composable ()->Unit) {
    val assets=LocalContext.current.assets
    var land by remember(assets) { mutableStateOf<Path?>(null) }
    LaunchedEffect(assets) {
        land = withContext(Dispatchers.IO) { DataInputStream(assets.open("sky/ne_110m_land.bin").buffered()).use(::landPath) }
    }
    val world=remember(time) { SunMoonMath.world(time) }
    val light=remember(time,l) { SunMoonMath.position(time,l.latitude,l.longitude).illumination.roundToInt().coerceIn(0,100) }
    val pin=remember { PathParser().parsePathString("M18 46C15 42 2 28 2 18a16 16 0 0 1 32 0c0 10-13 24-16 28Z").toPath() }
    Box(modifier.padding(top=6.dp,bottom=23.5.dp),contentAlignment=Alignment.Center) {
        BoxWithConstraints(Modifier.layout { m,c -> val mw=c.maxWidth;val mh=if(c.hasBoundedHeight) c.maxHeight else (mw/2f).roundToInt();val r=(mw.toFloat()/mh).coerceIn(1.8f,2f);var w=mw;var h=(w/r).roundToInt();if(h>mh) { h=mh;w=(h*r).roundToInt() };val p=m.measure(Constraints.fixed(w,h));layout(w,h) { p.place(0,0) } }.clipToBounds()) {
            val w=maxWidth; val h=maxHeight
            fun x(lon:Double)=w*((lon+180)/360).toFloat()
            fun y(lat:Double)=h*((90-lat)/180).toFloat()
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Color(0xff172b40))
                scale(size.width/360f,size.height/180f,Offset.Zero) {
                    land?.let { drawPath(it,Color(0xff608579));drawPath(it,Color(0xff93adab),style=Stroke(0.4f)) }
                }
                val width=size.width;val height=size.height
                val grid=Color.White.copy(alpha=.24f)
                for(f in listOf(.25f,.5f,.75f)) drawLine(grid,Offset(width*f,0f),Offset(width*f,height),if(f==.5f) .6.dp.toPx() else .35.dp.toPx())
                val dash=PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(),2.dp.toPx()))
                for(lat in listOf(-66.56f,-23.44f,0f,23.44f,66.56f)) {
                    val yy=height*(90-lat)/180
                    drawLine(grid,Offset(0f,yy),Offset(width,yy),.5.dp.toPx(),pathEffect=if(lat==0f) null else dash)
                }
                val dec=Math.toRadians(world.sunLat);val limit=sin(Math.toRadians(-.833))
                val center=(world.sunLon+180)/360
                val night=Path()
                val half=DoubleArray(721) { i->
                    val lat=Math.toRadians(90.0-i*.25)
                    acos(((limit-sin(lat)*sin(dec))/(cos(lat)*cos(dec))).coerceIn(-1.0,1.0))/(2*PI)
                }
                for(k in -1..0) {
                    fun edge(i:Int,right:Boolean) {
                        val f=center+k+(if(right) 1-half[i] else half[i])
                        val px=width*f.coerceIn(0.0,1.0).toFloat();val py=height*i/720f
                        if(i==0 && !right) night.moveTo(px,py) else night.lineTo(px,py)
                    }
                    for(i in 0..720) edge(i,false)
                    for(i in 720 downTo 0) edge(i,true)
                    night.close()
                }
                drawPath(night,Color(0xb0080d20))
            }
            for(k in -1..1) {
                fun marker(lat:Double,lon:Double)=Modifier.absoluteOffset(x(lon)+w*k.toFloat()-9.dp,y(lat)-9.dp).size(18.dp)
                sun(marker(world.sunLat,world.sunLon))
                MoonGraphic(light,world.waxing,l.latitude<0,marker(world.moonLat,world.moonLon))
            }
            Canvas(Modifier.fillMaxSize()) {
                val factor=18.dp.toPx()/48f
                for(k in -1..1) translate(x(l.longitude).toPx()+size.width*k-18*factor,y(l.latitude).toPx()-46*factor) {
                    scale(factor,factor,Offset.Zero) {
                        drawPath(pin,Color(0xffe53935));drawPath(pin,Color.White,style=Stroke(2f,join=StrokeJoin.Round))
                        drawCircle(Color.White,6f,Offset(18f,18f))
                    }
                }
            }

        }
        Box(Modifier.align(Alignment.BottomEnd).offset(y=29.5.dp)) { info() }
    }
}
