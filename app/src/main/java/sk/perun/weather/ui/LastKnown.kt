package sk.perun.weather.ui

import java.util.concurrent.ConcurrentHashMap

/**
 * The last value that loaded successfully, per kind of data and place, in memory while the app runs. A screen shows it at
 * once when it is opened again and keeps it when the next load fails; the disk cache (NetCache) covers a restart.
 */
internal object LastKnown {
    @PublishedApi internal val values=ConcurrentHashMap<String,Any>()
    fun put(key:String,value:Any) { values[key]=value }
    inline fun <reified T:Any> get(key:String):T? = values[key] as? T
}
