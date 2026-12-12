import re,glob
OUT='tools/patches/p23_code_probe.txt'
S='app/src/main/'
U=S+'java/sk/perun/weather/ui/'
out=[]
def dump(p,a=1,b=10**6,title=None):
    try: L=open(p,encoding='utf-8').read().split('\n')
    except Exception as e: out.append('!! '+p+' '+repr(e)); return
    out.append('\n==== %s %d-%d (of %d)'%(title or p,a,min(b,len(L)),len(L)))
    for i in range(a-1,min(b,len(L))): out.append('%5d|%s'%(i+1,L[i]))
def around(p,pat,before=5,after=40):
    try: L=open(p,encoding='utf-8').read().split('\n')
    except Exception as e: out.append('!! '+p+' '+repr(e)); return
    for i,l in enumerate(L):
        if re.search(pat,l): dump(p,max(1,i+1-before),i+1+after,p+' /'+pat+'/')
dump(U+'Gdacs.kt',140,200)
dump(U+'Gdacs.kt',258,420)
around(U+'AlertEvents.kt',r'gdacsDetails *=|gdacsDetails\[|loadGdacsDetail',8,30)
dump(U+'AppSettingsScreen.kt',295,330)
dump(U+'Overview.kt',180,300)
around(U+'NetCache.kt',r'fun (read|write|put|store)',2,20)
for p in glob.glob(S+'java/**/NetCache*.kt',recursive=True): dump(p,1,80)
dump(S+'assets/map/events_map.html',1,400)
around(U+'EventsMap.kt',r'"sep"|put\("sep',6,6)
for p in sorted(glob.glob(U+'*.kt')):
    s=open(p,encoding='utf-8').read()
    for m in re.finditer(r'.*(\\u00B7|\\u00b7|·).*',s):
        if 'joinToString' not in m.group(0): out.append('SEP %s: %s'%(p.split('/')[-1],m.group(0).strip()[:200]))
open(OUT,'w',encoding='utf-8').write('\n'.join(out)+'\n')
print('wrote',OUT,len(out))
