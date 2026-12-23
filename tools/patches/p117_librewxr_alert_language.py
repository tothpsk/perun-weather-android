import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit('app/src/main/java/sk/perun/weather/ui/AlertSources.kt',[
    ('String.format(Locale.US,"lat=%.6f&lon=%.6f&simplify=0",l.latitude,l.longitude)','String.format(Locale.US,"lat=%.6f&lon=%.6f&simplify=0&lang=%s",l.latitude,l.longitude,appLocale().language.ifBlank { "en" })'),
])
p.write_text(s,encoding='utf-8')
p,s=edit('app/src/main/res/values/ui_strings.xml',[
    ('a text v pôvodnom jazyku LibreWXR.','a text je v jazyku aplikácie, ak ho vydavateľ poskytuje, inak v pôvodnom jazyku.'),
])
p.write_text(s,encoding='utf-8')
p,s=edit('app/src/main/res/values-en/ui_strings.xml',[
    ('and the text stays in the original LibreWXR language.','and the text is in the app language when the issuer provides it, otherwise in the original language.'),
])
p.write_text(s,encoding='utf-8')
print('patched AlertSources.kt, ui_strings.xml')
