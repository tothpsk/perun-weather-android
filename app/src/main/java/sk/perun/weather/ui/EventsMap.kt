package sk.perun.weather.ui

import sk.perun.weather.R

import android.annotation.SuppressLint
import android.content.Intent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale

private const val EventsPage="https://appassets.androidplatform.net/assets/map/events_map.html"

/** Hex colour for the page, "#RRGGBB". */
internal fun cssColor(argb: Long)=String.format(Locale.ROOT,"#%06X",argb and 0xFFFFFF)
/** Marker radius on the map in CSS pixels: about as high as the lightning bolt (13 px at M 1 and less), growing a little
 *  with the magnitude up to 16 px at M 7 and more. */
internal fun quakeDotPx(m: Double?)=(QuakeMinPx+((m ?: 1.0)-1.0).coerceIn(0.0,6.0)*0.25)
/** The smallest earthquake marker radius, the same as the bolt's half height. */
internal const val QuakeMinPx=6.5
/** Colour of the seismogram on an earthquake marker: dark on the light colours, white on the dark ones (relative luminance). */
internal fun glyphOn(argb: Long): String {
    fun ch(shift: Int)=((argb shr shift) and 0xFF)/255.0
    fun lin(c: Double)=if (c<=0.03928) c/12.92 else Math.pow((c+0.055)/1.055,2.4)
    val lum=0.2126*lin(ch(16))+0.7152*lin(ch(8))+0.0722*lin(ch(0))
    return if (lum>0.3) GlyphDark else GlyphLight
}
internal const val GlyphDark="#10131A"
internal const val GlyphLight="#FFFFFF"
/** The earthquakes for the page: those inside the radius list in the magnitude colour, the rest grey; drawn in this order. */
internal fun quakeMapItems(all: List<NearbyEvent>,inside: Set<String>): List<JSONObject> =
    all.sortedWith(compareBy<NearbyEvent>({ it.id in inside },{ it.time })).map { e ->
        JSONObject().put("id",e.id).put("k","q").put("lat",e.latitude).put("lon",e.longitude).put("r",quakeDotPx(e.magnitude))
            .put("c",cssColor(if (e.id in inside) magnitudeArgb(e.magnitude) else QuakeOutsideArgb)).put("in",e.id in inside)
            .put("g",glyphOn(if (e.id in inside) magnitudeArgb(e.magnitude) else QuakeOutsideArgb))
    }
internal fun quakeMapJson(all: List<NearbyEvent>,inside: Set<String>): String = JSONArray(quakeMapItems(all,inside)).toString()
/** Half the height of the lightning bolt on the map in CSS pixels (a bolt of about 13 px), also its hit radius. */
internal const val BoltPx=6.5
/**
 * The strikes for the page, at most [MaxBolts]: those in the radius first, then the newest of the rest. Drawn outside
 * before inside and oldest before newest, so the newest strike in the radius is on top. Colour by the age of the strike.
 */
internal fun strikeMapItems(strikes: List<Strike>,inside: Set<String>,now: Instant): List<JSONObject> {
    val picked=strikes.sortedWith(compareBy<Strike>({ it.id !in inside }).thenByDescending { it.time }.thenBy { it.id }).take(MaxBolts)
    return picked.sortedWith(compareBy<Strike>({ it.id in inside },{ it.time },{ it.id })).map { s ->
        JSONObject().put("id",s.id).put("k","l").put("lat",s.latitude).put("lon",s.longitude).put("r",BoltPx)
            .put("c",cssColor(strikeAge(s.time,now).argb)).put("in",s.id in inside)
    }
}
/** Half the height of the flame on the map in CSS pixels, the same size as the bolt, also its hit radius. */
internal const val FlamePx=6.5
/**
 * The fire detections for the page, at most [MaxFlames]: those in the radius first, then the newest of the rest. Drawn
 * outside before inside and oldest before newest; colour by the age of the detection.
 */
