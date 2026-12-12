import os,re,sys,glob
UI='app/src/main/java/sk/perun/weather/ui/'
HTML='app/src/main/assets/map/events_map.html'
TESTS='app/src/test/java/sk/perun/weather/ui/'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,count=1):
    s=load(path); n=s.count(old)
    if n!=count: errors.append('%s: expected %d, found %d: %s'%(path,count,n,old[:90].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)
def imports(path,names):
    s=load(path); m=re.search(r'^import ',s,re.M)
    if not m: errors.append(path+': no import'); return
    add=''.join('import %s\n'%n for n in names if not re.search(r'^import '+re.escape(n)+r'$',s,re.M))
    files[path]=s[:m.start()]+add+s[m.start():]

# 1. Map popup: the separator keeps its spaces (the line is a flex box, which drops the spaces at the ends of a text node).
edit(HTML,r"l.appendChild(document.createTextNode((q.sep||' \u00b7 ')+q.time));",
          r"l.appendChild(document.createTextNode(String(q.sep||' \u00b7 ').replace(/ /g,'\u00a0')+q.time));")
# 2. Arrows of the direction along the track of a cyclone.
edit(HTML,"    if(q.k==='g'&&Array.isArray(q.trk))q.trk.forEach(s=>{if(Array.isArray(s)&&s.length>1)S.dots.addLayer(L.polyline(s,{color:q.c,weight:2.5,opacity:q.in?.9:.6,interactive:false}))});",
          "    if(q.k==='g'&&Array.isArray(q.trk))q.trk.forEach(s=>{if(Array.isArray(s)&&s.length>1){S.dots.addLayer(L.polyline(s,{color:q.c,weight:2.5,opacity:q.in?.9:.6,interactive:false}));arrows(s,q.c,q.in?.95:.65)}});")
edit(HTML,"function setData(list){",r'''// Arrows along the track of a cyclone in the order of its points (GDACS: oldest first), about six per segment, in the
// colour of the track with a thin dark outline. The angle is taken on the map (longitude shortened by the latitude).
function arrows(s,c,alpha){
  const step=Math.max(1,Math.floor((s.length-1)/6));
  for(let i=0;i+1<s.length;i+=step){
    const a=s[i],b=s[i+1];if(!Array.isArray(a)||!Array.isArray(b))continue;
    const dx=(b[1]-a[1])*Math.cos((a[0]+b[0])/2*Math.PI/180),dy=b[0]-a[0];if((!dx&&!dy)||Math.abs(b[1]-a[1])>180)continue;
    const deg=(-Math.atan2(dy,dx)*180/Math.PI).toFixed(0);
    const html='<svg width="12" height="12" viewBox="0 0 12 12" aria-hidden="true" style="display:block;transform:rotate('+deg+'deg);opacity:'+alpha+'"><path d="M3 2 L10 6 L3 10 L5 6 Z" fill="'+esc(c)+'" stroke="rgba(16,19,26,.75)" stroke-width="1" stroke-linejoin="round"/></svg>';
    S.dots.addLayer(L.marker([(a[0]+b[0])/2,(a[1]+b[1])/2],{icon:L.divIcon({className:'pin',iconSize:[12,12],iconAnchor:[6,6],html}),interactive:false,keyboard:false}));
  }
}
function setData(list){''')

# 3. GDACS detail: eventdata and the track side by side, kept on disk per episode (2 days, the life of the cache).
G=UI+'Gdacs.kt'
edit(G,'''/** The detail of an event, once per episode while the app runs; network, so on a background thread. null when it fails (asked again later). */
internal object GdacsDetails {
    private val memory=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    fun load(e: GdacsEvent): GdacsDetail? {
        val key=e.id+":"+e.episode
        memory[key]?.let { return it }
        val num=e.id.substringAfter(':')
        val answer=runCatching { parseGdacsDetail(String(fetchBytes(GdacsApi+"events/geteventdata?eventtype="+e.type.code+"&eventid="+num),Charsets.UTF_8)) }.getOrNull() ?: return null
        var d=answer.detail
        if (e.type==GdacsType.Cyclone) {
            answer.buffer74?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching { d=d.copy(exposed=parseGdacsPopulation(String(fetchBytes(u),Charsets.UTF_8))) } }
            runCatching { d=d.copy(track=parseGdacsTrack(String(fetchBytes(GdacsApi+"polygons/getgeometry?eventtype=TC&eventid="+num+"&episodeid="+e.episode),Charsets.UTF_8))) }
        }
        memory[key]=d
        return d
    }
}''','''/** The detail as stored on disk: the numbers and the track as [[lat,lon],...] per segment. */
internal fun encodeGdacsDetail(d: GdacsDetail): String = JSONObject().apply {
    d.vei?.let { put("vei",it) }; d.deaths?.let { put("deaths",it) }; d.displaced?.let { put("displaced",it) }; d.exposed?.let { put("exposed",it) }
    put("track",org.json.JSONArray().apply { d.track.forEach { s -> put(org.json.JSONArray().apply { s.forEach { (lat,lon) -> put(org.json.JSONArray().put(lat).put(lon)) } }) } })
}.toString()
internal fun decodeGdacsDetail(text: String): GdacsDetail? = runCatching {
    val o=JSONObject(text)
    fun long(k: String): Long? = if (o.has(k)) o.getLong(k) else null
    val t=o.optJSONArray("track")
    GdacsDetail(if (o.has("vei")) o.getInt("vei") else null,long("deaths"),long("displaced"),long("exposed"),
        if (t==null) emptyList() else (0 until t.length()).map { i -> val s=t.getJSONArray(i); (0 until s.length()).map { j -> val p=s.getJSONArray(j); p.getDouble(0) to p.getDouble(1) } })
}.getOrNull()
/**
 * The detail of an event, once per episode: in memory while the app runs and on disk for 2 days, so a restart does not
 * fetch it again (a new episode does). The track (getgeometry, up to 600 kB) loads side by side with eventdata.
 * Network, so on a background thread. null when it fails (asked again later); a cyclone without its track is not stored.
 */
internal object GdacsDetails {
    private val memory=java.util.concurrent.ConcurrentHashMap<String,GdacsDetail>()
    private const val KeepSeconds=2*86400L
    private fun diskKey(key: String)="gdacs-detail://"+key
    fun load(e: GdacsEvent): GdacsDetail? {
        val key=e.id+":"+e.episode
        memory[key]?.let { return it }
        NetCache.read(diskKey(key),KeepSeconds)?.let { b -> decodeGdacsDetail(String(b,Charsets.UTF_8))?.let { memory[key]=it; return it } }
        val num=e.id.substringAfter(':')
        val track=if (e.type==GdacsType.Cyclone) CompletableFuture.supplyAsync<List<List<Pair<Double,Double>>>?> {
            runCatching { parseGdacsTrack(String(fetchBytes(GdacsApi+"polygons/getgeometry?eventtype=TC&eventid="+num+"&episodeid="+e.episode),Charsets.UTF_8)) }.getOrNull()
        } else null
        val answer=runCatching { parseGdacsDetail(String(fetchBytes(GdacsApi+"events/geteventdata?eventtype="+e.type.code+"&eventid="+num),Charsets.UTF_8)) }.getOrNull()
        var d=answer?.detail
        if (e.type==GdacsType.Cyclone) {
            answer?.buffer74?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching { d=d?.copy(exposed=parseGdacsPopulation(String(fetchBytes(u),Charsets.UTF_8))) } }
            val path=runCatching { track?.join() }.getOrNull()
            if (!path.isNullOrEmpty()) d=(d ?: GdacsDetail()).copy(track=path)
        }
        val got=d ?: return null
        memory[key]=got
        if (e.type!=GdacsType.Cyclone || got.track.isNotEmpty()) NetCache.write(diskKey(key),encodeGdacsDetail(got).toByteArray(Charsets.UTF_8))
        return got
    }
}''')
A=UI+'AlertEvents.kt'
edit(A,'''    // The detail of GDACS is slow: the opened disaster, then the volcanoes (their VEI is the pill) and cyclones (their track) of the radius, one after another.
    LaunchedEffect(disasters,selected,outside) {
        val opened=listOfNotNull(selected?.let { disasters?.event(it) },(outside as? NearbyItem.Disaster)?.event)
        val wanted=(opened+disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano || it.type==GdacsType.Cyclone }).distinctBy { it.id }
        for (e in wanted) if (e.id !in gdacsDetails) withContext(Dispatchers.IO) { GdacsDetails.load(e) }?.let { gdacsDetails[e.id]=it }
    }''','''    // The detail of GDACS is slow: the opened disaster first, then the volcanoes (their VEI is the pill) and cyclones (their track) of the radius, three at a time.
    LaunchedEffect(disasters,selected,outside) {
        val opened=listOfNotNull(selected?.let { disasters?.event(it) },(outside as? NearbyItem.Disaster)?.event)
        val wanted=(opened+disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano || it.type==GdacsType.Cyclone }).distinctBy { it.id }
        val gate=Semaphore(3)
        coroutineScope { wanted.filter { it.id !in gdacsDetails }.forEach { e -> launch { gate.withPermit { withContext(Dispatchers.IO) { GdacsDetails.load(e) }?.let { gdacsDetails[e.id]=it } } } } }
    }''')
imports(A,['kotlinx.coroutines.coroutineScope','kotlinx.coroutines.launch','kotlinx.coroutines.sync.Semaphore','kotlinx.coroutines.sync.withPermit'])
NT=TESTS+'GdacsDetailCacheTest.kt'
if os.path.exists(NT): errors.append(NT+' exists')
else: files[NT]='''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GdacsDetailCacheTest {
    @Test fun theDetailSurvivesTheDisk() {
        val d=GdacsDetail(vei=4,deaths=12L,displaced=null,exposed=1528757L,track=listOf(listOf(-10.2 to -166.0,-10.9 to -166.5),listOf(-11.0 to -167.0,-11.5 to -168.0)))
        assertEquals(d,decodeGdacsDetail(encodeGdacsDetail(d)))
        assertEquals(GdacsDetail(),decodeGdacsDetail(encodeGdacsDetail(GdacsDetail())))
        assertEquals(null,decodeGdacsDetail("not json"))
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

# Probe for the next patch (settings of GDACS, the icon of the disasters): code only, nothing changes.
out=[]
def dump(p,a=1,b=10**6,title=None):
    try: L=open(p,encoding='utf-8').read().split('\n')
    except Exception as e: out.append('!! '+p+' '+repr(e)); return
    out.append('\n==== %s %d-%d (of %d)'%(title or p,a,min(b,len(L)),len(L)))
    for i in range(a-1,min(b,len(L))): out.append('%5d|%s'%(i+1,L[i]))
def around(pat,before=3,after=25,limit=12):
    n=0
    for p in sorted(glob.glob('app/src/main/java/**/*.kt',recursive=True)):
        L=open(p,encoding='utf-8').read().split('\n')
        for i,l in enumerate(L):
            if re.search(pat,l):
                n+=1
                if n>limit: return
                dump(p,max(1,i+1-before),i+1+after,p+' /'+pat+'/')
dump(G,1,139)
around(r'fun TypePills\(',3,45,2)
around(r'fun gdacsGlyphD\(',2,12,2)
around(r'object FireSettings|fun rememberFireSettings',2,30,3)
around(r'enum class Glyph\b|Glyph\.Cyclone ->|Cyclone *\(',2,14,6)
around(r'"!!!"|Exclaim|Glyph\.Disaster|NearbyType\.Disaster ->',2,10,10)
open('tools/patches/p24_probe.txt','w',encoding='utf-8').write('\n'.join(out)+'\n')
print('probe',len(out))
