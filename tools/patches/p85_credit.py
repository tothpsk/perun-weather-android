from pathlib import Path
import re
r=Path('app/src/main')
u=r/'java/sk/perun/weather/ui'
f={}
def edit(p,a,b):
 s=f.get(p,p.read_text())
 assert s.count(a)==1,a
 f[p]=s.replace(a,b)
p=u/'SunMoonMap.kt'
edit(p,'Box(modifier,contentAlignment=Alignment.Center) {','Box(modifier.padding(bottom=28.dp),contentAlignment=Alignment.Center) {')
edit(p,'            Box(Modifier.align(Alignment.BottomEnd)) { info() }','')
i=f[p].rindex('    }'+chr(10)+'}')
f[p]=f[p][:i]+'        Box(Modifier.align(Alignment.BottomEnd).offset(y=28.dp)) { info() }'+chr(10)+f[p][i:]
p=u/'SunMoonScreen.kt'
edit(p,'SkyWorld(l,t,Modifier.fillMaxWidth().height(234.dp).pointerInput(zone)','SkyWorld(l,t,Modifier.fillMaxWidth().heightIn(min=234.dp).pointerInput(zone)')
edit(p,'        AttributionFooter()','        AttributionFooter(naturalEarth=true)')
p=u/'AttributionFooter.kt'
edit(p,'noaa:Boolean=false) {','noaa:Boolean=false,naturalEarth:Boolean=false) {')
edit(p,'    val sources=footerSources(openMeteo,meteoAlarm,effis,noaa)','''    val earth=FooterSource(uiText(R.string.sky_credit),"https://www.naturalearthdata.com/downloads/110m-physical-vectors/")
    val sources=footerSources(openMeteo,meteoAlarm,effis,noaa)+if(naturalEarth) listOf(earth) else emptyList()''')
a='            SourceEntry(uiText(R.string.ui_aktualne_pocasie_e2638e4d)'
edit(p,a,'            if(naturalEarth) SourceEntry(uiText(R.string.sky_map_title),uiText(R.string.sky_earth_full),earth.url)'+chr(10)+a)
for folder,note,credit in [('values','Pri zmene medzi letným a štandardným časom sa hranica dňa a noci môže pri rovnakej miestnej hodine výraznejšie posunúť.','Made with Natural Earth · Pevnina 1 : 110 000 000 · voľné dielo (public domain)'),('values-en','When daylight saving time starts or ends, the day-night boundary may shift noticeably at the same local time.','Made with Natural Earth · Land 1:110,000,000 · Public domain')]:
 p=r/'res'/folder/'sky_world.xml'
 for key,txt in [('sky_credit','Natural Earth Data'),('sky_controls',None)]:
  m=re.search(r'<string name="'+key+r'" formatted="false">"([^<]*)"</string>',f.get(p,p.read_text()))
  assert m,key
  edit(p,m.group(0),m.group(0).replace(m[1],txt or m[1]+' '+note))
 edit(p,'</resources>',f'    <string name="sky_earth_full" formatted="false">"{credit}"</string>'+chr(10)+'</resources>')
for p,s in f.items():p.write_text(s,encoding='utf-8')
