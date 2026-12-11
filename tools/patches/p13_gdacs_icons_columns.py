import os,re,sys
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
def soft(path,old,new):
    s=load(path)
    if s.count(old)==1: files[path]=s.replace(old,new)

# 1. Icons: the flood is three waves, the cyclone one spiral line; every disaster sits in a disc on the map again.
FLOOD="M 2.9,6.7 C 4.54,5 5.81,5 7.45,6.7 C 9.09,8.4 10.36,8.4 12,6.7 C 13.64,5 14.91,5 16.55,6.7 C 18.19,8.4 19.46,8.4 21.1,6.7 M 2.9,12 C 4.54,10.3 5.81,10.3 7.45,12 C 9.09,13.7 10.36,13.7 12,12 C 13.64,10.3 14.91,10.3 16.55,12 C 18.19,13.7 19.46,13.7 21.1,12 M 2.9,17.3 C 4.54,15.6 5.81,15.6 7.45,17.3 C 9.09,19 10.36,19 12,17.3 C 13.64,15.6 14.91,15.6 16.55,17.3 C 18.19,19 19.46,19 21.1,17.3"
CYCLONE="M 9.46,11.13 C 9.25,10.8 9.19,10.31 9.38,9.82 C 9.57,9.33 10.01,8.85 10.64,8.62 C 11.27,8.39 12.08,8.41 12.81,8.78 C 13.54,9.15 14.18,9.87 14.47,10.8 C 14.76,11.73 14.68,12.85 14.15,13.84 C 13.62,14.83 12.64,15.66 11.42,16.03 C 10.2,16.4 8.76,16.29 7.49,15.63 C 6.23,14.96 5.18,13.74 4.7,12.23 C 4.22,10.73 4.33,8.96 5.11,7.41 C 5.89,5.86 7.33,4.56 9.12,3.95 C 10.9,3.33 13,3.42 14.85,4.29 C 16.69,5.15 18.26,6.8 19.03,8.85 C 19.81,10.9 19.78,13.34 18.85,15.49 C 17.92,17.65 16.09,19.49 13.79,20.46"
G=UI+'PerunGlyphs.kt'
for name,d in (('Flood',FLOOD),('Cyclone',CYCLONE)):
    s=load(G)
    s2,n=re.subn(r'^internal const val '+name+r'GlyphD=".*"$','internal const val '+name+'GlyphD="'+d+'"',s,flags=re.M)
    if n!=1: errors.append('PerunGlyphs.kt: '+name+'GlyphD found '+str(n))
    else: files[G]=s2
edit(G,'// GDACS disasters. Outlines: a volcano with a wisp of smoke, a roof above two waves. Filled: the cyclone (a pinwheel with an eye;\n// the eye runs against the outline, so it stays a hole) and the three exclamation marks of the type pill.',
    '// GDACS disasters. Outlines: a volcano with a wisp of smoke, three waves, a spiral. Filled: the three exclamation marks of the type pill.')
edit(G,'    Cyclone(1f,{ listOf(L(CycloneGlyphD,fill=true)) }),','    Cyclone(1f,{ listOf(L(CycloneGlyphD)) }),')

M=UI+'EventsMap.kt'
edit(M,'/** A filled icon stands on the map without the disc, itself in the colour of the alert level (the cyclone); the outlines sit in a disc. */\ninternal fun gdacsSolid(t: GdacsType)=t==GdacsType.Cyclone\n','')
edit(M,'.put("g",glyphOn(argb)).put("d",gdacsGlyphD(e.type)).put("f",gdacsSolid(e.type))','.put("g",glyphOn(argb)).put("d",gdacsGlyphD(e.type))')
edit(M,'.put("d",gdacsGlyphD(t)).put("f",gdacsSolid(t)) }))','.put("d",gdacsGlyphD(t)) }))')
edit(M,'.put("icon",gdacsGlyphD(e.type)).put("fill",gdacsSolid(e.type)).toString()','.put("icon",gdacsGlyphD(e.type)).toString()')

