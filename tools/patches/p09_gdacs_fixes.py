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

# The pill of the type: three exclamation marks on one baseline, the middle one taller.
G=UI+'PerunGlyphs.kt'
s=load(G)
s2,n=re.subn(r'^internal const val DisasterGlyphD=".*"$','internal const val DisasterGlyphD="M 12,4.3 L 12,14.2 M 12,19.2 L 12,19.25 M 5.6,8.3 L 5.6,14.2 M 5.6,19.2 L 5.6,19.25 M 18.4,8.3 L 18.4,14.2 M 18.4,19.2 L 18.4,19.25"',s,flags=re.M)
if n!=1: errors.append('PerunGlyphs.kt: DisasterGlyphD found '+str(n))
else: files[G]=s2
edit(G,'a spiral and the diamond of the pill.','a spiral; three exclamation marks are the pill of the type.')

# One size for the markers of all types: earthquakes, bolts and flames grow to the size of the disasters.
M=UI+'EventsMap.kt'
edit(M,'(13 px at M 1 and less)','(20 px at M 1 and less)')
edit(M,'up to 16 px at M 7 and more','up to 23 px at M 7 and more')
edit(M,'internal const val QuakeMinPx=6.5','internal const val QuakeMinPx=10.0')
edit(M,'(a bolt of about 13 px)','(a bolt of about 20 px)')
edit(M,'internal const val BoltPx=6.5','internal const val BoltPx=10.0')
edit(M,'internal const val FlamePx=6.5','internal const val FlamePx=10.0')
edit(M,"""/** Marker radius of a disaster on the map in CSS pixels: larger than the other markers so the icon of its type fits, growing a little with the alert level. */
internal fun gdacsDotPx(l: GdacsLevel)=10.0+l.ordinal
""","""/** Marker radius of a disaster on the map in CSS pixels, the same for every alert level: the level is the colour of the fill, as the magnitude of an earthquake. */
internal const val GdacsPx=10.0
""")
edit(M,'gdacsDotPx(e.level)','GdacsPx',2)
edit(UI+'AlertEvents.kt','gdacsDotPx(event.level)','GdacsPx')

edit(PAGE,'The markers are small (13 to 16 px)','The markers are small (20 to 23 px)')
edit(PAGE,"""function iconSvg(d,c){return '<svg width="14" height="14" viewBox="0 0 24 24" aria-hidden="true">""",r"""// The left edge of the drawn icon in its 24-unit box. The icons keep a margin inside the box, so in a popup the icon is
// moved left by it and starts where the text of the first line starts. Only absolute M, L, C, Q and Z; otherwise no shift.
function iconLeft(d){
  const t=String(d).match(/[A-Za-z]|-?\d*\.?\d+/g)||[];let min=24,i=0,cmd='';
  while(i<t.length){
    if(/[A-Za-z]/.test(t[i])){cmd=t[i++];if(cmd!=='Z'&&'MLCQ'.indexOf(cmd)<0)return 0;continue}
    if(!cmd||cmd==='Z')return 0;
    const x=parseFloat(t[i]);if(!(x>=0))return 0;if(x<min)min=x;i+=2;
  }
  return Math.max(0,Math.min(12,min-.9));
}
function iconSvg(d,c,boxed){return '<svg width="14" height="14" viewBox="0 0 24 24" aria-hidden="true"'+(boxed?'':' style="margin-left:-'+(iconLeft(d)*14/24).toFixed(1)+'px"')+'>""")
edit(PAGE,"iconSvg(t.d,'#BBC4D2')","iconSvg(t.d,'#BBC4D2',true)")

L=TESTS+'EventsMapLegendTest.kt'
edit(L,'About the size of the lightning bolt (13 px), a little bigger for stronger earthquakes, at most 16 px.','About the size of the lightning bolt (20 px), a little bigger for stronger earthquakes, at most 23 px.')
edit(L,'assertEquals(8.0,quakeDotPx(9.0),0.0)','assertEquals(11.5,quakeDotPx(9.0),0.0)')
edit(L,'assertEquals(7.5,quakeDotPx(5.0),1e-9)','assertEquals(11.0,quakeDotPx(5.0),1e-9)')

T=TESTS+'GdacsMapTest.kt'
edit(T,"""        assertEquals(listOf(12.0,10.0,12.0),items.map { it.getDouble("r") })
        assertEquals(listOf(10.0,11.0,12.0),GdacsLevel.values().map { gdacsDotPx(it) })
        // Larger than the largest earthquake marker, so the icon fits.
        assertTrue(gdacsDotPx(GdacsLevel.Green)>quakeDotPx(9.0))
""","""        // One size for every level: the level is the colour of the fill.
        assertTrue(items.all { it.getDouble("r")==GdacsPx })
""")
edit(T,'        assertEquals(11.0,named.getDouble("r"),0.0)\n','        assertEquals(GdacsPx,named.getDouble("r"),0.0)\n')
edit(T,'    @Test fun legend() {\n',"""    @Test fun oneSizeAndThePill() {
        // The markers of all types start at the same size; earthquakes still grow a little with the magnitude.
        assertEquals(10.0,GdacsPx,0.0); assertEquals(GdacsPx,BoltPx,0.0); assertEquals(GdacsPx,FlamePx,0.0); assertEquals(GdacsPx,quakeDotPx(null),0.0)
        // The pill of the type: three exclamation marks, each a bar and a dot.
        assertEquals(6,DisasterGlyphD.split("M ").size-1)
        // In a popup the icon starts where the text of the first line starts.
        val html=sequenceOf(java.io.File("src/main/assets/map/events_map.html"),java.io.File("app/src/main/assets/map/events_map.html")).first { it.exists() }.readText()
        assertTrue(html.contains("function iconLeft(d)"))
    }

    @Test fun legend() {
""")

if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
