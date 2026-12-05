package sk.perun.weather.ui

import sk.perun.weather.R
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private val FdPanel=Color(0xFF202833)
private val FdEdge=Color(0xFF4B586C)
private val FdText=Color(0xFFE8EAF0)
private val FdAccent=Color(0xFF4FC3F7)

internal fun dangerInk(c: FireDangerClass?): Color =
    if (c==null) ForecastMuted else Color(if (glyphOn(c.argb)==GlyphDark) 0xFF10131A else 0xFFFFFFFF)

/**
 * The fire danger section of the Alerts tab: the EFFIS model forecast for six days, as the chips of the FWI class and
 * as a grid of all indices (each coloured by its own EFFIS thresholds). Both share the opened [day]; the panel of the
 * day lists the class, FWI and the indices with a one-line explanation.
 */
@Composable internal fun FireDangerSection(band: FireDangerBand?,failed: Boolean,day: LocalDate?,onDay: (LocalDate?)->Unit,modifier: Modifier=Modifier) {
    var info by remember { mutableStateOf(false) }
    fun toggle(d: FireDangerDay) { if (d.values!=null) onDay(if (day==d.date) null else d.date) }
    Column(modifier.fillMaxWidth().padding(top=6.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(uiText(R.string.fire_danger_section_title),Modifier.weight(1f),color=FdText,fontSize=16.sp,fontWeight=FontWeight.Bold)
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(role=Role.Button,onClickLabel=uiText(R.string.ui_strucny_popis_e8d7e5f7)) { info=true }
                .semantics { contentDescription=uiText(R.string.ui_strucny_popis_e8d7e5f7) },contentAlignment=Alignment.Center) {
                Text("\u24D8",color=ForecastMuted,fontSize=18.sp)
            }
        }
        Text(uiText(R.string.fire_danger_model_note),color=ForecastMuted,fontSize=12.sp)
        if (band==null || band.failed) {
            if (failed || band!=null) Text(uiText(R.string.fire_danger_failed),color=ForecastMuted,fontSize=13.sp)
        } else {
            FireDangerChips(band,day) { toggle(it) }
            FireDangerGrid(band,day) { toggle(it) }
            band.days.firstOrNull { it.date==day }?.let { d -> d.values?.let { v -> FireDangerDayPanel(d.date,band.today,v) } }
                ?: Text(uiText(R.string.fire_danger_grid_hint),color=ForecastMuted,fontSize=12.sp)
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

/** Six chips (today and five days) in the colour of the FWI class with the short class name. */
@Composable private fun FireDangerChips(band: FireDangerBand,day: LocalDate?,onTap: (FireDangerDay)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        band.days.forEach { d ->
            val cls=d.dangerClass
            val bg=cls?.let { Color(it.argb) } ?: FdPanel
            val fg=dangerInk(cls)
            val label=dangerDayLabel(d.date,band.today)
            val spoken=label+": "+(cls?.let { uiText(it.label) } ?: uiText(R.string.fire_danger_none))
            val shape=RoundedCornerShape(10.dp)
            val selected=day==d.date
            Column(Modifier.weight(1f).clip(shape).background(bg).border(if (selected) 2.dp else 1.dp,if (selected) FdText else FdEdge.copy(alpha=if (cls==null) 1f else .4f),shape)
                .then(if (d.values!=null) Modifier.toggleable(value=selected,role=Role.Button,onValueChange={ onTap(d) }) else Modifier)
                .semantics(mergeDescendants=true) { contentDescription=spoken }.padding(vertical=6.dp,horizontal=2.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(1.dp)) {
                Text(label,Modifier.clearAndSetSemantics {},color=fg,fontSize=12.sp,fontWeight=FontWeight.Bold,maxLines=1)
                Text(cls?.let { uiText(it.short) } ?: "–",Modifier.clearAndSetSemantics {},color=fg,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis,lineHeight=12.sp)
            }
        }
    }
}

/** The grid: a column per day, a row per index, each cell in the EFFIS class colour of its index with the value. */
@Composable private fun FireDangerGrid(band: FireDangerBand,day: LocalDate?,onTap: (FireDangerDay)->Unit) {
    val cell=24.dp
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
        Column(Modifier.width(40.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Spacer(Modifier.height(18.dp))
            FwiIndex.entries.forEach { ix ->
                Box(Modifier.height(cell),contentAlignment=Alignment.CenterStart) { Text(ix.code,color=ForecastMuted,fontSize=11.sp,fontWeight=FontWeight.Bold,maxLines=1) }
            }
        }
        band.days.forEach { d ->
            val selected=day==d.date
            val shape=RoundedCornerShape(6.dp)
            val label=dangerDayLabel(d.date,band.today)
            val spoken=label+": "+(d.values?.let { v -> FwiIndex.entries.mapNotNull { ix -> ix.of(v)?.let { x -> ix.code+" "+ix.format(x)+" "+uiText(ix.classOf(x).label) } }.joinToString(", ") }
                ?: uiText(R.string.fire_danger_none))
            Column(Modifier.weight(1f).clip(shape).border(if (selected) 2.dp else 0.dp,if (selected) FdText else Color.Transparent,shape)
                .then(if (d.values!=null) Modifier.toggleable(value=selected,role=Role.Button,onValueChange={ onTap(d) }) else Modifier)
                .semantics(mergeDescendants=true) { contentDescription=spoken }.padding(if (selected) 2.dp else 0.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Box(Modifier.height(18.dp),contentAlignment=Alignment.Center) {
                    Text(label,Modifier.clearAndSetSemantics {},color=if (selected) FdText else ForecastMuted,fontSize=11.sp,fontWeight=FontWeight.Bold,maxLines=1)
                }
                FwiIndex.entries.forEach { ix ->
                    val x=d.values?.let { ix.of(it) }
                    val cls=x?.let { ix.classOf(it) }
                    Box(Modifier.fillMaxWidth().height(cell).clip(RoundedCornerShape(4.dp)).background(cls?.let { Color(it.argb) } ?: FdPanel),contentAlignment=Alignment.Center) {
                        val text=x?.let { ix.format(it) } ?: "–"
                        // The value only when it fits the cell.
                        var fits by remember(text) { mutableStateOf(true) }
                        Text(text,Modifier.clearAndSetSemantics {}.alpha(if (fits) 1f else 0f),color=dangerInk(cls),fontSize=11.sp,maxLines=1,softWrap=false,
                            overflow=TextOverflow.Clip,onTextLayout={ if (it.hasVisualOverflow) fits=false })
                    }
                }
            }
        }
    }
}

/** The opened day: class and FWI, then each index with its value, class and explanation. */
@Composable private fun FireDangerDayPanel(date: LocalDate,today: LocalDate,v: FwiValues) {
    val c=Color(fireDangerClass(v.fwi).argb)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(lerp(FdPanel,c,.10f)).border(1.dp,lerp(FdPanel,c,.5f),RoundedCornerShape(12.dp)).padding(10.dp),
        verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(dangerDayTitle(date,today),color=ForecastMuted,fontSize=12.sp)
            Text(dangerMainLine(v),color=FdText,fontSize=15.sp,fontWeight=FontWeight.Bold)
        }
        FwiIndex.entries.forEach { ix ->
            val x=ix.of(v) ?: return@forEach
            val cls=ix.classOf(x)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Box(Modifier.padding(top=4.dp).size(10.dp).clip(CircleShape).background(Color(cls.argb)).border(1.dp,FdEdge,CircleShape))
                Column(Modifier.weight(1f)) {
                    Text(ix.code+" "+ix.format(x)+" · "+uiText(cls.label),color=FdText,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                    Text(uiText(ix.explanation),color=ForecastMuted,fontSize=12.sp,lineHeight=15.sp)
                }
            }
        }
    }
}

/** The mini band of the Now tile: six small bars in the FWI class colours (today outlined); a tap on one opens that day. */
@Composable internal fun FireDangerMiniBand(band: FireDangerBand,onDay: (LocalDate)->Unit,modifier: Modifier=Modifier) {
    Row(modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
        band.days.forEach { d ->
            val cls=d.dangerClass
            val label=dangerDayLabel(d.date,band.today)
            Box(Modifier.weight(1f).height(18.dp).clickable(role=Role.Button) { onDay(d.date) }
                .semantics { contentDescription=label+": "+(cls?.let { uiText(it.label) } ?: uiText(R.string.fire_danger_none)) },contentAlignment=Alignment.Center) {
                val shape=RoundedCornerShape(3.dp)
                Box(Modifier.fillMaxWidth().height(9.dp).clip(shape).background(cls?.let { Color(it.argb) } ?: FdPanel)
                    .border(1.dp,if (d.date==band.today) FdText else FdEdge.copy(alpha=.6f),shape))
            }
        }
    }
}