edit(PAGE,r"""  // A filled icon (the cyclone) stands without the disc: the icon itself in the colour of the level with a thin dark
  // outline, as the bolt and the flame; its arms reach the radius of the marker.
  if(o.solid&&o.icon){const f=s/10;clean(ctx,o.opacity);ctx.translate(p.x,p.y);ctx.scale(f,f);ctx.translate(-12,-12);ctx.lineWidth=1.6/f;ctx.strokeStyle='rgba(16,19,26,.85)';ctx.stroke(iconPath(o.icon));ctx.fillStyle=o.color;ctx.fill(iconPath(o.icon));ctx.restore();return}
""",'')
edit(PAGE,'icon:q.d,solid:!!q.f,weight:0,','icon:q.d,weight:0,')
edit(PAGE,'function iconSvg(d,c,boxed,filled){','function iconSvg(d,c,boxed){')
edit(PAGE,r"""'><path d="'+esc(d)+'" fill="'+(filled?esc(c):'none')+'" stroke="'+(filled?'none':esc(c))+'" stroke-width""",r"""'><path d="'+esc(d)+'" fill="none" stroke="'+esc(c)+'" stroke-width""")
edit(PAGE,'iconSvg(q.icon,q.c,false,q.fill)','iconSvg(q.icon,q.c)')
edit(PAGE,"iconSvg(t.d,'#BBC4D2',true,t.f)","iconSvg(t.d,'#BBC4D2',true)")

# 2. Detail: the type is the label in the corner (in the colour of the level); left position and region, right distance, from, to.
A=UI+'AlertEvents.kt'
edit(A,'gdacsTitle(e,place),uiText(gdacsLevelName(e.level)),gdacsDetailNote(e),','gdacsTitle(e,place),uiText(gdacsTypeName(e.type)),gdacsDetailNote(e),')
soft(A,'/** The opened disaster: same layout, the level as the pill, the button to the GDACS report, GDACS as the issuer. */','/** The opened disaster: same layout, the type as the pill in the colour of the level, the button to the GDACS report, GDACS as the issuer. */')
D=UI+'Gdacs.kt'
edit(D,'/** Card title: the proper name (a volcano, a cyclone), otherwise the country, otherwise the type. */\n','')
edit(D,r"""/** Locality and region of a flood or a volcano; none for a cyclone or while the place is unknown. */
internal fun gdacsLocalityCell(e: GdacsEvent,place: QuakePlace?): EventCell? {
    if (e.type==GdacsType.Cyclone) return null
    val text=listOfNotNull(gdacsLocality(e,place),place?.region?.takeIf { it.isNotBlank() }).distinct().joinToString(", ")
    return if (text.isEmpty()) null else EventCell(EventIcon.Region,uiText(R.string.events_detail_locality),text)
}""",r"""/**
 * Where it is. A flood: region and country (its locality is the title); a volcano: locality, region and country; in the
 * language of the app once the place is known, before that the country of GDACS. A cyclone: the countries it reaches, as
 * GDACS names them (English).
 */
internal fun gdacsRegionCell(e: GdacsEvent,place: QuakePlace?): EventCell {
    if (e.type==GdacsType.Cyclone) return EventCell(EventIcon.Region,uiText(R.string.events_detail_exposed_countries),e.country.ifBlank { "\u2013" })
    val country=place?.country?.takeIf { it.isNotBlank() } ?: e.country
    val parts=listOfNotNull(gdacsLocality(e,place)?.takeIf { it!=gdacsTitle(e,place) },place?.region?.takeIf { it.isNotBlank() },country.takeIf { it.isNotBlank() }).distinct()
    return EventCell(EventIcon.Region,uiText(R.string.events_detail_region),parts.joinToString(", ").ifEmpty { "\u2013" })
}""")
edit(D,'/** Cells of the detail: type, country, position, severity when GDACS gives one / distance, from, to. The severity text comes from GDACS in English. */',
    '/** Cells of the detail: position, region (a cyclone: exposed countries), the severity text of a volcano / distance, from, to. The type is the label of the detail. */')
edit(D,'        EventCell(gdacsIcon(e.type),uiText(R.string.events_detail_type),uiText(gdacsTypeName(e.type))).takeIf { e.type==GdacsType.Volcano },\n','')
edit(D,r"""        EventCell(EventIcon.Region,uiText(R.string.events_detail_country),((if (e.type==GdacsType.Cyclone) null else place?.country?.takeIf { it.isNotBlank() }) ?: e.country).ifBlank { "\u2013" }),
        gdacsLocalityCell(e,place),
""",'')
edit(D,'        EventCell(EventIcon.Position,uiText(R.string.events_detail_position),positionText(e.latitude,e.longitude,direction)),\n',
    '        EventCell(EventIcon.Position,uiText(R.string.events_detail_position),positionText(e.latitude,e.longitude,direction)),\n        gdacsRegionCell(e,place),\n')

SK=RES+'values/strings_events.xml'; EN=RES+'values-en/strings_events.xml'
edit(SK,'>Povode\u0148 \u2013 poloha je pribli\u017en\u00e1:','>Poloha je pribli\u017en\u00e1:')
edit(EN,'>Flood \u2013 the position is approximate','>The position is approximate')
for path,text in ((SK,'Zasiahnut\u00e9 krajiny'),(EN,'Exposed countries')):
    s=load(path); i=s.rfind('</resources>')
    if i<0 or 'name="events_detail_exposed_countries"' in s: errors.append(path+': cannot add the string')
    else: files[path]=s[:i]+'    <string name="events_detail_exposed_countries">'+text+'</string>\n'+s[i:]

