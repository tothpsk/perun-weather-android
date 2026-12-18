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

@Composable internal fun SkyWorld(l:Location,time:Instant,modifier:Modifier,sun:@Composable (Modifier)->Unit) {
    val assets=LocalContext.current.assets
    var land by remember(assets) { mutableStateOf<Path?>(null) }
    LaunchedEffect(assets) {
        land = withContext(Dispatchers.IO) { DataInputStream(assets.open("sky/ne_110m_land.bin").buffered()).use(::landPath) }
    }
    val world=remember(time) { SunMoonMath.world(time) }
    val light=remember(time,l) { SunMoonMath.position(time,l.latitude,l.longitude).illumination.roundToInt().coerceIn(0,100) }
    val pin=remember { PathParser().parsePathString("M18 46C15 42 2 28 2 18a16 16 0 0 1 32 0c0 10-13 24-16 28Z").toPath() }
    Box(modifier,contentAlignment=Alignment.Center) {
        BoxWithConstraints(Modifier.aspectRatio(2f).clipToBounds()) {
            val w=maxWidth; val h=maxHeight
            fun x(lon:Double)=w*((lon+180)/360).toFloat()
            fun y(lat:Double)=h*((90-lat)/180).toFloat()
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Color(0xff172b40))
                scale(size.width/360f,size.height/180f,Offset.Zero) {
                    land?.let { drawPath(it,Color(0xff608579));drawPath(it,Color(0xff93adab),style=Stroke(0.4f)) }
                }
                val step=size.height/360f
                val dec=Math.toRadians(world.sunLat)
                val limit=sin(Math.toRadians(-0.833))
                for(i in 0 until 360) {
                    val lat=Math.toRadians(89.75-i*0.5)
                    val c=(limit-sin(lat)*sin(dec))/(cos(lat)*cos(dec))
                    val half=acos(c.coerceIn(-1.0,1.0))/ (2*PI)
                    val center=(world.sunLon+180)/360
                    for(k in -1..0) {
                        val a=max(0.0,center+k+half);val b=min(1.0,center+k+1-half)
                        if(b>a) drawRect(Color(0xb0080d20),Offset(size.width*a.toFloat(),i*step),Size(size.width*(b-a).toFloat(),step))
                    }
                }
            }
            for(k in -1..1) {
                fun marker(lat:Double,lon:Double)=Modifier.absoluteOffset(x(lon)+w*k.toFloat()-11.dp,y(lat)-11.dp).size(22.dp)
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
    }
}
