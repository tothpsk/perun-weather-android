package sk.perun.weather.ui

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import sk.perun.weather.R

import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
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

internal fun periodName(days: Int)=uiText(when (days) { 1 ->R.string.events_period_1; 3 ->R.string.events_period_3; 14 ->R.string.events_period_14; else ->R.string.events_period_7 })
private val SourceSites=mapOf(EmscSource to "https://www.emsc-csem.org/",UsgsSource to "https://earthquake.usgs.gov/",LibreWxrSource to LibreWxrSite,
    EffisSource to EffisSite,FirmsSource to FirmsSite,GdacsSource to GdacsSite)
private val SourceNames=mapOf(EmscSource to "European-Mediterranean Seismological Centre (EMSC)",UsgsSource to "U.S. Geological Survey (USGS)")

/** One setting of the perun_events store, read again whenever the store changes. */
@Composable private fun <T> rememberEventsPref(read: (SharedPreferences)->T): T {
    val context=LocalContext.current
    val prefs=remember(context) { NearbySettings.prefs(context) }
    var value by remember { mutableStateOf(read(prefs)) }
    DisposableEffect(prefs) {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { p,_ -> value=read(p) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}
/** Area and earthquake settings of the Nearby events tab (Settings > Nearby events). */
@Composable internal fun rememberNearbySettings(): NearbySettings = rememberEventsPref { NearbySettings.read(it) }
/** Radius (the shared area) and period of lightning, Settings > Nearby events. */
@Composable internal fun rememberLightningSettings(): LightningSettings = rememberEventsPref { LightningSettings.read(it) }
/** Period and the low confidence filter of fires (Settings > Nearby events), the radius is the shared area. */
@Composable internal fun rememberFireSettings(): FireSettings = rememberEventsPref { FireSettings.read(it) }
/** Period and types of disasters (Settings > Nearby events), the radius is the shared area. */
@Composable internal fun rememberGdacsSettings(): GdacsSettings = rememberEventsPref { GdacsSettings.read(it) }
/** The tab of the Alerts screen, saved in perun_events; PerunApp holds it above the key(location) of the screen. */
@Composable internal fun rememberAlertsTab(): Pair<Int,(Int)->Unit> {
    val context=LocalContext.current
    val tab=rememberEventsPref { readAlertsTab(it) }
    return tab to { t: Int -> writeAlertsTab(NearbySettings.prefs(context),t) }
}
/** The selected types of the tab, saved in perun_events. */
@Composable internal fun rememberNearbyTypes(): Pair<Set<NearbyType>,(Set<NearbyType>)->Unit> {
    val context=LocalContext.current
    val types=rememberEventsPref { readTypes(it) }
    return types to { t: Set<NearbyType> -> writeTypes(NearbySettings.prefs(context),t) }
}

/** The sort and grouping of the list, saved in perun_events (and so in the settings backup). */
@Composable internal fun rememberEventOrder(): Pair<EventOrder,(EventOrder)->Unit> {
    val context=LocalContext.current
    val order=rememberEventsPref { readEventOrder(it) }
    return order to { o: EventOrder -> writeEventOrder(NearbySettings.prefs(context),o) }
}

@Composable private fun EventPanel(content: @Composable ColumnScope.()->Unit) {
    OutlinedCard(Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp),colors=CardDefaults.outlinedCardColors(containerColor=EvPanel,contentColor=EvText),border=BorderStroke(1.dp,EvEdge)) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}

/**
 * Place names of the cards on the screen: a card asks while it is visible, one worker looks them up one by one (cache
 * first, Nominatim at most once a second) and skips cards scrolled away meanwhile, so hundreds of Europe events never
 * turn into hundreds of requests. Earthquakes ask for their epicentre, storms for their centroid (stormPlacePoint).
 */
private class PlaceResolver {
    val places=mutableStateMapOf<String,QuakePlace?>()
    private val visible=HashSet<String>()
    private val queued=HashSet<String>()
    // Failed lookups (offline, server error) wait for the next visit of the tab, never a retry on every scroll frame.
    private val failed=HashSet<String>()
    val queue=Channel<Pair<Double,Double>>(Channel.UNLIMITED)
    fun seen(point: Pair<Double,Double>,shown: Boolean) {
        val k=placeKey(point.first,point.second)
        if (!shown) { visible.remove(k); return }
        visible.add(k)
        if (k !in places && k !in failed && queued.add(k)) queue.trySend(point)
    }
    // A tapped dot or an opened detail outside the list wants its place even without a card on the screen.
    private val wanted=HashSet<String>()
    fun want(point: Pair<Double,Double>) {
        val k=placeKey(point.first,point.second)
        if (k in places || k in failed) return
        wanted.add(k)
        if (queued.add(k)) queue.trySend(point)
    }
    fun stillShown(k: String)=k in visible || k in wanted
    fun done(k: String,ok: Boolean) { queued.remove(k); wanted.remove(k); if (!ok) failed.add(k) }
    fun place(point: Pair<Double,Double>)=places[placeKey(point.first,point.second)]
}

/** Where the place of a row is looked up: the epicentre, or the centroid of a storm on its grid. */
private fun NearbyItem.placePoint(): Pair<Double,Double> = when (this) {
    is NearbyItem.Quake ->event.latitude to event.longitude
    is NearbyItem.Lightning ->stormPlacePoint(storm)
    is NearbyItem.Fire ->firePlacePoint(fire)
    is NearbyItem.Disaster ->event.latitude to event.longitude
}
/** A cyclone is mostly over the sea and has its name, so it needs no place; the other items look theirs up. */
private fun NearbyItem.needsPlace()=(this as? NearbyItem.Disaster)?.event?.type!=GdacsType.Cyclone
private fun NearbyItem.target(): MapTarget = when (this) {
    is NearbyItem.Quake ->MapTarget(id,event.latitude,event.longitude,quakeDotPx(event.magnitude))
    is NearbyItem.Lightning ->MapTarget(id,storm.latitude,storm.longitude,8.0)
    is NearbyItem.Fire ->MapTarget(id,fire.latitude,fire.longitude,8.0)
    is NearbyItem.Disaster ->MapTarget(id,event.latitude,event.longitude,GdacsPx)
}
// How close a card and the zoom button fly: earthquakes in their wide radius, storms closer, fires closest.
private fun NearbyItem.cardZoom()=when (this) { is NearbyItem.Lightning ->8; is NearbyItem.Fire ->9; is NearbyItem.Disaster ->when (this.event.type) { GdacsType.Volcano ->8; GdacsType.Flood ->7; GdacsType.Cyclone ->5; GdacsType.Tsunami ->5 }; else ->6 }
private fun NearbyItem.detailZoom()=when (this) { is NearbyItem.Lightning ->10; is NearbyItem.Fire ->12; is NearbyItem.Disaster ->when (this.event.type) { GdacsType.Volcano ->10; GdacsType.Flood ->9; GdacsType.Cyclone ->6; GdacsType.Tsunami ->6 }; else ->9 }

/**
 * The "Nearby events" tab of the Alerts screen: map, type pills, list title, one list of the selected types with details
 * in place, sources. A tap on a dot or a bolt shows its popup; a tap on the popup or a long press opens the detail (for
 * a point outside the radius at the top of the list).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun NearbyEventsContent(location: Location,data: NearbyData?,light: LightningData?,types: Set<NearbyType>,onTypes: (Set<NearbyType>)->Unit,failed: Boolean,
    loading: Boolean=false,onRefresh: ()->Unit={},focusId: String?=null,onFocusUsed: ()->Unit={},fireData: FireData?=null,targetTick: Long=0L,disasterData: GdacsData?=null) {
    var selected by remember { mutableStateOf<String?>(null) }
    var focus by remember { mutableStateOf(MapFocus(null,null,0)) }
    var note by remember { mutableStateOf(false) }
    var tapped by remember { mutableStateOf<String?>(null) }; var tapTick by remember { mutableIntStateOf(0) }
    var outside by remember { mutableStateOf<NearbyItem?>(null) }
    val mapView=remember { BringIntoViewRequester() }; val coroutines=rememberCoroutineScope()
    val detailViews=remember { HashMap<String,BringIntoViewRequester>() }
    val context=LocalContext.current
    val resolver=remember { PlaceResolver() }
    val gdacsDetails=remember { mutableStateMapOf<String,GdacsDetail>() }
    // Event and load of the list already asked for its detail: each load of the list (refresh) asks once more.
    val gdacsAsked=remember { HashSet<String>() }
    LaunchedEffect(resolver) {
        val language=appLocale().language
        for ((lat,lon) in resolver.queue) {
            val k=placeKey(lat,lon)
            var ok=true
            if (resolver.stillShown(k)) {
                val (known,place)=withContext(Dispatchers.IO) { QuakePlaces.resolve(context,lat,lon,language) }
                if (known) resolver.places[k]=place else ok=false
            }
            resolver.done(k,ok)
        }
    }
    val quakesOn=NearbyType.Earthquake in types; val lightOn=NearbyType.Lightning in types; val firesOn=NearbyType.Fire in types; val disastersOn=NearbyType.Disaster in types
    val quakes=data.takeIf { quakesOn }; val storms=light.takeIf { lightOn }; val fires=fireData.takeIf { firesOn }; val disasters=disasterData.takeIf { disastersOn }
    val items=nearbyItems(quakes?.events,storms?.storms,types,fires?.fires,disasters?.nearby)
    val (order,onOrder)=rememberEventOrder()
    val collator=remember(appLocale()) { titleCollator(appLocale()) }
    // A storm or a fire without its place yet has no title for A-Z (it goes last until its place is known).
    val groups=sortNearby(items,order,{ item -> when (item) {
        is NearbyItem.Quake ->quakeTitle(item.event,resolver.place(item.placePoint()))
        is NearbyItem.Lightning ->resolver.place(item.placePoint())?.let { stormTitle(it) }
        is NearbyItem.Fire ->resolver.place(item.placePoint())?.let { fireTitle(it) }
        is NearbyItem.Disaster ->gdacsTitle(item.event,resolver.place(item.placePoint()))
    } },collator)
    // The row behind a map point: an earthquake by its ID, the storm of a strike, a storm by its ID, the fire of a detection or a fire.
    fun itemFor(id: String): NearbyItem? = when {
        id.startsWith("L:") ->storms?.stormOf(id)?.let { NearbyItem.Lightning(it) }
        id.startsWith("S:") ->storms?.storm(id)?.let { NearbyItem.Lightning(it) }
        id.startsWith("D:") ->fires?.fireOf(id)?.let { NearbyItem.Fire(it) }
        id.startsWith("F:") ->fires?.fire(id)?.let { NearbyItem.Fire(it) }
        id.startsWith("VO:") || id.startsWith("FL:") || id.startsWith("TC:") || id.startsWith("TW:") ->disasters?.event(id)?.let { NearbyItem.Disaster(it) }
        else ->quakes?.mapEvents?.firstOrNull { it.id==id }?.let { NearbyItem.Quake(it) }
    }
    fun open(item: NearbyItem?,zoom: Int?) { selected=item?.id; focus=MapFocus(item?.target(),zoom,focus.tick+1); if (item==null || item.id!=outside?.id) outside=null }
    fun zoomTo(item: NearbyItem) { open(item,item.detailZoom()); coroutines.launch { mapView.bringIntoView() } }
    // From a notification: the earthquake or the storm of the strike opens once the data are there (outside the radius
    // above the list); when it is no longer in the data, nothing opens.
    // A new target first closes the opened row, so nothing stale stays open while its data load or when it is gone.
    LaunchedEffect(targetTick) { selected=null; outside=null }
    LaunchedEffect(focusId,quakes,storms,fires,disasters,targetTick) {
        val id=focusId ?: return@LaunchedEffect
        val item=itemFor(id)
        if (item!=null) {
            open(item,item.detailZoom())
            if (items.none { it.id==item.id }) { outside=item; if (item.needsPlace()) resolver.want(item.placePoint()) }
            onFocusUsed()
        } else if ((!quakesOn || quakes!=null) && (!lightOn || storms!=null) && (!firesOn || fires!=null) && (!disastersOn || disasters!=null)) onFocusUsed()
    }
    // The detail of GDACS is slow: the opened disaster first, then the volcanoes (their VEI is the pill) and cyclones (their track) of the radius, three at a time.
    LaunchedEffect(disasters,selected,outside) {
        val opened=listOfNotNull(selected?.let { disasters?.event(it) },(outside as? NearbyItem.Disaster)?.event).filter { it.type!=GdacsType.Tsunami }
        val wanted=(opened+disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano || (it.type==GdacsType.Cyclone && disasters?.settings?.track!=false) }).distinctBy { it.id }
        val gate=Semaphore(3)
        val stamp=disasters?.fetched
        coroutineScope { wanted.forEach { e ->
            val first=gdacsAsked.add(e.id+"@"+stamp)
            if (first || e.id !in gdacsDetails) launch {
                // What is known without the network (this episode, or the last complete track of the cyclone) shows at once.
                if (e.id !in gdacsDetails) withContext(Dispatchers.IO) { GdacsDetails.cached(e) }?.let { gdacsDetails[e.id]=it }
                gate.withPermit { withContext(Dispatchers.IO) { GdacsDetails.load(e,first) }?.let { gdacsDetails[e.id]=it } }
            }
        } }
    }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        // Same text as the empty Sea panel.
        if (failed) Text(uiText(R.string.events_failed),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        if (quakes!=null || storms!=null || fires!=null || disasters!=null) {
            val circles=listOfNotNull(quakes?.settings?.radiusKm,storms?.settings?.radiusKm,fires?.settings?.radiusKm,disasters?.settings?.radiusKm).distinct()
            val fit=circles.maxOrNull() ?: 100
            val now=storms?.fetched ?: java.time.Instant.now()
            val fireNow=fires?.fetched ?: now
            // Built once per load: a few thousand strikes are not turned into JSON again on every tap.
            val model=remember(quakes,storms,fires,disasters,gdacsDetails.toMap(),GdacsAreas.shown.toMap()) {
                MapModel(circles,fit,eventsMapJson(quakes?.let { quakeMapItems(it.mapEvents,it.events.map { e -> e.id }.toSet()) }.orEmpty(),
                    storms?.let { strikeMapItems(it.all,it.inside,now) }.orEmpty(),fires?.let { fireMapItems(it.all,it.inside,fireNow) }.orEmpty(),
                    disasters?.let { gdacsMapItems(it.all,it.nearby.map { e -> e.id }.toSet(),gdacsDetails,GdacsAreas.shown.toMap()) }.orEmpty()),
                    uiText(R.string.events_map_description,fit),mapLegend(quakes!=null,storms!=null,fit,fires!=null,disasters!=null).toString())
            }
            val popup=tapped?.let { id ->
                if (id.startsWith("L:")) storms?.let { l -> l.strike(id)?.let { s ->
                    val place=l.stormOf(id)?.let { resolver.place(stormPlacePoint(it)) }
                    strikePopupJson(s,place,uiText(R.string.events_popup_lightning),DetailTime.format(s.time.atZone(l.zone)),now,tapTick)
                } }
                else if (id.startsWith("D:")) fires?.let { f -> f.detection(id)?.let { d ->
                    val place=f.fireOf(id)?.let { resolver.place(firePlacePoint(it)) }
                    firePopupJson(d,place,uiText(R.string.events_popup_fire),DetailTime.format(d.time.atZone(f.zone)),fireNow,tapTick)
                } }
                else if (id.startsWith("VO:") || id.startsWith("FL:") || id.startsWith("TC:") || id.startsWith("TW:")) disasters?.let { g -> g.event(id)?.let { e -> gdacsPopupJson(e,DetailTime.format(e.from.atZone(g.zone)),tapTick,resolver.place(e.latitude to e.longitude)) } }
                else quakes?.let { d -> d.mapEvents.firstOrNull { it.id==id }?.let { e -> quakePopupJson(e,resolver.place(e.latitude to e.longitude),DetailTime.format(e.time.atZone(d.zone)),tapTick) } }
            }
            EventsMap(location,model,focus,popup,onTap={ id -> itemFor(id)?.let { item -> tapped=id; tapTick++; if (item.needsPlace()) resolver.want(item.placePoint()) } },
                onOpen={ id -> itemFor(id)?.let { item ->
                    open(item,null)
                    coroutines.launch { androidx.compose.runtime.withFrameNanos {}; androidx.compose.runtime.withFrameNanos {}; detailViews[item.id]?.bringIntoView() }
                    if (items.none { it.id==item.id }) { outside=item; if (item.needsPlace()) resolver.want(item.placePoint()) }
                } },heightDp=MapHeightDp,loading=loading,onRefresh=onRefresh,onHome={ selected=null; outside=null; focus=MapFocus(null,null,focus.tick+1) },modifier=Modifier.fillMaxWidth().height(MapHeightDp.dp).bringIntoViewRequester(mapView).border(1.dp,EvEdge,RoundedCornerShape(15.dp)))
        }
        TypePills(types,quakes?.events?.size,storms?.storms?.size,fires?.fires?.size,disasters?.nearby?.size) { next -> if (selected!=null) { val itm=itemFor(selected!!); if (itm!=null && itm.itemType !in next) { selected=null; outside=null; focus=MapFocus(null,null,focus.tick+1) } }; onTypes(next) }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ListTitle(uiText(R.string.events_list_title)) }
            // The row is as tall as the title, as "Prehlad vystrah" on the Alerts tab; the 48 dp targets reach over the gaps.
            SortButton(order,onOrder,Modifier.withoutHeight())
        }
        // A point outside the radius has no card: its detail stays above the list until it is closed.
        outside?.let { item -> key("outside:"+item.id) {
            Box(Modifier.bringIntoViewRequester(detailViews.getOrPut(item.id) { BringIntoViewRequester() })) {
                ItemDetail(item,resolver.place(item.placePoint()),quakes,storms,fires,disasters,onClose={ open(null,null) },onZoom={ zoomTo(item) },gdacsDetail=gdacsDetails[item.id])
            }
        } }
        if (items.isEmpty()) {
            // Same text as the empty Sea panel, one sentence per selected type that has loaded.
            quakes?.let { Text(uiText(R.string.events_empty,it.settings.radiusKm),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold) }
            storms?.let { Text(uiText(R.string.events_empty_lightning,it.settings.radiusKm,it.settings.minutes),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold) }
            fires?.let { Text(uiText(R.string.events_empty_fires,it.settings.radiusKm,periodName(it.settings.days)),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold) }
            disasters?.let { Text(uiText(R.string.events_empty_disasters,it.settings.radiusKm,periodName(it.settings.days)),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold) }
        } else groups.forEach { group -> group.type?.let { t -> key("group:"+t.name) { GroupHeading(t,group.items.size) } }; group.items.forEach { item -> key(item.id) {
            val point=item.placePoint()
            val place=resolver.place(point)
            val shown=Modifier.bringIntoViewRequester(detailViews.getOrPut(item.id) { BringIntoViewRequester() }).onGloballyPositioned { if (item.needsPlace()) resolver.seen(point,it.boundsInWindow().height>0f) }
            Box(shown) {
                if (item.id==selected && outside==null) ItemDetail(item,place,quakes,storms,fires,disasters,onClose={ open(null,null) },onZoom={ zoomTo(item) },gdacsDetail=gdacsDetails[item.id])
                else when (item) {
                    is NearbyItem.Quake ->quakes?.let { d -> QuakeCard(item.event,place,d) { open(item,item.cardZoom()) } }
                    is NearbyItem.Lightning ->storms?.let { l -> StormCard(item.storm,place,l) { open(item,item.cardZoom()) } }
                    is NearbyItem.Fire ->fires?.let { f -> FireCard(item.fire,place,f) { open(item,item.cardZoom()) } }
                    is NearbyItem.Disaster ->disasters?.let { d -> DisasterCard(item.event,d,place,gdacsDetails[item.event.id]) { open(item,item.cardZoom()) } }
                }
            }
        } } }
        // Fewer detections than there are: the server cap (newest first) was reached.
        fires?.takeIf { it.capped }?.let { Text(uiText(R.string.events_fire_capped,FireLimit),color=ForecastMuted,fontSize=12.sp) }
        disasters?.takeIf { it.capped }?.let { Text(uiText(R.string.events_gdacs_capped),color=ForecastMuted,fontSize=12.sp) }
        disasters?.takeIf { it.missing.isNotEmpty() }?.let { d -> Text(uiText(R.string.events_gdacs_missing,d.missing.joinToString(", ") { uiText(gdacsTypeName(it)) }),color=ForecastMuted,fontSize=12.sp) }
        val fireSources=firesOn && fires!=null
        val sources=quakes?.sources.orEmpty()+listOfNotNull(LibreWxrSource.takeIf { storms!=null || disasters?.all?.any { it.type==GdacsType.Tsunami }==true },EffisSource.takeIf { fireSources },FirmsSource.takeIf { fires!=null },GdacsSource.takeIf { disasters!=null })
        if (sources.isNotEmpty()) SourceLine(sources) { note=true }
    }
    if (note) AlertDialog(onDismissRequest={ note=false },containerColor=EvPanel,titleContentColor=EvText,textContentColor=ForecastMuted,
        title={ Text(uiText(R.string.events_info)) },
        text={ Text(listOfNotNull(uiText(R.string.events_note).takeIf { quakes!=null },uiText(R.string.events_note_lightning).takeIf { storms!=null },
            storms?.let { eumetsatCredit(it.all,it.fetched,it.zone) },uiText(R.string.events_note_fires).takeIf { fires!=null },
            listOfNotNull(EffisCredit+" (CC BY 4.0)",fires?.let { sentinelCredit(it.all,it.fetched,it.zone) }).joinToString("\n").takeIf { fires!=null },
            FirmsAcknowledgement.takeIf { fires!=null },uiText(R.string.events_note_disasters).takeIf { disasters!=null }).joinToString("\n\n"),Modifier.verticalScroll(rememberScrollState())) },
        confirmButton={ TextButton(onClick={ note=false }) { Text(uiText(R.string.events_close),color=EvAccent) } })
}

/** The opened row: an earthquake or a storm, in the same layout. */
@Composable private fun ItemDetail(item: NearbyItem,place: QuakePlace?,quakes: NearbyData?,light: LightningData?,fires: FireData?,disasters: GdacsData?,onClose: ()->Unit,onZoom: ()->Unit,gdacsDetail: GdacsDetail?=null) {
    when (item) {
        is NearbyItem.Quake ->quakes?.let { QuakeDetail(item.event,place,it,onClose,onZoom) }
        is NearbyItem.Lightning ->light?.let { StormDetail(item.storm,place,it,onClose,onZoom) }
        is NearbyItem.Fire ->fires?.let { FireDetail(item.fire,place,it,onClose,onZoom) }
        is NearbyItem.Disaster ->disasters?.let { DisasterDetail(item.event,it,place,gdacsDetail,onClose,onZoom) }
    }
}

private val TypeSelected=Color(0xFF254459)
private val TypeSelectedEdge=Color(0xFF4FC3F7)
/** (quake) 6 | (bolt) 0 | (fire) 3: three equal pills under the map, icon and count, any combination, at least one on. */
@Composable private fun TypePills(types: Set<NearbyType>,quakes: Int?,storms: Int?,fires: Int?,disasters: Int?,onTypes: (Set<NearbyType>)->Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(NearbyType.Earthquake,Glyph.SetQuake,quakes),
            Triple(NearbyType.Lightning,Glyph.Bolt,storms),
            Triple(NearbyType.Fire,Glyph.Fire,fires),
            Triple(NearbyType.Disaster,Glyph.Disaster,disasters),
        ).forEach { (type,glyph,count) ->
            TypePill(glyph,count,typeDescription(uiText(type.label()),count),type in types,type in EnabledTypes,Modifier.weight(1f).fillMaxHeight()) { onTypes(toggleType(types,type)) }
        }
    }
}
private fun NearbyType.label()=when (this) { NearbyType.Earthquake ->R.string.events_type_quakes; NearbyType.Lightning ->R.string.events_type_lightning; NearbyType.Fire ->R.string.events_type_fires; NearbyType.Disaster ->R.string.events_type_disasters }

