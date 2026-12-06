package sk.perun.weather.ui

import sk.perun.weather.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// The colours of the alerts overview panel (AlertsScreen.kt).
private val FdPanel=Color(FirePanelArgb)
private val FdTrack=Color(FireTrackArgb)
private val FdEdge=Color(0xFF4B586C)
private val FdText=Color(0xFFE8EAF0)
private val FdAccent=Color(0xFF4FC3F7)
private val FdGutter=28.dp
private const val DangerIssuer="Copernicus EMS – EFFIS"

/**
 * The fire danger section of the Alerts tab, in a panel like the alerts overview: one timeline row of six days in the
 * EFFIS class colours of the FWI, on the day axis of the alerts chart. A tap on a day opens its detail below the row
 * (as an opened warning); a tap on the header of the detail closes it. [day] is the opened day.
 */
@Composable internal fun FireDangerSection(band: FireDangerBand?,failed: Boolean,day: LocalDate?,onDay: (LocalDate?)->Unit,zone: ZoneId,modifier: Modifier=Modifier) {
    var info by remember { mutableStateOf(false) }
    AlertPanel(modifier=modifier) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(uiText(R.string.fire_danger_section_title),Modifier.weight(1f),fontSize=16.sp,fontWeight=FontWeight.Bold)
            // As AlertCounts in "Current alerts": no padding or box, so the glyph ends at the right content edge and
            // the row is as high as the title (both lines 24 sp). Compose still extends the touch target to 48 dp.
            Text("\u24D8",Modifier.clickable(role=Role.Button,onClickLabel=uiText(R.string.ui_strucny_popis_e8d7e5f7)) { info=true }
                .semantics { contentDescription=uiText(R.string.ui_strucny_popis_e8d7e5f7) },color=ForecastMuted,fontSize=18.sp)
        }
        if (band==null || band.failed) {
            if (failed || band!=null) Text(uiText(R.string.fire_danger_failed),color=ForecastMuted,fontSize=13.sp)
        } else {
            FireDangerRow(band,zone,day) { d -> onDay(if (day==d) null else d) }
            band.days.firstOrNull { it.date==day }?.let { d -> d.values?.let { v -> FireDangerDetail(band,d.date,v,zone) { onDay(null) } } }
        }
    }
    if (info) AlertDialog(onDismissRequest={ info=false },containerColor=FdPanel,titleContentColor=FdText,textContentColor=ForecastMuted,
        title={ Text(uiText(R.string.fire_danger_title)) },
        text={ Text(fireDangerInfo(),Modifier.verticalScroll(rememberScrollState())) },
        confirmButton={ TextButton(onClick={ info=false }) { Text(uiText(R.string.events_close),color=FdAccent) } })
}

/** The text of the (i): model forecast and where the warnings are, the indices, the scale and the source. */
internal fun fireDangerInfo(): String = listOf(
    uiText(R.string.fire_danger_info_model),
    FwiIndex.entries.joinToString("\n") { it.code+" – "+uiText(it.explanation) },
    uiText(R.string.fire_danger_info_scale),
    uiText(R.string.fire_danger_info_source)+"\n"+EffisCredit+" (CC BY 4.0)",
).joinToString("\n\n")

/**
 * The row of the timeline: the flame in the colour of the highest class, the bar of six day segments (a dark class with
 * a light outline), the white "now" marker and the day axis of the alerts chart. Each day is a button of its width.
 */
