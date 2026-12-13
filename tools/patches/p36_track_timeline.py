import os,sys
UI='app/src/main/java/sk/perun/weather/ui/'
TESTS='app/src/test/java/sk/perun/weather/ui/'
HTML='app/src/main/assets/map/events_map.html'
G=UI+'Gdacs.kt'; M=UI+'EventsMap.kt'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new):
    s=load(path); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:100].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)

# ---- Gdacs.kt: the points of the timeline (time, actual or forecast, wind, gusts, pressure, weakening, people).
edit(G,'''internal data class GdacsDetail(val vei: Int?=null,val deaths: Long?=null,val displaced: Long?=null,val exposed: Long?=null,
    val track: List<List<Pair<Double,Double>>> = emptyList())
internal class GdacsDetailAnswer(val detail: GdacsDetail,val buffer74: String?)''',
'''internal data class GdacsDetail(val vei: Int?=null,val deaths: Long?=null,val displaced: Long?=null,val exposed: Long?=null,
    val track: List<List<Pair<Double,Double>>> = emptyList(),val points: List<GdacsTrackPoint> = emptyList())
/**
 * One point of the track of a cyclone from the timeline of GDACS (gettimeline): a bulletin (actual) or a forecast of the
 * latest bulletin. Wind and gusts in km/h (GDACS gives m/s), pressure in hPa (GDACS gives 0 for a forecast), people in
 * the area of the bulletin; null where GDACS says nothing.
 */
internal data class GdacsTrackPoint(val latitude: Double,val longitude: Double,val time: Instant,val actual: Boolean,val current: Boolean,
    val windKmh: Double?=null,val gustKmh: Double?=null,val pressure: Int?=null,val weakening: Boolean=false,val people: Long?=null)
internal class GdacsDetailAnswer(val detail: GdacsDetail,val buffer74: String?,val timeline: String?=null)''')
edit(G,'''    var buffer: String?=null
    val imp=p.optJSONArray("impacts")
    if (imp!=null) for (i in 0 until imp.length()) {
        val u=imp.optJSONObject(i)?.optJSONObject("resource")?.gdacsText("buffer74")
        if (!u.isNullOrEmpty()) { buffer=u; break }
    }
    return GdacsDetailAnswer(GdacsDetail(vei,deaths.takeIf { hasDeaths },displaced.takeIf { hasDisplaced }),buffer)''',
'''    var buffer: String?=null; var timeline: String?=null
    val imp=p.optJSONArray("impacts")
    if (imp!=null) for (i in 0 until imp.length()) {
        val r=imp.optJSONObject(i)?.optJSONObject("resource") ?: continue
        if (buffer==null) r.gdacsText("buffer74").takeIf { it.isNotEmpty() }?.let { buffer=it }
        if (timeline==null) r.gdacsText("timeline").takeIf { it.isNotEmpty() }?.let { timeline=it }
    }
    return GdacsDetailAnswer(GdacsDetail(vei,deaths.takeIf { hasDeaths },displaced.takeIf { hasDisplaced }),buffer,timeline)''')
