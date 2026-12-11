import os,re,sys
UI='app/src/main/java/sk/perun/weather/ui/'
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
def after(path,anchor,add,count=1):
    edit(path,anchor,anchor+add,count)

# Filled icons: the cyclone is a pinwheel of six swept arms with an eye, the pill of the type three thick exclamation marks.
CYCLONE="M 18.36,4.42 L 19.29,5.88 L 19.91,7.43 L 20.23,9.01 L 20.25,10.55 L 19.99,12 L 19.49,13.32 L 18.79,14.47 L 17.93,15.42 L 16.95,16.15 L 15.91,16.66 L 14.85,16.94 L 16.12,16.91 L 17.54,16.65 L 19.01,16.05 L 20.44,15.07 L 21.75,13.72 L 20.94,15.26 L 19.91,16.57 L 18.71,17.63 L 17.38,18.41 L 16,18.92 L 14.6,19.15 L 13.26,19.12 L 12,18.85 L 10.88,18.37 L 9.92,17.72 L 9.15,16.94 L 9.81,18.03 L 10.74,19.12 L 12,20.09 L 13.56,20.85 L 15.39,21.3 L 13.65,21.37 L 12,21.14 L 10.48,20.62 L 9.14,19.87 L 8,18.92 L 7.11,17.83 L 6.46,16.65 L 6.07,15.42 L 5.93,14.21 L 6.01,13.06 L 6.3,12 L 5.68,13.11 L 5.2,14.47 L 4.99,16.05 L 5.12,17.78 L 5.64,19.58 L 4.71,18.12 L 4.09,16.57 L 3.77,14.99 L 3.75,13.45 L 4.01,12 L 4.51,10.68 L 5.21,9.53 L 6.07,8.58 L 7.05,7.85 L 8.09,7.34 L 9.15,7.06 L 7.88,7.09 L 6.46,7.35 L 4.99,7.95 L 3.56,8.93 L 2.25,10.28 L 3.06,8.74 L 4.09,7.43 L 5.29,6.37 L 6.62,5.59 L 8,5.08 L 9.4,4.85 L 10.74,4.88 L 12,5.15 L 13.12,5.63 L 14.08,6.28 L 14.85,7.06 L 14.19,5.97 L 13.26,4.88 L 12,3.91 L 10.44,3.15 L 8.61,2.7 L 10.35,2.63 L 12,2.86 L 13.52,3.38 L 14.86,4.13 L 16,5.08 L 16.89,6.17 L 17.54,7.35 L 17.93,8.58 L 18.07,9.79 L 17.99,10.94 L 17.7,12 L 18.32,10.89 L 18.8,9.53 L 19.01,7.95 L 18.88,6.22 Z M 14.5,12 C 14.5,10.62 13.38,9.5 12,9.5 C 10.62,9.5 9.5,10.62 9.5,12 C 9.5,13.38 10.62,14.5 12,14.5 C 13.38,14.5 14.5,13.38 14.5,12 Z"
DISASTER="M 3.9,5.6 C 3.9,4.5 4.8,3.6 5.9,3.6 C 7,3.6 7.9,4.5 7.9,5.6 L 7.9,12.6 C 7.9,13.7 7,14.6 5.9,14.6 C 4.8,14.6 3.9,13.7 3.9,12.6 Z M 3.9,18.6 C 3.9,17.5 4.8,16.6 5.9,16.6 C 7,16.6 7.9,17.5 7.9,18.6 C 7.9,19.7 7,20.6 5.9,20.6 C 4.8,20.6 3.9,19.7 3.9,18.6 Z M 10,5.6 C 10,4.5 10.9,3.6 12,3.6 C 13.1,3.6 14,4.5 14,5.6 L 14,12.6 C 14,13.7 13.1,14.6 12,14.6 C 10.9,14.6 10,13.7 10,12.6 Z M 10,18.6 C 10,17.5 10.9,16.6 12,16.6 C 13.1,16.6 14,17.5 14,18.6 C 14,19.7 13.1,20.6 12,20.6 C 10.9,20.6 10,19.7 10,18.6 Z M 16.1,5.6 C 16.1,4.5 17,3.6 18.1,3.6 C 19.2,3.6 20.1,4.5 20.1,5.6 L 20.1,12.6 C 20.1,13.7 19.2,14.6 18.1,14.6 C 17,14.6 16.1,13.7 16.1,12.6 Z M 16.1,18.6 C 16.1,17.5 17,16.6 18.1,16.6 C 19.2,16.6 20.1,17.5 20.1,18.6 C 20.1,19.7 19.2,20.6 18.1,20.6 C 17,20.6 16.1,19.7 16.1,18.6 Z"
G=UI+'PerunGlyphs.kt'
for name,d in (('Cyclone',CYCLONE),('Disaster',DISASTER)):
    s=load(G)
    s2,n=re.subn(r'^internal const val '+name+r'GlyphD=".*"$','internal const val '+name+'GlyphD="'+d+'"',s,flags=re.M)
    if n!=1: errors.append('PerunGlyphs.kt: '+name+'GlyphD found '+str(n))
    else: files[G]=s2
