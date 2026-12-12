import re,sys,glob
UI='app/src/main/java/sk/perun/weather/ui/'
HTML='app/src/main/assets/map/events_map.html'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]

# 1. Arrows exactly every ArrowKm along the track: placed inside a segment where the distance is reached, not at the next midpoint.
s=load(HTML); m=re.search(r'function arrows\(s,c,alpha,acc\)\{.*?\n\}\n',s,re.S)
if not m: errors.append(HTML+': arrows() of p29 not found')
else: files[HTML]=s[:m.start()]+r'''function arrows(s,c,alpha,acc){
  for(let i=0;i+1<s.length;i++){
    const a=s[i],b=s[i+1];if(!Array.isArray(a)||!Array.isArray(b)||Math.abs(b[1]-a[1])>180)continue;
    const k=Math.cos((a[0]+b[0])/2*Math.PI/180),dx=(b[1]-a[1])*k,dy=b[0]-a[0],len=Math.hypot(dx,dy)*111.2;if(!len)continue;
    const deg=(-Math.atan2(dy,dx)*180/Math.PI).toFixed(0);
    let at=ArrowKm-acc.d;
    while(at<=len){
      const t=at/len;
      const html='<svg width="12" height="12" viewBox="0 0 12 12" aria-hidden="true" style="display:block;transform:rotate('+deg+'deg);opacity:'+alpha+'"><path d="M3 2 L10 6 L3 10 L5 6 Z" fill="'+esc(c)+'" stroke="rgba(16,19,26,.75)" stroke-width="1" stroke-linejoin="round"/></svg>';
      S.dots.addLayer(L.marker([a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t],{icon:L.divIcon({className:'pin',iconSize:[12,12],iconAnchor:[6,6],html}),interactive:false,keyboard:false}));
      at+=ArrowKm;
    }
    acc.d=(acc.d+len)%ArrowKm;
  }
}
'''+s[m.end():]
# 2. The thin yellow line in the corners: the focus outline of the map (rectangular) around its rounded box.
s=files.get(HTML) or load(HTML); i=s.find('</style>')
if i<0: errors.append(HTML+': no </style>')
else: files[HTML]=s[:i]+'/* A tap focuses the map: no focus outline, its square corners showed outside the rounded box. */\n#map,#map:focus,.leaflet-container,.leaflet-container:focus,.leaflet-interactive:focus{outline:none!important}\n'+s[i:]
# 3. Disasters in the list: the value as coloured text like the magnitude of an earthquake, the pill only in the detail.
A=UI+'AlertEvents.kt'
s=load(A); r=re.compile(r'(gdacsPill\(e,\s*detail,\s*list\s*=\s*true\)\s*,\s*onClick\s*,\s*)pill\s*=\s*true')
if len(r.findall(s))!=1: errors.append(A+': the card of a disaster with pill=true not found once')
else: files[A]=r.sub(r'\1pill=false',s)
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)

# Probe: how Now gets the temperature, the feels-like and the day summary (93 deg / feels 320 deg over the Indian Ocean, Open-Meteo says 28 / 29).
out=[]
def dump(p,a,b,title=None):
    try: L=open(p,encoding='utf-8').read().split('\n')
    except Exception as e: out.append('!! %s %r'%(p,e)); return
    out.append('\n==== %s %d-%d (of %d)'%(title or p,a,min(b,len(L)),len(L)))
    for i in range(a-1,min(b,len(L))): out.append('%5d|%s'%(i+1,L[i]))
def around(p,pat,before=4,after=16,limit=8):
    try: L=open(p,encoding='utf-8').read().split('\n')
    except Exception as e: out.append('!! %s %r'%(p,e)); return
    n=0
    for i,l in enumerate(L):
        if re.search(pat,l):
            n+=1
            if n>limit: return
            dump(p,max(1,i+1-before),i+1+after,p+' /'+pat+'/')
dump(UI+'Overview.kt',90,230)
for p in sorted(glob.glob(UI+'Overview*.kt'))+[UI+'DaySummary.kt',UI+'LocationModelAvailability.kt',UI+'NetCache.kt']:
    around(p,r'temperature_2m|apparent|fun loadOverviewExtra|tmin|tmax|DaySummary|fallback|missing',3,10,10)
open('tools/patches/p31_temp_code_probe.txt','w',encoding='utf-8').write('\n'.join(out[:3000])+'\n')
print('probe',len(out))
