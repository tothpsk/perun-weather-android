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
private const val GdacsAreaRings=12
private const val GdacsAreaPoints=250

private fun gdacsPerpDist(p: Pair<Double,Double>,a: Pair<Double,Double>,b: Pair<Double,Double>): Double {
    val dx=b.second-a.second; val dy=b.first-a.first
    val l=dx*dx+dy*dy
    if (l==0.0) return Math.hypot(p.second-a.second,p.first-a.first)
    val t=(((p.second-a.second)*dx+(p.first-a.first)*dy)/l).coerceIn(0.0,1.0)
    return Math.hypot(p.second-(a.second+t*dx),p.first-(a.first+t*dy))
}
private fun gdacsDouglasPeucker(r: List<Pair<Double,Double>>,tol: Double): List<Pair<Double,Double>> {
    val keep=BooleanArray(r.size)
    keep[0]=true; keep[r.size-1]=true
    val stack=ArrayList<IntArray>()
    stack.add(intArrayOf(0,r.size-1))
    while (stack.isNotEmpty()) {
        val seg=stack.removeAt(stack.size-1)
        val s=seg[0]; val e=seg[1]
        var far=-1.0; var at=-1
        for (k in s+1 until e) { val d=gdacsPerpDist(r[k],r[s],r[e]); if (d>far) { far=d; at=k } }
        if (at>=0 && far>tol) { keep[at]=true; stack.add(intArrayOf(s,at)); stack.add(intArrayOf(at,e)) }
    }
    return r.filterIndexed { i,_ -> keep[i] }
}
/** A ring with at most maxPoints points: the tolerance (degrees) grows until it fits. */
internal fun simplifyGdacsRing(r: List<Pair<Double,Double>>,maxPoints: Int=GdacsAreaPoints): List<Pair<Double,Double>> {
    if (r.size<=maxPoints) return r
    var tol=0.0005
    var out=r
    while (out.size>maxPoints && tol<5.0) { out=gdacsDouglasPeucker(r,tol); tol*=1.6 }
    return out
}
/** getgeometry of a flood or a volcano: the rings of Poly_Affected (flood) or Poly_Circle (volcano), as latitude to longitude. */
internal fun parseGdacsArea(json: String): List<List<Pair<Double,Double>>> {
    val fs=JSONObject(json).optJSONArray("features") ?: return emptyList()
    for (i in 0 until fs.length()) {
        val f=fs.optJSONObject(i) ?: continue
        val cls=f.optJSONObject("properties")?.gdacsText("Class") ?: ""
        if (cls!="Poly_Affected" && cls!="Poly_Circle") continue
        val g=f.optJSONObject("geometry") ?: continue
        val c=g.optJSONArray("coordinates") ?: continue
        val parts: List<org.json.JSONArray> = when (g.gdacsText("type")) {
            "Polygon" -> listOf(c)
            "MultiPolygon" -> (0 until c.length()).mapNotNull { c.optJSONArray(it) }
            else -> continue
        }
        val rings=parts.mapNotNull { it.optJSONArray(0) }.map { r ->
            (0 until r.length()).mapNotNull { j -> r.optJSONArray(j)?.let { q ->
                val lon=q.optDouble(0); val lat=q.optDouble(1)
                if (lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
            } }
        }.filter { it.size>=4 }.sortedByDescending { it.size }.take(GdacsAreaRings).map { simplifyGdacsRing(it) }
        if (rings.isNotEmpty()) return rings
    }
    return emptyList()
}
/** The rings on disk: [[lat,lon],...] per ring, rounded to about 10 m. */
internal fun encodeGdacsRings(a: List<List<Pair<Double,Double>>>): org.json.JSONArray = org.json.JSONArray().apply {
    a.forEach { r -> put(org.json.JSONArray().apply { r.forEach { (la,lo) -> put(org.json.JSONArray().put(Math.round(la*1e4)/1e4).put(Math.round(lo*1e4)/1e4)) } }) }
}
internal fun decodeGdacsRings(a: org.json.JSONArray?): List<List<Pair<Double,Double>>> = if (a==null) emptyList() else (0 until a.length()).map { i ->
    val r=a.getJSONArray(i)
    (0 until r.length()).map { j -> val p=r.getJSONArray(j); p.getDouble(0) to p.getDouble(1) }
}
'''
p,s=edit(B+'Gdacs.kt',[
    ('val points: List<GdacsTrackPoint> = emptyList())','val points: List<GdacsTrackPoint> = emptyList(),\n    val area: List<List<Pair<Double,Double>>> = emptyList())'),
    ('if (d.points.isNotEmpty()) put("pts",encodeGdacsPoints(d.points))','if (d.points.isNotEmpty()) put("pts",encodeGdacsPoints(d.points))\n    if (d.area.isNotEmpty()) put("area",encodeGdacsRings(d.area))'),
    ('decodeGdacsPoints(o.optJSONArray("pts"))','decodeGdacsPoints(o.optJSONArray("pts")),decodeGdacsRings(o.optJSONArray("area"))'),
    ('val answer=runCatching { parseGdacsDetail(text(GdacsApi+"events/geteventdata?eventtype="+e.type.code+"&eventid="+num)) }.getOrNull()','val area=if (e.type==GdacsType.Volcano) CompletableFuture.supplyAsync<List<List<Pair<Double,Double>>>?> {\n            runCatching { parseGdacsArea(text(GdacsApi+"polygons/getgeometry?eventtype=VO&eventid="+num+"&episodeid="+e.episode)) }.getOrNull()\n        } else null\n        val answer=runCatching { parseGdacsDetail(text(GdacsApi+"events/geteventdata?eventtype="+e.type.code+"&eventid="+num)) }.getOrNull()'),
    ('if (!path.isNullOrEmpty()) d=(d ?: GdacsDetail()).copy(track=path)','if (!path.isNullOrEmpty()) d=(d ?: GdacsDetail()).copy(track=path)\n            val ring=runCatching { area?.join() }.getOrNull()\n            if (!ring.isNullOrEmpty()) d=(d ?: GdacsDetail()).copy(area=ring)'),
    ('"gdacs-detail3://"','"gdacs-detail4://"'),
])
p.write_text(s.rstrip('\n')+'\n'+COMP,encoding='utf-8')
print('patched Gdacs.kt')
p,s=edit(B+'EventsMap.kt',[
    ('.also { o -> details[e.id]?.points?.takeIf { it.size>=2 }?.let { p -> o.put("nm",gdacsTitle(e)).put("tp",gdacsPointsJson(p)) } }','.also { o -> details[e.id]?.points?.takeIf { it.size>=2 }?.let { p -> o.put("nm",gdacsTitle(e)).put("tp",gdacsPointsJson(p)) } }\n            .also { o -> details[e.id]?.area?.takeIf { it.isNotEmpty() }?.let { a -> o.put("area",JSONArray(a.map { r -> JSONArray(r.map { (la,lo) -> JSONArray().put(la).put(lo) }) })) } }'),
])
p.write_text(s,encoding='utf-8')
print('patched EventsMap.kt')
p,s=edit('app/src/main/assets/map/events_map.html',[
    ("if(q.k==='g'&&Array.isArray(q.tp)&&q.tp.length>1)trackPoints(q);","if(q.k==='g'&&Array.isArray(q.area)&&q.area.length)S.dots.addLayer(L.polygon(q.area.map(r=>[r]),{color:q.c,weight:2,opacity:q.in?.9:.65,fillColor:q.c,fillOpacity:q.in?.22:.14,interactive:false}));\n    if(q.k==='g'&&Array.isArray(q.tp)&&q.tp.length>1)trackPoints(q);"),
])
p.write_text(s,encoding='utf-8')
print('patched events_map.html')
T=r'''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GdacsAreaTest {
    @Test fun theAffectedAreaIsReadAndThePointLeftOut() {
        val g="""{"features":[{"geometry":{"type":"Point","coordinates":[1,2]},"properties":{"Class":"Point_Centroid"}},{"geometry":{"type":"Polygon","coordinates":[[[10.0,20.0],[11.0,20.0],[11.0,21.0],[10.0,20.0]]]},"properties":{"Class":"Poly_Affected"}}]}"""
        assertEquals(listOf(listOf(20.0 to 10.0,20.0 to 11.0,21.0 to 11.0,20.0 to 10.0)),parseGdacsArea(g))
    }
    @Test fun aMultiPolygonGivesOneRingPerPart() {
        val g="""{"features":[{"geometry":{"type":"MultiPolygon","coordinates":[[[[10.0,20.0],[11.0,20.0],[11.0,21.0],[10.0,20.0]]],[[[30.0,40.0],[31.0,40.0],[31.0,41.0],[32.0,41.0],[30.0,40.0]]]]},"properties":{"Class":"Poly_Affected"}}]}"""
        assertEquals(2,parseGdacsArea(g).size)
    }
    @Test fun otherClassesGiveNothing() {
        val g="""{"features":[{"geometry":{"type":"Polygon","coordinates":[[[10.0,20.0],[11.0,20.0],[11.0,21.0],[10.0,20.0]]]},"properties":{"Class":"Poly_Global"}}]}"""
        assertEquals(emptyList<List<Pair<Double,Double>>>(),parseGdacsArea(g))
    }
    @Test fun aBigRingIsSimplified() {
        val ring=(0 until 1000).map { i -> val a=2*Math.PI*i/1000; 10+Math.cos(a)*0.5 to 20+Math.sin(a)*0.5 }.let { it+it.first() }
        val out=simplifyGdacsRing(ring)
        assertTrue(out.size<=250)
        assertEquals(out.first(),out.last())
    }
    @Test fun theDiskKeepsTheArea() {
        val d=GdacsDetail(area=listOf(listOf(1.0 to 2.0,3.0 to 4.0,5.0 to 6.0,1.0 to 2.0)))
        assertEquals(d,decodeGdacsDetail(encodeGdacsDetail(d)))
    }
}
'''
pathlib.Path('app/src/test/java/sk/perun/weather/ui/GdacsAreaTest.kt').write_text(T,encoding='utf-8')
print('added GdacsAreaTest.kt')
