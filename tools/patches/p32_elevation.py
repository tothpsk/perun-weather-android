import os,re,sys,json,urllib.request
UI='app/src/main/java/sk/perun/weather/ui/'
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

# Open-Meteo corrects the temperature to the given elevation (about 6.5 K per km). A place over the sea can carry the
# depth of the sea floor as its elevation (several km below zero): the model air of 28 C then becomes 90 C and the
# feels-like hundreds of degrees. Every request goes through fetchBytes, so an elevation outside the land range is
# left out there for all screens (Open-Meteo then uses its own terrain, 0 m over the sea).
D=UI+'OverviewData.kt'
edit(D,'internal fun fetchBytes(url: String): ByteArray {\n    val cacheable = NetCache.cacheable(url)',
'''/** The lowest and highest land on Earth, with a margin: the Dead Sea shore (-430 m) and Everest (8849 m). */
internal val PlausibleElevation = -500.0..9000.0
/** The URL without an elevation parameter outside [PlausibleElevation] (or not a number). */
internal fun withSaneElevation(url: String): String =
    Regex("([?&])elevation=([^&]*)(&?)").replace(url) { m ->
        val v = m.groupValues[2].toDoubleOrNull()
        if (v != null && v.isFinite() && v in PlausibleElevation) m.value
        else if (m.groupValues[3].isNotEmpty()) m.groupValues[1] else ""
    }

internal fun fetchBytes(rawUrl: String): ByteArray {
    val url = withSaneElevation(rawUrl)
    val cacheable = NetCache.cacheable(url)''')
NT=TESTS+'ElevationTest.kt'
if os.path.exists(NT): errors.append(NT+' exists')
else: files[NT]='''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ElevationTest {
    @Test fun theDepthOfTheSeaIsNotAnElevation() {
        val base="https://api.open-meteo.com/v1/forecast?latitude=-7.3&longitude=72.4"
        assertEquals(base+"&elevation=134.0&current=x",withSaneElevation(base+"&elevation=134.0&current=x"))
        assertEquals(base+"&elevation=-420&current=x",withSaneElevation(base+"&elevation=-420&current=x"))
        assertEquals(base+"&current=x",withSaneElevation(base+"&elevation=-4870.0&current=x"))
        assertEquals(base,withSaneElevation(base+"&elevation=-4870.0"))
        assertEquals(base+"&current=x",withSaneElevation(base+"&elevation=NaN&current=x"))
        assertEquals("https://x/?current=y",withSaneElevation("https://x/?elevation=12000&current=y"))
        assertEquals(base,withSaneElevation(base))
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

# Probe: does a large negative elevation give 90 C over the Chagos? And where the app gets the elevation of a place.
out=[]
for elev in (None,0,-500,-2000,-5000,-8000,-10000):
    q='https://api.open-meteo.com/v1/forecast?latitude=-7.31&longitude=72.41&timezone=auto'+('' if elev is None else '&elevation=%d'%elev)+'&current=temperature_2m,apparent_temperature,relative_humidity_2m&hourly=temperature_2m&forecast_days=1'
    try:
        r=json.loads(urllib.request.urlopen(urllib.request.Request(q,headers={'User-Agent':'PerunWeather-probe'}),timeout=30).read())
        c=r.get('current',{}); h=r.get('hourly',{}).get('temperature_2m',[])
        out.append('elevation=%-7s -> elev %s  T %s  feels %s  RH %s  day %s..%s'%(elev,r.get('elevation'),c.get('temperature_2m'),c.get('apparent_temperature'),c.get('relative_humidity_2m'),min(h) if h else '-',max(h) if h else '-'))
    except Exception as e: out.append('elevation=%s %r'%(elev,e))
import glob
for p in sorted(glob.glob('app/src/main/java/**/*.kt',recursive=True)):
    L=open(p,encoding='utf-8').read().split('\n')
    for i,l in enumerate(L):
        if re.search(r'elevation\s*=|\.elevation\b|"elevation"',l) and 'elevation=$' not in l:
            out.append('%s:%d %s'%(p.split('/')[-1],i+1,l.strip()[:200]))
open('tools/patches/p32_elevation_probe.txt','w',encoding='utf-8').write('\n'.join(out[:400])+'\n')
print('probe',len(out))