internal fun fireMapItems(detections: List<FireDetection>,inside: Set<String>,now: Instant): List<JSONObject> {
    val picked=detections.sortedWith(compareBy<FireDetection>({ it.id !in inside }).thenByDescending { it.time }.thenBy { it.id }).take(MaxFlames)
    return picked.sortedWith(compareBy<FireDetection>({ it.id in inside },{ it.time },{ it.id })).map { d ->
        JSONObject().put("id",d.id).put("k","f").put("lat",d.latitude).put("lon",d.longitude).put("r",FlamePx)
            .put("c",cssColor(fireAge(d.time,now).argb)).put("in",d.id in inside)
    }
}
/** Marker radius of a disaster on the map in CSS pixels, the same for every alert level: the level is the colour of the fill, as the magnitude of an earthquake. */
internal const val GdacsPx=8.0
/** The path of the icon of a disaster type (24-unit box), the same as in the pills and cards. */
internal fun gdacsGlyphD(t: GdacsType): String = when (t) { GdacsType.Volcano ->VolcanoGlyphD; GdacsType.Flood ->FloodGlyphD; GdacsType.Cyclone ->CycloneGlyphD; GdacsType.Tsunami ->TsunamiGlyphD }
/**
 * The disasters for the page: those inside the radius in the colour of their alert level, the rest grey; drawn outside
 * before inside, weaker before stronger and older before newer, so a red event in the radius is on top.
 */
internal fun gdacsMapItems(all: List<GdacsEvent>,inside: Set<String>,details: Map<String,GdacsDetail> = emptyMap(),areas: Map<String,List<List<Pair<Double,Double>>>> = emptyMap()): List<JSONObject> =
    all.sortedWith(compareBy<GdacsEvent>({ it.id in inside },{ it.level },{ it.from },{ it.id })).map { e ->
        val argb=if (e.id in inside) gdacsLevelArgb(e.level) else QuakeOutsideArgb
        JSONObject().put("id",e.id).put("k","g").put("lat",e.latitude).put("lon",e.longitude).put("r",GdacsPx)
            .put("c",cssColor(argb)).put("in",e.id in inside).put("g",glyphOn(argb)).put("d",gdacsGlyphD(e.type))
            .also { o -> details[e.id]?.track?.takeIf { it.isNotEmpty() }?.let { t -> o.put("trk",JSONArray(t.map { s -> JSONArray(s.map { (la,lo) -> JSONArray().put(la).put(lo) }) })) } }
            .also { o -> details[e.id]?.points?.takeIf { it.size>=2 }?.let { p -> o.put("nm",gdacsTitle(e)).put("tp",gdacsPointsJson(p)) } }
            .also { o -> (areas[e.id] ?: e.tsunami?.rings)?.takeIf { it.isNotEmpty() }?.let { a -> o.put("area",JSONArray(a.map { r -> JSONArray(r.map { (la,lo) -> JSONArray().put(la).put(lo) }) })) } }
    }
/** The track points for the page: [lat,lon,epoch s,actual,wind km/h,gust km/h,hPa,weakening,people], 0 for nothing. */
internal fun gdacsPointsJson(points: List<GdacsTrackPoint>): JSONArray = JSONArray(points.map { p ->
    JSONArray().put(p.latitude).put(p.longitude).put(p.time.epochSecond).put(if (p.actual) 1 else 0).put(p.windKmh ?: 0.0).put(p.gustKmh ?: 0.0)
        .put(p.pressure ?: 0).put(if (p.weakening) 1 else 0).put(p.people ?: 0L) })
// Disasters go first in the list below: the largest markers, under the others, so those stay visible and can be tapped.
/** Earthquakes first, fires, then strikes: the page draws in this order, so the bolts are above the flames and the dots. */
internal fun eventsMapJson(quakes: List<JSONObject>,strikes: List<JSONObject>,fires: List<JSONObject> = emptyList(),disasters: List<JSONObject> = emptyList()): String = JSONArray(disasters+quakes+fires+strikes).toString()

