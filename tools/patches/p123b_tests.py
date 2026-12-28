import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:80])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
T='app/src/test/java/sk/perun/weather/ui/'
edit(T+'GdacsTextTest.kt',[
(r'''listOf(EventIcon.Volcano,EventIcon.Flood,EventIcon.Cyclone)''',r'''listOf(EventIcon.Volcano,EventIcon.Flood,EventIcon.Cyclone,EventIcon.Tsunami)'''),
])
edit(T+'GdacsTest.kt',[
(r'''assertEquals(setOf(GdacsType.Volcano,GdacsType.Flood,GdacsType.Cyclone),GdacsSettings.read(p).types)''',r'''assertEquals(setOf(GdacsType.Volcano,GdacsType.Flood,GdacsType.Cyclone,GdacsType.Tsunami),GdacsSettings.read(p).types)'''),
(r'''GdacsSettings.write(p,GdacsSettings(1000,14,volcano=false,flood=true,cyclone=false))''',r'''GdacsSettings.write(p,GdacsSettings(1000,14,volcano=false,flood=true,cyclone=false,tsunami=false))'''),
(r'''assertEquals(GdacsSettings(1000,14,false,true,false),GdacsSettings.read(p))''',r'''assertEquals(GdacsSettings(1000,14,false,true,false,tsunami=false),GdacsSettings.read(p))'''),
])
print('p123b applied')