private fun EventSort.label()=when (this) {
    EventSort.Newest ->R.string.events_sort_newest; EventSort.Nearest ->R.string.events_sort_nearest
    EventSort.Strength ->R.string.events_sort_strength; EventSort.Alphabetical ->R.string.events_sort_az
}
private fun EventSort.directionLabel(reversed: Boolean)=when (this) {
    EventSort.Newest ->if (reversed) R.string.events_sort_oldest_first else R.string.events_sort_newest_first
    EventSort.Nearest ->if (reversed) R.string.events_sort_farthest_first else R.string.events_sort_nearest_first
    EventSort.Strength ->if (reversed) R.string.events_sort_weakest_first else R.string.events_sort_strongest_first
    EventSort.Alphabetical ->if (reversed) R.string.events_sort_z_a else R.string.events_sort_a_z
}
private fun NearbyType.glyph()=when (this) { NearbyType.Earthquake ->Glyph.SetQuake; NearbyType.Lightning ->Glyph.Bolt; NearbyType.Fire ->Glyph.Fire; NearbyType.Disaster ->Glyph.Disaster }
// A group heading names the storms, not the lightning of the type pill.
private fun NearbyType.groupLabel()=when (this) { NearbyType.Lightning ->R.string.events_group_storms; else ->label() }