/** Magnitude bands of the map legend: label and a magnitude inside the band (colour from [magnitudeArgb]). */
internal val MagnitudeBands=listOf("< 2" to 1.0,"2–3" to 2.0,"3–4" to 3.0,"4–5" to 4.0,"5–6" to 5.0,"≥ 6" to 6.0)
/** The legend behind the (i) on the map: symbols of the selected types with the colours really used, area, location, outside. */
internal fun mapLegend(quakes: Boolean,lightning: Boolean,areaKm: Int,fires: Boolean=false,disasters: Boolean=false): JSONObject {
    val o=JSONObject().put("title",uiText(R.string.events_map_legend))
        .put("area",uiText(R.string.events_legend_area,areaKm)).put("location",uiText(R.string.events_legend_location))
        .put("outside",JSONObject().put("c",cssColor(QuakeOutsideArgb)).put("t",uiText(R.string.events_legend_outside)))
    if (quakes) o.put("quake",JSONObject().put("label",uiText(R.string.events_legend_quake)).put("bands",JSONArray(MagnitudeBands.map { (t,m) ->
        JSONObject().put("t",t).put("c",cssColor(magnitudeArgb(m))).put("g",glyphOn(magnitudeArgb(m))) })))
    if (lightning) o.put("bolt",JSONObject().put("label",uiText(R.string.events_legend_lightning)).put("bands",JSONArray(ageLegend().map { (a,label) ->
        JSONObject().put("t",uiText(label)).put("c",cssColor(a.argb)) })))
    if (fires) o.put("fire",JSONObject().put("label",uiText(R.string.events_legend_fire)).put("bands",JSONArray(fireAgeLegend().map { (a,label) ->
        JSONObject().put("t",uiText(label)).put("c",cssColor(a.argb)) })))
    // Disasters: the icons of the types and the colours of the alert levels of GDACS.
    if (disasters) o.put("disaster",JSONObject().put("label",uiText(R.string.events_legend_disaster))
        .put("types",JSONArray(GdacsType.values().map { t -> JSONObject().put("t",uiText(gdacsTypeName(t))).put("d",gdacsGlyphD(t)) }))
        .put("bands",JSONArray(GdacsLevel.values().map { l -> JSONObject().put("t",uiText(gdacsLevelName(l))).put("c",cssColor(gdacsLevelArgb(l))).put("g",glyphOn(gdacsLevelArgb(l))) })))
    worldNote(quakes,lightning,fires,disasters)?.let { o.put("world",it) }
    return o
}

/** What the World button shows: earthquakes from the whole world (USGS M 4.5+), lightning and fires only around the place. */
internal fun worldNote(quakes: Boolean,lightning: Boolean,fires: Boolean,disasters: Boolean=false): String? =
    listOfNotNull(uiText(R.string.events_legend_world_quakes).takeIf { quakes },uiText(R.string.events_legend_world_disasters).takeIf { disasters },uiText(R.string.events_legend_world_near).takeIf { lightning || fires })
        .joinToString(" ").ifEmpty { null }

/**
 * What the page shows: the dashed radius circles of the selected types, the radius it fits to, the data and the legend.
 * The map credits only Leaflet and OpenStreetMap; the event sources are credited in the source line under the list.
 */
internal data class MapModel(val circles: List<Int>,val fitKm: Int,val data: String,val description: String,val legend: String="{}")

// The page reports readiness, a tapped dot or bolt and a request for its detail; everything else goes in as JSON via evaluateJavascript.
// tap: a dot was tapped (the app answers with the popup); open: the popup or a long press asks for the detail.
private class EventsBridge(private val view: ()->WebView?,private val onReady: ()->Unit,private val onTap: (String)->Unit,private val onOpen: (String)->Unit,
    private val onRefresh: ()->Unit,private val onHome: ()->Unit = {}) {
    @JavascriptInterface fun refresh() { view()?.post { onRefresh() } }
    @JavascriptInterface fun ready() { view()?.post { onReady() } }
    @JavascriptInterface fun tap(id: String) { view()?.post { onTap(id) } }
    @JavascriptInterface fun open(id: String) { view()?.post { onOpen(id) } }
    @JavascriptInterface fun home() { view()?.post { onHome() } }
}

/**
 * One call of the page as a script: each in its own evaluateJavascript, guarded, so a missing page object or an error
 * in one call shows in the page (#msg) instead of failing silently. JSON is valid JavaScript; U+2028/9 escaped anyway.
 */
internal fun mapCall(name: String,json: String): String {
    val arg=json.replace("\u2028","\\u2028").replace("\u2029","\\u2029")
    return "(function(){var m=window.PerunEventsMap;if(!m){var e=document.getElementById('msg');if(e){e.textContent='PerunEventsMap missing';e.hidden=false}return}m.$name($arg)})()"
}

/**
 * The popups: place with the muted country (or the source region), then the icon of the event (the path of its glyph in
 * the pills and cards, drawn by the page as a 14 px outline) and "M 4,6 · time" with the magnitude in its colour.
 */
internal fun quakePopupJson(e: NearbyEvent,place: QuakePlace?,time: String,tick: Int): String =
    JSONObject().put("id",e.id).put("tick",tick).put("lat",e.latitude).put("lon",e.longitude).put("r",quakeDotPx(e.magnitude))
        .put("title",quakeTitle(e,place)).put("country",popupCountry(quakeTitle(e,place),quakeCountry(e,place))).put("mag",magnitudePill(e)).put("sep"," · ").put("time",time)
        .put("c",cssColor(magnitudeArgb(e.magnitude))).put("icon",QuakeGlyphD).toString()