# 3. Tests.
T=TESTS+'GdacsMapTest.kt'
edit(T,'        assertEquals(listOf(false,false,true),items.map { it.getBoolean("f") })\n','')
edit(T,'        assertTrue(named.getBoolean("fill"))\n','')
edit(T,'        assertFalse(flood.getBoolean("fill"))\n','')
edit(T,r"""        // The cyclone is a filled icon without the disc, the others are outlines in a disc.
        assertEquals(listOf(false,false,true),GdacsType.values().map { gdacsSolid(it) })
        assertTrue(CycloneGlyphD.endsWith("Z")); assertEquals(2,CycloneGlyphD.split("M ").size-1)
""",r"""        // Every disaster sits in a disc: nothing tells the page to draw a filled icon.
        assertTrue(gdacsMapItems(listOf(ev(GdacsType.Cyclone,1,GdacsLevel.Red,1)),emptySet()).none { it.has("f") })
        // The flood is three waves, the cyclone one spiral line; outlines of M and C only, which the page can measure.
        assertEquals(3,FloodGlyphD.split("M ").size-1); assertEquals(1,CycloneGlyphD.split("M ").size-1)
        assertTrue(Regex("[A-Za-z]").findAll(FloodGlyphD+CycloneGlyphD).all { it.value in setOf("M","C") })
""")
edit(T,'        assertTrue(d.getJSONArray("types").getJSONObject(2).getBoolean("f")); assertFalse(d.getJSONArray("types").getJSONObject(0).getBoolean("f"))\n','')
edit(TESTS+'EventsMapLegendTest.kt','assertTrue(html.contains("iconSvg(q.icon,q.c,false,q.fill)"))','assertTrue(html.contains("iconSvg(q.icon,q.c)"))')
X=TESTS+'GdacsTextTest.kt'
edit(X,"""        // The type is the icon and the title of the card; a cyclone has its severity text under the title of the detail.
        assertEquals(listOf("Krajina","Poloha"),left.map { it.label })
        assertEquals(listOf(EventIcon.Region,EventIcon.Position),left.map { it.icon })
        assertEquals("\u2013",left[0].value)
""","""        // The type is the label of the detail; a cyclone has its severity text under the title and its countries in a cell.
        assertEquals(listOf("Poloha","Zasiahnut\u00e9 krajiny"),left.map { it.label })
        assertEquals(listOf(EventIcon.Position,EventIcon.Region),left.map { it.icon })
        assertEquals("\u2013",left[1].value)
""")
edit(X,"""        // A flood has no type cell either.
        assertEquals(listOf("Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood,country="Indonesia")""","""        // A flood: the position and the region.
        assertEquals(listOf("Poloha","Regi\u00f3n"),gdacsCells(ev(GdacsType.Flood,country="Indonesia")""")
P=TESTS+'GdacsPlaceTest.kt'
edit(P,r"""; assertNull(gdacsLocalityCell(cyclone,legazpi))
""",r"""
        val exposed=gdacsRegionCell(ev(GdacsType.Cyclone,name="X",country="Madagascar, Mozambique"),legazpi)
        assertEquals("Zasiahnut\u00e9 krajiny",exposed.label); assertEquals("Madagascar, Mozambique",exposed.value)
""")
edit(P,r"""        assertEquals(listOf("Krajina","Lokalita","Poloha"),left.map { it.label })
        assertEquals("Filip\u00edny",left[0].value); assertEquals("Legazpi, Bicol",left[1].value)
        // Not known yet: no locality row, the country of GDACS.
        assertEquals(listOf("Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters).first.map { it.label })
""",r"""        assertEquals(listOf("Poloha","Regi\u00f3n"),left.map { it.label })
        // The locality is the title of a flood, so the region is the region and the country, in the language of the app.
        assertEquals("Bicol, Filip\u00edny",left[1].value)
        // Not known yet: the country of GDACS.
        val bare=gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters).first
        assertEquals(listOf("Poloha","Regi\u00f3n"),bare.map { it.label }); assertEquals("Philippines",bare[1].value)
""")
edit(P,r"""        // A volcano keeps the type cell and its severity.
        assertEquals(listOf("Typ","Krajina","Poloha","Sila"),gdacsCells(ev(GdacsType.Volcano,name="Mayon",country="Philippines",severity="Eruption"),{ it.toString() },letters).first.map { it.label })
""",r"""        // A volcano: its name is the title, so the region starts with the locality; its severity text stays a cell.
        val volcano=gdacsCells(ev(GdacsType.Volcano,name="Mayon",country="Philippines",severity="Eruption"),{ it.toString() },letters,legazpi).first
        assertEquals(listOf("Poloha","Regi\u00f3n","Sila"),volcano.map { it.label }); assertEquals("Legazpi, Bicol, Filip\u00edny",volcano[1].value)
""")
edit(P,r'assertEquals("Povode\u0148 \u2013 poloha je pribli\u017en\u00e1: ide o okolie',r'assertEquals("Poloha je pribli\u017en\u00e1: ide o okolie')

