import sys
UI='app/src/main/java/sk/perun/weather/ui/'
G=UI+'OverviewTileGraphics.kt'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new):
    s=load(path); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:100])); return
    files[path]=s.replace(old,new)
def between(path,start,end,new):
    s=load(path); a=s.find(start); b=s.find(end)
    if s.count(start)!=1 or s.count(end)!=1 or a>b: errors.append('%s: block not found once: %s .. %s'%(path,start[:60],end[:40])); return
    files[path]=s[:a]+new+s[b:]
def create(path,text): files[path]=text

create(UI+'SunPath.kt',r"""package sk.perun.weather.ui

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
""")

create('app/src/test/java/sk/perun/weather/ui/SunPathTest.kt',r"""package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SunPathTest {
    private val rise=Instant.parse("2026-12-13T06:00:00Z")
    private val set=Instant.parse("2026-12-13T18:00:00Z")
    private val noon=Instant.parse("2026-12-13T12:00:00Z")
    private val arc=20.0
    private fun at(t:Instant)=SunPath.position(t,rise,set,arc)

    @Test fun keyMomentsFollowOpenMeteo() {
        // The sunrise: the upper edge of the disc touches the horizon, the centre is one radius below it.
        assertEquals(-1.0,at(rise)!!,1e-9)
        // The solar noon, the middle of the sunrise and the sunset: the top of the arc.
        assertEquals(arc/2,at(noon)!!,1e-9)
        // The sunset mirrors the sunrise.
        assertEquals(arc+1.0,at(set)!!,1e-9)
        // The disc is fully above the horizon after the ramp, before the sunset the same time earlier.
        assertEquals(1.0,at(rise.plusMillis((SunPath.RampSeconds*1000).toLong()))!!,1e-3)
        assertEquals(arc-1.0,at(set.minusMillis((SunPath.RampSeconds*1000).toLong()))!!,1e-3)
    }

    @Test fun glowShowsFirst() {
        // Five minutes before the sunrise the top of the glow (1.9 radii) is at the horizon: the centre is 1.9 radii below it.
        assertEquals(-SunPath.Glow,at(rise.minusSeconds(300))!!,1e-9)
        assertNull(at(rise.minusSeconds(301)))
        assertNotNull(at(rise.minusSeconds(299)))
        // The disc (one radius) is still below the horizon while the glow already shows.
        assertTrue(at(rise.minusSeconds(120))!!<-1.0)
        assertNotNull(at(set.plusSeconds(299)));assertNull(at(set.plusSeconds(301)))
    }

    @Test fun movesOnlyForward() {
        var last=-100.0;var t=rise.minusSeconds(300)
        while(!t.isAfter(set.plusSeconds(300))) {
            val v=at(t)!!
            assertTrue("went back at $t",v>=last-1e-9);last=v;t=t.plusSeconds(30)
        }
    }

    @Test fun noDataNoSun() {
        assertNull(SunPath.position(noon,null,set,arc));assertNull(SunPath.position(noon,rise,null,arc))
        assertNull(SunPath.position(noon,set,rise,arc))
    }

    @Test fun veryShortDayMovesPlainly() {
        val r=Instant.parse("2026-12-13T12:00:00Z");val s=Instant.parse("2026-12-13T12:10:00Z")
        assertEquals(arc/2,SunPath.position(Instant.parse("2026-12-13T12:05:00Z"),r,s,arc)!!,1e-9)
        assertNull(SunPath.position(Instant.parse("2026-12-13T11:59:00Z"),r,s,arc))
    }

    @Test fun ticksOftenAtTheHorizonAndRarelyOtherwise() {
        assertEquals(5L,SunPath.tickSeconds(rise,set,rise))
        assertEquals(5L,SunPath.tickSeconds(rise,set,rise.minusSeconds(200)))
        assertEquals(5L,SunPath.tickSeconds(rise,set,set))
        assertEquals(60L,SunPath.tickSeconds(rise,set,noon))
        // Shortly before a window begins the tick waits only for it.
        assertEquals(20L,SunPath.tickSeconds(rise,set,rise.minusSeconds(320)))
        assertEquals(60L,SunPath.tickSeconds(null,set,noon))
    }

    @Test fun debugMoments() {
        assertTrue(sunTestMoments(null,set).isEmpty())
        val m=sunTestMoments(rise,set)
        assertEquals(10,m.size);assertEquals(noon,m[4].time)
        assertEquals(m.map { it.time },m.map { it.time }.sorted())
    }
}
""")