edit(G,'// GDACS disasters, one continuous line each: a volcano with a wisp of smoke, a roof above two waves, a spiral; three exclamation marks are the pill of the type.',
    '// GDACS disasters. Outlines: a volcano with a wisp of smoke, a roof above two waves. Filled: the cyclone (a pinwheel with an eye;\n// the eye runs against the outline, so it stays a hole) and the three exclamation marks of the type pill.')
edit(G,'    Cyclone(1f,{ listOf(L(CycloneGlyphD)) }),','    Cyclone(1f,{ listOf(L(CycloneGlyphD,fill=true)) }),')
edit(G,'    Disaster(1f,{ listOf(L(DisasterGlyphD)) }),','    Disaster(1f,{ listOf(L(DisasterGlyphD,fill=true)) }),')

# The markers of earthquakes, bolts and flames go back to their size; a disaster is as large as the strongest earthquake.
M=UI+'EventsMap.kt'
edit(M,'(20 px at M 1 and less)','(13 px at M 1 and less)')
edit(M,'up to 23 px at M 7 and more','up to 16 px at M 7 and more')
edit(M,'internal const val QuakeMinPx=10.0','internal const val QuakeMinPx=6.5')
edit(M,'(a bolt of about 20 px)','(a bolt of about 13 px)')
edit(M,'internal const val BoltPx=10.0','internal const val BoltPx=6.5')
edit(M,'internal const val FlamePx=10.0','internal const val FlamePx=6.5')
edit(M,'internal const val GdacsPx=10.0','internal const val GdacsPx=8.0')
edit(M,'/** The path of the icon of a disaster type (24-unit box), the same as in the pills and cards. */',
    '/** A filled icon stands on the map without the disc, itself in the colour of the alert level (the cyclone); the outlines sit in a disc. */\ninternal fun gdacsSolid(t: GdacsType)=t==GdacsType.Cyclone\n/** The path of the icon of a disaster type (24-unit box), the same as in the pills and cards. */')
after(M,'.put("g",glyphOn(argb)).put("d",gdacsGlyphD(e.type))','.put("f",gdacsSolid(e.type))')
edit(M,'.put("d",gdacsGlyphD(t)) }))','.put("d",gdacsGlyphD(t)).put("f",gdacsSolid(t)) }))')
edit(M,'.put("icon",gdacsGlyphD(e.type)).toString()','.put("icon",gdacsGlyphD(e.type)).put("fill",gdacsSolid(e.type)).toString()')

