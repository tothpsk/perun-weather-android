from pathlib import Path
u=Path('app/src/main/java/sk/perun/weather/ui')
def sub(p,a,b):
    s=p.read_text(encoding='utf8')
    assert s.count(a)==1,(p.name,a)
    p.write_text(s.replace(a,b),encoding='utf8')
(u/'LastKnown.kt').write_text('''package sk.perun.weather.ui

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
''',encoding='utf8')
o=u/'Overview.kt'
sub(o,'    var data by remember(location,model,alertSource) { mutableStateOf<OverviewData?>(null) }\n    var extra by remember(location,model,alertSource) { mutableStateOf<OverviewExtra?>(null) }\n','''    val ovKey="ov:${location.latitude},${location.longitude}:$model:$alertSource"
    var data by remember(location,model,alertSource) { mutableStateOf<OverviewData?>(LastKnown.get<OverviewData>(ovKey)) }
    var extra by remember(location,model,alertSource) { mutableStateOf<OverviewExtra?>(LastKnown.get<OverviewExtra>(ovKey+":x")) }
''')
sub(o,'                data=weather\n                extra=details\n','''                data=weather
                extra=details
                LastKnown.put(ovKey,weather)
                details?.let { LastKnown.put(ovKey+":x",it) }
''')
sub(o,'    var fireBand by remember(location) { mutableStateOf<FireDangerBand?>(null) }\n','''    val fireKey="fire:${location.latitude},${location.longitude}"
    var fireBand by remember(location) { mutableStateOf<FireDangerBand?>(LastKnown.get<FireDangerBand>(fireKey)) }
''')
sub(o,'        try { fireBand=withContext(Dispatchers.IO) { loadDanger(location) } } catch(e:CancellationException) { throw e } catch(e:Exception) { }','        try { withContext(Dispatchers.IO) { loadDanger(location) }.takeIf { !it.failed }?.let { fireBand=it;LastKnown.put(fireKey,it) } } catch(e:CancellationException) { throw e } catch(e:Exception) { }')
sub(o,'    var auroraKp by remember { mutableStateOf<AuroraKp?>(null) }','    var auroraKp by remember { mutableStateOf<AuroraKp?>(LastKnown.get<AuroraKp>("kp")) }')
sub(o,'        try { auroraKp=withContext(Dispatchers.IO) { loadKp() } } catch(e:CancellationException) { throw e } catch(e:Exception) { }','        try { withContext(Dispatchers.IO) { loadKp() }?.let { auroraKp=it;LastKnown.put("kp",it) } } catch(e:CancellationException) { throw e } catch(e:Exception) { }')
sub(Path('CHANGELOG.md'),'- Offline: one retention policy for all cached data.','''- Now: the screen shows the last loaded data at once when it is opened again, and the Aurora and Fire danger tiles keep their last value when a refresh fails, so they no longer drop to "no data" after a short outage.
- Offline: one retention policy for all cached data.''')
