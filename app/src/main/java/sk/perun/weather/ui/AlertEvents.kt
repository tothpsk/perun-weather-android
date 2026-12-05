package sk.perun.weather.ui

import sk.perun.weather.R

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// Same dark panels as the Warnings tab; earthquakes in the magnitude colours (magnitudeArgb), never a warning level colour.
private val EvPanel=Color(0xFF202833)
private val EvEdge=Color(0xFF4B586C)
private val EvText=Color(0xFFE8EAF0)
private val EvWarn=Color(0xFFFFB74D)
private val EvAccent=Color(0xFF4FC3F7)
internal fun magnitudeColor(m: Double?)=Color(magnitudeArgb(m))

private fun periodName(days: Int)=uiText(when (days) { 1 ->R.string.events_period_1; 3 ->R.string.events_period_3; else ->R.string.events_period_7 })
private val SourceSites=mapOf(EmscSource to "https://www.emsc-csem.org/",UsgsSource to "https://earthquake.usgs.gov/")

@Composable private fun EventPanel(open: Boolean=false,content: @Composable ColumnScope.()->Unit) {
    OutlinedCard(Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp),colors=CardDefaults.outlinedCardColors(containerColor=EvPanel,contentColor=EvText),border=BorderStroke(1.dp,if (open) Color(0xFF7E57C2) else EvEdge)) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}

/** The "Nearby events" tab of the Alerts screen: settings line, map, scope chips, list with details in place, source. */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun NearbyEventsContent(location: Location,data: NearbyData?,failed: Boolean,settings: NearbySettings,onSettings: (NearbySettings)->Unit) {
    var editing by remember { mutableStateOf(false) }
    var scopeIndex by rememberSaveable { mutableIntStateOf(0) }
    val scope=QuakeScope.entries[scopeIndex]
    var selected by remember { mutableStateOf<String?>(null) }
    var focus by remember { mutableStateOf(MapFocus(null,null,0)) }
    var note by remember { mutableStateOf(false) }
    val mapView=remember { BringIntoViewRequester() }; val coroutines=rememberCoroutineScope()
    fun open(e: NearbyEvent?,zoom: Int?) { selected=e?.id; focus=MapFocus(e,zoom,focus.tick+1) }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        EventSettings(settings,editing,{ editing=!editing },onSettings)
        if (failed) Text(uiText(R.string.events_failed),color=EvWarn,fontSize=13.sp)
        data?.let { d ->
            val list=d.scope(scope)
            // A dot on the map opens its card; a grey one is in another scope, which is chosen with it.
            EventsMap(location,d,focus,onSelect={ id -> d.mapEvents.firstOrNull { it.id==id }?.let { e ->
                if (list?.any { it.id==id }!=true) QuakeScope.entries.firstOrNull { s -> d.scope(s)?.any { it.id==id }==true }?.let { scopeIndex=it.ordinal }
                open(e,null)
            } },onInfo={ note=true },modifier=Modifier.fillMaxWidth().height(250.dp).bringIntoViewRequester(mapView).clip(RoundedCornerShape(15.dp)).border(1.dp,EvEdge,RoundedCornerShape(15.dp)))
            ScopeChips(d,scope) { scopeIndex=it.ordinal }
            when {
                list==null ->Text(uiText(R.string.events_scope_failed),color=EvWarn,fontSize=13.sp)
                list.isEmpty() ->Text(if (scope==QuakeScope.Radius) uiText(R.string.events_empty,d.settings.radiusKm) else uiText(R.string.events_empty_scope),color=EvText,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                else ->list.forEach { e -> key(e.id) {
                    QuakeCard(e,d,e.id==selected,onToggle={ open(if (e.id==selected) null else e,if (e.id==selected) null else 6) },onZoom={ open(e,8); coroutines.launch { mapView.bringIntoView() } })
                } }
            }
            SourceLine(d.sources) { note=true }
        }
    }
    if (note) AlertDialog(onDismissRequest={ note=false },containerColor=EvPanel,titleContentColor=EvText,textContentColor=ForecastMuted,
        title={ Text(uiText(R.string.events_note_title)) },text={ Text(uiText(R.string.events_note)) },
        confirmButton={ TextButton(onClick={ note=false }) { Text(uiText(R.string.events_close),color=EvAccent) } })
}

@Composable private fun ScopeChips(d: NearbyData,scope: QuakeScope,onScope: (QuakeScope)->Unit) {
    fun count(l: List<NearbyEvent>?)=l?.size?.toString() ?: "–"
    val labels=listOf(uiText(R.string.events_scope_radius,d.settings.radiusKm,count(d.events)),uiText(R.string.events_scope_europe,count(d.europe)),uiText(R.string.events_scope_world,magnitudeText(WorldMinMagnitude)))
    PerunChips(labels,scope.ordinal,{ onScope(QuakeScope.entries[it]) })
}

/** "EMSC · USGS (i)" centred: each name opens its site, (i) the note. Style of AttributionFooter. */
@Composable private fun SourceLine(sources: List<String>,onInfo: ()->Unit) {
    val uri=LocalUriHandler.current
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        sources.forEachIndexed { i,s ->
            if (i>0) Text(" · ",color=ForecastMuted,fontSize=12.sp)
            Text(s,Modifier.clickable { SourceSites[s]?.let { uri.openUri(it) } }.padding(vertical=8.dp),color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
        }
        val info=uiText(R.string.events_info)
        Box(Modifier.size(36.dp).clip(CircleShape).clickable(role=Role.Button,onClick=onInfo).semantics { contentDescription=info },contentAlignment=Alignment.Center) { InfoGlyph(ForecastMuted,16.dp) }
    }
}

