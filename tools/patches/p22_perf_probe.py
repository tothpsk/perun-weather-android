import os,re,time,json,glob,urllib.request,datetime
OUT='tools/patches/p22_perf_probe.txt'
out=[]
def w(s=''): out.append(str(s))
def get(url,timeout=40):
    t=time.time()
    try:
        r=urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'PerunWeather-probe','Accept':'application/json'}),timeout=timeout)
        b=r.read(); return time.time()-t,len(b),r.status,b
    except Exception as e: return time.time()-t,0,repr(e)[:120],b''
now=datetime.datetime.utcnow(); fr=(now-datetime.timedelta(days=30)).strftime('%Y-%m-%d'); to=now.strftime('%Y-%m-%d')
w('== 1. GDACS timing (CI runner, not the phone)')
lists={}
for t in ('VO','FL','TC'):
    for run in (1,2):
        u='https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH?eventlist=%s&fromDate=%s&toDate=%s&alertlevel=green;orange;red'%(t,fr,to)
        s,n,st,b=get(u); w('%s run%d  %.2fs  %d B  %s'%(t,run,s,n,st))
        if b: lists[t]=b
for t,b in lists.items():
    try:
        fs=json.loads(b).get('features',[]); w('%s features %d'%(t,len(fs)))
        for f in fs[:2]:
            p=f['properties']; eid,ep=p.get('eventid'),p.get('episodeid')
            for kind,u in (('eventdata','https://www.gdacs.org/gdacsapi/api/events/geteventdata?eventtype=%s&eventid=%s&episodeid=%s'%(t,eid,ep)),
                           ('geometry','https://www.gdacs.org/gdacsapi/api/polygons/getgeometry?eventtype=%s&eventid=%s&episodeid=%s'%(t,eid,ep))):
                s,n,st,g=get(u); w('  %s:%s ep%s %s  %.2fs  %d B  %s'%(t,eid,ep,kind,s,n,st))
                if kind=='geometry' and t=='TC' and g:
                    try:
                        for gf in json.loads(g).get('features',[])[:8]:
                            pp=gf.get('properties',{}); geo=gf.get('geometry',{})
                            w('    geo %s %s keys=%s %s'%(geo.get('type'),str(geo.get('coordinates'))[:120],sorted(pp.keys())[:14],{k:pp[k] for k in ('Class','polygonlabel','trackdate','todate','fromdate','name') if k in pp}))
                    except Exception as e: w('    geo parse '+repr(e))
    except Exception as e: w('parse '+repr(e))
SRC='app/src/main'
kt=sorted(glob.glob(SRC+'/java/**/*.kt',recursive=True)); assets=sorted(glob.glob(SRC+'/assets/**/*.*',recursive=True))
w('\n== 2. URLs in the code')
for p in kt:
    for i,l in enumerate(open(p,encoding='utf-8').read().split('\n')):
        if 'https://' in l and ('"' in l): w('%s:%d %s'%(os.path.basename(p),i+1,l.strip()[:220]))
def grep(title,pats,files,ctx=3,limit=40):
    w('\n== '+title); n=0
    for p in files:
        try: L=open(p,encoding='utf-8').read().split('\n')
        except Exception: continue
        for i,l in enumerate(L):
            if any(re.search(x,l) for x in pats):
                n+=1
                if n>limit: w('...more'); return
                w('-- %s:%d'%(p.replace(SRC+'/',''),i+1))
                for j in range(max(0,i-ctx),min(len(L),i+ctx+1)): w('%5d  %s'%(j+1,L[j]))
grep('3. loading: timeouts, parallel, waiting for all',[r'connectTimeout|readTimeout|callTimeout|withTimeout',r'awaitAll|async *\{',r'fun loadGdacs\b',r'fun loadGdacsDetail|fun gdacsDetail'],kt,4)
grep('4. map popup / track in the assets',[r'\u00b7|&middot;|\\u00b7',r'trk',r'polyline|L\.polyline'],assets,3)
grep('5. chips separator in kotlin map items',[r'gdacsMapItems',r'put\("(sub|line|text|lbl)"'],kt,6,15)
grep('6. events settings screen',[r'hideLow',r'FireSettings\.|NearbySettings\(|QuakeSettings\.',r'GdacsSettings\('],kt,5,30)
grep('7. Now screen alerts / events chips',[r'NowScreen|OverviewScreen',r'NearbyChip|EventChip|AlertChip'],kt,4,20)
grep('8. notification small icon',[r'setSmallIcon',r'setLargeIcon'],kt,3)
open(OUT,'w',encoding='utf-8').write('\n'.join(out)+'\n')
print('wrote',OUT,len(out),'lines')
