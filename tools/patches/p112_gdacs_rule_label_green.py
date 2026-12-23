import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit('app/src/main/java/sk/perun/weather/ui/NearbyNotify.kt',[
    ('val level=uiText(if (gdacsRuleLevel(r)>=2) R.string.nt_nb_gdacs_red else R.string.nt_nb_gdacs_orange)','val level=uiText(when (gdacsRuleLevel(r)) { 0 ->R.string.nt_nb_gdacs_green; 1 ->R.string.nt_nb_gdacs_orange; else ->R.string.nt_nb_gdacs_red })'),
])
p.write_text(s,encoding='utf-8')
print('patched NearbyNotify.kt')
p,s=edit('app/src/main/res/values/strings_events.xml',[
    ('    <string name="nt_nb_gdacs_orange">od oran\u017eovej</string>','    <string name="nt_nb_gdacs_green">v\u0161etky \u00farovne</string>\n    <string name="nt_nb_gdacs_orange">od oran\u017eovej</string>'),
])
p.write_text(s,encoding='utf-8')
print('patched values/strings_events.xml')
p,s=edit('app/src/main/res/values-en/strings_events.xml',[
    ('    <string name="nt_nb_gdacs_orange">orange and above</string>','    <string name="nt_nb_gdacs_green">all levels</string>\n    <string name="nt_nb_gdacs_orange">orange and above</string>'),
])
p.write_text(s,encoding='utf-8')
print('patched values-en/strings_events.xml')