/**
 * Takes no height in its row and is drawn centred on the row's middle: the touch targets keep 48 dp but the row stays
 * as tall as its text. Compose hit-tests children outside the bounds of their parent, so the overhang stays tappable.
 */
internal fun Modifier.withoutHeight(): Modifier = layout { measurable,constraints ->
    val p=measurable.measure(constraints.copy(minHeight=0,maxHeight=Constraints.Infinity))
    layout(p.width,0) { p.place(0,-p.height/2) }
}

/**
 * "Najblizsie - podla typu" (a tap opens the menu of sorts and grouping) and the direction icon at the end of the list
 * title: each tap on the icon turns the current sort around, its arrow shows the direction (up ascending, down descending).
 */
@Composable private fun SortButton(order: EventOrder,onOrder: (EventOrder)->Unit,modifier: Modifier=Modifier) {
    var open by remember { mutableStateOf(false) }
    val byType=uiText(R.string.events_sort_by_type).takeIf { order.groups }
    val summary=listOfNotNull(uiText(order.sort.label()),byType).joinToString(" \u00B7 ")
    val description=uiText(R.string.events_sort_description,summary)
    val direction=uiText(order.sort.directionLabel(order.reversed))
    val reverse=uiText(R.string.events_sort_reverse)
    Row(modifier,verticalAlignment=Alignment.CenterVertically) {
    Box {
        Box(Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(50)).clickable(role=Role.Button) { open=true }.semantics { contentDescription=description }.padding(horizontal=8.dp),
            contentAlignment=Alignment.Center) {
            Text(summary,color=ForecastMuted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.clearAndSetSemantics { })
        }
        DropdownMenu(expanded=open,onDismissRequest={ open=false },containerColor=EvPanel,border=BorderStroke(1.dp,EvEdge),shape=RoundedCornerShape(12.dp)) {
            Text(uiText(R.string.events_sort_title),color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(horizontal=12.dp,vertical=6.dp))
            EventSort.entries.forEach { s ->
                val on=s==order.sort
                DropdownMenuItem(text={ Text(uiText(s.label()),color=EvText,fontWeight=if (on) FontWeight.SemiBold else FontWeight.Normal) },
                    leadingIcon={ RadioButton(selected=on,onClick=null,colors=RadioButtonDefaults.colors(selectedColor=EvAccent,unselectedColor=ForecastMuted)) },
                    onClick={ onOrder(order.choose(s)); open=false },modifier=Modifier.semantics { selected=on })
            }
            HorizontalDivider(Modifier.padding(vertical=4.dp),color=EvEdge)
            val locked=order.sort==EventSort.Strength
            DropdownMenuItem(text={ Column {
                    Text(uiText(R.string.events_sort_group),color=if (locked) ForecastMuted else EvText)
                    if (locked) Text(uiText(R.string.events_sort_group_strength),color=ForecastMuted,fontSize=12.sp)
                } },
                leadingIcon={ Checkbox(checked=order.groups,onCheckedChange=null,enabled=!locked,colors=CheckboxDefaults.colors(checkedColor=EvAccent,uncheckedColor=ForecastMuted,checkmarkColor=EvPanel,disabledCheckedColor=EvAccent.copy(alpha=.45f))) },
                enabled=!locked,onClick={ onOrder(order.toggleGroup()); open=false })
        }
    }
    // Own 48 dp target; spoken as the direction in words, the action as "Obratit poradie".
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role=Role.Button,onClickLabel=reverse) { onOrder(order.direction(!order.reversed)) }
        .semantics { contentDescription=direction },contentAlignment=Alignment.Center) {
        GlyphIcon(if (order.ascending) Glyph.SortUp else Glyph.Sort,ForecastMuted,20.dp)
    }
    }
}

