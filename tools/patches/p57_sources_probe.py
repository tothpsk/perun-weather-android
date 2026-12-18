import os,re
ROOT="app/src/main"
OUT="p57_sources_probe.txt"
NAMES=re.compile(r'(Source|Sources|Notif|Notify|Rule|Widget|Aurora|Settings|Prefs|Preferences|Worker|Receiver)',re.I)
GREP=[r'may_be_visible|maybe_visible|aurora',r'fun cursor\(',r'chanceAt',r'\+%d|"\+"',r'AppWidgetProvider|GlanceAppWidget',r'NotificationChannel|NotificationCompat',r'SharedPreferences|DataStore|preferencesDataStore',r'LocationSource|sourceEnabled|enabledSources']
out=[]
kt=[]
for d,_,fs in os.walk(ROOT):
    for f in fs:
        if f.endswith(('.kt','.xml')): kt.append(os.path.join(d,f))
out.append('== FILE LIST ==')
for p in sorted(kt): out.append('%s %d'%(p,os.path.getsize(p)))
full=[p for p in kt if p.endswith('.kt') and NAMES.search(os.path.basename(p))]
full+=[p for p in kt if '/xml/' in p and 'widget' in p.lower()]
out.append('\n== GREP ==')
for p in sorted(kt):
    if '/values' in p and not p.endswith(('values/strings.xml','values-sk/strings.xml')): continue
    lines=open(p,encoding='utf-8',errors='replace').read().split('\n')
    for g in GREP:
        for i,l in enumerate(lines):
            if re.search(g,l,re.I): out.append('%s:%d [%s] %s'%(p,i+1,g,l.strip()[:300]))
out.append('\n== FULL FILES ==')
for p in sorted(set(full)):
    out.append('\n##### %s'%p); out.append(open(p,encoding='utf-8',errors='replace').read())
for p in sorted(kt):
    if p.endswith('ForecastScreen.kt') or p.endswith('AndroidManifest.xml'):
        out.append('\n##### %s'%p); out.append(open(p,encoding='utf-8',errors='replace').read())
open(OUT,'w',encoding='utf-8').write('\n'.join(out))
print('wrote',OUT,os.path.getsize(OUT),'bytes')