/** The popup of a bolt: "place · country" of its storm on one line, the bolt and "blesk" in the colour of the strike's age and the time of that strike. */
internal fun strikePopupJson(s: Strike,place: QuakePlace?,label: String,time: String,now: Instant,tick: Int): String =
    JSONObject().put("id",s.id).put("tick",tick).put("lat",s.latitude).put("lon",s.longitude).put("r",BoltPx)
        .put("title",stormTitle(place)).put("country",popupCountry(stormTitle(place),stormCountry(place))).put("mag",label).put("sep"," · ").put("time",time)
        .put("c",cssColor(strikeAge(s.time,now).argb)).put("icon",BoltGlyphD).toString()

/** The popup of a flame: "place · country" of its fire, the flame and "požiar" in the colour of the detection's age and its time. */
internal fun firePopupJson(d: FireDetection,place: QuakePlace?,label: String,time: String,now: Instant,tick: Int): String =
    JSONObject().put("id",d.id).put("tick",tick).put("lat",d.latitude).put("lon",d.longitude).put("r",FlamePx)
        .put("title",fireTitle(place)).put("country",popupCountry(fireTitle(place),fireCountry(place))).put("mag",label).put("sep"," · ").put("time",time)
        .put("c",cssColor(fireAge(d.time,now).argb)).put("icon",FireGlyphD).toString()

/** The popup of a disaster: the title with the muted country, the icon of its type in the colour of the alert level, then the type (unless it is the title) and the start. */
internal fun gdacsPopupJson(e: GdacsEvent,time: String,tick: Int,place: QuakePlace?=null): String {
    // The type in the colour of the alert level, as "fire" in the colour of its age; left out when it is the title.
    val type=e.tsunami?.event?.takeIf { it.isNotBlank() } ?: uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e,place) }
    return JSONObject().put("id",e.id).put("tick",tick).put("lat",e.latitude).put("lon",e.longitude).put("r",GdacsPx)
        .put("title",gdacsTitle(e,place)).put("country",popupCountry(gdacsTitle(e,place),gdacsPlaceLine(e,place)))
        .put("mag",type ?: "").put("sep",if (type==null) "" else " \u00B7 ").put("time",time)
        .put("c",cssColor(gdacsLevelArgb(e.level))).put("icon",gdacsGlyphD(e.type)).toString()
}

/** A point to highlight (and fly to): an earthquake, or the centroid of a storm. */
internal data class MapTarget(val id: String,val latitude: Double,val longitude: Double,val r: Double)
/** Selection request for the page: the target, and how close to fly (null: highlight only). */
internal class MapFocus(val target: MapTarget?,val zoom: Int?,val tick: Int)

/**
 * The map of the Nearby events tab: Leaflet with OpenStreetMap tiles as on the Maps screen (tiles through osmTile, so
 * OSM gets the app's User-Agent), the location pin, dashed circles of the radii, earthquake dots and lightning bolts.
 */
