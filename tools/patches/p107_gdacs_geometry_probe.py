import json,urllib.request,datetime
base='https://www.gdacs.org/gdacsapi/api/'
today=datetime.date.today()
def get(u):
    r=urllib.request.Request(u,headers={'User-Agent':'perun-weather-probe'})
    with urllib.request.urlopen(r,timeout=60) as x: return x.read()
def pts(c):
    if c and isinstance(c[0],(int,float)): return 1
    return sum(pts(i) for i in c)
def lst(t):
    u=base+'events/geteventlist/SEARCH?eventlist='+t+'&alertlevel=green;orange;red&fromdate='+str(today-datetime.timedelta(days=30))+'&todate='+str(today)
    try: return json.loads(get(u)).get('features',[])
    except Exception as e:
        print('list',t,'failed',e); return []
def show(t,per,total):
    fs=lst(t)
    print('==',t,len(fs),'events in the list')
    if fs: print('url field of the first event:',json.dumps(fs[0]['properties'].get('url')))
    cnt={}; done=0
    for f in fs:
        p=f['properties']; lv=p.get('alertlevel')
        if cnt.get(lv,0)>=per or done>=total: continue
        cnt[lv]=cnt.get(lv,0)+1; done+=1
        u=base+'polygons/getgeometry?eventtype='+t+'&eventid='+str(p['eventid'])+'&episodeid='+str(p['episodeid'])
        print('--',t,p['eventid'],p['episodeid'],lv,p.get('country'),u)
        try:
            raw=get(u); j=json.loads(raw)
        except Exception as e:
            print('   failed',e); continue
        print('   bytes',len(raw),'features',len(j.get('features',[])))
        for g in j.get('features',[]):
            q=g.get('properties') or {}; geo=g.get('geometry') or {}
            print('   ',q.get('Class'),'|',geo.get('type'),'|',pts(geo.get('coordinates',[])),'points | keys',sorted(q.keys()))
show('FL',2,6)
show('VO',1,2)
show('TC',1,1)
