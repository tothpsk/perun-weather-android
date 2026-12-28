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
    ('// The direction of the movement as one of eight arrows, the way it goes on a map with the north up.\nprivate fun ncArrow(heading:Double)=listOf("↑","↗","→","↘","↓","↙","←","↖")[(((heading%360+360)%360+22.5)/45).toInt()%8]\n',''),
    ('val center=Offset(size.width/2,size.height/2);val radius=size.width*.40f','val center=Offset(size.width/2,size.height/2);val radius=size.width*.48f'),
    ('drawText(north,topLeft=Offset(center.x-north.size.width/2f,center.y-radius-north.size.height-1.dp.toPx()))',
     '// The N inside the radar, as on the widget, so that the radar can fill the height of the tile.\n        drawText(north,topLeft=Offset(center.x-north.size.width/2f,center.y-radius+2.dp.toPx()))'),
    ('Modifier.fillMaxWidth().height(180.dp),shape=RoundedCornerShape(15.dp)','Modifier.fillMaxWidth().height(192.dp),shape=RoundedCornerShape(15.dp)'),
    ('NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),136.dp)','NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),146.dp)'),
    ('Text(ncArrow(main.heading),fontSize=19.sp,fontWeight=FontWeight.Bold,maxLines=1)',
     '// The arrow of the wind tile turned to where the cell moves; TkDirectionArrow takes the direction it comes from.\n                        TkDirectionArrow(main.heading+180,Color(0xFFE8EAF0),18.dp,"")'),
])
print('patched OverviewNowcast.kt')
