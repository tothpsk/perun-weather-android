import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
edit('app/src/main/java/sk/perun/weather/ui/OverviewNowcast.kt',[
    ('val center=Offset(size.width/2,size.height/2);val radius=size.width*.48f','val center=Offset(size.width/2,size.height/2);val radius=size.width/2-1.dp.toPx()'),
    ('Box(Modifier.fillMaxSize()) {\n        Column(Modifier.fillMaxSize()) {',
     'BoxWithConstraints(Modifier.fillMaxSize()) {\n        // The radar fills the height of the tile except for the same 10 dp above and below.\n        val radarSize=maxHeight-20.dp\n        Column(Modifier.fillMaxSize()) {'),
    ('Modifier.weight(1f).fillMaxWidth().padding(start=12.dp,end=188.dp,bottom=6.dp)','Modifier.weight(1f).fillMaxWidth().padding(start=12.dp,end=radarSize+20.dp,bottom=6.dp)'),
    ('NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),168.dp)','NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),radarSize)'),
])
print('patched OverviewNowcast.kt')
