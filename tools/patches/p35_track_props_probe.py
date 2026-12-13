import json,urllib.request
OUT='tools/patches/p35_track_props_probe.txt'
out=[]
def w(s=''): out.append(str(s))
def raw(u): return urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'PerunWeather-probe'}),timeout=90).read()
A='https://www.gdacs.org/gdacsapi/api/'
for name,eid,ep in (('BERTRAND-27',1001353,43),('KAANI-26',1001355,12)):
    w('\n==== %s %s ep %s'%(name,eid,ep))
    try:
        b=raw(A+'polygons/getgeometry?eventtype=TC&eventid=%s&episodeid=%s'%(eid,ep)); g=json.loads(b)
        w('geometry bytes %d'%len(b))
        for x in g.get('features',[]):
            pr=x.get('properties',{}); c=pr.get('Class',''); gm=x.get('geometry',{})
            if c.startswith('Point_Polygon_Point') or c.startswith('Line_Line'):
                co=gm.get('coordinates')
                short=co if gm.get('type') in ('Point','LineString') else str(co)[:60]
                w('%s %s %s | %s'%(c,gm.get('type'),json.dumps(short)[:120],json.dumps({k:v for k,v in pr.items() if k!='Class'},ensure_ascii=False)[:600]))
    except Exception as e: w('geometry %r'%e)
    try:
        d=json.loads(raw(A+'events/geteventdata?eventtype=TC&eventid=%s'%eid))
        tl=None
        for im in d.get('properties',{}).get('impacts',[]) or []:
            tl=tl or (im.get('resource') or {}).get('timeline')
        if tl:
            items=json.loads(raw(tl)).get('channel',{}).get('item',[])
            w('TIMELINE %s items %d'%(tl,len(items)))
            drop=('wind39coordinates','wind58coordinates','wind74coordinates','gisdata','wind39','wind58','wind74')
            for it in items[:4]+items[-30:]:
                w('  '+json.dumps({k:v for k,v in it.items() if k not in drop},ensure_ascii=False)[:700])
    except Exception as e: w('timeline %r'%e)
open(OUT,'w',encoding='utf-8').write('\n'.join(out[:1200])+'\n')
print('wrote',OUT)
