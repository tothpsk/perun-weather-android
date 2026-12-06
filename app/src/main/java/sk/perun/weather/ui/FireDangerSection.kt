package sk.perun.weather.ui

import sk.perun.weather.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(role=Role.Button,onClickLabel=uiText(R.string.ui_strucny_popis_e8d7e5f7)) { info=true }
                .semantics { contentDescription=uiText(R.string.ui_strucny_popis_e8d7e5f7) },contentAlignment=Alignment.Center) {
                Text("\u24D8",color=ForecastMuted,fontSize=18.sp)
            }
        }
        Text(uiText(R.string.fire_danger_model_note),color=ForecastMuted,fontSize=12.sp)
        if (band==null || band.failed) {
            if (failed || band!=null) Text(uiText(R.string.fire_danger_failed),color=ForecastMuted,fontSize=13.sp)
        } else {
            FireDangerRow(band,zone,day) { d -> onDay(if (day==d) null else d) }
            band.days.firstOrNull { it.date==day }?.let { d -> d.values?.let { v -> FireDangerDetail(band,d.date,v,zone) { onDay(null) } } }
            Text("$EffisCredit (CC BY 4.0)",color=ForecastMuted,fontSize=11.sp)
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
    Box(Modifier.fillMaxWidth().drawWithContent {
        drawContent()
        timelineMarker(measurer,now,FdText,uiText(R.string.ui_teraz_e6989b57)+clock,0f,from,to,FdGutter.toPx(),TimelineAxisHeight.toPx())
    }) {
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.height(32.dp))
            Row(Modifier.fillMaxWidth().height(28.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.width(FdGutter),contentAlignment=Alignment.CenterStart) { GlyphIcon(Glyph.Fire,top?.let { Color(it.textArgb()) } ?: ForecastMuted,20.dp) }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    Canvas(Modifier.fillMaxSize()) {
                        val barH=14.dp.toPx(); val y=(size.height-barH)/2; val r=CornerRadius(barH/2); val w=size.width
                        drawRoundRect(FdTrack,Offset(0f,y),Size(w,barH),r)
                        clipPath(Path().apply { addRoundRect(RoundRect(0f,y,w,y+barH,r)) }) {
                            segments.forEach { s ->
                                val c=s.dangerClass ?: return@forEach
                                val alpha=if (day!=null && day!=s.date) .35f else 1f
                                val x0=s.start*w; val x1=s.end*w
                                drawRect(Color(c.argb).copy(alpha=alpha),Offset(x0,y),Size(x1-x0,barH))
                                c.outlineArgb(FireTrackArgb)?.let { o ->
                                    val sw=1.5.dp.toPx()
                                    drawRect(Color(o).copy(alpha=alpha),Offset(x0+sw/2,y+sw/2),Size(x1-x0-sw,barH-sw),style=Stroke(sw))
                                }
                            }
                        }
                        val total=Duration.between(from,to).toMillis().coerceAtLeast(1).toDouble()
                        marks.forEach { t ->
                            val dx=(Duration.between(from,t).toMillis()/total).toFloat()*w
                            drawLine(FdEdge.copy(alpha=.6f),Offset(dx,y),Offset(dx,y+barH),1.dp.toPx())
                        }
                        segments.firstOrNull { it.date==day }?.let { s ->
                            val x0=s.start*w; val x1=s.end*w; val e=1.5.dp.toPx()
                            drawRoundRect(FdAccent,Offset(x0-e,y-e),Size(x1-x0+2*e,barH+2*e),CornerRadius(4.dp.toPx()),style=Stroke(2.dp.toPx()))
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

/** A pill with its text in the middle; [minWidth] keeps the values of one column equally wide. */
@Composable private fun CentredPill(text: String,fill: Color,edge: Color,ink: Color,modifier: Modifier=Modifier,minWidth: Dp=0.dp,size: TextUnit=12.sp,bold: Boolean=true) {
    val shape=RoundedCornerShape(50)
    Box(modifier.clip(shape).background(fill).border(1.dp,edge,shape).heightIn(min=24.dp).widthIn(min=minWidth).padding(horizontal=10.dp,vertical=4.dp),
        contentAlignment=Alignment.Center) {
        Text(text,style=centred(size),color=ink,fontWeight=if (bold) FontWeight.Bold else FontWeight.Normal,maxLines=1,softWrap=false)
    }
}

/**
 * The opened day, in the structure of an opened warning: the flame badge of the class and the level pill; validity of
 * the day; the FWI and its indices with their classes and explanations; issuer, sources and the time of the data.
 */
@Composable private fun FireDangerDetail(band: FireDangerBand,date: LocalDate,v: FwiValues,zone: ZoneId,onClose: ()->Unit) {
    val c=fireDangerClass(v.fwi); val fill=Color(c.argb); val text=Color(c.textArgb())
    val shape=RoundedCornerShape(15.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(lerp(FdPanel,fill,.12f)).border(1.dp,lerp(FdEdge,text,.6f),shape).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        // A tap on the header closes the detail.
        Row(Modifier.fillMaxWidth().clickable(onClickLabel=uiText(R.string.alert_detail_close),onClick=onClose),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            val ink=Color(c.inkArgb())
            val badge=RoundedCornerShape(50)
            Row(Modifier.weight(1f,fill=false).clip(badge).background(fill).border(1.dp,c.outlineArgb()?.let { Color(it) } ?: fill,badge).heightIn(min=30.dp)
                .padding(start=8.dp,end=12.dp,top=4.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                GlyphIcon(Glyph.Fire,ink,20.dp)
                Text(uiText(c.label).replaceFirstChar { it.titlecase(appLocale()) },style=centred(15.sp),color=ink,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Spacer(Modifier.weight(1f))
            CentredPill(uiText(c.short).replaceFirstChar { it.titlecase(appLocale()) },fill.copy(alpha=.18f),text,text)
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