edit(G,'''/** The detail as stored on disk: the numbers and the track as [[lat,lon],...] per segment. */''',
'''/** "13 Dec 2026 00:00", UTC. */
private val GdacsAdvisoryTime=java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy HH:mm",java.util.Locale.ENGLISH)
/**
 * gettimeline of a cyclone: one item per bulletin plus the forecast points of the latest one (actual False), oldest
 * first. The outlines of the wind areas (wind39coordinates, most of the 1 MB) are not read. Sorted by time, one per time.
 */
internal fun parseGdacsTimeline(json: String): List<GdacsTrackPoint> {
    val items=JSONObject(json).optJSONObject("channel")?.optJSONArray("item") ?: return emptyList()
    val points=(0 until items.length()).mapNotNull { i ->
        val o=items.optJSONObject(i) ?: return@mapNotNull null
        val lat=o.gdacsText("latitude").toDoubleOrNull()?.takeIf { it.isFinite() && it in -90.0..90.0 } ?: return@mapNotNull null
        val lon=o.gdacsText("longitude").toDoubleOrNull()?.takeIf { it.isFinite() && it in -180.0..180.0 } ?: return@mapNotNull null
        val time=runCatching { LocalDateTime.parse(o.gdacsText("advisory_datetime"),GdacsAdvisoryTime).toInstant(ZoneOffset.UTC) }.getOrNull() ?: return@mapNotNull null
        fun num(k: String)=o.gdacsText(k).toDoubleOrNull()?.takeIf { it.isFinite() && it>0.0 }
        GdacsTrackPoint(lat,lon,time,o.gdacsText("actual").equals("true",ignoreCase=true),o.gdacsText("current").equals("true",ignoreCase=true),
            num("wind_speed")?.times(3.6),num("wind_gusts")?.times(3.6),num("pressure")?.roundToInt(),
            o.gdacsText("alertdecreased").equals("true",ignoreCase=true),num("pop")?.toLong())
    }
    return points.sortedBy { it.time }.distinctBy { it.time }
}
/** The points on disk: [lat,lon,epoch s,actual,current,wind,gust,pressure,weakening,people], -1 for nothing. */
internal fun encodeGdacsPoints(points: List<GdacsTrackPoint>): org.json.JSONArray = org.json.JSONArray(points.map { p ->
    org.json.JSONArray().put(p.latitude).put(p.longitude).put(p.time.epochSecond).put(if (p.actual) 1 else 0).put(if (p.current) 1 else 0)
        .put(p.windKmh ?: -1.0).put(p.gustKmh ?: -1.0).put(p.pressure ?: -1).put(if (p.weakening) 1 else 0).put(p.people ?: -1L) })
internal fun decodeGdacsPoints(a: org.json.JSONArray?): List<GdacsTrackPoint> = if (a==null) emptyList() else (0 until a.length()).map { i ->
    val p=a.getJSONArray(i)
    GdacsTrackPoint(p.getDouble(0),p.getDouble(1),Instant.ofEpochSecond(p.getLong(2)),p.getInt(3)==1,p.getInt(4)==1,
        p.getDouble(5).takeIf { it>=0 },p.getDouble(6).takeIf { it>=0 },p.getInt(7).takeIf { it>=0 },p.getInt(8)==1,p.getLong(9).takeIf { it>=0 })
}
/** The detail as stored on disk: the numbers and the track as [[lat,lon],...] per segment. */''')
edit(G,'''}) } })
}.toString()''','''}) } })
    if (d.points.isNotEmpty()) put("pts",encodeGdacsPoints(d.points))
}.toString()''')
edit(G,'''p.getDouble(0) to p.getDouble(1) } })
}.getOrNull()''','''p.getDouble(0) to p.getDouble(1) } },decodeGdacsPoints(o.optJSONArray("pts")))
}.getOrNull()''')
# A new key: the details stored by earlier builds have no points.
edit(G,'''private fun diskKey(key: String)="gdacs-detail://"+key''','''private fun diskKey(key: String)="gdacs-detail2://"+key''')
edit(G,'''            val path=runCatching { track?.join() }.getOrNull()''',
'''            // The timeline (up to 1 MB, the outlines of the wind areas) for the times and the winds of the track points.
            answer?.timeline?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching {
                val points=parseGdacsTimeline(String(fetchBytes(u),Charsets.UTF_8))
                if (points.size>=2) d=(d ?: GdacsDetail()).copy(points=points)
            } }
            val path=runCatching { track?.join() }.getOrNull()''')

# ---- EventsMap.kt: the points for the page and the texts of the bubble.
edit(M,'''            .also { o -> details[e.id]?.track?.takeIf { it.isNotEmpty() }?.let { t -> o.put("trk",JSONArray(t.map { s -> JSONArray(s.map { (la,lo) -> JSONArray().put(la).put(lo) }) })) } }''',
'''            .also { o -> details[e.id]?.track?.takeIf { it.isNotEmpty() }?.let { t -> o.put("trk",JSONArray(t.map { s -> JSONArray(s.map { (la,lo) -> JSONArray().put(la).put(lo) }) })) } }
            .also { o -> details[e.id]?.points?.takeIf { it.size>=2 }?.let { p -> o.put("nm",gdacsTitle(e)).put("tp",gdacsPointsJson(p)) } }''')
edit(M,'''// Disasters go first in the list below:''','''/** The track points for the page: [lat,lon,epoch s,actual,wind km/h,gust km/h,hPa,weakening,people], 0 for nothing. */
internal fun gdacsPointsJson(points: List<GdacsTrackPoint>): JSONArray = JSONArray(points.map { p ->
    JSONArray().put(p.latitude).put(p.longitude).put(p.time.epochSecond).put(if (p.actual) 1 else 0).put(p.windKmh ?: 0.0).put(p.gustKmh ?: 0.0)
        .put(p.pressure ?: 0).put(if (p.weakening) 1 else 0).put(p.people ?: 0L) })
// Disasters go first in the list below:''')
edit(M,'''.put("refresh",uiText(R.string.events_map_refresh)).put("legend",uiText(R.string.events_map_legend))''',
'''.put("refresh",uiText(R.string.events_map_refresh)).put("legend",uiText(R.string.events_map_legend))
        // The bubble of an arrow on the track of a cyclone: time in the zone of the place, the categories, the forecast.
        .put("lang",appLocale.toLanguageTag()).put("tz",(runCatching { java.time.ZoneId.of(location.timezone) }.getOrNull() ?: java.time.ZoneId.systemDefault()).id)
        .put("forecast",uiText(R.string.events_gdacs_forecast)).put("people",uiText(R.string.events_detail_exposed_population))
        .put("cats",JSONArray(listOf(uiText(R.string.events_tc_td),uiText(R.string.events_tc_ts))+(1..5).map { uiText(R.string.events_tc_category,it) }))''')

