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
    ('drawText(scale,topLeft=Offset(0f,center.y+radius-scale.size.height))',
     '// The scale left of the radar, beside its lower edge.\n        drawText(scale,topLeft=Offset(-scale.size.width-4.dp.toPx(),center.y+radius-scale.size.height))'),
    ('        Column(Modifier.fillMaxSize()) {\n            Row(Modifier.padding(start=2.dp),verticalAlignment=Alignment.CenterVertically) {\n                TileDot(dot,',
     '        // The radar sits outside the layout of the title: 12 dp from the right and 10 dp from the bottom, as the bars of the nowcast.\n        Box(Modifier.fillMaxSize()) {\n        Column(Modifier.fillMaxSize()) {\n            Row(Modifier.padding(start=2.dp),verticalAlignment=Alignment.CenterVertically) {\n                TileDot(dot,'),
    ('Modifier.weight(1f).fillMaxWidth().padding(start=12.dp,end=10.dp,bottom=6.dp)','Modifier.weight(1f).fillMaxWidth().padding(start=12.dp,end=188.dp,bottom=6.dp)'),
    ('                if(main!=null || !s.strikes.isNullOrEmpty()) NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),146.dp)\n            }\n        }\n    }\n}',
     '            }\n        }\n        if(main!=null || !s.strikes.isNullOrEmpty()) Box(Modifier.align(Alignment.BottomEnd).padding(end=12.dp,bottom=10.dp)) { NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),168.dp) }\n        }\n    }\n}'),
])
print('patched OverviewNowcast.kt')
