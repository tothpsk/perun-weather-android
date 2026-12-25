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
    ('        // The radar sits outside the layout of the title: 12 dp from the right and 10 dp from the bottom, as the bars of the nowcast.\n        BoxWithConstraints(Modifier.fillMaxSize()) {\n        // The radar fills the height of the tile except for the same 10 dp above and below.\n        val radarSize=maxHeight-20.dp\n        Column(Modifier.fillMaxSize()) {','        Column(Modifier.fillMaxSize()) {'),
    ('Modifier.weight(1f).fillMaxWidth().padding(start=12.dp,end=radarSize+20.dp,bottom=6.dp)','Modifier.weight(1f).fillMaxWidth().padding(start=12.dp,end=12.dp,bottom=10.dp)'),
    ('                    }\n                }\n            }\n        }\n        if(main!=null || !s.strikes.isNullOrEmpty()) Box(Modifier.align(Alignment.BottomEnd).padding(end=12.dp,bottom=10.dp)) { NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),radarSize) }\n        }\n    }\n}','                    }\n                }\n                // The radar below the title fills the rest of the height: 12 dp from the right and 10 dp from the bottom, as the bars of the nowcast.\n                if(main!=null || !s.strikes.isNullOrEmpty()) BoxWithConstraints(Modifier.fillMaxHeight()) { NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),maxHeight) }\n            }\n        }\n    }\n}'),
    ('val scale=measurer.measure(uiText(R.string.ui_value_km_d66a9de4, range.toInt()),TextStyle(color=ForecastMuted,fontSize=11.sp))\n        // The scale left of the radar, beside its lower edge.\n        drawText(scale,topLeft=Offset(-scale.size.width-4.dp.toPx(),center.y+radius-scale.size.height))',
     'val scale=measurer.measure(uiText(R.string.ui_value_km_d66a9de4, range.toInt()),TextStyle(color=ForecastMuted,fontSize=10.sp))\n        val half=measurer.measure((range/2).roundToInt().toString(),TextStyle(color=ForecastMuted,fontSize=10.sp))\n        // The scale inside the radar at the lower right, as on the widget: the range of the outer ring and the number of the dashed one.\n        val p1=Offset(center.x+.82f*radius,center.y+.57f*radius);val p2=Offset(center.x+.41f*radius,center.y+.285f*radius)\n        drawText(scale,topLeft=Offset(p1.x-scale.size.width-2.dp.toPx(),p1.y-scale.size.height-2.dp.toPx()))\n        drawText(half,topLeft=Offset(p2.x-half.size.width-2.dp.toPx(),p2.y-half.size.height-2.dp.toPx()))'),
    ('} else Text(if(s.cells!=null) uiText(R.string.ui_bez_burkovych_buniek_07125c80) else "—",fontSize=18.sp,fontWeight=FontWeight.SemiBold)',
     '} else Text(if(s.cells==null) "—" else if(near>0) uiText(R.string.storm_no_cells_strikes) else uiText(R.string.ui_bez_burkovych_buniek_07125c80),fontSize=18.sp,fontWeight=FontWeight.SemiBold)'),
    ('HelpText(uiText(R.string.storm_help_strikes))','HelpText(uiText(R.string.storm_help_strikes))\n                        HelpText(uiText(R.string.storm_help_radar))'),
])
edit('app/src/main/res/values/overview_tile_strings.xml',[
    ('<string name="storm_help_strikes">Číslo pri blesku je počet bleskov za posledných 30 minút do 25 km od lokality.</string>',
     '<string name="storm_help_strikes">Číslo pri blesku je počet bleskov za posledných 30 minút do 25 km od lokality.</string>\n    <string name="storm_no_cells_strikes">Búrka pri vás</string>\n    <string name="storm_help_radar">Búrkové bunky sa zisťujú len z radarových údajov. Tam, kde radar nie je, dlaždica ukáže iba blesky.</string>'),
])
edit('app/src/main/res/values-en/overview_tile_strings.xml',[
    ('<string name="storm_help_strikes">"The number by the bolt is the count of lightning strikes in the last 30 minutes within 25 km of the location."</string>',
     '<string name="storm_help_strikes">"The number by the bolt is the count of lightning strikes in the last 30 minutes within 25 km of the location."</string>\n    <string name="storm_no_cells_strikes">"Storm near you"</string>\n    <string name="storm_help_radar">"Storm cells are found only from radar data. Where there is no radar, the tile shows only lightning."</string>'),
])
edit('CHANGELOG.md',[
    ('the help explains the lightning count (the last 30 minutes, within 25 km).\n','the help explains the lightning count (the last 30 minutes, within 25 km).\n- Storms nearby: the radar sits below the title with the scale inside it; with lightning within 25 km but no storm cell the tile says that a storm is near you, and the help explains that cells need a radar.\n'),
])
print('patched OverviewNowcast.kt, overview_tile_strings.xml (SK, EN), CHANGELOG.md')
