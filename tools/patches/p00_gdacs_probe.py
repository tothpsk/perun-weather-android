# Second run: the first one finished before the pull request existed.
import json,urllib.request,datetime
BASE='https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH'
today=datetime.date.today()
def get(types,levels,days):
    url=f'{BASE}?eventlist={types}&alertlevel={levels}&fromdate={today-datetime.timedelta(days=days)}&todate={today}'
    req=urllib.request.Request(url,headers={'User-Agent':'PerunWeather-probe','Accept':'application/json'})
    with urllib.request.urlopen(req,timeout=40) as r: return url,json.loads(r.read().decode('utf-8'))
def short(v,n=300):
    s=json.dumps(v,ensure_ascii=False)
    return s if len(s)<=n else s[:n]+'...'
def hits(o,path=''):
    out=[]
    if isinstance(o,dict):
        for k,v in o.items():
            p=path+'/'+str(k)
            if 'tsunami' in str(k).lower(): out.append(p+' = '+short(v,200))
            out+=hits(v,p)
    elif isinstance(o,list):
        for i,v in enumerate(o[:20]): out+=hits(v,path+'['+str(i)+']')
    elif isinstance(o,str) and 'tsunami' in o.lower(): out.append(path+' = '+short(o,200))
    return out
for types,levels,days in [('EQ','orange;red',365),('EQ','green',14),('VO','green;orange;red',60),('FL','green;orange;red',14),('TC','green;orange;red',30)]:
    try:
        url,d=get(types,levels,days)
    except Exception as e:
        print('FAILED',types,levels,repr(e))
        continue
    f=d.get('features',[]) if isinstance(d,dict) else []
    print('==',url)
    print('features:',len(f),'top keys:',sorted(d.keys()) if isinstance(d,dict) else type(d).__name__)
    if not f: continue
    p=f[0].get('properties',{})
    print('property keys:',sorted(p.keys()))
    print('geometry:',short(f[0].get('geometry'),200))
    print('sample:',short(p,1800))
    h=[]
    for x in f[:200]: h+=[str(x.get('properties',{}).get('eventid'))+' '+y for y in hits(x.get('properties',{}))]
    print('tsunami mentions:',len(h))
    for y in h[:12]: print('  ',y)