edit(PAGE,'The markers are small (20 to 23 px)','The markers are small (13 to 16 px)')
after(PAGE,'o=this.options,k=s*1.5/24;\n',r"""  // A filled icon (the cyclone) stands without the disc: the icon itself in the colour of the level with a thin dark
  // outline, as the bolt and the flame; its arms reach the radius of the marker.
  if(o.solid&&o.icon){const f=s/10;clean(ctx,o.opacity);ctx.translate(p.x,p.y);ctx.scale(f,f);ctx.translate(-12,-12);ctx.lineWidth=1.6/f;ctx.strokeStyle='rgba(16,19,26,.85)';ctx.stroke(iconPath(o.icon));ctx.fillStyle=o.color;ctx.fill(iconPath(o.icon));ctx.restore();return}
""")
edit(PAGE,'icon:q.d,weight:0,','icon:q.d,solid:!!q.f,weight:0,')
edit(PAGE,'function iconSvg(d,c,boxed){','function iconSvg(d,c,boxed,filled){')
edit(PAGE,"""'><path d="'+esc(d)+'" fill="none" stroke="'+esc(c)+'\"""","""'><path d="'+esc(d)+'" fill="'+(filled?esc(c):'none')+'" stroke="'+(filled?'none':esc(c))+'\"""")
edit(PAGE,'iconSvg(q.icon,q.c)','iconSvg(q.icon,q.c,false,q.fill)')
edit(PAGE,"iconSvg(t.d,'#BBC4D2',true)","iconSvg(t.d,'#BBC4D2',true,t.f)")

L=TESTS+'EventsMapLegendTest.kt'
edit(L,'About the size of the lightning bolt (20 px), a little bigger for stronger earthquakes, at most 23 px.','About the size of the lightning bolt (13 px), a little bigger for stronger earthquakes, at most 16 px.')
edit(L,'assertEquals(11.5,quakeDotPx(9.0),0.0)','assertEquals(8.0,quakeDotPx(9.0),0.0)')
edit(L,'assertEquals(11.0,quakeDotPx(5.0),1e-9)','assertEquals(7.5,quakeDotPx(5.0),1e-9)')
edit(L,'assertTrue(html.contains("iconSvg(q.icon,q.c)"))','assertTrue(html.contains("iconSvg(q.icon,q.c,false,q.fill)"))')

T=TESTS+'GdacsMapTest.kt'
edit(T,"""        // The markers of all types start at the same size; earthquakes still grow a little with the magnitude.
        assertEquals(10.0,GdacsPx,0.0); assertEquals(GdacsPx,BoltPx,0.0); assertEquals(GdacsPx,FlamePx,0.0); assertEquals(GdacsPx,quakeDotPx(null),0.0)
""","""        // Earthquakes, bolts and flames keep their size; a disaster is as large as the strongest earthquake.
        assertEquals(6.5,BoltPx,0.0); assertEquals(BoltPx,FlamePx,0.0); assertEquals(BoltPx,quakeDotPx(null),0.0)
        assertEquals(8.0,GdacsPx,0.0); assertEquals(GdacsPx,quakeDotPx(9.0),0.0)
        // The cyclone is a filled icon without the disc, the others are outlines in a disc.
        assertEquals(listOf(false,false,true),GdacsType.values().map { gdacsSolid(it) })
        assertTrue(CycloneGlyphD.endsWith("Z")); assertEquals(2,CycloneGlyphD.split("M ").size-1)
""")
after(T,'        assertEquals(listOf(VolcanoGlyphD,FloodGlyphD,CycloneGlyphD),items.map { it.getString("d") })\n','        assertEquals(listOf(false,false,true),items.map { it.getBoolean("f") })\n')
after(T,'assertEquals(4,named.getInt("tick")); assertEquals("TC:1",named.getString("id"))\n','        assertTrue(named.getBoolean("fill"))\n')
after(T,'        assertEquals("Indonesia",flood.getString("title")); assertEquals("",flood.getString("country"))\n','        assertFalse(flood.getBoolean("fill"))\n')
after(T,'        assertEquals(VolcanoGlyphD,d.getJSONArray("types").getJSONObject(0).getString("d"))\n','        assertTrue(d.getJSONArray("types").getJSONObject(2).getBoolean("f")); assertFalse(d.getJSONArray("types").getJSONObject(0).getBoolean("f"))\n')

if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
