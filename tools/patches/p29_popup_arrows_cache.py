import re,sys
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

# 1. The disaster popup: the icon in the colour of the level carries the level, no "Green" text.
M=UI+'EventsMap.kt'
edit(M,'.put("mag",uiText(gdacsLevelName(e.level))).put("sep"," \\u00B7 ")','.put("mag","").put("sep","")')
edit(M,'/** The popup of a disaster: the title with the muted country, the icon of its type and the alert level in its colour, then the type (unless it is the title) and the start. */',
       '/** The popup of a disaster: the title with the muted country, the icon of its type in the colour of the alert level, then the type (unless it is the title) and the start. */')
T=TESTS+'GdacsMapTest.kt'
edit(T,'assertEquals(uiText(R.string.events_gdacs_level_orange),named.getString("mag"))','assertEquals("",named.getString("mag")); assertEquals("",named.getString("sep"))')
edit(T,'        assertTrue(Glyph.Disaster.let { true })\n','')

# 2. Arrows on the track: one about every 600 km along the whole track instead of six per segment.
edit(HTML,"    if(q.k==='g'&&Array.isArray(q.trk))q.trk.forEach(s=>{if(Array.isArray(s)&&s.length>1){S.dots.addLayer(L.polyline(s,{color:q.c,weight:2.5,opacity:q.in?.9:.6,interactive:false}));arrows(s,q.c,q.in?.95:.65)}});",
          "    if(q.k==='g'&&Array.isArray(q.trk)){const acc={d:ArrowKm/2};q.trk.forEach(s=>{if(Array.isArray(s)&&s.length>1){S.dots.addLayer(L.polyline(s,{color:q.c,weight:2.5,opacity:q.in?.9:.6,interactive:false}));arrows(s,q.c,q.in?.95:.65,acc)}})}")
s=load(HTML); m=re.search(r'// Arrows along the track of a cyclone.*?\nfunction setData\(list\)\{',s,re.S)
if not m: errors.append(HTML+': the arrows function not found')
else: files[HTML]=s[:m.start()]+r'''// Arrows along the track of a cyclone in the order of its points (GDACS: oldest first): one about every ArrowKm along
// the whole track (acc carries the distance over the segments), the first half way, in the colour of the track with a
// thin dark outline. The angle is taken on the map (longitude shortened by the latitude).
const ArrowKm=600;
function arrows(s,c,alpha,acc){
  for(let i=0;i+1<s.length;i++){
    const a=s[i],b=s[i+1];if(!Array.isArray(a)||!Array.isArray(b)||Math.abs(b[1]-a[1])>180)continue;
    const k=Math.cos((a[0]+b[0])/2*Math.PI/180),dx=(b[1]-a[1])*k,dy=b[0]-a[0];if(!dx&&!dy)continue;
    acc.d+=Math.hypot(dx,dy)*111.2;if(acc.d<ArrowKm)continue;acc.d=0;
    const deg=(-Math.atan2(dy,dx)*180/Math.PI).toFixed(0);
    const html='<svg width="12" height="12" viewBox="0 0 12 12" aria-hidden="true" style="display:block;transform:rotate('+deg+'deg);opacity:'+alpha+'"><path d="M3 2 L10 6 L3 10 L5 6 Z" fill="'+esc(c)+'" stroke="rgba(16,19,26,.75)" stroke-width="1" stroke-linejoin="round"/></svg>';
    S.dots.addLayer(L.marker([(a[0]+b[0])/2,(a[1]+b[1])/2],{icon:L.divIcon({className:'pin',iconSize:[12,12],iconAnchor:[6,6],html}),interactive:false,keyboard:false}));
  }
}
function setData(list){'''+s[m.end():]

# 3. GDACS lists are not Open-Meteo, so fetchBytes does not store them: the 30-minute cache and the 6-hour fallback need the write here.
G=UI+'Gdacs.kt'
edit(G,'    return try { String(fetchBytes(url),Charsets.UTF_8) } catch (e: Exception) {\n        if (gdacsNoContent(e))',
       '    return try { fetchBytes(url).also { NetCache.write(url,it) }.let { String(it,Charsets.UTF_8) } } catch (e: Exception) {\n        if (gdacsNoContent(e))')
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