@SuppressLint("SetJavaScriptEnabled","AddJavascriptInterface","JavascriptInterface","ClickableViewAccessibility")
@Composable internal fun EventsMap(location: Location,model: MapModel,focus: MapFocus,popup: String?,onTap: (String)->Unit,onOpen: (String)->Unit,heightDp: Int,
    loading: Boolean=false,onRefresh: ()->Unit={},onHome: ()->Unit={},modifier: Modifier=Modifier) {
    var ready by remember { mutableStateOf(false) }
    val views=remember { arrayOfNulls<WebView>(1) }
    // The last calls for the page (init, data, selection), sent on ready and again on onPageFinished; init is idempotent.
    val calls=remember { arrayOfNulls<String>(4) }
    fun push() { val v=views[0] ?: return; calls.forEach { js -> if (js!=null) v.evaluateJavascript(js,null) } }
    val tap by rememberUpdatedState(onTap); val openDetail by rememberUpdatedState(onOpen); val refresh by rememberUpdatedState(onRefresh); val goHome by rememberUpdatedState(onHome)
    DisposableEffect(Unit) {
        onDispose {
            views[0]?.let { v -> v.removeJavascriptInterface("PerunEvents"); v.stopLoading(); (v.parent as? ViewGroup)?.removeView(v); v.destroy() }
            views[0]=null
        }
    }
    val description=model.description
    AndroidView(modifier=modifier.semantics { contentDescription=description },factory={ ctx ->
        WebView(ctx).apply {
            views[0]=this
            // AndroidView gives WRAP_CONTENT: inside the scrolling tab the page would get a height of 0. Fill the 250 dp box.
            layoutParams=ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT)
            // The page draws the rounded map on the colour of the screen, so the view needs no clip.
            setBackgroundColor(0xFF323E4F.toInt()); overScrollMode=View.OVER_SCROLL_NEVER
            // The map sits in the scrolling tab: a finger on the map pans the map, not the screen.
            // A long press belongs to the page (it opens the detail of a dot): no text selection or context menu of the view.
            isLongClickable=false; isHapticFeedbackEnabled=false; setOnLongClickListener { true }
            setOnTouchListener { v,e -> if (e.actionMasked==MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true); false }
            settings.apply {
                javaScriptEnabled=true; domStorageEnabled=true; allowFileAccess=false; allowContentAccess=false
                mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW; setSupportZoom(false); builtInZoomControls=false
                userAgentString="$userAgentString PerunWeatherAndroid/0.1 (+https://github.com/tothpsk/perun-weather-android)"
            }
            webViewClient=object : WebViewClient() {
                override fun onPageFinished(view: WebView,url: String) {
                    super.onPageFinished(view,url)
                    if (url==EventsPage) { ready=true; push() }
                }
                override fun shouldInterceptRequest(view: WebView,request: WebResourceRequest): WebResourceResponse? = when {
                    request.method!="GET" ->null
                    request.url.toString()==EventsPage ->WebResourceResponse("text/html","UTF-8",ctx.assets.open("map/events_map.html"))
                    else ->osmTile(ctx.applicationContext,request.url)
                }
                override fun shouldOverrideUrlLoading(view: WebView,request: WebResourceRequest): Boolean {
                    val uri=request.url
                    if (uri.toString()==EventsPage) return false
                    if (uri.scheme=="https") runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW,uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    return true
                }
                override fun onRenderProcessGone(view: WebView,detail: RenderProcessGoneDetail): Boolean=true
            }
            addJavascriptInterface(EventsBridge({ views[0] },{ ready=true },{ tap(it) },{ openDetail(it) },{ refresh() },{ goHome() }),"PerunEvents")
            loadUrl(EventsPage)
        }
    })
    val labels=JSONObject().put("home",uiText(R.string.events_map_home)).put("world",uiText(R.string.events_map_world))
        .put("failed",uiText(R.string.ui_kniznicu_mapy_leaflet_sa_nepodarilo_nacitat_skontroluj_pri_a323dd2e)).put("map",description)
        .put("refresh",uiText(R.string.events_map_refresh)).put("legend",uiText(R.string.events_map_legend))
        // The bubble of an arrow on the track of a cyclone: time in the zone of the place, the categories, the forecast.
        .put("lang",appLocale().toLanguageTag()).put("tz",(runCatching { java.time.ZoneId.of(location.timezone) }.getOrNull() ?: java.time.ZoneId.systemDefault()).id)
        .put("forecast",uiText(R.string.events_gdacs_forecast)).put("people",uiText(R.string.events_detail_exposed_population)).put("gusts",uiText(R.string.events_tc_gusts))
        .put("cats",JSONArray(listOf(uiText(R.string.events_tc_td_full),uiText(R.string.events_tc_ts_full))+(1..5).map { uiText(R.string.events_tc_category,it) }))
    LaunchedEffect(ready,location,model) {
        val cfg=JSONObject().put("lat",location.latitude).put("lon",location.longitude).put("radiusKm",model.fitKm).put("circles",JSONArray(model.circles))
            .put("name",location.name).put("labels",labels).put("height",heightDp)
            .put("legend",JSONObject(model.legend))
        calls[0]=mapCall("init",cfg.toString())
        calls[1]=mapCall("setData",model.data)
        if (ready) push()
    }
    // The spinning refresh button while earthquakes or lightning load; kept for a reloaded page.
    LaunchedEffect(ready,loading) { calls[3]=mapCall("setLoading",if (loading) "true" else "false"); if (ready) views[0]?.evaluateJavascript(calls[3]!!,null) }
    // The popup of a tapped dot: sent again with the same tick when its place name arrives (the page then only updates it).
    LaunchedEffect(ready,popup) { if (ready && popup!=null) views[0]?.evaluateJavascript(mapCall("popup",popup),null) }
    LaunchedEffect(ready,focus.tick) {
        val t=focus.target
        val arg=if (t==null) "null" else JSONObject().put("id",t.id).put("lat",t.latitude).put("lon",t.longitude).put("r",t.r).put("zoom",focus.zoom ?: 0).toString()
        calls[2]=mapCall("select",arg)
        // Only the selection: init and data are already on the page.
        if (ready) views[0]?.evaluateJavascript(calls[2]!!,null)
    }
}
