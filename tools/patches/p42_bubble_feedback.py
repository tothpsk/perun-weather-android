import re,sys
UI='app/src/main/java/sk/perun/weather/ui/'
HTML='app/src/main/assets/map/events_map.html'
M=UI+'EventsMap.kt'
T='app/src/test/java/sk/perun/weather/ui/GdacsMapTest.kt'
SK='app/src/main/res/values/strings_events.xml'; EN='app/src/main/res/values-en/strings_events.xml'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new):
    s=load(path); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:100])); return
    files[path]=s.replace(old,new)
def between(path,start,end,new):
    s=load(path); a=s.find(start); b=s.find(end)
    if s.count(start)!=1 or s.count(end)!=1 or a>b: errors.append('%s: block not found once: %s .. %s'%(path,start[:60],end[:40])); return
    files[path]=s[:a]+new+s[b:]
def resub(path,pattern,new):
    s=load(path); n=len(re.findall(pattern,s))
    if n!=1: errors.append('%s: pattern expected 1, found %d: %s'%(path,n,pattern[:80])); return
    files[path]=re.sub(pattern,lambda m:new,s)

# 1. The bubble of a flood, a cyclone and a volcano: the type in the colour of the level next to the icon of that colour,
#    as "fire" and the magnitude; then the time.
between(M,'internal fun gdacsPopupJson(','/** A point to highlight',r'''internal fun gdacsPopupJson(e: GdacsEvent,time: String,tick: Int,place: QuakePlace?=null): String {
    // The type in the colour of the alert level, as "fire" in the colour of its age; left out when it is the title.
    val type=uiText(gdacsTypeName(e.type)).takeIf { it!=gdacsTitle(e,place) }
    return JSONObject().put("id",e.id).put("tick",tick).put("lat",e.latitude).put("lon",e.longitude).put("r",GdacsPx)
        .put("title",gdacsTitle(e,place)).put("country",popupCountry(gdacsTitle(e,place),gdacsPlaceLine(e,place)))
        .put("mag",type ?: "").put("sep",if (type==null) "" else " \u00B7 ").put("time",time)
        .put("c",cssColor(gdacsLevelArgb(e.level))).put("icon",gdacsGlyphD(e.type)).toString()
}

''')
edit(T,'assertEquals("",named.getString("mag")); assertEquals("",named.getString("sep"));',r'''assertEquals(uiText(R.string.events_gdacs_cyclone),named.getString("mag")); assertEquals(" \u00B7 ",named.getString("sep"));''')
resub(T,r'assertEquals\(uiText\(R\.string\.events_gdacs_cyclone\)\+"[^"\n]*",named\.getString\("time"\)\)','assertEquals("11. 12. 11:00",named.getString("time"))')
edit(T,'assertEquals("t",bare.getString("time"))','assertEquals("t",bare.getString("time")); assertEquals("",bare.getString("mag")); assertEquals("",bare.getString("sep"))')

# 2. The bubble of an arrow: the state in words instead of TD / TS, the gusts by their word instead of an arrow.
edit(M,'listOf(uiText(R.string.events_tc_td),uiText(R.string.events_tc_ts))','listOf(uiText(R.string.events_tc_td_full),uiText(R.string.events_tc_ts_full))')
edit(M,'.put("people",uiText(R.string.events_detail_exposed_population))','.put("people",uiText(R.string.events_detail_exposed_population)).put("gusts",uiText(R.string.events_tc_gusts))')
for p,w in ((SK,('Tropická depresia','Tropická búrka','nárazy')),(EN,('Tropical depression','Tropical storm','gusts'))):
    edit(p,'</resources>','    <string name="events_tc_td_full">%s</string>\n    <string name="events_tc_ts_full">%s</string>\n    <string name="events_tc_gusts">%s</string>\n</resources>'%w)