/** (quake) Zemetrasenia 6: the heading of a type group, muted like the list title. */
@Composable private fun GroupHeading(type: NearbyType,count: Int) {
    val name=uiText(type.groupLabel())
    Row(Modifier.padding(top=4.dp).semantics(mergeDescendants=true) { heading() },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        GlyphIcon(type.glyph(),ForecastMuted,16.dp)
        Text(name,color=ForecastMuted,fontSize=12.sp,fontWeight=FontWeight.Bold)
        Text(count.toString(),color=ForecastMuted,fontSize=12.sp)
    }
}

/** A pill shows only the icon and the count; the name is in its description ("Zemetrasenia: 6"). */
@Composable private fun TypePill(glyph: Glyph,count: Int?,description: String,selected: Boolean,enabled: Boolean,modifier: Modifier,onClick: ()->Unit) {
    val shape=RoundedCornerShape(50)
    val on=selected && enabled
    val later=uiText(R.string.events_type_later)
    val color=if (on) EvText else ForecastMuted
    Row(modifier.alpha(if (enabled) 1f else .45f).heightIn(min=36.dp).clip(shape).background(if (on) TypeSelected else Color.Transparent).border(1.dp,if (on) TypeSelectedEdge else EvEdge,shape)
        .then(if (enabled) Modifier.toggleable(value=selected,role=Role.Checkbox,onValueChange={ onClick() }) else Modifier.semantics { disabled(); stateDescription=later })
        .semantics(mergeDescendants=true) { contentDescription=description }
        .padding(horizontal=8.dp,vertical=8.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        GlyphIcon(glyph,color,16.dp)
        count?.let {
            Spacer(Modifier.width(6.dp))
            Text(it.toString(),Modifier.clearAndSetSemantics {},color=color,fontSize=14.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
        }
    }
}

/** "EMSC · USGS · LibreWXR (i)" centred, the sources of the selected types: each name opens its site, (i) the note. Style of AttributionFooter. */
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
@Composable internal fun EventCard(icon: @Composable ()->Unit,color: Color,title: String,subtitle: String,value: String,onClick: ()->Unit,pill: Boolean=false) {
    Box(Modifier.clip(RoundedCornerShape(15.dp)).clickable(onClickLabel=title,onClick=onClick)) {
        EventPanel {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                icon()
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text(title,fontSize=15.sp,fontWeight=FontWeight.Bold,color=EvText,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(subtitle,fontSize=13.sp,color=ForecastMuted,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if (pill) LevelPill(value,color) else Text(value,fontSize=17.sp,fontWeight=FontWeight.Bold,color=color)
            }
        }
    }
}

private val DetailTime get()=DateTimeFormatter.ofPattern(appPattern("d. M. HH:mm"),appLocale())

@Composable private fun QuakeCard(e: NearbyEvent,place: QuakePlace?,d: NearbyData,onClick: ()->Unit) {
    val color=magnitudeColor(e.magnitude)
    EventCard({ QuakeGlyph(color,24.dp) },color,quakeTitle(e,place),quakeSubtitle(e,place,d.now),magnitudeText(e.magnitude),onClick)
}

/** A storm: bolt and strike count in the colour of its last strike's age. */
@Composable private fun StormCard(s: Storm,place: QuakePlace?,l: LightningData,onClick: ()->Unit) {
    val color=Color(strikeAge(s.last,l.fetched).argb)
    EventCard({ GlyphIcon(Glyph.Bolt,color,24.dp) },color,stormTitle(place),stormSubtitle(s,place,l.fetched),s.count.toString(),onClick)
}

/**
 * "M 4,6" in the bubble, the detail pill and notifications. ML, mb, Ms, Mw and Md are different methods and cannot be
 * converted, so the type appears only in the Magnitude cell of the detail (magnitudeDetail).
 */
internal fun magnitudePill(e: NearbyEvent): String = "M "+magnitudeText(e.magnitude)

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

// Its own names for the icons, so the cells can be tested without the Glyph enum (its paths need the Android runtime).
internal enum class EventIcon { Position, Region, Time, Distance, Depth, Magnitude, Felt, Tsunami, Strikes, Fire, Volcano, Flood, Cyclone, Level, Explosivity, Deaths, Displaced, Population }
private val EventIcon.glyph get()=when (this) {
    EventIcon.Position ->Glyph.QuakePin; EventIcon.Region ->Glyph.QuakeRegion; EventIcon.Time ->Glyph.QuakeTime; EventIcon.Distance ->Glyph.QuakeDistance
    EventIcon.Depth ->Glyph.QuakeDepth; EventIcon.Magnitude ->Glyph.SetQuake; EventIcon.Felt ->Glyph.QuakeFelt; EventIcon.Tsunami ->Glyph.Wave; EventIcon.Strikes ->Glyph.Bolt; EventIcon.Fire ->Glyph.Fire
    EventIcon.Volcano ->Glyph.Volcano; EventIcon.Flood ->Glyph.Flood; EventIcon.Cyclone ->Glyph.Cyclone; EventIcon.Level ->Glyph.Disaster
    EventIcon.Explosivity ->Glyph.Burst; EventIcon.Deaths ->Glyph.Memorial; EventIcon.Displaced ->Glyph.Leaving; EventIcon.Population ->Glyph.People
}
/** One cell of a detail grid (earthquake or storm); note: a muted line under the value. */
internal data class EventCell(val icon: EventIcon,val label: String,val value: String,val note: String?=null)
/** The cells of the earthquake detail, left column first: position, region, time / distance, depth, magnitude; felt and tsunami when given. */
internal fun quakeCells(e: NearbyEvent,place: QuakePlace?,time: String,direction: (Double)->String=::cardinal): Pair<List<EventCell>,List<EventCell>> {
    val left=listOf(
        EventCell(EventIcon.Position,uiText(R.string.events_detail_position),positionText(e.latitude,e.longitude,direction)),
        EventCell(EventIcon.Region,uiText(R.string.events_detail_region),placeArea(place) ?: e.title.ifBlank { "–" }),
        EventCell(EventIcon.Time,uiText(R.string.events_detail_time),time),
    )
    val right=listOf(
        EventCell(EventIcon.Distance,uiText(R.string.events_detail_distance),uiText(R.string.ui_value_km_d66a9de4,e.distanceKm.roundToInt())+" "+direction(e.bearing)),
        EventCell(EventIcon.Depth,uiText(R.string.events_detail_depth),e.depthKm?.let { uiText(R.string.ui_value_km_d66a9de4,it.roundToInt()) } ?: "–"),
        EventCell(EventIcon.Magnitude,uiText(R.string.events_detail_magnitude),magnitudeDetail(e.magnitude,e.magType)),
    )
    val felt=e.felt?.let { EventCell(EventIcon.Felt,uiText(R.string.events_detail_felt),uiQuantityText(R.plurals.events_felt_reports,it,it)) }
    val tsunami=if (e.tsunami) EventCell(EventIcon.Tsunami,uiText(R.string.events_detail_tsunami),uiText(R.string.events_detail_tsunami_value)) else null
    return (left+listOfNotNull(felt)) to (right+listOfNotNull(tsunami))
}

/** The opened earthquake, in the layout of EventDetail. */
@Composable private fun QuakeDetail(e: NearbyEvent,place: QuakePlace?,d: NearbyData,onClose: ()->Unit,onZoom: ()->Unit) {
    val c=magnitudeColor(e.magnitude)
    EventDetail(e.id,c,{ QuakeGlyph(c,22.dp) },quakeTitle(e,place),magnitudePill(e),magnitudeClass(e.magnitude)?.let { uiText(it) },
        quakeCells(e,place,DetailTime.format(e.time.atZone(d.zone))),e.url?.let { e.source+" ↗" to it },
        SourceNames[e.source] ?: e.source,SourceSites[e.source],listOf(e.source)+listOfNotNull(NominatimCredit.takeIf { place!=null }),
        e.updated?.let { DetailTime.format(it.atZone(d.zone)) },onClose,onZoom)
}

/** The opened storm: same layout, one button (LibreWXR has no page per storm), the satellites as sources. */
@Composable private fun StormDetail(s: Storm,place: QuakePlace?,l: LightningData,onClose: ()->Unit,onZoom: ()->Unit) {
    val c=Color(strikeAge(s.last,l.fetched).argb)
    EventDetail(s.id,c,{ GlyphIcon(Glyph.Bolt,c,22.dp) },stormTitle(place),stormPill(s),stormClass(s,l.fetched),
        stormCells(s,place,{ DetailTime.format(it.atZone(l.zone)) },l.settings.minutes),null,
        LibreWxrSource,LibreWxrSite,s.satellites+listOfNotNull(NominatimCredit.takeIf { place!=null }),DetailTime.format(l.fetched.atZone(l.zone)),onClose,onZoom,
        eumetsatCredit(s.strikes,l.fetched,l.zone))
}

/** A fire: flame and detection count in the colour of its last detection's age. */
@Composable private fun FireCard(f: Fire,place: QuakePlace?,d: FireData,onClick: ()->Unit) {
    val color=Color(fireAge(f.last,d.fetched).argb)
    EventCard({ GlyphIcon(Glyph.Fire,color,24.dp) },color,fireTitle(place),fireSubtitle(f,place,d.fetched),f.count.toString(),onClick)
}

/**
 * The opened fire: same layout, only the zoom button (the GWIS viewer has no link to a position: its URL keeps layers
 * and the day, not coordinates) and the satellites as sources. No credit line: the licence credits are in the (i) note
 * of the tab and in the More sheet.
 */
@Composable private fun FireDetail(f: Fire,place: QuakePlace?,d: FireData,onClose: ()->Unit,onZoom: ()->Unit) {
    val c=Color(fireAge(f.last,d.fetched).argb)
    EventDetail(f.id,c,{ GlyphIcon(Glyph.Fire,c,22.dp) },fireTitle(place),firePill(f),fireClass(f,d.fetched),
        fireCells(f,place,{ DetailTime.format(it.atZone(d.zone)) }),null,
        EffisIssuer,EffisSite,f.sources+listOfNotNull(NominatimCredit.takeIf { place!=null }),DetailTime.format(d.fetched.atZone(d.zone)),onClose,onZoom)
}

/** The alert level of GDACS as a label, as the pill of the detail: the level colour on its own tint. */
@Composable private fun LevelPill(text: String,c: Color) {
    val shape=RoundedCornerShape(50)
    Text(text,Modifier.clip(shape).background(c.copy(alpha=.18f)).border(1.dp,c,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,fontWeight=FontWeight.Bold,color=c)
}

/** A disaster: the icon of its type, the title and one line, the alert level as the label on the right, all in the colour of the level. */
@Composable private fun DisasterCard(e: GdacsEvent,d: GdacsData,place: QuakePlace?,detail: GdacsDetail?,onClick: ()->Unit) {
    val color=Color(gdacsLevelArgb(e.level))
    EventCard({ if (e.type==GdacsType.Tsunami) AlertGlyph(AlertHazard.Tsunami,color,24.dp) else GlyphIcon(gdacsIcon(e.type).glyph,color,24.dp) },color,gdacsTitle(e,place),gdacsSubtitle(e,d.fetched,place=place),gdacsPill(e,detail,list=true),onClick,pill=false)
}

/** The opened disaster: same layout, the type as the pill in the colour of the level, the button to the GDACS report, GDACS as the issuer. */
@Composable private fun DisasterDetail(e: GdacsEvent,d: GdacsData,place: QuakePlace?,detail: GdacsDetail?,onClose: ()->Unit,onZoom: ()->Unit) {
    androidx.compose.runtime.LaunchedEffect(e.id) {
        if (e.id !in GdacsAreas.shown) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsAreas.load(e) }?.let { GdacsAreas.shown[e.id]=it }
    }
    androidx.compose.runtime.LaunchedEffect(e.id) {
        if (e.type!=GdacsType.Tsunami) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsDetails.reload(e) }?.let { GdacsAreas.details[e.id]=it }
    }
    val live=GdacsAreas.details[e.id] ?: detail
    val c=Color(gdacsLevelArgb(e.level))
    EventDetail(e.id,c,{ if (e.type==GdacsType.Tsunami) AlertGlyph(AlertHazard.Tsunami,c,22.dp) else GlyphIcon(gdacsIcon(e.type).glyph,c,22.dp) },gdacsTitle(e,place),gdacsPill(e,live,list=false),(if (e.type==GdacsType.Volcano) uiText(R.string.events_gdacs_volcano_note).takeIf { !GdacsAreas.shown[e.id].isNullOrEmpty() } else gdacsDetailNote(e).takeUnless { e.type==GdacsType.Flood && !GdacsAreas.shown[e.id].isNullOrEmpty() }),
        gdacsCells(e,{ DetailTime.format(it.atZone(d.zone)) },place=place,detail=live),(e.tsunami?.web ?: e.url)?.let { (if (e.tsunami!=null) tsunamiLinkLabel(it) else GdacsSource)+" \u2197" to it },
        if (e.tsunami!=null) e.tsunami.issuer.ifBlank { LibreWxrSource } else GdacsIssuer,if (e.tsunami!=null) e.tsunami.web?.let { tsunamiSite(it) } else GdacsSite,if (e.tsunami!=null) listOf(LibreWxrSource) else listOf(GdacsSource),e.modified?.let { DetailTime.format(it.atZone(d.zone)) },onClose,onZoom)
}

// Credit for the place name; the map itself links the OpenStreetMap copyright.
private const val NominatimCredit="OpenStreetMap Nominatim"

/**
 * An opened row in the container of the alert detail, tinted by its colour: header with the glyph, title and pill, a
 * muted line, a grid of two columns, the zoom button (and a link when there is one), issuer, sources, update time.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable private fun EventDetail(id: String,c: Color,glyph: @Composable ()->Unit,title: String,pill: String,line: String?,cells: Pair<List<EventCell>,List<EventCell>>,
    link: Pair<String,String>?,issuer: String,issuerSite: String?,sources: List<String>,updated: String?,onClose: ()->Unit,onZoom: ()->Unit,credit: String?=null) {
    val view=remember { BringIntoViewRequester() }
    LaunchedEffect(id) { delay(80); view.bringIntoView() }
    val uri=LocalUriHandler.current
    CompositionLocalProvider(LocalContentColor provides EvText) {
    Column(Modifier.bringIntoViewRequester(view).fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(lerp(EvPanel,c,.08f)).border(1.dp,lerp(EvPanel,c,.45f),RoundedCornerShape(15.dp)).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            // A tap on the header closes the detail, as on the Alerts tab.
            Row(Modifier.fillMaxWidth().clickable(onClickLabel=uiText(R.string.alert_detail_close),onClick=onClose),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                glyph()
                Text(title,Modifier.weight(1f),fontSize=17.sp,fontWeight=FontWeight.Bold)
                val shape=RoundedCornerShape(50)
                Text(pill,Modifier.clip(shape).background(c.copy(alpha=.18f)).border(1.dp,c,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,fontWeight=FontWeight.Bold,color=c)
            }
            line?.let { Text(it,fontSize=13.sp,color=ForecastMuted) }
        }
        val (left,right)=cells
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            listOf(left,right).forEach { column ->
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) { column.forEach { DetailCell(it.icon.glyph,it.label,it.value,it.note) } }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick=onZoom,Modifier.weight(1f),shape=RoundedCornerShape(50),border=BorderStroke(1.dp,EvAccent)) { Text(uiText(R.string.events_detail_zoom),color=EvAccent,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis) }
            link?.let { (label,url) -> OutlinedButton(onClick={ uri.openUri(url) },Modifier.weight(1f),shape=RoundedCornerShape(50),border=BorderStroke(1.dp,EvAccent)) { Text(label,color=EvAccent,fontWeight=FontWeight.SemiBold,maxLines=1) } }
        }
        Section(uiText(R.string.alert_detail_issuer)) {
            Text(linkText(issuer,issuerSite),fontSize=14.sp)
        }
        Section(uiText(R.string.alert_detail_sources)) {
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                val shape=RoundedCornerShape(50)
                sources.forEach { Text(it,Modifier.clip(shape).border(1.dp,EvEdge,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,color=EvText) }
            }
            // Attribution required by the data licence (EUMETSAT Meteosat, CC BY 4.0).
            credit?.let { Text(it,Modifier.padding(top=6.dp),fontSize=11.sp,color=ForecastMuted) }
        }
        updated?.let { Text(uiText(R.string.alert_detail_updated,it),fontSize=12.sp,color=ForecastMuted) }
    }
    }
}