if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)

# 4. Probe (changes nothing in the app): what GDACS really sends for the impact of a flood and a cyclone and for the track
# of a cyclone. Printed here and saved next to this script; a failure of the probe does not fail the patch.
def probe():
    import json,urllib.request,datetime
    out=[]
    def say(s=''):
        print(s); out.append(s)
    def get(url,timeout):
        req=urllib.request.Request(url,headers={'User-Agent':'PerunWeatherAndroid/0.1 (+https://github.com/tothpsk/perun-weather-android)','Accept':'application/json'})
        with urllib.request.urlopen(req,timeout=timeout) as r: return r.read().decode('utf-8','replace')
    def short(v,n=170):
        s=json.dumps(v,ensure_ascii=False)
        return s if len(s)<=n else s[:n]+' ...['+str(len(s))+']'
    want=('sendai','impact','popul','death','displac','affected','severity','exposed','casualt')
    def props(title,p):
        say('-- '+title+' ('+str(len(p))+' keys)')
        for k in sorted(p): say('   '+k+' = '+short(p[k],900 if any(w in k.lower() for w in want) else 170))
    def points(c): return sum(points(i) for i in c) if isinstance(c,list) and c and isinstance(c[0],list) else 1
    base='https://www.gdacs.org/gdacsapi/api/'
    today=datetime.datetime.now(datetime.timezone.utc).date()
    rank={'red':3,'orange':2,'green':1}
    for code in ('FL','TC'):
        try:
            url=base+'events/geteventlist/SEARCH?eventlist='+code+'&alertlevel=green;orange;red&fromdate='+str(today-datetime.timedelta(days=30))+'&todate='+str(today)
            say('== '+code+' list '+url)
            body=get(url,60)
            feats=json.loads(body).get('features') or [] if body.strip() else []
            say('   features: '+str(len(feats)))
            if not feats: continue
            def key(f):
                p=f.get('properties') or {}
                return (str(p.get('iscurrent')).lower()=='true',rank.get(str(p.get('alertlevel')).lower(),0),str(p.get('fromdate')))
            p=sorted(feats,key=key)[-1].get('properties') or {}
            props(code+' list item',p)
            urls=p.get('url') if isinstance(p.get('url'),dict) else {}
            durl=urls.get('details') or base+'events/geteventdata?eventtype='+code+'&eventid='+str(p.get('eventid'))
            if durl.startswith('https://www.gdacs.org/'):
                try:
                    say('== '+code+' detail '+durl)
                    d=json.loads(get(durl,100))
                    say('   top keys: '+short(sorted(d.keys()),400)+' geometry '+short(d.get('geometry'),200))
                    props(code+' detail',d.get('properties') or {})
                except Exception as e: say('   detail failed: '+repr(e)[:300])
            gurl=urls.get('geometry') or ''
            if gurl.startswith('https://www.gdacs.org/'):
                try:
                    say('== '+code+' geometry '+gurl)
                    gf=json.loads(get(gurl,100)).get('features') or []
                    say('   features: '+str(len(gf)))
                    groups={}
                    for x in gf:
                        geo=x.get('geometry') or {}; gp=x.get('properties') or {}
                        groups.setdefault(str(geo.get('type'))+' | '+str(gp.get('Class')),[]).append(x)
                    for name in list(groups)[:30]:
                        x=groups[name][0]; c=(x.get('geometry') or {}).get('coordinates')
                        say('   '+name+' x'+str(len(groups[name]))+', points '+str(points(c) if isinstance(c,list) else 0)+', first '+short(c,120))
                        say('      properties '+short(x.get('properties'),600))
                except Exception as e: say('   geometry failed: '+repr(e)[:300])
        except Exception as e: say('   '+code+' failed: '+repr(e)[:300])
    with open('tools/patches/p13_gdacs_probe.txt','w',encoding='utf-8',newline='\n') as fh: fh.write('\n'.join(out)+'\n')
try: probe()
except Exception as e: print('probe failed:',repr(e)[:300])