@Composable private fun InfoGlyph(color: Color,size: Dp) {
    Canvas(Modifier.size(size)) {
        val w=1.5.dp.toPx(); val c=center; val r=this.size.width/2-w/2
        drawCircle(color,r,c,style=Stroke(w))
        drawLine(color,c.copy(y=c.y-r*.05f),c.copy(y=c.y+r*.5f),w,StrokeCap.Round)
        drawCircle(color,w*.7f,c.copy(y=c.y-r*.45f))
    }
}

@Composable private fun EventSettings(s: NearbySettings,editing: Boolean,onToggle: ()->Unit,onChange: (NearbySettings)->Unit) {
    EventPanel {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(uiText(R.string.events_summary,s.radiusKm,magnitudeText(s.minMagnitude),periodName(s.days)),Modifier.weight(1f),fontSize=14.sp,color=EvText)
            TextButton(onClick=onToggle) { Text(uiText(if (editing) R.string.events_done else R.string.events_edit),color=EvAccent) }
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

/**
 * One observed event in the list: icon on the left, title and line in the middle, the value on the right, all in the
 * event's colour; the detail opens in place. Generic, so fire detections and lightning can use it later.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun EventCard(icon: @Composable ()->Unit,color: Color,title: String,subtitle: String,value: String,open: Boolean,onToggle: ()->Unit,detail: @Composable ColumnScope.()->Unit) {
    val view=remember { BringIntoViewRequester() }
    LaunchedEffect(open) { if (open) { delay(80); view.bringIntoView() } }
    Box(Modifier.bringIntoViewRequester(view)) {
        EventPanel(open) {
            Row(Modifier.fillMaxWidth().clickable(onClick=onToggle),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                icon()
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text(title,fontSize=15.sp,fontWeight=FontWeight.Bold,color=EvText)
                    Text(subtitle,fontSize=13.sp,color=ForecastMuted)
                }
                Text(value,fontSize=17.sp,fontWeight=FontWeight.Bold,color=color)
            }
            if (open) detail()
        }
    }
}

private val DetailTime get()=DateTimeFormatter.ofPattern(appPattern("d. M. HH:mm"),appLocale())

@Composable private fun QuakeCard(e: NearbyEvent,d: NearbyData,open: Boolean,onToggle: ()->Unit,onZoom: ()->Unit) {
    val color=magnitudeColor(e.magnitude)
    EventCard({ QuakeGlyph(color,24.dp) },color,e.title.ifBlank { uiText(R.string.events_note_title) },eventLine(e,d.now),"M "+magnitudeText(e.magnitude),open,onToggle) {
        magnitudeClass(e.magnitude)?.let { Text(uiText(it),fontSize=13.sp,color=ForecastMuted) }
        val km=uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())
        val cells=listOfNotNull(
            uiText(R.string.events_detail_time) to DetailTime.format(e.time.atZone(d.zone)),
            uiText(R.string.events_detail_distance) to km+" "+cardinal(e.bearing),
            uiText(R.string.events_detail_position) to positionText(e.latitude,e.longitude),
            e.depthKm?.let { uiText(R.string.events_detail_depth) to uiText(R.string.ui_value_km_d66a9de4,it.roundToInt()) },
            uiText(R.string.events_detail_magnitude) to listOfNotNull(magnitudeText(e.magnitude),e.magType?.uppercase(appLocale())).joinToString(" "),
            e.felt?.let { uiText(R.string.events_detail_felt) to uiQuantityText(R.plurals.events_felt_reports,it,it) },
            if (e.tsunami) uiText(R.string.events_detail_tsunami) to uiText(R.string.events_detail_tsunami_value) else null,
        )
        cells.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                row.forEach { (label,value) -> Column(Modifier.weight(1f)) {
                    Text(label,fontSize=12.sp,color=ForecastMuted)
                    Text(value,fontSize=15.sp,fontWeight=FontWeight.Bold,color=EvText)
                } }
                if (row.size==1) Spacer(Modifier.weight(1f))
            }
        }
        val uri=LocalUriHandler.current
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick=onZoom,Modifier.weight(1f),border=BorderStroke(1.dp,EvAccent)) { Text(uiText(R.string.events_detail_zoom),color=EvAccent,fontWeight=FontWeight.SemiBold,maxLines=1) }
            e.url?.let { url -> OutlinedButton(onClick={ uri.openUri(url) },Modifier.weight(1f),border=BorderStroke(1.dp,EvAccent)) { Text(e.source+" ↗",color=EvAccent,fontWeight=FontWeight.SemiBold,maxLines=1) } }
        }
        val updated=e.updated?.let { DetailTime.format(it.atZone(d.zone)) }
        Text(listOfNotNull(if (updated!=null) uiText(R.string.events_detail_updated,e.source,updated) else e.source,uiText(R.string.events_detail_collapse)).joinToString(" · "),fontSize=11.sp,color=ForecastMuted)
    }
}