# 3. The page: arrows on the canvas (they were page elements, always above the canvas markers), all tracks before all
#    markers, the bubble without the arrows of gusts and weakening.
edit(HTML,'const ArrowKm=600;',r"""// An arrow of a cyclone track on the canvas, like the markers: the icon of the cyclone is added after the tracks, so it
// is drawn above the line and the arrows and a tap on both goes to the icon. 12 px, turned along the track (deg).
const ArrowPath=window.Path2D?new Path2D('M3 2 L10 6 L3 10 L5 6 Z'):null;
const Arrow=window.L&&ArrowPath?L.CircleMarker.extend({_updatePath(){
  const r=this._renderer;if(!r||!r._drawing||this._empty())return;
  const p=this._point,ctx=r._ctx,o=this.options;
  clean(ctx,o.opacity);ctx.translate(p.x,p.y);ctx.rotate(o.deg*Math.PI/180);ctx.translate(-6,-6);
  ctx.fillStyle=o.color;ctx.fill(ArrowPath);
  ctx.lineWidth=1;ctx.strokeStyle='rgba(16,19,26,.75)';ctx.stroke(ArrowPath);ctx.restore();
}}):null;
function arrowAt(lat,lon,deg,c,alpha,tap){
  if(!Arrow)return;
  const m=new Arrow([lat,lon],{radius:6,color:c,deg:deg,weight:0,opacity:alpha,interactive:!!tap});
  if(tap)m.on('click',tap);
  S.dots.addLayer(m);
}
const ArrowKm=600;""")
between(HTML,'function arrows(s,c,alpha,acc){','// The track from the timeline of GDACS',r"""function arrows(s,c,alpha,acc){
  for(let i=0;i+1<s.length;i++){
    const a=s[i],b=s[i+1];if(!Array.isArray(a)||!Array.isArray(b)||Math.abs(b[1]-a[1])>180)continue;
    const k=Math.cos((a[0]+b[0])/2*Math.PI/180),dx=(b[1]-a[1])*k,dy=b[0]-a[0],len=Math.hypot(dx,dy)*111.2;if(!len)continue;
    const deg=-Math.atan2(dy,dx)*180/Math.PI;
    let at=ArrowKm-acc.d;
    while(at<=len){const t=at/len;arrowAt(a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t,deg,c,alpha,null);at+=ArrowKm}
    acc.d=(acc.d+len)%ArrowKm;
  }
}
""")
between(HTML,'function arrowSvg(','function trackPoints(q){',r"""function trackPopup(q,p){
  if(!S.map)return;
  const L0=S.labels||{},now=Date.now()/1000,el=div('qp');el.setAttribute('role','button');
  el.appendChild(div('qt',q.nm||''));
  let when=tpTime(p.t);
  if(p.fc)when+=' \u00b7 '+(L0.forecast||'')+(p.t<now&&q.iss?' ('+tpTime(q.iss,true)+')':'');
  el.appendChild(div('ql',when));
  // The state in words (tropical depression, tropical storm, category) in the colour of the level, the wind and the gusts.
  if(p.w>0){const l=div('ql'),b=document.createElement('b');l.style.display='block';b.textContent=tpCat(p.w);b.style.color=q.c;l.appendChild(b);
    l.appendChild(document.createTextNode(' \u00b7 '+Math.round(p.w)+' km/h'+(p.g>0?' \u00b7 '+(L0.gusts?L0.gusts+' ':'')+Math.round(p.g)+' km/h':'')));el.appendChild(l)}
  const x=[];if(p.pr>0)x.push(p.pr+' hPa');
  if(p.pop>0)x.push((L0.people||'')+': '+String(p.pop).replace(/\B(?=(\d{3})+(?!\d))/g,'\u00a0'));
  if(x.length)el.appendChild(div('ql',x.join(' \u00b7 ')));
  el.addEventListener('click',ev=>{ev.stopPropagation();call('open',q.id)});
  if(pop)pop.remove();popTick=null;popId=null;
  pop=L.popup({closeButton:false,className:'qpop',maxWidth:240,autoPanPadding:[12,12],offset:[0,-2]}).setLatLng([p.lat,p.lon]).setContent(el).openOn(S.map);
}
function arrowsOn(a,b,q,alpha,acc){
  const k=Math.cos((a.lat+b.lat)/2*Math.PI/180),dx=(b.lon-a.lon)*k,dy=b.lat-a.lat,len=Math.hypot(dx,dy)*111.2;if(!len)return;
  const deg=-Math.atan2(dy,dx)*180/Math.PI;
  let at=ArrowKm-acc.d;
  while(at<=len){
    const t=at/len,n=t<.5?a:b;
    const p={lat:a.lat+(b.lat-a.lat)*t,lon:a.lon+(b.lon-a.lon)*t,t:Math.round((a.t+(b.t-a.t)*t)/3600)*3600,fc:b.fc,w:n.w,g:n.g,pr:n.fc?0:n.pr,dec:n.dec,pop:n.fc?0:n.pop};
    arrowAt(p.lat,p.lon,deg,q.c,alpha,()=>{try{trackPopup(q,p)}catch(e){show('track: '+(e&&e.message||e))}});
    at+=ArrowKm;
  }
  acc.d=(acc.d+len)%ArrowKm;
}
""")
edit(HTML,"    const m=q.k==='l'&&Bolt?new Bolt(","  });\n  // Then the markers, above every track: the icon of a cyclone is never under a line or an arrow.\n  S.data.forEach(q=>{\n    const m=q.k==='l'&&Bolt?new Bolt(")

if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
