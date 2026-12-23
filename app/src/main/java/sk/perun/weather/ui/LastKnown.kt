package sk.perun.weather.ui

import java.util.concurrent.ConcurrentHashMap

/**
 * The last value that loaded successfully, per kind of data and place, in memory while the app runs. A screen shows it at
 * once when it is opened again and keeps it when the next load fails; the disk cache (NetCache) covers a restart.
 */
internal object LastKnown {
    @PublishedApi internal val values=ConcurrentHashMap<String,Any>()
    private val times=ConcurrentHashMap<String,Long>()
    fun put(key:String,value:Any) { values[key]=value;times[key]=System.currentTimeMillis() }
    /** Milliseconds since the value was stored, null when there is none. */
    fun ageMillis(key:String):Long? = times[key]?.let { System.currentTimeMillis()-it }
    inline fun <reified T:Any> get(key:String):T? = values[key] as? T
}
