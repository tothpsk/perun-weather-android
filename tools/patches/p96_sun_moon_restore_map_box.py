import pathlib
B='app/src/main/java/sk/perun/weather/ui/'
def rep(name,pairs):
    p=pathlib.Path(B+name)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(name,n,old[:80])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
    print('patched',name)
rep('SunMoonMap.kt',[
 ('sun:@Composable (Modifier)->Unit)','sun:@Composable (Modifier)->Unit,info:@Composable ()->Unit)'),
 ('Box(modifier,contentAlignment','Box(modifier.padding(bottom=28.dp),contentAlignment'),
 ('        }\n    }\n}','        }\n        Box(Modifier.align(Alignment.BottomEnd).offset(y=38.dp)) { info() }\n    }\n}'),
])
rep('SunMoonScreen.kt',[
 ('},sun={ m-> SkyMapSun(m) })','},sun={ m-> SkyMapSun(m) }) {\n                SkyInfoButton(uiText(R.string.sky_credit),uiText(R.string.sky_map_title),Modifier) { HelpText(uiText(R.string.sky_controls)) }\n            }'),
 ('Text(t.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm")),color=SkyBlue,fontSize=14.sp)\n                SkyInfoButton(uiText(R.string.sky_credit),uiText(R.string.sky_map_title),Modifier.padding(start=2.dp)) { HelpText(uiText(R.string.sky_controls)) }\n            }\n            SkyWorld(l,t,Modifier.fillMaxWidth().pointerInput(zone) {','Text(t.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm")),color=SkyBlue,fontSize=14.sp)\n            }\n            SkyWorld(l,t,Modifier.fillMaxWidth().heightIn(min=234.dp).pointerInput(zone) {'),
 ('Column(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {\n            Row(Modifier.fillMaxWidth().heightIn(min=28.dp).padding(horizontal=8.dp),verticalAlignment','Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {\n            Row(Modifier.fillMaxWidth().heightIn(min=28.dp),verticalAlignment'),
])