edit(G,'import androidx.compose.runtime.Composable\n','import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.LaunchedEffect\nimport androidx.compose.runtime.mutableStateOf\nimport androidx.compose.runtime.remember\nimport androidx.compose.foundation.gestures.detectTapGestures\nimport androidx.compose.material3.Text\nimport androidx.compose.ui.input.pointer.pointerInput\nimport androidx.compose.ui.platform.LocalContext\nimport androidx.compose.ui.unit.sp\nimport android.content.pm.ApplicationInfo\nimport kotlinx.coroutines.delay\n')
between(G,'// The day arc of the Sun and Moon widget (arc in SkyWidget.kt)','// Particles of the air quality tile',r"""// The day arc of the Sun and Moon widget (arc in SkyWidget.kt), with its colours and proportions: a faint arc over the horizon
// from the sunrise on the left to the sunset on the right. The part of the day that has passed is in the colour of the Sun
// and the Sun stands at its end; at night the arc stays empty.
// The Sun follows the clock of the phone, not the time of the loaded data, with the sunrise and the sunset of Open-Meteo (SunPath):
// the glow comes up from behind the horizon first, then the disc; at the sunset they go down behind it. The horizon is in front of the Sun.
// 64 x 40 dp; the dots, the Sun with its glow and the horizon grow with the width (drawn first for 58 dp), the track has
// the line of the tile graphics.
// In the debug build a long press on the arc steps through moments around the sunrise, the noon and the sunset, and back to the real time.
@Suppress("UNUSED_PARAMETER")
@Composable internal fun TkSunArc(sunrise:Instant?,sunset:Instant?,dataNow:Instant) {
    val live=remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(sunrise,sunset) {
        while(true) {
            live.value=Instant.now()
            delay(SunPath.tickSeconds(sunrise,sunset,live.value)*1000L)
        }
    }
    val debug=(LocalContext.current.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE)!=0
    val moments=remember(sunrise,sunset,debug) { if(debug) sunTestMoments(sunrise,sunset) else emptyList() }
    val pick=remember(sunrise,sunset) { mutableStateOf(0) }
    val press=if(moments.isNotEmpty()) Modifier.pointerInput(moments) { detectTapGestures(onLongPress={ pick.value=(pick.value+1)%(moments.size+1) }) } else Modifier
    Box(Modifier.size(64.dp,40.dp).then(press)) {
        Canvas(Modifier.size(64.dp,40.dp)) {
            val now=if(pick.value in 1..moments.size) moments[pick.value-1].time else live.value
            val w=size.width
            val q=w/58.dp.toPx()
            val base=size.height-3.dp.toPx()*q
            val r=min(w/2f-5.dp.toPx()*q,base-7.5.dp.toPx()*q).coerceAtLeast(1f)
            val cx=w/2f
            val thick=TileLine.toPx()
            val corner=Offset(cx-r,base-r)
            val box=Size(2*r,2*r)
            val horizon=maxOf(1.3.dp.toPx(),1.dp.toPx()*q)
            drawArc(Color(0x33FFFFFF),180f,180f,false,topLeft=corner,size=box,style=Stroke(thick,cap=StrokeCap.Round))
            drawLine(Color(0xFFBBC4D2),Offset(cx-r-5.dp.toPx()*q,base),Offset(cx+r+5.dp.toPx()*q,base),horizon,StrokeCap.Round)
            // The dots of the sunrise and the sunset first, so that the Sun is drawn over them.
            drawCircle(Color(0xFF66D17A),2.5.dp.toPx()*q,Offset(cx-r,base))
            drawCircle(Color(0xFFFF8F6B),2.5.dp.toPx()*q,Offset(cx+r,base))
            val d=maxOf(3.5.dp.toPx()*q,r*0.13f)
            val arcLength=(PI*r).toFloat()
            val along=SunPath.position(now,sunrise,sunset,PI*r/d)
            if(along!=null) {
                val l=(along*d).toFloat()
                val sweep=180f*(l.coerceIn(0f,arcLength)/arcLength)
                if(sweep>0f) drawArc(Color(0xFFFFD166),180f,sweep,false,topLeft=corner,size=box,style=Stroke(thick,cap=StrokeCap.Round))
                val pos=when {
                    l<0f -> Offset(cx-r,base-l)
                    l>arcLength -> Offset(cx+r,base+(l-arcLength))
                    else -> { val a=PI*(1-l/arcLength);Offset((cx+r*cos(a)).toFloat(),(base-r*sin(a)).toFloat()) }
                }
                // Nothing of the Sun below the horizon; the line of the horizon is drawn again over the Sun, so that it stands in front of it.
                clipRect(0f,0f,w,base) {
                    drawCircle(Color(0x55FFD166),d*1.9f,pos)
                    drawCircle(Color(0xFFFFD166),d,pos)
                }
                clipRect(pos.x-d*1.9f-1f,base-horizon,pos.x+d*1.9f+1f,base+horizon) {
                    drawLine(Color(0xFFBBC4D2),Offset(cx-r-5.dp.toPx()*q,base),Offset(cx+r+5.dp.toPx()*q,base),horizon,StrokeCap.Round)
                }
            }
        }
        if(pick.value in 1..moments.size) Text(moments[pick.value-1].label,fontSize=8.sp,color=Color(0xFFFFB74D),modifier=Modifier.align(Alignment.TopCenter))
    }
}

""")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
