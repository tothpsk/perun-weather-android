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
import androidx.compose.runtime.saveable.rememberSaveable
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
private val EvWarn=Color(0xFFFFB74D)
private val EvAccent=Color(0xFF4FC3F7)
internal fun magnitudeColor(m: Double?)=Color(magnitudeArgb(m))

internal fun periodName(days: Int)=uiText(when (days) { 1 ->R.string.events_period_1; 3 ->R.string.events_period_3; else ->R.string.events_period_7 })
private val SourceSites=mapOf(EmscSource to "https://www.emsc-csem.org/",UsgsSource to "https://earthquake.usgs.gov/")
private val SourceNames=mapOf(EmscSource to "European-Mediterranean Seismological Centre (EMSC)",UsgsSource to "U.S. Geological Survey (USGS)")
private const val OsmSite="https://www.openstreetmap.org/copyright"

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
    fun stillShown(k: String)=k in visible
    fun done(k: String,ok: Boolean) { queued.remove(k); if (!ok) failed.add(k) }
}

/** The "Nearby events" tab of the Alerts screen: map, list title, scope chips, list with details in place, source. */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun NearbyEventsContent(location: Location,data: NearbyData?,failed: Boolean) {
    var scopeIndex by rememberSaveable { mutableIntStateOf(0) }
    val scope=QuakeScope.entries[scopeIndex]
    var selected by remember { mutableStateOf<String?>(null) }
    var focus by remember { mutableStateOf(MapFocus(null,null,0)) }
    var note by remember { mutableStateOf(false) }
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
    fun open(e: NearbyEvent?,zoom: Int?) { selected=e?.id; focus=MapFocus(e,zoom,focus.tick+1) }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        if (failed) Text(uiText(R.string.events_failed),color=EvWarn,fontSize=13.sp)
        data?.let { d ->
            val list=d.scope(scope)
            // A dot on the map opens its card; a grey one is in another scope, which is chosen with it.
            EventsMap(location,d,focus,onSelect={ id -> d.mapEvents.firstOrNull { it.id==id }?.let { e ->
                if (list?.any { it.id==id }!=true) QuakeScope.entries.firstOrNull { s -> d.scope(s)?.any { it.id==id }==true }?.let { scopeIndex=it.ordinal }
                open(e,null)
            } },onInfo={ note=true },modifier=Modifier.fillMaxWidth().height(250.dp).bringIntoViewRequester(mapView).clip(RoundedCornerShape(15.dp)).border(1.dp,EvEdge,RoundedCornerShape(15.dp)))
            ListTitle(uiText(R.string.events_list_title))
            ScopeChips(d,scope) { scopeIndex=it.ordinal }
            when {
                list==null ->Text(uiText(R.string.events_scope_failed),color=EvWarn,fontSize=13.sp)
                list.isEmpty() ->Text(if (scope==QuakeScope.Radius) uiText(R.string.events_empty,d.settings.radiusKm) else uiText(R.string.events_empty_scope),color=EvText,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                else ->list.forEach { e -> key(e.id) {
                    val place=resolver.places[placeKey(e.latitude,e.longitude)]
                    val shown=Modifier.onGloballyPositioned { resolver.seen(e,it.boundsInWindow().height>0f) }
                    Box(shown) {
                        if (e.id==selected) QuakeDetail(e,place,d,onClose={ open(null,null) },onZoom={ open(e,8); coroutines.launch { mapView.bringIntoView() } })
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

/** The opened card, built like the alert detail: coloured container, header with the pill, labelled sections, sources at the end. */
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun QuakeDetail(e: NearbyEvent,place: QuakePlace?,d: NearbyData,onClose: ()->Unit,onZoom: ()->Unit) {
    val c=magnitudeColor(e.magnitude)
    val view=remember { BringIntoViewRequester() }
    LaunchedEffect(e.id) { delay(80); view.bringIntoView() }
    val title=quakeTitle(e,place)
    CompositionLocalProvider(LocalContentColor provides EvText) {
    Column(Modifier.bringIntoViewRequester(view).fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(lerp(EvPanel,c,.08f)).border(1.dp,lerp(EvPanel,c,.45f),RoundedCornerShape(15.dp)).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        // A tap on the header closes the detail, as on the Warnings tab.
        Row(Modifier.fillMaxWidth().clickable(onClickLabel=uiText(R.string.alert_detail_close),onClick=onClose),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            QuakeGlyph(c,22.dp)
            Text(title,Modifier.weight(1f),fontSize=17.sp,fontWeight=FontWeight.Bold)
            val shape=RoundedCornerShape(50)
            Text(magnitudePill(e),Modifier.clip(shape).background(c.copy(alpha=.18f)).border(1.dp,c,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,fontWeight=FontWeight.Bold,color=c)
        }
        Section(uiText(R.string.events_detail_time)) {
            Text(DetailTime.format(e.time.atZone(d.zone)),fontSize=14.sp)
            Text(eventAgo(e.time,d.now),fontSize=13.sp,color=ForecastMuted)
        }
        Section(uiText(R.string.events_detail_location)) {
            val area=placeArea(place)
            if (place?.name?.isNotBlank()==true) Text(place.name,fontSize=14.sp)
            Text(area ?: e.title,fontSize=14.sp)
            if (area!=null && e.title.isNotBlank() && e.title!=title) Text(e.title,fontSize=13.sp,color=ForecastMuted)
            Text(positionText(e.latitude,e.longitude),fontSize=13.sp,color=ForecastMuted)
            Text(uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+cardinal(e.bearing),fontSize=13.sp,color=ForecastMuted)
        }
        e.depthKm?.let { Section(uiText(R.string.events_detail_depth)) { Text(uiText(R.string.ui_value_km_d66a9de4,it.roundToInt()),fontSize=14.sp) } }
        Section(uiText(R.string.events_detail_magnitude)) {
            Text(listOfNotNull(magnitudeText(e.magnitude),e.magType?.uppercase(appLocale())).joinToString(" "),fontSize=14.sp)
            magnitudeClass(e.magnitude)?.let { Text(uiText(it),fontSize=13.sp,color=ForecastMuted) }
        }
        e.felt?.let { Section(uiText(R.string.events_detail_felt)) { Text(uiQuantityText(R.plurals.events_felt_reports,it,it),fontSize=14.sp) } }
        if (e.tsunami) Section(uiText(R.string.events_detail_tsunami)) { Text(uiText(R.string.events_detail_tsunami_value),fontSize=14.sp) }
        Section(uiText(R.string.alert_detail_issuer)) {
            Text(linkText(SourceNames[e.source] ?: e.source,SourceSites[e.source]),fontSize=14.sp)
            if (place!=null) Text(linkText("OpenStreetMap Nominatim",OsmSite),fontSize=14.sp)
        }
        Section(uiText(R.string.alert_detail_sources)) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOfNotNull(e.source,if (place!=null) "OSM" else null).forEach { s -> val shape=RoundedCornerShape(50); Text(s,Modifier.clip(shape).border(1.dp,EvEdge,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,color=EvText) }
            }
        }
        val zoom=uiText(R.string.events_detail_zoom)
        Text(zoom,Modifier.clickable(onClickLabel=zoom,onClick=onZoom),fontSize=13.sp,color=EvAccent)
        val uri=LocalUriHandler.current
        e.url?.let { url -> val page=uiText(R.string.events_detail_page,e.source); Text(page,Modifier.clickable(onClickLabel=page) { uri.openUri(url) },fontSize=13.sp,color=EvAccent) }
        e.updated?.let { Text(uiText(R.string.alert_detail_updated,DetailTime.format(it.atZone(d.zone))),fontSize=12.sp,color=ForecastMuted) }
    }
    }
}
