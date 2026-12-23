import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit('app/src/main/java/sk/perun/weather/ui/AlertEvents.kt',[
    ('gdacsDetailNote(e).takeUnless { e.type==GdacsType.Flood && !GdacsAreas.shown[e.id].isNullOrEmpty() },','(if (e.type==GdacsType.Volcano) uiText(R.string.events_gdacs_volcano_note).takeIf { !GdacsAreas.shown[e.id].isNullOrEmpty() } else gdacsDetailNote(e).takeUnless { e.type==GdacsType.Flood && !GdacsAreas.shown[e.id].isNullOrEmpty() }),'),
])
p.write_text(s,encoding='utf-8')
print('patched AlertEvents.kt')
p,s=edit('app/src/main/res/values/strings_events.xml',[
    ('    <string name="events_gdacs_level_green">Zelen\u00e1</string>','    <string name="events_gdacs_volcano_note">Kruh je orienta\u010dn\u00fd, nie modelovan\u00e1 z\u00f3na dopadu.</string>\n    <string name="events_gdacs_level_green">Zelen\u00e1</string>'),
])
p.write_text(s,encoding='utf-8')
print('patched values/strings_events.xml')
p,s=edit('app/src/main/res/values-en/strings_events.xml',[
    ('    <string name="events_gdacs_level_green">Green</string>','    <string name="events_gdacs_volcano_note">The circle is indicative, not a modelled impact zone.</string>\n    <string name="events_gdacs_level_green">Green</string>'),
])
p.write_text(s,encoding='utf-8')
print('patched values-en/strings_events.xml')