@Composable private fun FireDangerRow(band: FireDangerBand,zone: ZoneId,day: LocalDate?,onSelect: (LocalDate)->Unit) {
    val measurer=rememberTextMeasurer()
    val range=remember(band,zone) { dangerRange(band,zone) }; val from=range.first; val to=range.second
    val segments=remember(band,zone) { dangerSegments(band,zone) }
    val marks=remember(from,to,zone) { dayMarks(from,to,zone) }
    val now=Instant.now()
    val clock=DateTimeFormatter.ofPattern("HH:mm").format(now.atZone(zone))
    val top=segments.mapNotNull { it.dangerClass }.maxOrNull()
    var cursor by remember(band) { mutableStateOf<Instant?>(null) }
    // The cursor of the alerts chart: while the finger is down the blue line with its time and the class of the day
    // under it in the outlined label; a tap on a day still opens it.
    Box(Modifier.fillMaxWidth().timelineCursorInput(from,to,FdGutter) { cursor=it }.drawWithContent {
        drawContent()
        timelineMarker(measurer,now,FdText,uiText(R.string.ui_teraz_e6989b57)+clock,0f,from,to,FdGutter.toPx(),TimelineAxisHeight.toPx())
        cursor?.let { t ->
            val c=dangerDayAtTime(segments,from,to,t)?.dangerClass
            val line=c?.let { dangerClassName(it) to Color(it.textArgb()) } ?: (uiText(R.string.fire_danger_none) to ForecastMuted)
            timelineCursor(measurer,t,zone,listOf(line),from,to,FdGutter.toPx(),TimelineAxisHeight.toPx())
        }
    }) {
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.height(32.dp))
            Row(Modifier.fillMaxWidth().height(28.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.width(FdGutter),contentAlignment=Alignment.CenterStart) { GlyphIcon(Glyph.Fire,top?.let { Color(it.textArgb()) } ?: ForecastMuted,20.dp) }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    // As a row of the alerts chart: the track, the midnight lines, a capsule per day touching its
                    // neighbours (the others faded while one is open) and the open one outlined around its capsule.
                    Canvas(Modifier.fillMaxSize()) {
                        val barH=14.dp.toPx(); val y=(size.height-barH)/2; val r=CornerRadius(barH/2); val w=size.width; val gap=0f // the day capsules touch
                        drawRoundRect(FdTrack,Offset(0f,y),Size(w,barH),r)
                        val total=Duration.between(from,to).toMillis().coerceAtLeast(1).toDouble()
                        marks.forEach { t ->
                            val dx=(Duration.between(from,t).toMillis()/total).toFloat()*w
                            drawLine(FdEdge.copy(alpha=.6f),Offset(dx,y),Offset(dx,y+barH),1.dp.toPx())
                        }
                        segments.forEach { s ->
                            val c=s.dangerClass ?: return@forEach
                            val alpha=if (day!=null && day!=s.date) .35f else 1f
                            val (x0,x1)=dangerCapsule(s,w,gap)
                            drawRoundRect(Color(c.argb).copy(alpha=alpha),Offset(x0,y),Size(x1-x0,barH),r)
                            c.outlineArgb(FireTrackArgb)?.let { o ->
                                val sw=1.dp.toPx()
                                drawRoundRect(Color(o).copy(alpha=alpha),Offset(x0+sw/2,y+sw/2),Size(x1-x0-sw,barH-sw),CornerRadius((barH-sw)/2),style=Stroke(sw))
                            }
                        }
                        // The capsules touch, so the outline goes on top of all of them, else the next day hides it.
                        segments.firstOrNull { it.date==day && it.dangerClass!=null }?.let { s ->
                            val (x0,x1)=dangerCapsule(s,w,gap); val e=1.5.dp.toPx()
                            drawRoundRect(FdAccent,Offset(x0-e,y-e),Size(x1-x0+2*e,barH+2*e),CornerRadius(barH/2+e),style=Stroke(2.dp.toPx()))
                        }
                    }
                    Row(Modifier.fillMaxSize()) {
                        segments.forEach { s ->
                            val d=band.days.firstOrNull { it.date==s.date }
                            val spoken=dangerDayTitle(s.date,band.today)+": "+(s.dangerClass?.let { uiText(it.label) } ?: uiText(R.string.fire_danger_none))
                            Box(Modifier.weight((s.end-s.start).coerceAtLeast(.001f)).fillMaxHeight()
                                .then(if (d?.values!=null) Modifier.toggleable(value=day==s.date,role=Role.Button,onValueChange={ onSelect(s.date) }) else Modifier)
                                .semantics { contentDescription=spoken })
                        }
                    }
                }
            }
            TimelineAxis(from,to,marks,zone,band.today,FdGutter,uiText(R.string.fire_danger_timeline_hint))
        }
    }
}

/** Text centred in a pill or a circle: the line box trimmed to the glyphs, so it sits in the middle both ways. */
private fun centred(size: TextUnit)=TextStyle(fontSize=size,lineHeight=size,textAlign=TextAlign.Center,
    lineHeightStyle=LineHeightStyle(LineHeightStyle.Alignment.Center,LineHeightStyle.Trim.Both))

/** The class in the style of the level pill of a warning ("YELLOW"): the colour faded inside, its border and text. */
/** The short class name as in the level pill and the cursor label ("Nízke"). */
private fun dangerClassName(c: FireDangerClass)=uiText(c.short).replaceFirstChar { it.titlecase(appLocale()) }

@Composable private fun DangerLevelPill(c: FireDangerClass) {
    val ink=Color(c.textArgb()); val shape=RoundedCornerShape(50)
    Text(dangerClassName(c),Modifier.clip(shape).background(Color(c.argb).copy(alpha=.18f)).border(1.dp,ink,shape)
        .padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,fontWeight=FontWeight.Bold,color=ink,maxLines=1)
}