# ---- The page: segments solid (past) or dotted (forecast), arrows every ArrowKm with their own bubble.
edit(HTML,'''  const labels=cfg.labels||{};
''','''  const labels=cfg.labels||{};S.labels=labels;
''')
edit(HTML,'''function setData(list){''',r'''// The track from the timeline of GDACS: q.tp = [lat,lon,epoch s,actual,wind,gust,hPa,weakening,people], oldest first.
// A segment ending in a bulletin is solid, one ending in a forecast dotted; a forecast whose time has passed is fainter.
// Each arrow can be tapped (32 px target): time interpolated along the segment, the values of the nearer point.
const Fmt={};
function tpTime(sec,dayOnly){
  const L0=S.labels||{},k=(L0.lang||'')+'|'+(L0.tz||'')+'|'+(dayOnly?1:0);
  try{const f=Fmt[k]||(Fmt[k]=new Intl.DateTimeFormat(L0.lang||undefined,dayOnly?{timeZone:L0.tz||undefined,day:'numeric',month:'numeric'}:{timeZone:L0.tz||undefined,weekday:'short',day:'numeric',month:'numeric',hour:'2-digit',minute:'2-digit'}));return f.format(new Date(sec*1000))}
  catch(e){return new Date(sec*1000).toLocaleString()}
}
function tpCat(w){const c=(S.labels||{}).cats||[];if(!(w>0)||c.length<7)return '';return w<63?c[0]:w<119?c[1]:w<154?c[2]:w<178?c[3]:w<209?c[4]:w<252?c[5]:c[6]}
function arrowSvg(deg,c,alpha){return '<svg width="12" height="12" viewBox="0 0 12 12" aria-hidden="true" style="display:block;transform:rotate('+deg+'deg);opacity:'+alpha+'"><path d="M3 2 L10 6 L3 10 L5 6 Z" fill="'+esc(c)+'" stroke="rgba(16,19,26,.75)" stroke-width="1" stroke-linejoin="round"/></svg>'}
function trackPopup(q,p){
  if(!S.map)return;
  const L0=S.labels||{},now=Date.now()/1000,el=div('qp');el.setAttribute('role','button');
  el.appendChild(div('qt',q.nm||''));
  let when=tpTime(p.t);
  if(p.fc)when+=' \u00b7 '+(L0.forecast||'')+(p.t<now&&q.iss?' ('+tpTime(q.iss,true)+')':'');
  el.appendChild(div('ql',when));
  if(p.w>0){const l=div('ql'),b=document.createElement('b');b.textContent=tpCat(p.w);b.style.color=q.c;l.appendChild(b);
    l.appendChild(document.createTextNode('\u00a0\u00b7 '+Math.round(p.w)+' km/h'+(p.g>0?' \u00b7 \u2191'+Math.round(p.g)+' km/h':'')));el.appendChild(l)}
  const x=[];if(p.pr>0)x.push(p.pr+' hPa');if(p.dec)x.push('\u2198');
  if(p.pop>0)x.push((L0.people||'')+': '+String(p.pop).replace(/\B(?=(\d{3})+(?!\d))/g,'\u00a0'));
  if(x.length)el.appendChild(div('ql',x.join(' \u00b7 ')));
  el.addEventListener('click',ev=>{ev.stopPropagation();call('open',q.id)});
  if(pop)pop.remove();popTick=null;popId=null;
  pop=L.popup({closeButton:false,className:'qpop',maxWidth:240,autoPanPadding:[12,12],offset:[0,-2]}).setLatLng([p.lat,p.lon]).setContent(el).openOn(S.map);
}
function arrowsOn(a,b,q,alpha,acc){
  const k=Math.cos((a.lat+b.lat)/2*Math.PI/180),dx=(b.lon-a.lon)*k,dy=b.lat-a.lat,len=Math.hypot(dx,dy)*111.2;if(!len)return;
  const deg=(-Math.atan2(dy,dx)*180/Math.PI).toFixed(0);
  let at=ArrowKm-acc.d;
  while(at<=len){
    const t=at/len,n=t<.5?a:b;
    const p={lat:a.lat+(b.lat-a.lat)*t,lon:a.lon+(b.lon-a.lon)*t,t:Math.round((a.t+(b.t-a.t)*t)/3600)*3600,fc:b.fc,w:n.w,g:n.g,pr:n.fc?0:n.pr,dec:n.dec,pop:n.fc?0:n.pop};
    const m=L.marker([p.lat,p.lon],{icon:L.divIcon({className:'pin',iconSize:[32,32],iconAnchor:[16,16],html:'<div style="width:32px;height:32px;display:flex;align-items:center;justify-content:center">'+arrowSvg(deg,q.c,alpha)+'</div>'}),keyboard:false});
    m.on('click',()=>{try{trackPopup(q,p)}catch(e){show('track: '+(e&&e.message||e))}});
    S.dots.addLayer(m);
    at+=ArrowKm;
  }
  acc.d=(acc.d+len)%ArrowKm;
}
function trackPoints(q){
  const P=q.tp.filter(Array.isArray).map(a=>({lat:a[0],lon:a[1],t:a[2],fc:!a[3],w:a[4],g:a[5],pr:a[6],dec:!!a[7],pop:a[8]}));
  const now=Date.now()/1000,acc={d:ArrowKm/2};
  const last=P.filter(p=>!p.fc).pop();q.iss=last?last.t:0;
  for(let i=0;i+1<P.length;i++){
    const a=P[i],b=P[i+1];if(Math.abs(b.lon-a.lon)>180)continue;
    const old=b.fc&&b.t<now,op=(q.in?.9:.6)*(old?.5:1);
    S.dots.addLayer(L.polyline([[a.lat,a.lon],[b.lat,b.lon]],{color:q.c,weight:2.5,opacity:op,dashArray:b.fc?'1 6':null,lineCap:'round',interactive:false}));
    arrowsOn(a,b,q,Math.min(1,(q.in?.95:.65)*(b.fc?.8:1)*(old?.6:1)),acc);
  }
}
function setData(list){''')
edit(HTML,'''    if(q.k==='g'&&Array.isArray(q.trk)){''','''    if(q.k==='g'&&Array.isArray(q.tp)&&q.tp.length>1)trackPoints(q);
    else if(q.k==='g'&&Array.isArray(q.trk)){''')

