import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
JS=r'''function ageText(ms){const m=Math.max(0,Math.floor((Date.now()-ms)/60000));if(m<1)return tr('map_age_now');if(m<60)return tr('map_age_min',m);return tr('map_age_hm',Math.floor(m/60),m%60)}
function renderAges(){
  const el=$('ages'),m=S.meta;if(!el)return;
  const line=(name,a)=>{const x=a&&a.length?Number(a[a.length-1].time)*1000:0;const clock=x?new Date(x).toLocaleTimeString('sk-SK',{hour:'2-digit',minute:'2-digit'}):'';return '<div class="l">'+esc(x?tr('map_data_age_line',name,clock,ageText(x)):name+' · '+tr('map_age_none'))+'</div>'};
  el.innerHTML=m?'<div class="t">'+esc(tr('map_data_age_title'))+'</div>'+line(tr('ui_radar_524f8327'),m.past)+line(tr('ui_satelit_4a02d9f5'),m.sat)+'<p class="small">'+esc(tr('map_data_age_note'))+'</p>':'';
}
const sevColor=s=>'''
p,s=edit('app/src/main/assets/map/librewxr_map.html',[
    ('.small{font-size:12px;color:#BBC4D2;margin:4px 0 0}\n','.small{font-size:12px;color:#BBC4D2;margin:4px 0 0}\n#ages{margin:0 0 12px}\n#ages .t{font-weight:600;margin-bottom:4px}\n#ages .l{font-size:13px;margin:2px 0}\n'),
    ('<div data-body="legend" hidden><div id="legend"></div></div>','<div data-body="legend" hidden><div id="ages"></div><div id="legend"></div></div>'),
    ('showFrame(idx);buildLegend();syncUi();','showFrame(idx);buildLegend();renderAges();syncUi();'),
    ("  $('panel').hidden=false;\n}","  $('panel').hidden=false;\n  if(id==='legend')renderAges();\n}"),
    ('const sevColor=s=>',JS),
    ('setInterval(()=>{if(!S.playing&&!document.hidden)loadMeta(false)},300000);','setInterval(()=>{if(!S.playing&&!document.hidden)loadMeta(false)},300000);\n  setInterval(()=>{if(activePanel===\'legend\'&&!document.hidden)renderAges()},30000);'),
])
p.write_text(s,encoding='utf-8')
p,s=edit('app/src/main/java/sk/perun/weather/ui/MapStrings.kt',[
    ('    "map_now_time" to R.string.map_now_time,\n','    "map_now_time" to R.string.map_now_time,\n    "map_data_age_title" to R.string.map_data_age_title,\n    "map_data_age_line" to R.string.map_data_age_line,\n    "map_data_age_note" to R.string.map_data_age_note,\n    "map_age_now" to R.string.map_age_now,\n    "map_age_min" to R.string.map_age_min,\n    "map_age_hm" to R.string.map_age_hm,\n    "map_age_none" to R.string.map_age_none,\n'),
])
p.write_text(s,encoding='utf-8')
A='    <string name="map_now_time">"Teraz · %1$s"</string>\n'
p,s=edit('app/src/main/res/values/ui_strings.xml',[
    (A,A+'    <string name="map_data_age_title">"Aktuálnosť údajov"</string>\n    <string name="map_data_age_line">"%1$s · %2$s · %3$s"</string>\n    <string name="map_data_age_note">"Čas snímky podľa servera LibreWXR, nie nutne čas merania."</string>\n    <string name="map_age_now">"práve teraz"</string>\n    <string name="map_age_min">"pred %1$s min"</string>\n    <string name="map_age_hm">"pred %1$s h %2$s min"</string>\n    <string name="map_age_none">"nedostupné"</string>\n'),
])
p.write_text(s,encoding='utf-8')
B='    <string name="map_now_time">"Now · %1$s"</string>\n'
p,s=edit('app/src/main/res/values-en/ui_strings.xml',[
    (B,B+'    <string name="map_data_age_title">"Data freshness"</string>\n    <string name="map_data_age_line">"%1$s · %2$s · %3$s"</string>\n    <string name="map_data_age_note">"Frame time as given by the LibreWXR server, not necessarily the time of measurement."</string>\n    <string name="map_age_now">"just now"</string>\n    <string name="map_age_min">"%1$s min ago"</string>\n    <string name="map_age_hm">"%1$s h %2$s min ago"</string>\n    <string name="map_age_none">"unavailable"</string>\n'),
])
p.write_text(s,encoding='utf-8')
print('patched librewxr_map.html, MapStrings.kt, ui_strings.xml')