/** A pill with its text in the middle; [minWidth] keeps the values of one column equally wide. */
@Composable private fun CentredPill(text: String,fill: Color,edge: Color,ink: Color,modifier: Modifier=Modifier,minWidth: Dp=0.dp,size: TextUnit=12.sp,bold: Boolean=true) {
    val shape=RoundedCornerShape(50)
    Box(modifier.clip(shape).background(fill).border(1.dp,edge,shape).heightIn(min=24.dp).widthIn(min=minWidth).padding(horizontal=10.dp,vertical=4.dp),
        contentAlignment=Alignment.Center) {
        Text(text,style=centred(size),color=ink,fontWeight=if (bold) FontWeight.Bold else FontWeight.Normal,maxLines=1,softWrap=false)
    }
}

/**
 * The opened day, in the structure of an opened warning: the flame, the name and the level pill; validity of
 * the day; the FWI and its indices with their classes and explanations; issuer, sources and the time of the data.
 */
@Composable private fun FireDangerDetail(band: FireDangerBand,date: LocalDate,v: FwiValues,zone: ZoneId,onClose: ()->Unit) {
    val c=fireDangerClass(v.fwi); val fill=Color(c.argb); val text=Color(c.textArgb())
    val shape=RoundedCornerShape(15.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(lerp(FdPanel,fill,.12f)).border(1.dp,lerp(FdEdge,text,.6f),shape).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        // The header of an opened warning: the flame, the name, the level pill at the right edge; a tap closes it.
        Row(Modifier.fillMaxWidth().clickable(onClickLabel=uiText(R.string.alert_detail_close),onClick=onClose),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            GlyphIcon(Glyph.Fire,text,22.dp)
            Text(uiText(R.string.fire_danger_detail_title),Modifier.weight(1f),color=FdText,fontSize=17.sp,fontWeight=FontWeight.Bold)
            DangerLevelPill(c)
        }
        Section(uiText(R.string.alert_detail_validity)) {
            val start=date.atStartOfDay(zone).toInstant(); val end=date.plusDays(1).atStartOfDay(zone).toInstant(); val now=Instant.now()
            Canvas(Modifier.fillMaxWidth().padding(vertical=3.dp).height(6.dp)) {
                val r=CornerRadius(size.height/2); val length=Duration.between(start,end).toMillis().coerceAtLeast(1).toFloat()
                val done=(Duration.between(start,now).toMillis()/length).coerceIn(0f,1f)
                drawRoundRect(text.copy(alpha=.3f),cornerRadius=r)
                if (done>0f) drawRoundRect(text,size=Size(size.width*done,size.height),cornerRadius=r)
                if (done>0f && done<1f) drawLine(FdText,Offset(size.width*done,-2.dp.toPx()),Offset(size.width*done,size.height+2.dp.toPx()),1.5.dp.toPx())
            }
            Text(DateTimeFormatter.ofPattern(appPattern("EEE d. M. HH:mm"),appLocale()).format(start.atZone(zone))+" – 24:00",fontSize=14.sp)
            Text(when {
                now.isBefore(start) ->uiText(R.string.alert_starts_in,alertSpan(Duration.between(now,start)))
                now.isBefore(end) ->uiText(R.string.alert_ends_in,alertSpan(Duration.between(now,end)))
                else ->uiText(R.string.alert_ended)
            },fontSize=13.sp,color=ForecastMuted)
        }
        Section(uiText(R.string.fire_danger_details)) {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                FwiIndex.entries.forEach { ix ->
                    val x=ix.of(v) ?: return@forEach
                    val k=ix.classOf(x)
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.Top) {
                        CentredPill(ix.format(x),Color(k.argb),k.outlineArgb()?.let { Color(it) } ?: Color(k.argb),Color(k.inkArgb()),minWidth=56.dp,size=13.sp)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)) {
                            Text(ix.code+" · "+uiText(k.label),fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                            Text(uiText(ix.explanation),color=ForecastMuted,fontSize=12.sp,lineHeight=15.sp)
                        }
                    }
                }
            }
        }
        Section(uiText(R.string.alert_detail_issuer)) { Text(linkText(DangerIssuer,EffisSite),fontSize=14.sp) }
        Section(uiText(R.string.alert_detail_sources)) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("EFFIS","ECMWF").forEach { CentredPill(it,Color.Transparent,FdEdge,FdText,bold=false) }
            }
        }
        Text(uiText(R.string.alert_detail_updated,DateTimeFormatter.ofPattern(appPattern("d. M. HH:mm"),appLocale()).format(band.fetched.atZone(zone))),fontSize=12.sp,color=ForecastMuted)
    }
}
