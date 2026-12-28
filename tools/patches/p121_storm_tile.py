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
    ('val heading:Double,val eta:Int?) {','val heading:Double,val eta:Int?,val area:Double=Double.NaN) {'),
    ('private fun ncJson(url:String)=',
     '// The direction of the movement as one of eight arrows, the way it goes on a map with the north up.\nprivate fun ncArrow(heading:Double)=listOf("↑","↗","→","↘","↓","↙","←","↖")[(((heading%360+360)%360+22.5)/45).toInt()%8]\nprivate fun ncJson(url:String)='),
    ('val speed=p.optDouble("motion_speed_kmh",Double.NaN);val heading=p.optDouble("motion_heading_deg",Double.NaN)',
     'val speed=p.optDouble("motion_speed_kmh",Double.NaN);val heading=p.optDouble("motion_heading_deg",Double.NaN)\n                // The arrival counts from the edge of the cell: its radius from the area above 40 dBZ.\n                val area=p.optDouble("area_km2",Double.NaN);val edge=if(area.isFinite() && area>0) sqrt(area/PI) else 0.0'),
    ('cos(heading*PI/180)/60*t)<8 } else null','cos(heading*PI/180)/60*t)<8+edge } else null'),
    ('NcCell(dx,dy,p.optDouble("max_dbz",Double.NaN),speed,heading,eta)','NcCell(dx,dy,p.optDouble("max_dbz",Double.NaN),speed,heading,eta,area)'),
    ('cells.take(6).filter { it.dist<=range*1.05 }.forEach { drawCircle(color(it),if(it===main) 7.dp.toPx() else 4.dp.toPx(),xy(it.dx,it.dy)) }',
     'cells.take(6).filter { it.dist<=range*1.05 }.forEach {\n            if(it===main) {\n                // The main cell by its area, with a soft glow; at least the former 7 dp.\n                val r=if(it.area.isFinite() && it.area>0) (sqrt(it.area/PI)/range*radius).toFloat().coerceIn(7.dp.toPx(),14.dp.toPx()) else 7.dp.toPx()\n                drawCircle(color(it).copy(alpha=.25f),r*1.6f,xy(it.dx,it.dy))\n                drawCircle(color(it),r,xy(it.dx,it.dy))\n            } else drawCircle(color(it),4.dp.toPx(),xy(it.dx,it.dy))\n        }'),
    ('var ex=main.dx+main.speed*.5*sin(main.heading*PI/180);var ey=main.dy+main.speed*.5*cos(main.heading*PI/180)',
     'var ex=main.dx+main.speed*.75*sin(main.heading*PI/180);var ey=main.dy+main.speed*.75*cos(main.heading*PI/180)'),
    ('if(animate) {\n                val fade=min(phase',
     '// Where the cell will be in 15, 30 and 45 minutes, fading with the time.\n            for((t,alpha) in listOf(15 to .75f,30 to .55f,45 to .35f)) {\n                val px=main.dx+main.speed*t/60*sin(main.heading*PI/180);val py=main.dy+main.speed*t/60*cos(main.heading*PI/180)\n                if(hypot(px,py)<=range*1.02) drawCircle(color(main).copy(alpha=alpha),2.5.dp.toPx(),xy(px,py))\n            }\n            if(animate) {\n                val fade=min(phase'),
    ('val main=s.cells?.firstOrNull()\n    val near=','val main=s.cells?.firstOrNull()\n    val wind=rememberForecastPreferences().units.wind\n    val near='),
    ('if(main!=null) Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(3.dp)) {',
     'if(main!=null) Row(Modifier.semantics(mergeDescendants=true) { contentDescription=main.dist.roundToInt().toString()+" "+uiText(R.string.unit_km)+", "+uiText(R.string.storm_cell_bearing,cardinal(main.bearing)) },verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(3.dp)) {'),
    ('Text(uiText(R.string.unit_km),color=ForecastMuted,fontSize=13.sp,maxLines=1)','Text(uiText(R.string.unit_km)+" "+cardinal(main.bearing),color=ForecastMuted,fontSize=13.sp,maxLines=1)'),
    ('                    if(main!=null) Text(uiText(R.string.storm_cell_bearing,cardinal(main.bearing)),fontSize=13.sp,color=ForecastMuted)\n',''),
    ('Text(uiText(R.string.ui_pohyb_na_920fce15)+cardinal(main.heading),fontSize=13.sp,color=ForecastMuted)',
     'Text(ncArrow(main.heading)+" "+overviewNumber(wind.fromKmh(main.speed)," "+wind.symbol,0),Modifier.semantics { contentDescription=uiText(R.string.ui_pohyb_na_920fce15)+cardinal(main.heading)+", "+overviewNumber(wind.fromKmh(main.speed)," "+wind.symbol,0) },fontSize=15.sp,maxLines=1)'),
    ('if(main?.eta!=null) Text(if(main.eta==0) uiText(R.string.ui_uz_je_pri_vas_f67eeb25) else uiText(R.string.ui_pri_vas_o_value_min_84402b5d, main.eta),fontSize=13.sp,color=ForecastMuted)',
     'if(main?.eta!=null) Text(\n                        if(main.eta==0) uiText(R.string.ui_uz_je_pri_vas_f67eeb25) else uiText(R.string.ui_pri_vas_o_value_min_84402b5d, main.eta),\n                        Modifier.background(Color(0x38FF8B00),RoundedCornerShape(50)).border(1.dp,Color(0xFFFF8B00),RoundedCornerShape(50)).padding(horizontal=8.dp,vertical=2.dp),\n                        fontSize=12.sp,fontWeight=FontWeight.SemiBold,color=Color(0xFFFFB74D),maxLines=1,\n                    )'),
    ('Text(uiText(R.string.ui_blesky_do_25_km_62a7ba5c)+(s.strikes?.count { it.dist<=25 }?.toString() ?: "—"),fontSize=13.sp,color=ForecastMuted)',
     'Row(Modifier.semantics(mergeDescendants=true) { contentDescription=uiText(R.string.ui_blesky_do_25_km_62a7ba5c)+(s.strikes?.count { it.dist<=25 }?.toString() ?: "—") },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {\n                        Canvas(Modifier.size(12.dp)) { ncBolt(center,1.2.dp.toPx(),Color(0xFFFFE14D)) }\n                        Text(s.strikes?.count { it.dist<=25 }?.toString() ?: "—",fontSize=14.sp,maxLines=1)\n                    }'),
])
edit('app/src/main/res/values/overview_tile_strings.xml',[
    ('Odhad príchodu znamená priblíženie do 8 km','Odhad príchodu znamená priblíženie okraja cely do 8 km'),
])
edit('app/src/main/res/values-en/overview_tile_strings.xml',[
    ('Estimated arrival means getting within 8 km','Estimated arrival means the edge of the cell getting within 8 km'),
])
edit('CHANGELOG.md',[
    ('## [Unreleased]\n\n','## [Unreleased]\n\n### Changed\n\n- Storms nearby: a shorter left side - the distance with the direction, the movement as an arrow with the speed in the wind unit, the arrival as a highlighted label and the lightning count with a bolt.\n- Storms nearby: the arrival counts from the edge of the cell (its radius from the area of LibreWXR), not from its centre.\n- Storms nearby: the radar shows where the main cell will be in 15, 30 and 45 minutes, and draws the main cell by its area.\n\n'),
])
print('patched OverviewNowcast.kt, overview_tile_strings.xml (SK, EN), CHANGELOG.md')
