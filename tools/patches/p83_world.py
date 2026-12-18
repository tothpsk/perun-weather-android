from pathlib import Path
root=Path('app/src/main')
u=root/'java/sk/perun/weather/ui'
files={}
def load(name):return (u/name).read_text()
def sub(a,b):
 global s
 assert s.count(a)==1,a
 s=s.replace(a,b)
s=load('SunMoonScreen.kt')
sub('    if(!mapMode) SkyChart',"""    var step by remember { mutableIntStateOf(2) }
    var menu by remember { mutableStateOf(false) }
    val labels=listOf("15 min","1 h","1 d","7 d")
    fun target(n:Long):ZonedDateTime {
        val z=instant().atZone(zone)
        return when(if(mapMode) step else 2) { 0->z.plusMinutes(n*15);1->z.plusHours(n);3->z.plusDays(n*7);else->z.plusDays(n) }
    }
    fun shift(n:Long) {
        if(!mapMode) { choose(date.plusDays(n));return }
        val z=target(n);choose(z.toLocalDate());picked=z.toInstant()
    }
    val prevOk=if(mapMode) target(-1).toLocalDate()>=SkyMin else date>SkyMin
    val nextOk=if(mapMode) target(1).toLocalDate()<=SkyMax else date<SkyMax
    if(!mapMode) SkyChart""")
for old,new in [('minus','-1'),('plus','1')]:sub('choose(date.'+old+'Days(1))','shift('+new+')')
for old,new in [('date>SkyMin','prevOk'),('date<SkyMax','nextOk')]:
 sub('alpha(if('+old+')','alpha(if('+new+')');sub('enabled='+old+',','enabled='+new+',')
sub('                Text(t.atZone(zone)',"""                Box {
                    Text(labels[step]+" ▾",Modifier.clickable { menu=true }.padding(horizontal=10.dp,vertical=5.dp),color=SkyBlue,fontSize=14.sp)
                    DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                        labels.forEachIndexed { i,v -> DropdownMenuItem(text={Text(v)},onClick={step=i;menu=false}) }
                    }
                }
                Text(t.atZone(zone)""")
sub('}) { m-> SkyMapSun(m) }','''},sun={ m-> SkyMapSun(m) }) {
                SkyInfoButton(uiText(R.string.sky_credit),uiText(R.string.sky_map_title),Modifier) { HelpText(uiText(R.string.sky_controls)) }
            }''')
files[u/'SunMoonScreen.kt']=s
s=load('SunMoonMap.kt')
sub('sun:@Composable (Modifier)->Unit)', 'sun:@Composable (Modifier)->Unit,info:@Composable ()->Unit)')
s=s.replace('11.dp','9.dp').replace('22.dp','18.dp')
a=s.index('                val step=size.height');b=s.index('            for(k in -1..1)',a)
s=s[:a]+'''                val width=size.width;val height=size.height
                val grid=Color.White.copy(alpha=.24f)
                for(f in listOf(.25f,.5f,.75f)) drawLine(grid,Offset(width*f,0f),Offset(width*f,height),if(f==.5f) .6.dp.toPx() else .35.dp.toPx())
                val dash=PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(),2.dp.toPx()))
                for(lat in listOf(-66.56f,-23.44f,0f,23.44f,66.56f)) {
                    val yy=height*(90-lat)/180
                    drawLine(grid,Offset(0f,yy),Offset(width,yy),.5.dp.toPx(),pathEffect=if(lat==0f) null else dash)
                }
                val dec=Math.toRadians(world.sunLat);val limit=sin(Math.toRadians(-.833))
                val center=(world.sunLon+180)/360
                val night=Path()
                val half=DoubleArray(721) { i->
                    val lat=Math.toRadians(90.0-i*.25)
                    acos(((limit-sin(lat)*sin(dec))/(cos(lat)*cos(dec))).coerceIn(-1.0,1.0))/(2*PI)
                }
                for(k in -1..0) {
                    fun edge(i:Int,right:Boolean) {
                        val f=center+k+(if(right) 1-half[i] else half[i])
                        val px=width*f.coerceIn(0.0,1.0).toFloat();val py=height*i/720f
                        if(i==0 && !right) night.moveTo(px,py) else night.lineTo(px,py)
                    }
                    for(i in 0..720) edge(i,false)
                    for(i in 720 downTo 0) edge(i,true)
                    night.close()
                }
                drawPath(night,Color(0xb0080d20))
            }
'''+s[b:]
a=s.rindex('        }');s=s[:a]+'            Box(Modifier.align(Alignment.BottomEnd)) { info() }'+chr(10)+s[a:]
files[u/'SunMoonMap.kt']=s
s=load('OverviewArt.kt');a=s.index('        val k=size.minDimension/100f',s.index('fun SkyMapSun('));b=s.index('    }'+chr(10)+'}',a)
s=s[:a]+'''        val r=size.minDimension/2f
        drawCircle(androidx.compose.ui.graphics.Color(0x55FFD166),r)
        drawCircle(androidx.compose.ui.graphics.Color(0xFFFFD166),r*5f/9f)
'''+s[b:];files[u/'OverviewArt.kt']=s
for folder,credit,helptext in [('values','Mapové podklady: Natural Earth · naturalearthdata.com · 1 : 110 000 000','Červený pin označuje lokalitu. Potiahnutím po mape plynulo meníte miestny čas. Vedľa času vyberte krok pre šípky pri dátume. Ťuknutím na dátum otvoríte kalendár. Teraz obnoví aktuálny čas. Kruhovým tlačidlom prepnete na graf.'),('values-en','Map data: Natural Earth · naturalearthdata.com · 1 : 110 000 000','The red pin marks your location. Drag the map to change local time smoothly. Select the step beside the time for the date arrows. Tap the date for the calendar, Now for the current time or the round button for the chart.')]:
 p=root/'res'/folder/'sky_world.xml';s=p.read_text();sub('</resources>',f'''    <string name="sky_credit" formatted="false">"{credit}"</string>
    <string name="sky_controls" formatted="false">"{helptext}"</string>
</resources>''');files[p]=s
for p,s in files.items():p.write_text(s,encoding='utf-8')
