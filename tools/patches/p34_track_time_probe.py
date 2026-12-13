import json,urllib.request,math
OUT='tools/patches/p34_track_time_probe.txt'
out=[]
def w(s=''): out.append(str(s))
def get(u):
    return json.loads(urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'PerunWeather-probe'}),timeout=60).read())
A='https://www.gdacs.org/gdacsapi/api/'
try:
    lst=get(A+'events/geteventlist/SEARCH?eventlist=TC&alertlevel=green;orange;red&fromdate=2026-11-25&todate=2026-12-13')
except Exception as e: lst={'features':[]}; w('list %r'%e)
for f in lst.get('features',[]):
    p=f['properties']
    if p.get('eventname') not in ('BERTRAND-27','KAANI-26'): continue
    eid,ep=p['eventid'],p['episodeid']
    w('\n==== %s %s ep %s from %s to %s'%(p['eventname'],eid,ep,p.get('fromdate'),p.get('todate')))
    try: g=get(A+'polygons/getgeometry?eventtype=TC&eventid=%s&episodeid=%s'%(eid,ep))
    except Exception as e: w('geometry %r'%e); continue
    classes={}
    for x in g.get('features',[]):
        c=x.get('properties',{}).get('Class','?'); classes[c]=classes.get(c,0)+1
    w('classes %s'%classes)
    n=0
    for x in g.get('features',[]):
        pr=x.get('properties',{}); gm=x.get('geometry',{})
        if gm.get('type')!='Point': continue
        n+=1
        if n<=40: w('PT %s %s | %s'%(pr.get('Class'),gm.get('coordinates'),json.dumps({k:v for k,v in pr.items() if k not in ('Class',)},ensure_ascii=False)[:420]))
    w('points %d'%n)
    for x in g.get('features',[])[:3]:
        if x.get('geometry',{}).get('type')=='LineString': w('LINE %s %s'%(x['properties'].get('Class'),json.dumps(x['properties'])[:300]))
    try:
        d=get(A+'events/geteventdata?eventtype=TC&eventid=%s'%eid)
        for im in d.get('properties',{}).get('impacts',[]) or []:
            tl=(im.get('resource') or {}).get('timeline')
            if tl:
                t=urllib.request.urlopen(urllib.request.Request(tl,headers={'User-Agent':'PerunWeather-probe'}),timeout=60).read().decode('utf-8','replace')
                w('TIMELINE %s len %d\n%s'%(tl,len(t),t[:3000])); break
    except Exception as e: w('timeline %r'%e)
open(OUT,'w',encoding='utf-8').write('\n'.join(out[:900])+'\n')
print('wrote',OUT)
