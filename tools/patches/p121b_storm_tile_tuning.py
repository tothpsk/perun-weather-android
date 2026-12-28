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
    ('drawLine(ForecastMuted.copy(alpha=.5f),a,b,1.dp.toPx(),pathEffect=dash)','drawLine(ForecastMuted.copy(alpha=.8f),a,b,1.6.dp.toPx(),pathEffect=dash)'),
    ('val head=5.dp.toPx()\n','val head=6.dp.toPx()\n'),
    ('b.y-(head*sin(angle+side)).toFloat()),1.4.dp.toPx())','b.y-(head*sin(angle+side)).toFloat()),2.dp.toPx())'),
    ('Modifier.fillMaxWidth().height(218.dp),shape=RoundedCornerShape(15.dp)','Modifier.fillMaxWidth().height(180.dp),shape=RoundedCornerShape(15.dp)'),
    ('NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),176.dp)','NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),136.dp)'),
    ('Text(uiText(R.string.unit_km)+" "+cardinal(main.bearing),color=ForecastMuted,fontSize=13.sp,maxLines=1)',
     'Text(uiText(R.string.storm_cell_km_to,cardinal(main.bearing)),color=ForecastMuted,fontSize=13.sp,maxLines=1)'),
    ('Text(ncArrow(main.heading)+" "+overviewNumber(wind.fromKmh(main.speed)," "+wind.symbol,0),Modifier.semantics { contentDescription=uiText(R.string.ui_pohyb_na_920fce15)+cardinal(main.heading)+", "+overviewNumber(wind.fromKmh(main.speed)," "+wind.symbol,0) },fontSize=15.sp,maxLines=1)',
     'Row(Modifier.semantics(mergeDescendants=true) { contentDescription=uiText(R.string.ui_pohyb_na_920fce15)+cardinal(main.heading)+", "+overviewNumber(wind.fromKmh(main.speed)," "+wind.symbol,0) },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {\n                        Text(ncArrow(main.heading),fontSize=19.sp,fontWeight=FontWeight.Bold,maxLines=1)\n                        Text(overviewNumber(wind.fromKmh(main.speed)," "+wind.symbol,0),fontSize=15.sp,maxLines=1)\n                    }'),
    ('Canvas(Modifier.size(12.dp)) { ncBolt(center,1.2.dp.toPx(),Color(0xFFFFE14D)) }','Canvas(Modifier.size(18.dp)) { ncBolt(center,1.9.dp.toPx(),Color(0xFFFFE14D)) }'),
    ('HelpText(uiText(R.string.storm_help_direction))','HelpText(uiText(R.string.storm_help_direction))\n                        HelpText(uiText(R.string.storm_help_strikes))'),
])
edit('app/src/main/res/values/overview_tile_strings.xml',[
    ('<string name="storm_cell_bearing">Búrková cela na %1$s</string>',
     '<string name="storm_cell_bearing">Búrková cela na %1$s</string>\n    <string name="storm_cell_km_to">km na %1$s</string>\n    <string name="storm_help_strikes">Číslo pri blesku je počet bleskov za posledných 30 minút do 25 km od lokality.</string>'),
])
edit('app/src/main/res/values-en/overview_tile_strings.xml',[
    ('<string name="storm_cell_bearing">"Storm cell to the %1$s"</string>',
     '<string name="storm_cell_bearing">"Storm cell to the %1$s"</string>\n    <string name="storm_cell_km_to">"km to %1$s"</string>\n    <string name="storm_help_strikes">"The number by the bolt is the count of lightning strikes in the last 30 minutes within 25 km of the location."</string>'),
])
edit('CHANGELOG.md',[
    ('and draws the main cell by its area.\n','and draws the main cell by its area.\n- Storms nearby: a lower tile with a smaller radar, a bolt as large as on the radar, a bolder movement arrow and the distance as "km to S"; the help explains the lightning count (the last 30 minutes, within 25 km).\n'),
])
print('patched OverviewNowcast.kt, overview_tile_strings.xml (SK, EN), CHANGELOG.md')
