import sys,json,time,urllib.request
UI='app/src/main/java/sk/perun/weather/ui/'
HTML='app/src/main/assets/map/events_map.html'
G=UI+'Gdacs.kt'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new):
    s=load(path); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:100].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)

# 1. The timeline in its own thread as soon as eventdata names it, side by side with the population and the track.
edit(G,'''        if (e.type==GdacsType.Cyclone) {
            answer?.buffer74?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching { d=d?.copy(exposed=parseGdacsPopulation(String(fetchBytes(u),Charsets.UTF_8))) } }
            // The timeline (up to 1 MB, the outlines of the wind areas) for the times and the winds of the track points.
            answer?.timeline?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching {
                val points=parseGdacsTimeline(String(fetchBytes(u),Charsets.UTF_8))
                if (points.size>=2) d=(d ?: GdacsDetail()).copy(points=points)
            } }
            val path=runCatching { track?.join() }.getOrNull()''',
'''        if (e.type==GdacsType.Cyclone) {
            // The timeline (up to 1 MB, the outlines of the wind areas) for the times and the winds of the track points.
            val timeline=answer?.timeline?.takeIf { it.startsWith(GdacsSite) }?.let { u -> CompletableFuture.supplyAsync<List<GdacsTrackPoint>?> {
                runCatching { parseGdacsTimeline(String(fetchBytes(u),Charsets.UTF_8)) }.getOrNull()
            } }
            answer?.buffer74?.takeIf { it.startsWith(GdacsSite) }?.let { u -> runCatching { d=d?.copy(exposed=parseGdacsPopulation(String(fetchBytes(u),Charsets.UTF_8))) } }
            runCatching { timeline?.join() }.getOrNull()?.takeIf { it.size>=2 }?.let { p -> d=(d ?: GdacsDetail()).copy(points=p) }
            val path=runCatching { track?.join() }.getOrNull()''')
# 2. On disk only a complete cyclone (track and points): one whose timeline failed is asked again next time. New key:
#    the entries of p36 may be such incomplete ones.
edit(G,'''        if (e.type!=GdacsType.Cyclone || got.track.isNotEmpty()) NetCache.write''','''        if (e.type!=GdacsType.Cyclone || (got.track.isNotEmpty() && got.points.isNotEmpty())) NetCache.write''')
edit(G,'''private fun diskKey(key: String)="gdacs-detail2://"+key''','''private fun diskKey(key: String)="gdacs-detail3://"+key''')
# 3. The bubble of a disaster sends sep "": it was taken as missing and became " \u00b7 ", a dot and a gap after the icon.
edit(HTML,'''String(q.sep||' \\u00b7 ')''','''String(q.sep!=null?q.sep:' \\u00b7 ')''')
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)

# Probe: the exact keys of a timeline item and how long the requests take (the app reads with 15 s timeouts).
out=[]
def get(u):
    t0=time.time(); b=urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'PerunWeatherAndroid/0.1'}),timeout=90).read(); return b,time.time()-t0
A='https://www.gdacs.org/gdacsapi/api/'
for eid,ep in ((1001353,43),):
    try:
        b,dt=get(A+'events/geteventdata?eventtype=TC&eventid=%d'%eid); out.append('eventdata %d B %.1f s'%(len(b),dt))
        tl=[ (i.get('resource') or {}).get('timeline') for i in json.loads(b).get('properties',{}).get('impacts',[]) ]
        tl=[t for t in tl if t]; out.append('timeline urls %s'%tl)
        if tl:
            b,dt=get(tl[0]); out.append('timeline %d B %.1f s'%(len(b),dt))
            items=json.loads(b)['channel']['item']
            out.append('keys %s'%sorted(items[-1].keys()))
            out.append('last %s'%json.dumps({k:v for k,v in items[-1].items() if 'coordinates' not in k},ensure_ascii=False)[:900])
        b,dt=get(A+'polygons/getgeometry?eventtype=TC&eventid=%d&episodeid=%d'%(eid,ep)); out.append('geometry %d B %.1f s'%(len(b),dt))
    except Exception as e: out.append('error %r'%e)
open('tools/patches/p39_timeline_probe.txt','w',encoding='utf-8').write('\n'.join(out)+'\n')
print('\n'.join(out))
