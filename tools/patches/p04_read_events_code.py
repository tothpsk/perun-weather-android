import re,glob,os
UI='app/src/main/java/sk/perun/weather/ui/'
out=[]
def read(p):
    with open(p,encoding='utf-8') as f: return f.read()
def tail(path,marker):
    s=read(path); i=s.find(marker)
    out.append('==== '+path+' from '+repr(marker)+(' NOT FOUND' if i<0 else ''))
    if i>=0: out.append(s[i:])
def grep(paths,pattern,before=0,after=0,limit=400):
    rx=re.compile(pattern); n=0
    for p in sorted(paths):
        lines=read(p).split('\n'); keep=set()
        for i,l in enumerate(lines):
            if rx.search(l): keep.update(range(max(0,i-before),min(len(lines),i+after+1)))
        last=None
        for i in sorted(keep):
            if n>=limit: return
            if last is None or i!=last+1: out.append('---- '+p+':'+str(i+1))
            out.append(lines[i][:600]); last=i; n+=1
tail(UI+'AlertEvents.kt','@Composable private fun SourceLine(')
out.append('==== definitions')
others=[p for p in glob.glob(UI+'*.kt') if os.path.basename(p) not in ('AlertEvents.kt','EventSort.kt','Gdacs.kt')]
grep(others,r'enum class NearbyType|(sealed|interface|class) .*NearbyItem\b|fun nearbyItems|val EnabledTypes|fun readTypes|fun writeTypes|fun toggleType|fun typeDescription|enum class EventIcon|class EventCell|fun readAlertsTab',0,10)
out.append('==== AlertsScreen.kt')
grep([UI+'AlertsScreen.kt'],r'NearbyEventsContent|loadFires|fireData|FireData|rememberFireSettings|FireRefreshMs|loadNearby\(|loadLightning',4,4)
out.append('==== strings')
grep(glob.glob('app/src/main/res/values*/*.xml'),r'name="events_(type_|group_|fire|period_|empty|note|popup_|detail_|info|close|failed|list_title|sort_strength|sort_group)')
out.append('==== tests')
grep(glob.glob('app/src/test/java/sk/perun/weather/ui/*.kt'),r'NearbyType\.entries|EnabledTypes|NearbyType\.Fire|nearbyItems\(|typeDescription\(|toggleType\(')
text='\n'.join(out)
print(text[:52000])
if len(text)>52000: print('... cut, '+str(len(text))+' characters in all')
