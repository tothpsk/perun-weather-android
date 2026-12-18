import sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,n=1):
    s=load(path); k=s.count(old)
    if k!=n: errors.append('%s: expected %d, found %d: %s'%(path,n,k,old[:100])); return
    files[path]=s.replace(old,new)
U='app/src/main/java/sk/perun/weather/ui/'
W=U+'Widgets.kt'; M=U+'MeteogramChart.kt'
edit(W,r'''"gust","direction","pressure","uv","visibility")''',r'''"gust","direction","pressure","uv","visibility","aurora")''')
edit(W,r'''"direction"->uiText(R.string.wg_param_direction)''',r'''"direction"->uiText(R.string.wg_param_direction)
    "aurora"->uiText(R.string.tile_aurora)''')
edit(W,r'''if("aurora" in cfg.params || cfg.extra=="aurora") WidgetAurora.prepare(l,auroraEnabled(l,sources.read(l)),data.first)''',r'''if("aurora" in cfg.params || cfg.extra=="aurora") WidgetAurora.prepare(l,auroraEnabled(l,sources.read(l)),data.first)
                if("aurora" in cfg.meteo && auroraEnabled(l,sources.read(l))) withContext(Dispatchers.IO) { runCatching { loadKp() } }''')
edit(W,r'''meteogramBitmap(c,d,u,w.hours,w.meteo,pal.muted,pal.dark,cw,ch,more)''',r'''meteogramBitmap(c,d,u,w.hours,w.meteo.filter { it!="aurora" || auroraEnabled(l,LocationSourceStore(c).read(l)) },pal.muted,pal.dark,cw,ch,more)''')
edit(M,r'''own.forEach { if(left.size<=right.size) left+=it else right+=it }''',r'''// The Kp of NOAA on an axis of its own, 0 to 12 in steps of 3, from the cache only; the widget worker keeps the cache fresh.
    if("aurora" in show) {
        val kp=cachedAuroraKp()
        if(kp!=null) {
            val values=s.map { h -> kp.at(h.time.atZone(d.zone).toInstant())?.kp ?: Double.NaN }
            if(values.any { it.isFinite() }) own+=MeteoAxis("aurora",0xFF5CF2A0.toInt(),0.0,3.0,0,"",listOf(MeteoLine("aurora",0xFF5CF2A0.toInt(),values,false,1.8f*dn)))
        }
    }
    own.forEach { if(left.size<=right.size) left+=it else right+=it }''')
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
