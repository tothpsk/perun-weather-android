package sk.perun.weather.ui

import sk.perun.weather.R

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Same dark panels as the Warnings tab; earthquakes in a neutral purple, never a warning level colour.
private val EvPanel=Color(0xFF202833)
private val EvEdge=Color(0xFF4B586C)
private val EvText=Color(0xFFE8EAF0)
private val EvWarn=Color(0xFFFFB74D)
internal val QuakeColor=Color(0xFFCE93D8)

private fun periodName(days: Int)=uiText(when (days) { 1 ->R.string.events_period_1; 3 ->R.string.events_period_3; else ->R.string.events_period_7 })

@Composable private fun EventPanel(content: @Composable ColumnScope.()->Unit) {
    OutlinedCard(Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp),colors=CardDefaults.outlinedCardColors(containerColor=EvPanel,contentColor=EvText),border=BorderStroke(1.dp,EvEdge)) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}

/** The "Nearby events" tab of the Alerts screen: settings line, radar circle, list, source. */
@Composable internal fun NearbyEventsContent(data: NearbyData?,failed: Boolean,settings: NearbySettings,onSettings: (NearbySettings)->Unit) {
    var editing by remember { mutableStateOf(false) }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        EventSettings(settings,editing,{ editing=!editing },onSettings)
        if (failed) Text(uiText(R.string.events_failed),color=EvWarn,fontSize=13.sp)
        data?.let { d ->
            EventPanel { Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) { EventsRadar(d.events,d.settings.radiusKm,260.dp) } }
            if (d.events.isEmpty()) Text(uiText(R.string.events_empty,d.settings.radiusKm),color=EvText,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
            d.events.forEach { EventCard(it,d) }
            Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Text(uiText(R.string.events_source,d.source),color=ForecastMuted,fontSize=12.sp)
                Text(uiText(R.string.events_note),color=ForecastMuted,fontSize=12.sp)
            }
        }
    }
}

@Composable private fun EventSettings(s: NearbySettings,editing: Boolean,onToggle: ()->Unit,onChange: (NearbySettings)->Unit) {
    EventPanel {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(uiText(R.string.events_summary,s.radiusKm,magnitudeText(s.minMagnitude),periodName(s.days)),Modifier.weight(1f),fontSize=14.sp,color=EvText)
            TextButton(onClick=onToggle) { Text(uiText(if (editing) R.string.events_done else R.string.events_edit),color=Color(0xFF4FC3F7)) }
        }
        if (editing) {
            Text(uiText(R.string.events_radius),color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.Bold)
            PerunChips(NearbySettings.Radii.map { uiText(R.string.ui_value_km_d66a9de4,it) },NearbySettings.Radii.indexOf(s.radiusKm),{ onChange(s.copy(radiusKm=NearbySettings.Radii[it])) })
            Text(uiText(R.string.events_min_magnitude),color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.Bold)
            PerunChips(NearbySettings.Magnitudes.map { "M "+magnitudeText(it) },NearbySettings.Magnitudes.indexOf(s.minMagnitude),{ onChange(s.copy(minMagnitude=NearbySettings.Magnitudes[it])) })
            Text(uiText(R.string.events_period),color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.Bold)
            PerunChips(NearbySettings.Days.map { periodName(it) },NearbySettings.Days.indexOf(s.days),{ onChange(s.copy(days=NearbySettings.Days[it])) })
        }
    }
}

/** The circle of the storm tile: location cross in the centre, dashed ring at half the radius, north up. */
@Composable private fun EventsRadar(events: List<NearbyEvent>,radiusKm: Int,dimension: Dp) {
    val measurer=rememberTextMeasurer()
    Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(dimension).semantics { contentDescription=uiText(R.string.events_radar_description,radiusKm) }) {
            val center=Offset(size.width/2,size.height/2); val radius=size.width*.42f
            val dash=PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(),3.dp.toPx()))
            drawCircle(Color(0xFF141821),radius,center)
            drawCircle(EvEdge,radius,center,style=Stroke(1.dp.toPx()))
            drawCircle(EvEdge,radius/2,center,style=Stroke(1.dp.toPx(),pathEffect=dash))
            val north=measurer.measure(uiText(R.string.ui_s_8de0b3c4),TextStyle(color=EvText,fontSize=12.sp,fontWeight=FontWeight.Bold))
            drawText(north,topLeft=Offset(center.x-north.size.width/2f,center.y-radius-north.size.height-1.dp.toPx()))
            val half=measurer.measure(uiText(R.string.ui_value_km_d66a9de4,radiusKm/2),TextStyle(color=ForecastMuted,fontSize=11.sp))
            drawText(half,topLeft=Offset(center.x+radius/2+3.dp.toPx(),center.y-half.size.height-2.dp.toPx()))
            // Oldest first, so the newest point is drawn on top; a bigger point for a stronger earthquake.
            events.sortedBy { it.time }.forEach { e ->
                val r=(e.distanceKm/radiusKm).coerceIn(0.0,1.0)*radius; val a=e.bearing*PI/180
                val p=Offset(center.x+(r*sin(a)).toFloat(),center.y-(r*cos(a)).toFloat())
                val dot=(3.0+((e.magnitude ?: 2.0)-2.0).coerceIn(0.0,4.0)*1.2).dp.toPx()
                drawCircle(QuakeColor.copy(alpha=.3f),dot+2.dp.toPx(),p)
                drawCircle(QuakeColor,dot,p)
            }
            val k=6.dp.toPx(); val w=2.dp.toPx()
            drawLine(Color.White,Offset(center.x-k,center.y),Offset(center.x+k,center.y),w,StrokeCap.Round)
            drawLine(Color.White,Offset(center.x,center.y-k),Offset(center.x,center.y+k),w,StrokeCap.Round)
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            Canvas(Modifier.size(8.dp)) { drawCircle(QuakeColor) }
            Text(uiText(R.string.events_legend_quake),color=ForecastMuted,fontSize=12.sp)
        }
    }
}

/** A seismogram line, the earthquake mark of the list. */
@Composable private fun QuakeGlyph(color: Color,size: Dp) {
    Canvas(Modifier.size(size)) {
        val w=this.size.width; val h=this.size.height; val m=h/2
        val path=Path().apply {
            moveTo(0f,m); lineTo(w*.22f,m); lineTo(w*.32f,h*.25f); lineTo(w*.44f,h*.8f); lineTo(w*.56f,h*.12f); lineTo(w*.66f,h*.7f); lineTo(w*.76f,m); lineTo(w,m)
        }
        drawPath(path,color,style=Stroke(1.8.dp.toPx(),cap=StrokeCap.Round))
    }
}

@Composable private fun SourceTag(name: String) {
    val shape=RoundedCornerShape(50)
    Text(name,Modifier.clip(shape).border(1.dp,EvEdge,shape).padding(horizontal=8.dp,vertical=1.dp),fontSize=11.sp,color=ForecastMuted)
}

@Composable private fun EventCard(e: NearbyEvent,d: NearbyData) {
    EventPanel {
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
            QuakeGlyph(QuakeColor,22.dp)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(uiText(R.string.events_quake_title,magnitudeText(e.magnitude)),fontSize=15.sp,fontWeight=FontWeight.Bold,color=EvText)
                    SourceTag(e.source)
                }
                Text(eventLine(e,d.now),fontSize=13.sp,color=ForecastMuted)
            }
        }
    }
}
