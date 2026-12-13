import os,sys
UI='app/src/main/java/sk/perun/weather/ui/'
TESTS='app/src/test/java/sk/perun/weather/ui/'
G=UI+'Gdacs.kt'; O=UI+'OverviewData.kt'; A=UI+'AlertEvents.kt'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new):
    s=load(path); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:100].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)
def between(path,start,end,new):
    s=load(path); a=s.find(start); b=s.find(end)
    if s.count(start)!=1 or s.count(end)!=1 or a>b: errors.append('%s: block not found once: %s .. %s'%(path,start[:60].replace('\n','\\n'),end[:40])); return
    files[path]=s[:a]+new+s[b:]

# 1. A request with its own read timeout (GDACS detail: eventdata and getgeometry gave nothing in 45 s, the timeline took 32 s).
edit(O,'private fun fetchNetwork(url: String): ByteArray {',r'''/** A request outside the cache that waits longer for data: the detail of GDACS answers in tens of seconds. */
internal fun fetchSlow(url: String, readTimeoutMs: Int): ByteArray = fetchNetwork(url, readTimeoutMs)

private fun fetchNetwork(url: String, readTimeoutMs: Int = 15000): ByteArray {''')
edit(O,'        connection.readTimeout = 15000','        connection.readTimeout = readTimeoutMs')

# 2. GdacsDetails: only a complete cyclone (track and points) is the answer of its episode; an incomplete one is asked
#    again, and the last complete detail of the cyclone fills what is missing. One load per event at a time.
between(G,'/**\n * The detail of an event, once per episode','/** A count with thin groups',r'''/** GDACS answers the detail requests slowly: they wait this long for data; the lists keep the 15 s of the app. */
internal const val GdacsDetailReadMs=60_000
/**
 * The detail of an event, once per episode: in memory while the app runs and on disk for 2 days, so a restart does not
 * fetch it again (a new episode does). A cyclone is complete with its track (getgeometry) and its points (gettimeline).
 * An incomplete one is not kept as the answer of the episode: it is asked again on the next refresh of the list, and
 * meanwhile the last complete detail of that cyclone (an earlier episode, at most 2 days old) fills what is missing.
 * Network, so on a background thread.
 */
internal object GdacsDetails {
    /** Complete details by event and episode. */
    private val memory=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    /** The best of an episode that did not load whole: what came, the rest from the last complete detail. */
    private val partial=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    /** The last complete detail of a cyclone, whatever its episode. */
    private val last=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    private val locks=java.util.concurrent.ConcurrentHashMap<String,Any>()
    private val tried=java.util.concurrent.ConcurrentHashMap<String,Long>()
    private const val KeepSeconds=2*86400L
    /** After a load that did not give a complete detail, an unforced one (a tap) waits this long. */
    private const val RetryMs=30_000L
    private fun diskKey(key: String)="gdacs-detail3://"+key
    private fun lastKey(id: String)="gdacs-last://"+id
    private fun text(u: String)=String(fetchSlow(u,GdacsDetailReadMs),Charsets.UTF_8)
    fun complete(e: GdacsEvent,d: GdacsDetail): Boolean = e.type!=GdacsType.Cyclone || (d.track.isNotEmpty() && d.points.isNotEmpty())
    /** What is known without the network: this episode, else the last complete detail of the cyclone. Reads the disk. */
    fun cached(e: GdacsEvent): GdacsDetail? {
        val key=e.id+":"+e.episode
        memory[key]?.let { return it }
        NetCache.read(diskKey(key),KeepSeconds)?.let { b -> decodeGdacsDetail(String(b,Charsets.UTF_8))?.takeIf { complete(e,it) }?.let { memory[key]=it; return it } }
        partial[key]?.let { return it }
        if (e.type!=GdacsType.Cyclone) return null
        last[e.id]?.let { return it }
        return NetCache.read(lastKey(e.id),KeepSeconds)?.let { b -> decodeGdacsDetail(String(b,Charsets.UTF_8)) }?.also { last[e.id]=it }
    }
    /**
     * The detail, from the network unless the episode is complete. force: a new load of the list (refresh), which asks
     * again at once; otherwise a failed load is not repeated for RetryMs. null only when nothing is known at all.
     */
    fun load(e: GdacsEvent,force: Boolean=false): GdacsDetail? = synchronized(locks.getOrPut(e.id+":"+e.episode) { Any() }) { loadLocked(e,force) }
    private fun loadLocked(e: GdacsEvent,force: Boolean): GdacsDetail? {
        val key=e.id+":"+e.episode
        val have=cached(e)
        if (memory.containsKey(key)) return have
        if (!force && System.currentTimeMillis()-(tried[key] ?: 0L)<RetryMs) return have
        val got=fetch(e)
        tried[key]=System.currentTimeMillis()
        if (got==null) return have
        if (complete(e,got)) {
            memory[key]=got; partial.remove(key)
            val bytes=encodeGdacsDetail(got).toByteArray(Charsets.UTF_8)
            NetCache.write(diskKey(key),bytes)
            if (e.type==GdacsType.Cyclone) { last[e.id]=got; NetCache.write(lastKey(e.id),bytes) }
            return got
        }
        val merged=got.copy(exposed=got.exposed ?: have?.exposed,track=got.track.ifEmpty { have?.track.orEmpty() },points=got.points.ifEmpty { have?.points.orEmpty() })
        partial[key]=merged
        return merged
    }
    /** The requests of one event: eventdata, and for a cyclone side by side its track, its timeline and the population. */
    private fun fetch(e: GdacsEvent): GdacsDetail? {
        val num=e.id.substringAfter(':')
        val track=if (e.type==GdacsType.Cyclone) CompletableFuture.supplyAsync<List<List<Pair<Double,Double>>>?> {
            runCatching { parseGdacsTrack(text(GdacsApi+"polygons/getgeometry?eventtype=TC&eventid="+num+"&episodeid="+e.episode)) }.getOrNull()
        } else null
        val answer=runCatching { parseGdacsDetail(text(GdacsApi+"events/geteventdata?eventtype="+e.type.code+"&eventid="+num)) }.getOrNull()
        var d=answer?.detail
        if (e.type==GdacsType.Cyclone) {
            // The timeline (up to 1 MB, the outlines of the wind areas) for the times and the winds of the track points.
            val timeline=answer?.timeline?.takeIf { it.startsWith(GdacsSite) }?.let { u -> CompletableFuture.supplyAsync<List<GdacsTrackPoint>?> {
                runCatching { parseGdacsTimeline(text(u)) }.getOrNull()
            } }
            answer?.buffer74?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching { d=d?.copy(exposed=parseGdacsPopulation(text(u))) } }
            runCatching { timeline?.join() }.getOrNull()?.takeIf { it.size>=2 }?.let { p -> d=(d ?: GdacsDetail()).copy(points=p) }
            val path=runCatching { track?.join() }.getOrNull()
            if (!path.isNullOrEmpty()) d=(d ?: GdacsDetail()).copy(track=path)
        }
        return d
    }
}
''')

