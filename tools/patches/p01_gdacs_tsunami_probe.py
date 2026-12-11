import json,urllib.request,datetime
API='https://www.gdacs.org/gdacsapi/api/events/'
today=datetime.date.today()
def fetch(url):
    req=urllib.request.Request(url,headers={'User-Agent':'PerunWeather-probe','Accept':'application/json'})
    with urllib.request.urlopen(req,timeout=40) as r: return json.loads(r.read().decode('utf-8'))
def lst(types,levels,days):
    d=fetch(f'{API}geteventlist/SEARCH?eventlist={types}&alertlevel={levels}&fromdate={today-datetime.timedelta(days=days)}&todate={today}')
    return d.get('features',[]) if isinstance(d,dict) else []
def short(v,n=300):
    s=json.dumps(v,ensure_ascii=False)
    return s if len(s)<=n else s[:n]+'...'
def hits(o,path=''):
    out=[]
    if isinstance(o,dict):
        for k,v in o.items():
            p=path+'/'+str(k)
            if 'tsunami' in str(k).lower() or str(k).lower().startswith('ts'): out.append(p+' = '+short(v,200))
            out+=hits(v,p)
    elif isinstance(o,list):
        for i,v in enumerate(o[:50]): out+=hits(v,path+'['+str(i)+']')
    elif isinstance(o,str) and 'tsunami' in o.lower(): out.append(path+' = '+short(o,200))
    return out
try:
    print('TS list features:',len(lst('TS','green;orange;red',365)))
except Exception as e:
    print('TS list FAILED',repr(e))
ids=[1571248]
for types,levels,days,n in [('EQ','orange;red',365,8),('EQ','green',14,3)]:
    try:
        for x in lst(types,levels,days)[:n]:
            i=x.get('properties',{}).get('eventid')
            if i is not None and i not in ids: ids.append(i)
    except Exception as e:
        print('list FAILED',types,levels,repr(e))
first=True
for i in ids:
    try:
        d=fetch(f'{API}geteventdata?eventtype=EQ&eventid={i}')
    except Exception as e:
        print('== detail FAILED',i,repr(e))
        continue
    p=d.get('properties',{}) if isinstance(d,dict) else {}
    print('==',i,p.get('name'),'|',p.get('alertlevel'),'|',(p.get('severitydata') or {}).get('severitytext'))
    if first:
        print('top keys:',sorted(d.keys()) if isinstance(d,dict) else type(d).__name__)
        print('property keys:',sorted(p.keys()))
        print('sample:',short(p,2500))
        first=False
    h=hits(d)
    print('tsunami mentions:',len(h))
    for y in h[:15]: print('  ',y)
