import json,time,urllib.request
OUT='tools/patches/p40_gdacs_timing_probe.txt'
out=[]
def get(u,tries=2,timeout=45):
    for n in range(tries):
        t0=time.time()
        try:
            b=urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'PerunWeatherAndroid/0.1'}),timeout=timeout).read()
            out.append('ok   %5.1f s %8d B try %d ...%s'%(time.time()-t0,len(b),n+1,u[-58:])); return b
        except Exception as e:
            out.append('fail %5.1f s try %d %r ...%s'%(time.time()-t0,n+1,e,u[-58:]))
    return None
A='https://www.gdacs.org/gdacsapi/api/'
get(A+'events/geteventlist/SEARCH?eventlist=TC&alertlevel=green;orange;red&fromdate=2026-12-01&todate=2026-12-13')
tl=A+'export/gettimeline?id=829544'
b=get(A+'events/geteventdata?eventtype=TC&eventid=1001353')
if b:
    try:
        u=[(i.get('resource') or {}).get('timeline') for i in json.loads(b).get('properties',{}).get('impacts',[]) or []]
        u=[x for x in u if x]; out.append('timeline urls %s'%u)
        if u: tl=u[0]
    except Exception as e: out.append('eventdata parse %r'%e)
b=get(tl)
if b:
    try:
        items=json.loads(b)['channel']['item']
        if isinstance(items,dict): items=[items]
        it=items[-1]
        out.append('items %d keys %s'%(len(items),sorted(k for k in it.keys() if 'coordinates' not in k)))
        for k in ('advisory_datetime','actual','current','latitude','longitude','wind_speed','wind_gusts','pressure','alertdecreased','pop'):
            out.append('%s: last %r | first %r'%(k,it.get(k),items[0].get(k)))
        bad=[]
        for x in items:
            try: time.strptime(str(x.get('advisory_datetime')).strip(),'%d %b %Y %H:%M')
            except Exception: bad.append(x.get('advisory_datetime'))
        out.append('times not in the format "d MMM yyyy HH:mm": %d of %d %r'%(len(bad),len(items),bad[:3]))
    except Exception as e: out.append('timeline parse %r'%e)
get(A+'polygons/getgeometry?eventtype=TC&eventid=1001353&episodeid=43',1)
open(OUT,'w',encoding='utf-8').write('\n'.join(out)+'\n')
print('\n'.join(out))
