# Probe only, changes nothing in the app: the field names of VEI, deaths, displaced, exposed population and the track.
import json,urllib.request
out=[]
def say(s=''):
    print(s); out.append(s)
def get(url,timeout=100):
    req=urllib.request.Request(url,headers={'User-Agent':'PerunWeatherAndroid/0.1 (+https://github.com/tothpsk/perun-weather-android)','Accept':'application/json'})
    with urllib.request.urlopen(req,timeout=timeout) as r: return r.read().decode('utf-8','replace')
def short(v,n=1500):
    s=json.dumps(v,ensure_ascii=False)
    return s if len(s)<=n else s[:n]+' ...['+str(len(s))+']'
B='https://www.gdacs.org/gdacsapi/api/'
def props(title,url,keys=None):
    try:
        say('== '+title+' '+url)
        d=json.loads(get(url))
        p=d.get('properties') if isinstance(d,dict) and 'properties' in d else d
        if isinstance(p,dict):
            for k in sorted(p):
                if keys is None or k in keys or any(w in k.lower() for w in ('vei','explos','popul','death','displac','exposed','sendai','severity','impact','score','categ','wind')):
                    say('   '+k+' = '+short(p[k]))
        else: say('   '+short(p,4000))
        return d
    except Exception as e: say('   failed: '+repr(e)[:300])
def raw(title,url,n=4000):
    try:
        say('== '+title+' '+url); say('   '+get(url)[:n])
    except Exception as e: say('   failed: '+repr(e)[:300])
props('VO list 2026-09',B+'events/geteventlist/SEARCH?eventlist=VO&alertlevel=green;orange;red&fromdate=2026-09-01&todate=2026-09-10')
props('VO detail',B+'events/geteventdata?eventtype=VO&eventid=1000148')
props('VO episode',B+'events/getepisodedata?eventtype=VO&eventid=1000148&episodeid=2')
props('FL detail',B+'events/geteventdata?eventtype=FL&eventid=1103757')
props('FL episode',B+'events/getepisodedata?eventtype=FL&eventid=1103757&episodeid=25')
d=props('TC detail',B+'events/geteventdata?eventtype=TC&eventid=1001256')
props('TC episode',B+'events/getepisodedata?eventtype=TC&eventid=1001256&episodeid=47')
try:
    for imp in (d.get('properties') or {}).get('impacts') or []:
        for name,u in (imp.get('resource') or {}).items(): raw('TC '+str(imp.get('source'))+' '+name,u,3000)
except Exception as e: say('impacts failed: '+repr(e)[:300])
with open('tools/patches/p14_gdacs_probe.txt','w',encoding='utf-8',newline='\n') as fh: fh.write('\n'.join(out)+'\n')
