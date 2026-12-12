# Probe only, changes nothing in the app: the code of the nearby notification rules, so GDACS rules follow the same logic.
import os,re
ROOTS=['app/src/main/java/sk/perun/weather','app/src/test/java/sk/perun/weather']
PAT=re.compile(r'NearbyRules\.(Fire|Quake|Lightning)|loadNearbyFindings|NearbyFindings|fireNotice|firesToNotify|fireTimeout|FireFinding|K_NEARBY|G_NEARBY|nearbyRuleLabel|fireKm|nb_fire|NotifyRule\(|gdacsSeverityCell|events_detail_severity|gdacsPill|announcedDetections|nt_nb_fire')
CTX=14
out=[]
for root in ROOTS:
    for dp,_,fs in os.walk(root):
        for f in sorted(fs):
            if not f.endswith('.kt') or f=='NearbyNotify.kt': continue
            p=os.path.join(dp,f)
            with open(p,encoding='utf-8') as fh: lines=fh.read().split('\n')
            hits=[i for i,l in enumerate(lines) if PAT.search(l)]
            if not hits: continue
            ranges=[]
            for i in hits:
                a,b=max(0,i-CTX),min(len(lines),i+CTX+1)
                if ranges and a<=ranges[-1][1]: ranges[-1][1]=max(ranges[-1][1],b)
                else: ranges.append([a,b])
            out.append('#### '+p)
            for a,b in ranges:
                out.append('---- lines %d-%d'%(a+1,b))
                out.extend('%5d  %s'%(n+1,lines[n]) for n in range(a,b))
for p in ('app/src/main/res/values/strings_notifications.xml','app/src/main/res/values/strings.xml'):
    if os.path.exists(p):
        with open(p,encoding='utf-8') as fh: s=fh.read()
        out.append('#### '+p+' (nt_nb_*)')
        out.extend(l for l in s.split('\n') if 'nt_nb_' in l or 'nt_group_nearby' in l)
with open('tools/patches/p19_notify_probe.txt','w',encoding='utf-8',newline='\n') as fh: fh.write('\n'.join(out)+'\n')
print(len(out),'lines')
