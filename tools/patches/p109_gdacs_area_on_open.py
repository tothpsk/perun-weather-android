import pathlib
B='app/src/main/java/sk/perun/weather/ui/'
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
COMP=r'''
/** The area of a flood or a volcano, asked for when its detail opens: it is big, so it does not come with the details of the whole list. Network, so on a background thread. */
internal object GdacsAreas {
    /** What was loaded in this run, for the map. */
    val shown=androidx.compose.runtime.mutableStateMapOf<String,List<List<Pair<Double,Double>>>>()
    private val memory=java.util.concurrent.ConcurrentHashMap<String,List<List<Pair<Double,Double>>>>()
    private val tried=java.util.concurrent.ConcurrentHashMap<String,Long>()
    private const val KeepSeconds=2*86400L
    private const val RetryMs=30_000L
    private fun key(e: GdacsEvent)=e.id+":"+e.episode
    private fun diskKey(k: String)="gdacs-area1://"+k
    private fun code(e: GdacsEvent): String? = when (e.type) { GdacsType.Flood -> "FL"; GdacsType.Volcano -> "VO"; else -> null }
    fun load(e: GdacsEvent): List<List<Pair<Double,Double>>>? {
        val code=code(e) ?: return null
        val k=key(e)
        memory[k]?.let { return it }
        NetCache.read(diskKey(k),KeepSeconds)?.let { b -> runCatching { decodeGdacsRings(org.json.JSONArray(String(b,Charsets.UTF_8))) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { memory[k]=it; return it } }
        val now=System.currentTimeMillis()
        if (now-(tried[k] ?: 0L)<RetryMs) return null
        tried[k]=now
        val rings=runCatching { parseGdacsArea(String(fetchSlow(GdacsApi+"polygons/getgeometry?eventtype="+code+"&eventid="+e.id.substringAfter(':')+"&episodeid="+e.episode,GdacsDetailReadMs),Charsets.UTF_8)) }.getOrNull()
        if (rings.isNullOrEmpty()) return null
        memory[k]=rings
        NetCache.write(diskKey(k),encodeGdacsRings(rings).toString().toByteArray(Charsets.UTF_8))
        return rings
    }
}
'''
p,s=edit(B+'Gdacs.kt',[
    ('val points: List<GdacsTrackPoint> = emptyList(),\n    val area: List<List<Pair<Double,Double>>> = emptyList())','val points: List<GdacsTrackPoint> = emptyList())'),
    ('\n    if (d.area.isNotEmpty()) put("area",encodeGdacsRings(d.area))',''),
    (',decodeGdacsRings(o.optJSONArray("area"))',''),
    ('val area=if (e.type==GdacsType.Volcano) CompletableFuture.supplyAsync<List<List<Pair<Double,Double>>>?> {\n            runCatching { parseGdacsArea(text(GdacsApi+"polygons/getgeometry?eventtype=VO&eventid="+num+"&episodeid="+e.episode)) }.getOrNull()\n        } else null\n        ',''),
    ('\n            val ring=runCatching { area?.join() }.getOrNull()\n            if (!ring.isNullOrEmpty()) d=(d ?: GdacsDetail()).copy(area=ring)',''),
    ('"gdacs-detail4://"','"gdacs-detail3://"'),
])
p.write_text(s.rstrip('\n')+'\n'+COMP,encoding='utf-8')
print('patched Gdacs.kt')
p,s=edit(B+'EventsMap.kt',[
    ('details: Map<String,GdacsDetail> = emptyMap()): List<JSONObject> =','details: Map<String,GdacsDetail> = emptyMap(),areas: Map<String,List<List<Pair<Double,Double>>>> = emptyMap()): List<JSONObject> ='),
    ('.also { o -> details[e.id]?.area?.takeIf { it.isNotEmpty() }?.let { a -> o.put(','.also { o -> areas[e.id]?.takeIf { it.isNotEmpty() }?.let { a -> o.put('),
])
p.write_text(s,encoding='utf-8')
print('patched EventsMap.kt')
p,s=edit(B+'AlertEvents.kt',[
    ('private fun DisasterDetail(e: GdacsEvent,d: GdacsData,place: QuakePlace?,detail: GdacsDetail?,onClose: ()->Unit,onZoom: ()->Unit) {','private fun DisasterDetail(e: GdacsEvent,d: GdacsData,place: QuakePlace?,detail: GdacsDetail?,onClose: ()->Unit,onZoom: ()->Unit) {\n    androidx.compose.runtime.LaunchedEffect(e.id) {\n        if (e.id !in GdacsAreas.shown) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsAreas.load(e) }?.let { GdacsAreas.shown[e.id]=it }\n    }'),
    ('val model=remember(quakes,storms,fires,disasters,gdacsDetails.toMap()) {','val model=remember(quakes,storms,fires,disasters,gdacsDetails.toMap(),GdacsAreas.shown.toMap()) {'),
    ('gdacsMapItems(it.all,it.nearby.map { e -> e.id }.toSet(),gdacsDetails)','gdacsMapItems(it.all,it.nearby.map { e -> e.id }.toSet(),gdacsDetails,GdacsAreas.shown.toMap())'),
])
p.write_text(s,encoding='utf-8')
print('patched AlertEvents.kt')
p,s=edit('app/src/test/java/sk/perun/weather/ui/GdacsAreaTest.kt',[
    ('    @Test fun theDiskKeepsTheArea() {\n        val d=GdacsDetail(area=listOf(listOf(1.0 to 2.0,3.0 to 4.0,5.0 to 6.0,1.0 to 2.0)))\n        assertEquals(d,decodeGdacsDetail(encodeGdacsDetail(d)))\n    }\n','    @Test fun theRingsSurviveTheDisk() {\n        val a=listOf(listOf(1.0 to 2.0,3.0 to 4.0,5.0 to 6.0,1.0 to 2.0))\n        assertEquals(a,decodeGdacsRings(org.json.JSONArray(encodeGdacsRings(a).toString())))\n    }\n'),
])
p.write_text(s,encoding='utf-8')
print('patched GdacsAreaTest.kt')
