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
import java.util.Locale

private const val EventsPage="https://appassets.androidplatform.net/assets/map/events_map.html"

/** Hex colour for the page, "#RRGGBB". */
internal fun cssColor(argb: Long)=String.format(Locale.ROOT,"#%06X",argb and 0xFFFFFF)
/** Dot radius on the map in CSS pixels: a bigger dot for a stronger earthquake. */
internal fun quakeDotPx(m: Double?)=(3.0+((m ?: 1.0)-1.0).coerceIn(0.0,7.0)*1.6)
/** The earthquakes for the page: those inside the radius list in the magnitude colour, the rest grey; drawn in this order. */
internal fun quakeMapJson(all: List<NearbyEvent>,inside: Set<String>): String {
    val a=JSONArray()
    all.sortedWith(compareBy<NearbyEvent>({ it.id in inside },{ it.time })).forEach { e ->
        a.put(JSONObject().put("id",e.id).put("lat",e.latitude).put("lon",e.longitude).put("r",quakeDotPx(e.magnitude))
            .put("c",cssColor(if (e.id in inside) magnitudeArgb(e.magnitude) else QuakeOutsideArgb)).put("in",e.id in inside))
    }
    return a.toString()
}

// The page reports readiness, a tapped earthquake and the (i) button; everything else goes in as JSON via evaluateJavascript.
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

/** The popup of a dot: place, country (or the source region), magnitude in its colour and time, all formatted by the app. */
internal fun quakePopupJson(e: NearbyEvent,place: QuakePlace?,time: String,tick: Int): String =
    JSONObject().put("id",e.id).put("tick",tick).put("lat",e.latitude).put("lon",e.longitude).put("r",quakeDotPx(e.magnitude))
        .put("title",quakeTitle(e,place)).put("country",quakeCountry(e,place) ?: "").put("mag",magnitudePill(e)).put("time",time)
        .put("c",cssColor(magnitudeArgb(e.magnitude))).toString()

/** Selection request for the page: the event, and how close to fly (null: highlight only). */
internal class MapFocus(val event: NearbyEvent?,val zoom: Int?,val tick: Int)

/**
 * The map of the Nearby events tab: Leaflet with OpenStreetMap tiles as on the Maps screen (tiles through osmTile, so
 * OSM gets the app's User-Agent), the location pin, a dashed circle of the radius and the earthquakes.
 */
@SuppressLint("SetJavaScriptEnabled","AddJavascriptInterface","JavascriptInterface","ClickableViewAccessibility")
@Composable internal fun EventsMap(location: Location,d: NearbyData,focus: MapFocus,popup: String?,onTap: (String)->Unit,onOpen: (String)->Unit,heightDp: Int,modifier: Modifier=Modifier) {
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
    val description=uiText(R.string.events_map_description,d.settings.radiusKm)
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
    LaunchedEffect(ready,location,d) {
        val cfg=JSONObject().put("lat",location.latitude).put("lon",location.longitude).put("radiusKm",d.settings.radiusKm).put("name",location.name).put("labels",labels).put("height",heightDp)
        calls[0]=mapCall("init",cfg.toString())
        calls[1]=mapCall("setData",quakeMapJson(d.mapEvents,d.events.map { it.id }.toSet()))
        if (ready) push()
    }
    // The popup of a tapped dot: sent again with the same tick when its place name arrives (the page then only updates it).
    LaunchedEffect(ready,popup) { if (ready && popup!=null) views[0]?.evaluateJavascript(mapCall("popup",popup),null) }
    LaunchedEffect(ready,focus.tick) {
        val e=focus.event
        val arg=if (e==null) "null" else JSONObject().put("id",e.id).put("lat",e.latitude).put("lon",e.longitude).put("r",quakeDotPx(e.magnitude)).put("zoom",focus.zoom ?: 0).toString()
        calls[2]=mapCall("select",arg)
        // Only the selection: init and data are already on the page.
        if (ready) views[0]?.evaluateJavascript(calls[2]!!,null)
    }
}
