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
/** Dot radius on the map in CSS pixels: a bigger dot for a stronger earthquake. */
internal fun quakeDotPx(m: Double?)=(3.0+((m ?: 1.0)-1.0).coerceIn(0.0,7.0)*1.6)
/** The earthquakes for the page: those inside the radius list in the magnitude colour, the rest grey; drawn in this order. */
internal fun quakeMapItems(all: List<NearbyEvent>,inside: Set<String>): List<JSONObject> =
    all.sortedWith(compareBy<NearbyEvent>({ it.id in inside },{ it.time })).map { e ->
        JSONObject().put("id",e.id).put("k","q").put("lat",e.latitude).put("lon",e.longitude).put("r",quakeDotPx(e.magnitude))
            .put("c",cssColor(if (e.id in inside) magnitudeArgb(e.magnitude) else QuakeOutsideArgb)).put("in",e.id in inside)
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
/** Earthquakes first, strikes after them: the page draws in this order, so the bolts are above the dots. */
internal fun eventsMapJson(quakes: List<JSONObject>,strikes: List<JSONObject>): String = JSONArray(quakes+strikes).toString()

/** What the page shows: the dashed radius circles of the selected types, the radius it fits to, the data. */
internal data class MapModel(val circles: List<Int>,val fitKm: Int,val data: String,val description: String)

// The page reports readiness, a tapped dot or bolt and a request for its detail; everything else goes in as JSON via evaluateJavascript.
// tap: a dot was tapped (the app answers with the popup); open: the popup or a long press asks for the detail.
private class EventsBridge(private val view: ()->WebView?,private val onReady: ()->Unit,private val onTap: (String)->Unit,private val onOpen: (String)->Unit) {
    @JavascriptInterface fun ready() { view()?.post { onReady() } }
    @JavascriptInterface fun tap(id: String) { view()?.post { onTap(id) } }
    @JavascriptInterface fun open(id: String) { view()?.post { onOpen(id) } }
}

/**
 * One call of the page as a script: each in its own evaluateJavascript, guarded, so a missing page object or an error
 * in one call shows in the page (#msg) instead of failing silently. JSON is valid JavaScript; U+2028/9 escaped anyway.
 */
internal fun mapCall(name: String,json: String): String {
    val arg=json.replace("\u2028","\\u2028").replace("\u2029","\\u2029")
    return "(function(){var m=window.PerunEventsMap;if(!m){var e=document.getElementById('msg');if(e){e.textContent='PerunEventsMap missing';e.hidden=false}return}m.$name($arg)})()"
}

/** The popup of a dot: "place · country" on one line (or the source region), magnitude in its colour and time, all formatted by the app. */
internal fun quakePopupJson(e: NearbyEvent,place: QuakePlace?,time: String,tick: Int): String =
    JSONObject().put("id",e.id).put("tick",tick).put("lat",e.latitude).put("lon",e.longitude).put("r",quakeDotPx(e.magnitude))
        .put("title",popupPlace(quakeTitle(e,place),quakeCountry(e,place))).put("country","").put("mag",magnitudePill(e)).put("time",time)
        .put("c",cssColor(magnitudeArgb(e.magnitude))).toString()
/** The popup of a bolt: "place · country" of its storm on one line, "⚡ blesk" in the colour of the strike's age and the time of that strike. */
internal fun strikePopupJson(s: Strike,place: QuakePlace?,label: String,time: String,now: Instant,tick: Int): String =
    JSONObject().put("id",s.id).put("tick",tick).put("lat",s.latitude).put("lon",s.longitude).put("r",BoltPx)
        .put("title",popupPlace(stormTitle(place),stormCountry(place))).put("country","").put("mag",label).put("sep"," · ").put("time",time)
        .put("c",cssColor(strikeAge(s.time,now).argb)).toString()

/** A point to highlight (and fly to): an earthquake, or the centroid of a storm. */
internal data class MapTarget(val id: String,val latitude: Double,val longitude: Double,val r: Double)
/** Selection request for the page: the target, and how close to fly (null: highlight only). */
internal class MapFocus(val target: MapTarget?,val zoom: Int?,val tick: Int)

/**
 * The map of the Nearby events tab: Leaflet with OpenStreetMap tiles as on the Maps screen (tiles through osmTile, so
 * OSM gets the app's User-Agent), the location pin, dashed circles of the radii, earthquake dots and lightning bolts.
 */
@SuppressLint("SetJavaScriptEnabled","AddJavascriptInterface","JavascriptInterface","ClickableViewAccessibility")
@Composable internal fun EventsMap(location: Location,model: MapModel,focus: MapFocus,popup: String?,onTap: (String)->Unit,onOpen: (String)->Unit,heightDp: Int,modifier: Modifier=Modifier) {
    var ready by remember { mutableStateOf(false) }
    val views=remember { arrayOfNulls<WebView>(1) }
    // The last calls for the page (init, data, selection), sent on ready and again on onPageFinished; init is idempotent.
    val calls=remember { arrayOfNulls<String>(3) }
    fun push() { val v=views[0] ?: return; calls.forEach { js -> if (js!=null) v.evaluateJavascript(js,null) } }
    val tap by rememberUpdatedState(onTap); val openDetail by rememberUpdatedState(onOpen)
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
            addJavascriptInterface(EventsBridge({ views[0] },{ ready=true },{ tap(it) },{ openDetail(it) }),"PerunEvents")
            loadUrl(EventsPage)
        }
    })
    val labels=JSONObject().put("home",uiText(R.string.events_map_home)).put("world",uiText(R.string.events_map_world))
        .put("failed",uiText(R.string.ui_kniznicu_mapy_leaflet_sa_nepodarilo_nacitat_skontroluj_pri_a323dd2e)).put("map",description)
    LaunchedEffect(ready,location,model) {
        val cfg=JSONObject().put("lat",location.latitude).put("lon",location.longitude).put("radiusKm",model.fitKm).put("circles",JSONArray(model.circles))
            .put("name",location.name).put("labels",labels).put("height",heightDp)
        calls[0]=mapCall("init",cfg.toString())
        calls[1]=mapCall("setData",model.data)
        if (ready) push()
    }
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