# 3. The tab: once per load of the list every wanted event is asked again (a complete one answers from memory, an
#    incomplete cyclone retries); what is known without the network shows at once.
edit(A,'    val gdacsDetails=remember { mutableStateMapOf<String,GdacsDetail>() }',r'''    val gdacsDetails=remember { mutableStateMapOf<String,GdacsDetail>() }
    // Event and load of the list already asked for its detail: each load of the list (refresh) asks once more.
    val gdacsAsked=remember { HashSet<String>() }''')
edit(A,'coroutineScope { wanted.filter { it.id !in gdacsDetails }.forEach { e -> launch { gate.withPermit { withContext(Dispatchers.IO) { GdacsDetails.load(e) }?.let { gdacsDetails[e.id]=it } } } } }',r'''val stamp=disasters?.fetched
        coroutineScope { wanted.forEach { e ->
            val first=gdacsAsked.add(e.id+"@"+stamp)
            if (first || e.id !in gdacsDetails) launch {
                // What is known without the network (this episode, or the last complete track of the cyclone) shows at once.
                if (e.id !in gdacsDetails) withContext(Dispatchers.IO) { GdacsDetails.cached(e) }?.let { gdacsDetails[e.id]=it }
                gate.withPermit { withContext(Dispatchers.IO) { GdacsDetails.load(e,first) }?.let { gdacsDetails[e.id]=it } }
            }
        } }''')

NT=TESTS+'GdacsDetailsTest.kt'
if os.path.exists(NT): errors.append(NT+' exists')
else: files[NT]='''package sk.perun.weather.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsDetailsTest {
    private fun event(type: GdacsType)=GdacsEvent(type,type.code+":1",1L,GdacsLevel.Green,"X","",0.0,0.0,Instant.EPOCH,Instant.EPOCH,null,null,true,null,0.0,0.0)
    private val track=listOf(listOf(1.0 to 2.0,3.0 to 4.0))
    private val points=listOf(GdacsTrackPoint(1.0,2.0,Instant.EPOCH,true,false),GdacsTrackPoint(3.0,4.0,Instant.EPOCH.plusSeconds(3600),true,true))
    @Test fun aCycloneIsCompleteWithItsTrackAndItsPoints() {
        val tc=event(GdacsType.Cyclone)
        assertFalse(GdacsDetails.complete(tc,GdacsDetail(exposed=5)))
        assertFalse(GdacsDetails.complete(tc,GdacsDetail(track=track)))
        assertFalse(GdacsDetails.complete(tc,GdacsDetail(points=points)))
        assertTrue(GdacsDetails.complete(tc,GdacsDetail(track=track,points=points)))
        assertTrue(GdacsDetails.complete(event(GdacsType.Volcano),GdacsDetail(vei=3)))
    }
}
'''
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
