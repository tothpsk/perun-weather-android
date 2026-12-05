package sk.perun.weather.ui

import sk.perun.weather.R

import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// Same dark panels as the Warnings tab; earthquakes in the magnitude colours (magnitudeArgb), never a warning level colour.
private val EvPanel=Color(0xFF202833)
private val EvEdge=Color(0xFF4B586C)
private val EvText=Color(0xFFE8EAF0)
private val EvAccent=Color(0xFF4FC3F7)
// The map box; the page gets the same number as CSS pixels (1 dp = 1 CSS px at the default zoom).
private const val MapHeightDp=250
internal fun magnitudeColor(m: Double?)=Color(magnitudeArgb(m))

internal fun periodName(days: Int)=uiText(when (days) { 1 ->R.string.events_period_1; 3 ->R.string.events_period_3; else ->R.string.events_period_7 })
private val SourceSites=mapOf(EmscSource to "https://www.emsc-csem.org/",UsgsSource to "https://earthquake.usgs.gov/")
private val SourceNames=mapOf(EmscSource to "European-Mediterranean Seismological Centre (EMSC)",UsgsSource to "U.S. Geological Survey (USGS)")

/** Settings of the Nearby events tab (Settings > Earthquakes), read again whenever they change. */
@Composable internal fun rememberNearbySettings(): NearbySettings {
    val context=LocalContext.current
    val prefs=remember(context) { NearbySettings.prefs(context) }
    var settings by remember { mutableStateOf(NearbySettings.read(prefs)) }
    DisposableEffect(prefs) {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { p,_ -> settings=NearbySettings.read(p) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return settings
}

@Composable private fun EventPanel(content: @Composable ColumnScope.()->Unit) {
    OutlinedCard(Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp),colors=CardDefaults.outlinedCardColors(containerColor=EvPanel,contentColor=EvText),border=BorderStroke(1.dp,EvEdge)) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}

/**
 * Place names of the cards on the screen: a card asks while it is visible, one worker looks them up one by one (cache
 * first, Nominatim at most once a second) and skips cards scrolled away meanwhile, so hundreds of Europe events never
 * turn into hundreds of requests.
 */
private class PlaceResolver {
    val places=mutableStateMapOf<String,QuakePlace?>()
    private val visible=HashSet<String>()
    private val queued=HashSet<String>()
    // Failed lookups (offline, server error) wait for the next visit of the tab, never a retry on every scroll frame.
    private val failed=HashSet<String>()
    val queue=Channel<NearbyEvent>(Channel.UNLIMITED)
    fun seen(e: NearbyEvent,shown: Boolean) {
        val k=placeKey(e.latitude,e.longitude)
        if (!shown) { visible.remove(k); return }
        visible.add(k)
        if (k !in places && k !in failed && queued.add(k)) queue.trySend(e)
    }
    // A tapped dot or an opened detail outside the list wants its place even without a card on the screen.
    private val wanted=HashSet<String>()
    fun want(e: NearbyEvent) {
        val k=placeKey(e.latitude,e.longitude)
        if (k in places || k in failed) return
        wanted.add(k)
        if (queued.add(k)) queue.trySend(e)
    }
    fun stillShown(k: String)=k in visible || k in wanted
    fun done(k: String,ok: Boolean) { queued.remove(k); wanted.remove(k); if (!ok) failed.add(k) }
}

/**
 * The "Nearby events" tab of the Alerts screen: map, list title, list with details in place, source. A tap on a dot shows
 * its popup; a tap on the popup or a long press opens the detail (for a grey dot outside the radius at the top of the list).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun NearbyEventsContent(location: Location,data: NearbyData?,failed: Boolean) {
    var selected by remember { mutableStateOf<String?>(null) }
    var focus by remember { mutableStateOf(MapFocus(null,null,0)) }
    var note by remember { mutableStateOf(false) }
    var tapped by remember { mutableStateOf<NearbyEvent?>(null) }; var tapTick by remember { mutableIntStateOf(0) }
    var outside by remember { mutableStateOf<NearbyEvent?>(null) }
    val mapView=remember { BringIntoViewRequester() }; val coroutines=rememberCoroutineScope()
    val context=LocalContext.current
    val resolver=remember { PlaceResolver() }
    LaunchedEffect(resolver) {
        val language=appLocale().language
        for (e in resolver.queue) {
            val k=placeKey(e.latitude,e.longitude)
            var ok=true
            if (resolver.stillShown(k)) {
                val (known,place)=withContext(Dispatchers.IO) { QuakePlaces.resolve(context,e.latitude,e.longitude,language) }
                if (known) resolver.places[k]=place else ok=false
            }
            resolver.done(k,ok)
        }
    }
    fun open(e: NearbyEvent?,zoom: Int?) { selected=e?.id; focus=MapFocus(e,zoom,focus.tick+1); if (e==null || e.id!=outside?.id) outside=null }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        // Same text as the empty Sea panel.
        if (failed) Text(uiText(R.string.events_failed),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        data?.let { d ->
            // The list shows the radius only; a dot on the map opens its card, a grey one (outside the radius) is only marked.
            val list=d.events
            val popup=tapped?.let { e -> quakePopupJson(e,resolver.places[placeKey(e.latitude,e.longitude)],DetailTime.format(e.time.atZone(d.zone)),tapTick) }
            EventsMap(location,d,focus,popup,onTap={ id -> d.mapEvents.firstOrNull { it.id==id }?.let { e -> tapped=e; tapTick++; resolver.want(e) } },
                onOpen={ id -> d.mapEvents.firstOrNull { it.id==id }?.let { e ->
                    open(e,null)
                    if (list.none { it.id==id }) { outside=e; resolver.want(e) }
                } },heightDp=MapHeightDp,modifier=Modifier.fillMaxWidth().height(MapHeightDp.dp).bringIntoViewRequester(mapView).border(1.dp,EvEdge,RoundedCornerShape(15.dp)))
            ListTitle(uiText(R.string.events_list_title))
            // A grey dot has no card: its detail stays above the list until it is closed.
            outside?.let { e -> key("outside:"+e.id) {
                QuakeDetail(e,resolver.places[placeKey(e.latitude,e.longitude)],d,onClose={ open(null,null) },onZoom={ open(e,8); coroutines.launch { mapView.bringIntoView() } })
            } }
            when {
                // Same text as the empty Sea panel.
                list.isEmpty() ->Text(uiText(R.string.events_empty,d.settings.radiusKm),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                else ->list.forEach { e -> key(e.id) {
                    val place=resolver.places[placeKey(e.latitude,e.longitude)]
                    val shown=Modifier.onGloballyPositioned { resolver.seen(e,it.boundsInWindow().height>0f) }
                    Box(shown) {
                        if (e.id==selected && outside==null) QuakeDetail(e,place,d,onClose={ open(null,null) },onZoom={ open(e,8); coroutines.launch { mapView.bringIntoView() } })
                        else QuakeCard(e,place,d) { open(e,6) }
                    }
                } }
            }
            SourceLine(d.sources) { note=true }
        }
    }
    if (note) AlertDialog(onDismissRequest={ note=false },containerColor=EvPanel,titleContentColor=EvText,textContentColor=ForecastMuted,
        title={ Text(uiText(R.string.events_note_title)) },text={ Text(uiText(R.string.events_note)) },
        confirmButton={ TextButton(onClick={ note=false }) { Text(uiText(R.string.events_close),color=EvAccent) } })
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
 * One observed event in the list: icon on the left, title and one line in the middle, the value on the right in the
 * event's colour. Generic, so fire detections and lightning can use it later.
 */
@Composable internal fun EventCard(icon: @Composable ()->Unit,color: Color,title: String,subtitle: String,value: String,onClick: ()->Unit) {
    Box(Modifier.clip(RoundedCornerShape(15.dp)).clickable(onClickLabel=title,onClick=onClick)) {
        EventPanel {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                icon()
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text(title,fontSize=15.sp,fontWeight=FontWeight.Bold,color=EvText,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(subtitle,fontSize=13.sp,color=ForecastMuted,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                Text(value,fontSize=17.sp,fontWeight=FontWeight.Bold,color=color)
            }
        }
    }
}

private val DetailTime get()=DateTimeFormatter.ofPattern(appPattern("d. M. HH:mm"),appLocale())

@Composable private fun QuakeCard(e: NearbyEvent,place: QuakePlace?,d: NearbyData,onClick: ()->Unit) {
    val color=magnitudeColor(e.magnitude)
    EventCard({ QuakeGlyph(color,24.dp) },color,quakeTitle(e,place),quakeSubtitle(e,place,d.now),magnitudeText(e.magnitude),onClick)
}

/** "M 2,8" or "2,8 ML": the magnitude pill of the detail header. */
internal fun magnitudePill(e: NearbyEvent): String = e.magType?.takeIf { it.isNotBlank() }?.let { magnitudeText(e.magnitude)+" "+it.uppercase(appLocale()) } ?: "M "+magnitudeText(e.magnitude)

/** One cell of the detail grid: a small glyph with the label in one row, the value under the label as in the alert detail. */
@Composable private fun DetailCell(glyph: Glyph,label: String,value: String,note: String?=null,modifier: Modifier=Modifier) {
    Row(modifier,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        GlyphIcon(glyph,ForecastMuted,14.dp,modifier=Modifier.padding(top=1.dp))
        Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(label,fontSize=12.sp,color=ForecastMuted,lineHeight=16.sp)
            Text(value,fontSize=14.sp)
            note?.let { Text(it,fontSize=12.sp,color=ForecastMuted) }
        }
    }
}

/** The cells of the detail, left column first: position, region, time / distance, depth, magnitude; felt and tsunami when given. */
// Its own names for the icons, so the cells can be tested without the Glyph enum (its paths need the Android runtime).
internal enum class QuakeIcon { Position, Region, Time, Distance, Depth, Magnitude, Felt, Tsunami }
private val QuakeIcon.glyph get()=when (this) {
    QuakeIcon.Position ->Glyph.QuakePin; QuakeIcon.Region ->Glyph.QuakeRegion; QuakeIcon.Time ->Glyph.QuakeTime; QuakeIcon.Distance ->Glyph.QuakeDistance
    QuakeIcon.Depth ->Glyph.QuakeDepth; QuakeIcon.Magnitude ->Glyph.SetQuake; QuakeIcon.Felt ->Glyph.QuakeFelt; QuakeIcon.Tsunami ->Glyph.Wave
}
internal data class QuakeCell(val icon: QuakeIcon,val label: String,val value: String,val note: String?=null)
internal fun quakeCells(e: NearbyEvent,place: QuakePlace?,time: String,direction: (Double)->String=::cardinal): Pair<List<QuakeCell>,List<QuakeCell>> {
    val left=listOf(
        QuakeCell(QuakeIcon.Position,uiText(R.string.events_detail_position),positionText(e.latitude,e.longitude,direction)),
        QuakeCell(QuakeIcon.Region,uiText(R.string.events_detail_region),placeArea(place) ?: e.title.ifBlank { "–" }),
        QuakeCell(QuakeIcon.Time,uiText(R.string.events_detail_time),time),
    )
    val right=listOf(
        QuakeCell(QuakeIcon.Distance,uiText(R.string.events_detail_distance),uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+direction(e.bearing)),
        QuakeCell(QuakeIcon.Depth,uiText(R.string.events_detail_depth),e.depthKm?.let { uiText(R.string.ui_value_km_d66a9de4,it.roundToInt()) } ?: "–"),
        QuakeCell(QuakeIcon.Magnitude,uiText(R.string.events_detail_magnitude),listOfNotNull(magnitudeText(e.magnitude),e.magType?.takeIf { it.isNotBlank() }?.uppercase(appLocale())).joinToString(" ")),
    )
    val felt=e.felt?.let { QuakeCell(QuakeIcon.Felt,uiText(R.string.events_detail_felt),uiQuantityText(R.plurals.events_felt_reports,it,it)) }
    val tsunami=if (e.tsunami) QuakeCell(QuakeIcon.Tsunami,uiText(R.string.events_detail_tsunami),uiText(R.string.events_detail_tsunami_value)) else null
    return (left+listOfNotNull(felt)) to (right+listOfNotNull(tsunami))
}

/** The opened card, in the container of the alert detail: header with the pill, class, a grid of two columns, buttons, sources. */
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun QuakeDetail(e: NearbyEvent,place: QuakePlace?,d: NearbyData,onClose: ()->Unit,onZoom: ()->Unit) {
    val c=magnitudeColor(e.magnitude)
    val view=remember { BringIntoViewRequester() }
    LaunchedEffect(e.id) { delay(80); view.bringIntoView() }
    val title=quakeTitle(e,place)
    val uri=LocalUriHandler.current
    CompositionLocalProvider(LocalContentColor provides EvText) {
    Column(Modifier.bringIntoViewRequester(view).fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(lerp(EvPanel,c,.08f)).border(1.dp,lerp(EvPanel,c,.45f),RoundedCornerShape(15.dp)).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            // A tap on the header closes the detail, as on the Alerts tab.
            Row(Modifier.fillMaxWidth().clickable(onClickLabel=uiText(R.string.alert_detail_close),onClick=onClose),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                QuakeGlyph(c,22.dp)
                Text(title,Modifier.weight(1f),fontSize=17.sp,fontWeight=FontWeight.Bold)
                val shape=RoundedCornerShape(50)
                Text(magnitudePill(e),Modifier.clip(shape).background(c.copy(alpha=.18f)).border(1.dp,c,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,fontWeight=FontWeight.Bold,color=c)
            }
            magnitudeClass(e.magnitude)?.let { Text(uiText(it),fontSize=13.sp,color=ForecastMuted) }
        }
        val (left,right)=quakeCells(e,place,DetailTime.format(e.time.atZone(d.zone)))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            listOf(left,right).forEach { column ->
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) { column.forEach { DetailCell(it.icon.glyph,it.label,it.value,it.note) } }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick=onZoom,Modifier.weight(1f),shape=RoundedCornerShape(50),border=BorderStroke(1.dp,EvAccent)) { Text(uiText(R.string.events_detail_zoom),color=EvAccent,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis) }
            e.url?.let { url -> OutlinedButton(onClick={ uri.openUri(url) },Modifier.weight(1f),shape=RoundedCornerShape(50),border=BorderStroke(1.dp,EvAccent)) { Text(e.source+" ↗",color=EvAccent,fontWeight=FontWeight.SemiBold,maxLines=1) } }
        }
        Section(uiText(R.string.alert_detail_issuer)) {
            Text(linkText(SourceNames[e.source] ?: e.source,SourceSites[e.source]),fontSize=14.sp)
        }
        Section(uiText(R.string.alert_detail_sources)) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                val shape=RoundedCornerShape(50)
                Text(e.source,Modifier.clip(shape).border(1.dp,EvEdge,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,color=EvText)
                // Credit for the place name; the map itself links the OpenStreetMap copyright.
                if (place!=null) Text("OpenStreetMap Nominatim",Modifier.clip(shape).border(1.dp,EvEdge,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,color=EvText)
            }
        }
        e.updated?.let { Text(uiText(R.string.alert_detail_updated,DetailTime.format(it.atZone(d.zone))),fontSize=12.sp,color=ForecastMuted) }
    }
    }
}