NT=TESTS+'GdacsTimelineTest.kt'
if os.path.exists(NT): errors.append(NT+' exists')
else: files[NT]='''package sk.perun.weather.ui

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsTimelineTest {
    private val json="""{"channel":{"item":[
      {"latitude":"-13.84","longitude":"69.55","actual":"True","current":"true","wind_speed":"61.57368","wind_gusts":"77.16","pressure":"944","alertdecreased":"false","pop":"0","advisory_datetime":"13 Dec 2026 00:00","wind39coordinates":"1,2,3"},
      {"latitude":"-4.2","longitude":"94.2","actual":"True","current":"false","wind_speed":"17.59248","wind_gusts":"20.576","pressure":"1009","alertdecreased":"false","pop":"36278","advisory_datetime":"02 Dec 2026 12:00"},
      {"latitude":"-24.37","longitude":"72.36","actual":"False","current":"false","wind_speed":"26.38872","wind_gusts":"33.436","pressure":"0","alertdecreased":"true","pop":"0","advisory_datetime":"16 Dec 2026 12:00"},
      {"latitude":"x","longitude":"72.36","advisory_datetime":"16 Dec 2026 18:00"}]}}"""
    @Test fun pointsInTimeOrderWithKmh() {
        val p=parseGdacsTimeline(json)
        assertEquals(3,p.size)
        assertEquals(Instant.parse("2026-12-02T12:00:00Z"),p[0].time)
        assertEquals(63.3,p[0].windKmh!!,0.1)
        assertEquals(36278L,p[0].people)
        assertTrue(p[1].actual && p[1].current)
        assertEquals(221.7,p[1].windKmh!!,0.1)
        assertEquals(944,p[1].pressure)
        assertTrue(!p[2].actual && p[2].weakening)
        assertEquals(null,p[2].pressure)
    }
    @Test fun theDiskKeepsThePoints() {
        val d=GdacsDetail(exposed=5,track=listOf(listOf(1.0 to 2.0,3.0 to 4.0)),points=parseGdacsTimeline(json))
        assertEquals(d,decodeGdacsDetail(encodeGdacsDetail(d)))
        assertEquals(GdacsDetail(vei=3),decodeGdacsDetail(encodeGdacsDetail(GdacsDetail(vei=3))))
    }
    @Test fun theDetailNamesTheTimeline() {
        val a=parseGdacsDetail(JSONObject().put("properties",JSONObject().put("impacts",org.json.JSONArray()
            .put(JSONObject().put("resource",JSONObject().put("timeline","https://www.gdacs.org/t?id=1").put("buffer74","https://www.gdacs.org/b?id=2"))))).toString())
        assertEquals("https://www.gdacs.org/t?id=1",a.timeline)
        assertEquals("https://www.gdacs.org/b?id=2",a.buffer74)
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
