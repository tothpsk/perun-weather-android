import os,sys
UI='app/src/main/java/sk/perun/weather/ui/'
RES='app/src/main/res/'
TESTS='app/src/test/java/sk/perun/weather/ui/'
PAGE='app/src/main/assets/map/events_map.html'
files={}
errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,count=1):
    s=load(path); n=s.count(old)
    if n!=count: errors.append('%s: expected %d, found %d: %s'%(path,count,n,old[:90].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)
def before(path,anchor,add,count=1):
    edit(path,anchor,add+anchor,count)

M=UI+'EventsMap.kt'
before(M,'/** Earthquakes first, fires, then strikes:',r"""/** Marker radius of a disaster on the map in CSS pixels: larger than the other markers so the icon of its type fits, growing a little with the alert level. */
internal fun gdacsDotPx(l: GdacsLevel)=10.0+l.ordinal
/** The path of the icon of a disaster type (24-unit box), the same as in the pills and cards. */
internal fun gdacsGlyphD(t: GdacsType): String = when (t) { GdacsType.Volcano ->VolcanoGlyphD; GdacsType.Flood ->FloodGlyphD; GdacsType.Cyclone ->CycloneGlyphD }
/**
 * The disasters for the page: those inside the radius in the colour of their alert level, the rest grey; drawn outside
 * before inside, weaker before stronger and older before newer, so a red event in the radius is on top.
 */
internal fun gdacsMapItems(all: List<GdacsEvent>,inside: Set<String>): List<JSONObject> =
    all.sortedWith(compareBy<GdacsEvent>({ it.id in inside },{ it.level },{ it.from },{ it.id })).map { e ->
        val argb=if (e.id in inside) gdacsLevelArgb(e.level) else QuakeOutsideArgb
        JSONObject().put("id",e.id).put("k","g").put("lat",e.latitude).put("lon",e.longitude).put("r",gdacsDotPx(e.level))
            .put("c",cssColor(argb)).put("in",e.id in inside).put("g",glyphOn(argb)).put("d",gdacsGlyphD(e.type))
    }
// Disasters go first in the list below: the largest markers, under the others, so those stay visible and can be tapped.
""")
edit(M,'fires: List<JSONObject> = emptyList()): String','fires: List<JSONObject> = emptyList(),disasters: List<JSONObject> = emptyList()): String')
edit(M,'JSONArray(quakes+fires+strikes)','JSONArray(disasters+quakes+fires+strikes)')
edit(M,'areaKm: Int,fires: Boolean=false): JSONObject {','areaKm: Int,fires: Boolean=false,disasters: Boolean=false): JSONObject {')
edit(M,'worldNote(quakes,lightning,fires)?.let { o.put("world",it) }',r"""// Disasters: the icons of the types and the colours of the alert levels of GDACS.
    if (disasters) o.put("disaster",JSONObject().put("label",uiText(R.string.events_legend_disaster))
        .put("types",JSONArray(GdacsType.values().map { t -> JSONObject().put("t",uiText(gdacsTypeName(t))).put("d",gdacsGlyphD(t)) }))
        .put("bands",JSONArray(GdacsLevel.values().map { l -> JSONObject().put("t",uiText(gdacsLevelName(l))).put("c",cssColor(gdacsLevelArgb(l))).put("g",glyphOn(gdacsLevelArgb(l))) })))
    worldNote(quakes,lightning,fires,disasters)?.let { o.put("world",it) }""")
edit(M,'fires: Boolean): String? =','fires: Boolean,disasters: Boolean=false): String? =')
edit(M,'.takeIf { quakes },uiText(R.string.events_legend_world_near)','.takeIf { quakes },uiText(R.string.events_legend_world_disasters).takeIf { disasters },uiText(R.string.events_legend_world_near)')
before(M,'/** A point to highlight (and fly to):',r"""/** The popup of a disaster: the title with the muted country, the icon of its type and the alert level in its colour, then the type (unless it is the title) and the start. */
internal fun gdacsPopupJson(e: GdacsEvent,time: String,tick: Int): String =
    JSONObject().put("id",e.id).put("tick",tick).put("lat",e.latitude).put("lon",e.longitude).put("r",gdacsDotPx(e.level))
        .put("title",gdacsTitle(e)).put("country",popupCountry(gdacsTitle(e),gdacsCountry(e))).put("mag",uiText(gdacsLevelName(e.level))).put("sep"," \u00B7 ")
        .put("time",listOfNotNull(uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e) },time).joinToString(" \u00B7 "))
        .put("c",cssColor(gdacsLevelArgb(e.level))).put("icon",gdacsGlyphD(e.type)).toString()

""")

A=UI+'AlertEvents.kt'
edit(A,'    is NearbyItem.Disaster ->MapTarget(id,event.latitude,event.longitude,10.0)','    is NearbyItem.Disaster ->MapTarget(id,event.latitude,event.longitude,gdacsDotPx(event.level))')
edit(A,'if (quakes!=null || storms!=null || fires!=null) {','if (quakes!=null || storms!=null || fires!=null || disasters!=null) {')
edit(A,'fires?.settings?.radiusKm).distinct()','fires?.settings?.radiusKm,disasters?.settings?.radiusKm).distinct()')
edit(A,'val model=remember(quakes,storms,fires) {','val model=remember(quakes,storms,fires,disasters) {')
edit(A,'fires?.let { fireMapItems(it.all,it.inside,fireNow) }.orEmpty()),','fires?.let { fireMapItems(it.all,it.inside,fireNow) }.orEmpty(),\n                    disasters?.let { gdacsMapItems(it.all,it.nearby.map { e -> e.id }.toSet()) }.orEmpty()),')
edit(A,'mapLegend(quakes!=null,storms!=null,fit,fires!=null).toString())','mapLegend(quakes!=null,storms!=null,fit,fires!=null,disasters!=null).toString())')
before(A,'else quakes?.let { d -> d.mapEvents.firstOrNull { it.id==id }?.let { e -> quakePopupJson(','else if (id.startsWith("VO:") || id.startsWith("FL:") || id.startsWith("TC:")) disasters?.let { g -> g.event(id)?.let { e -> gdacsPopupJson(e,DetailTime.format(e.from.atZone(g.zone)),tapTick) } }\n                ')
# A disaster has its name and country from GDACS: no place lookup (Nominatim) for its card, its marker or its detail.
edit(A,'resolver.want(item.placePoint())','if (item !is NearbyItem.Disaster) resolver.want(item.placePoint())',3)
edit(A,'resolver.seen(point,it.boundsInWindow().height>0f)','if (item !is NearbyItem.Disaster) resolver.seen(point,it.boundsInWindow().height>0f)')

before(PAGE,"function esc(t){return String(t)",r"""// A disaster of GDACS: a disc in the colour of its alert level (grey and faded outside the area) with the icon of its
// type inside, in white or dark (g from the app). The path of the icon comes from the app (24-unit box), one Path2D per icon.
const iconPaths={};
function iconPath(d){return iconPaths[d]||(iconPaths[d]=new Path2D(d))}
const Disaster=window.L&&window.Path2D?L.CircleMarker.extend({_updatePath(){
  const r=this._renderer;if(!r||!r._drawing||this._empty())return;
  const p=this._point,ctx=r._ctx,s=this._radius,o=this.options,k=s*1.5/24;
  clean(ctx,o.opacity);ctx.beginPath();ctx.arc(p.x,p.y,s,0,Math.PI*2);ctx.fillStyle=o.color;ctx.fill();
  ctx.lineWidth=1;ctx.strokeStyle='rgba(16,19,26,.6)';ctx.stroke();
  if(o.icon){ctx.translate(p.x,p.y);ctx.scale(k,k);ctx.translate(-12,-12);ctx.lineWidth=Math.max(1.3,s*.15)/k;ctx.strokeStyle=o.glyph;ctx.stroke(iconPath(o.icon))}
  ctx.restore();
}}):null;
""")
before(PAGE,"const pinSvg=svg(14,18,",r"""function disasterSvg(c,g,d,size,alpha){return svg(size,size,'<g opacity="'+(alpha||1)+'"><circle cx="12" cy="12" r="11" fill="'+esc(c)+'" stroke="rgba(16,19,26,.6)" stroke-width="1"/>'+(d?'<path transform="translate(12 12) scale(.72) translate(-12 -12)" d="'+esc(d)+'" fill="none" stroke="'+esc(g)+'" stroke-width="2.4" stroke-linejoin="round" stroke-linecap="round"/>':'')+'</g>')}
""")
before(PAGE,"h+=row(ringSvg,L0.area||'');",r"""if(L0.disaster){const D=L0.disaster,T=D.types||[],B=D.bands||[],d0=T.length?T[0].d:'',b1=B[1]||B[0]||{c:'#FFA726',g:'#10131A'};
    h+=row(disasterSvg(b1.c,b1.g,d0,18),D.label);h+=bands(T.map(t=>({sym:iconSvg(t.d,'#BBC4D2'),t:t.t})));h+=bands(B.map(b=>({sym:disasterSvg(b.c,b.g,'',12),t:b.t})))}
  """)
before(PAGE,"(L0.quake?quakeSvg(L0.outside.c,'#10131A',16,.7):'')+",r"""(L0.disaster?disasterSvg(L0.outside.c,'#10131A',(L0.disaster.types||[]).length?L0.disaster.types[0].d:'',16,.7):'')+""")
before(PAGE,":q.k==='q'&&Quake?new Quake(",r""":q.k==='g'&&Disaster?new Disaster([q.lat,q.lon],{radius:q.r,color:q.c,glyph:q.g||'#10131A',icon:q.d,weight:0,opacity:q.in?1:.7})
      """)
edit(PAGE,"// The app sends earthquakes first, then fires and strikes,","// The app sends disasters first, then earthquakes, fires and strikes,")

def strings(path,rows):
    s=load(path); i=s.rfind('</resources>')
    if i<0: errors.append(path+': no resources end'); return
    if 'name="events_legend_disaster"' in s: errors.append(path+': events_legend_disaster exists'); return
    files[path]=s[:i]+rows+s[i:]
strings(RES+'values/strings_events.xml',r'''    <string name="events_legend_disaster">Katastrofa (farba podľa úrovne GDACS)</string>
    <string name="events_legend_world_disasters">Katastrofy GDACS sú na mape z celého sveta.</string>
''')
strings(RES+'values-en/strings_events.xml',r'''    <string name="events_legend_disaster">Disaster (colour by GDACS level)</string>
    <string name="events_legend_world_disasters">GDACS disasters are shown for the whole world.</string>
''')

T=TESTS+'GdacsMapTest.kt'
if os.path.exists(T): errors.append(T+' exists')
else: files[T]=r"""package sk.perun.weather.ui

import sk.perun.weather.R
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsMapTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private fun ev(type: GdacsType,n: Long,level: GdacsLevel,hoursAgo: Long,name: String="",country: String="")=
        GdacsEvent(type,type.code+":"+n,1,level,name,country,10.0,20.0,now.minusSeconds(hoursAgo*3600),now,null,null,true,null,500.0,0.0)

    @Test fun markers() {
        val red=ev(GdacsType.Cyclone,1,GdacsLevel.Red,9); val green=ev(GdacsType.Flood,2,GdacsLevel.Green,1); val far=ev(GdacsType.Volcano,3,GdacsLevel.Red,2)
        val items=gdacsMapItems(listOf(red,green,far),setOf(red.id,green.id))
        // Outside first, then weaker before stronger: the red event of the radius is drawn on top.
        assertEquals(listOf("VO:3","FL:2","TC:1"),items.map { it.getString("id") })
        assertTrue(items.all { it.getString("k")=="g" })
        assertEquals(listOf(false,true,true),items.map { it.getBoolean("in") })
        assertEquals(listOf(cssColor(QuakeOutsideArgb),"#66BB6A","#EF5350"),items.map { it.getString("c") })
        assertEquals(listOf(VolcanoGlyphD,FloodGlyphD,CycloneGlyphD),items.map { it.getString("d") })
        assertEquals(listOf(12.0,10.0,12.0),items.map { it.getDouble("r") })
        assertEquals(listOf(10.0,11.0,12.0),GdacsLevel.values().map { gdacsDotPx(it) })
        // Larger than the largest earthquake marker, so the icon fits.
        assertTrue(gdacsDotPx(GdacsLevel.Green)>quakeDotPx(9.0))
        // Under the other markers.
        val q=JSONObject().put("k","q"); val l=JSONObject().put("k","l"); val f=JSONObject().put("k","f")
        val json=JSONArray(eventsMapJson(listOf(q),listOf(l),listOf(f),items))
        assertEquals(listOf("g","g","g","q","f","l"),(0 until json.length()).map { json.getJSONObject(it).getString("k") })
    }

    @Test fun popup() {
        val named=JSONObject(gdacsPopupJson(ev(GdacsType.Cyclone,1,GdacsLevel.Orange,3,"BERTRAND-27","Madagascar"),"11. 12. 11:00",4))
        assertEquals("BERTRAND-27",named.getString("title")); assertEquals("Madagascar",named.getString("country"))
        assertEquals(uiText(R.string.events_gdacs_level_orange),named.getString("mag")); assertEquals("#FFA726",named.getString("c"))
        assertEquals(uiText(R.string.events_gdacs_cyclone)+" \u00B7 11. 12. 11:00",named.getString("time"))
        assertEquals(CycloneGlyphD,named.getString("icon")); assertEquals(4,named.getInt("tick")); assertEquals("TC:1",named.getString("id"))
        assertEquals(11.0,named.getDouble("r"),0.0)
        // The country is the title: not repeated. No name and no country: the type is the title and is not repeated either.
        val flood=JSONObject(gdacsPopupJson(ev(GdacsType.Flood,2,GdacsLevel.Green,3,"","Indonesia"),"t",1))
        assertEquals("Indonesia",flood.getString("title")); assertEquals("",flood.getString("country"))
        val bare=JSONObject(gdacsPopupJson(ev(GdacsType.Volcano,3,GdacsLevel.Red,3),"t",1))
        assertEquals(uiText(R.string.events_gdacs_volcano),bare.getString("title")); assertEquals("t",bare.getString("time"))
    }

    @Test fun legend() {
        val d=mapLegend(false,false,1000,false,true).getJSONObject("disaster")
        assertEquals(3,d.getJSONArray("types").length()); assertEquals(3,d.getJSONArray("bands").length())
        assertEquals(VolcanoGlyphD,d.getJSONArray("types").getJSONObject(0).getString("d"))
        assertEquals(listOf("#66BB6A","#FFA726","#EF5350"),(0 until 3).map { d.getJSONArray("bands").getJSONObject(it).getString("c") })
        assertFalse(mapLegend(true,true,1000,true).has("disaster"))
        assertEquals(uiText(R.string.events_legend_world_disasters),worldNote(false,false,false,true))
        assertNull(worldNote(false,false,false))
        assertTrue(mapLegend(true,false,1000,false,true).getString("world").contains(uiText(R.string.events_legend_world_disasters)))
    }
}
"""
if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
