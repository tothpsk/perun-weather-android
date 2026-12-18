package sk.perun.weather.ui

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import android.content.SharedPreferences
import org.json.JSONObject
import java.security.MessageDigest

internal data class LocationSourcePreferences(
    val weatherModel:String="best_match",
    val ensembleModel:String=LocationModelCatalogue.AutomaticEnsemble,
    val alertSource:String=AlertSourceDefaults.value,
    val nowcastSource:String="libre",
    // "auto": on where the aurora can be seen (needed Kp 6 or less), "on" and "off" are the choice of the user.
    val aurora:String="auto",
    // "auto": on where the sea is within 30 km (the relevance found by the last load of the sea data), "on" and "off" are the choice of the user.
    val marine:String="auto",
)
internal val AlertSourceIds=listOf("local","meteo","libre","kde")
// "v2:" plus comma-separated ids. Older values ("kde" or "libre") meant local estimates, MeteoAlarm and that one source.
internal fun alertSourceSet(value:String):Set<String> = if(value.startsWith("v2:")) value.removePrefix("v2:").split(",").filter {it in AlertSourceIds}.toSet() else setOf("local","meteo",if(value=="libre") "libre" else "kde")
internal fun alertSourceValue(ids:Set<String>):String="v2:"+AlertSourceIds.filter {it in ids}.joinToString(",")
internal fun normalizeAlertSource(raw:String?):String=alertSourceValue(alertSourceSet(raw ?: AlertSourceDefaults.value))
internal fun locationSourceKey(location:Location):String {
    // The sources of the Current location stay the same when it moves.
    if(location.current) return "location.gps"
    return positionSourceKey(location)
}
// Key of the position itself, also for the Current location (model availability depends on the place).
internal fun positionSourceKey(location:Location):String {
    require(location.latitude.isFinite() && location.longitude.isFinite())
    require(location.latitude in -90.0..90.0 && location.longitude in -180.0..180.0)
    val lat=if(location.latitude==0.0) 0.0 else location.latitude
    val lon=if(location.longitude==0.0) 0.0 else location.longitude
    val bytes=MessageDigest.getInstance("SHA-256").digest("$lat,$lon".toByteArray(Charsets.UTF_8))
    return "location.v1."+bytes.joinToString("") {(it.toInt() and 255).toString(16).padStart(2,'0')}
}
internal class LocationSourceStore(context:Context) {
    internal val preferences:SharedPreferences=context.applicationContext.getSharedPreferences("perun_location_preferences",Context.MODE_PRIVATE)
    init {
        // The sea data were one switch for all places until 1.7.0: once, the places saved then keep it off when it was off; new places are automatic.
        val marine=context.applicationContext.getSharedPreferences("perun_marine",Context.MODE_PRIVATE)
        if(!marine.getBoolean("perLocationV1",false)) {
            marine.edit().putBoolean("perLocationV1",true).apply()
            if(!marine.getBoolean("enabled",false)) runCatching { LocationStore(context).load().forEach { l -> runCatching { save(l,read(l).copy(marine="off")) } } }
        }
    }
    fun read(location:Location):LocationSourcePreferences {
        val raw=preferences.getString(locationSourceKey(location),null) ?: return LocationSourcePreferences()
        return runCatching {
            val o=JSONObject(raw)
            LocationSourcePreferences(
                o.optString("weatherModel","best_match").takeIf {it in LocationModelCatalogue.weatherIds} ?: "best_match",
                o.optString("ensembleModel",LocationModelCatalogue.AutomaticEnsemble).takeIf {it in LocationModelCatalogue.ensembleIds} ?: LocationModelCatalogue.AutomaticEnsemble,
                normalizeAlertSource(o.optString("alertSource",AlertSourceDefaults.value)),
                o.optString("nowcastSource","libre").takeIf {it in setOf("libre","openmeteo")} ?: "libre",
                o.optString("aurora","auto").takeIf {it in setOf("auto","on","off")} ?: "auto",
                o.optString("marine","auto").takeIf {it in setOf("auto","on","off")} ?: "auto",
            )
        }.getOrDefault(LocationSourcePreferences())
    }
    fun save(location:Location,value:LocationSourcePreferences) {
        require(value.weatherModel in LocationModelCatalogue.weatherIds)
        require(value.ensembleModel in LocationModelCatalogue.ensembleIds)
        require(value.alertSource.length<=64)
        require(value.nowcastSource in setOf("libre","openmeteo"))
        require(value.aurora in setOf("auto","on","off"))
        require(value.marine in setOf("auto","on","off"))
        val raw=JSONObject().put("version",1).put("weatherModel",value.weatherModel).put("ensembleModel",value.ensembleModel).put("alertSource",normalizeAlertSource(value.alertSource)).put("nowcastSource",value.nowcastSource).put("aurora",value.aurora).put("marine",value.marine).toString()
        preferences.edit().putString(locationSourceKey(location),raw).apply()
    }
}
internal val LocalLocationSourcePreferences=staticCompositionLocalOf<LocationSourcePreferences?> {null}
@Composable internal fun rememberLocationSourcePreferences(location:Location):LocationSourcePreferences {
    val context=LocalContext.current
    val store=remember(context) {LocationSourceStore(context)}
    val key=locationSourceKey(location)
    var value by remember(store,key) {mutableStateOf(store.read(location))}
    DisposableEffect(store,key) {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener {_,changed->if(changed==key || changed==null) value=store.read(location)}
        store.preferences.registerOnSharedPreferenceChangeListener(listener)
        value=store.read(location)
        onDispose {store.preferences.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    return value
}

private fun marineRelevanceKey(location:Location):String? = runCatching { "relevant."+positionSourceKey(location) }.getOrNull()
/** Whether the last load of the sea data found the sea near the place; null before the first load. */
internal fun marineRelevance(context:Context,location:Location):Boolean? {
    val p=context.applicationContext.getSharedPreferences("perun_marine",Context.MODE_PRIVATE);val k=marineRelevanceKey(location) ?: return null
    return if(p.contains(k)) p.getBoolean(k,false) else null
}
internal fun storeMarineRelevance(context:Context,location:Location,relevant:Boolean) {
    val k=marineRelevanceKey(location) ?: return
    context.applicationContext.getSharedPreferences("perun_marine",Context.MODE_PRIVATE).edit().putBoolean(k,relevant).apply()
}
/** The sea data of the place: automatic ones are on until a load finds no sea near it. */
internal fun marineEnabled(context:Context,location:Location,p:LocationSourcePreferences):Boolean=when(p.marine) {
    "on"->true
    "off"->false
    else->marineRelevance(context,location)!=false
}

internal fun auroraEnabled(location:Location,p:LocationSourcePreferences):Boolean=when(p.aurora) {
    "on"->true
    "off"->false
    else->location.latitude.isFinite() && location.longitude.isFinite() && neededKp(location.latitude,location.longitude)<=6
}
