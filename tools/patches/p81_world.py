from pathlib import Path
import json,sys,urllib.request
sys.dont_write_bytecode=True
sys.path.insert(0,str(Path('tools').resolve()))
from p81_land_converter import encode
from p81_sky import transform
base=Path('app/src/main')
ui=base/'java/sk/perun/weather/ui'
url='https://raw.githubusercontent.com/nvkelso/natural-earth-vector/v5.1.2/geojson/ne_110m_land.geojson'
with urllib.request.urlopen(url,timeout=60) as response:
    land=encode(json.load(response))
assert len(land)>30000
s=(ui/'SunMoonScreen.kt').read_text()
def edit(a,b):
    global s
    assert s.count(a)==1,a
    s=s.replace(a,b)
flags='var showSun by remember { mutableStateOf(true) };var showMoon by remember { mutableStateOf(true) }'
edit(flags,'var showSun by sunState;var showMoon by moonState')
edit('select:(Long?)->Unit,span:Long)', 'select:(Long?)->Unit,span:Long,sunState:MutableState<Boolean>,moonState:MutableState<Boolean>)')
edit('    fun choose(day:LocalDate)', '''    val sunState=remember { mutableStateOf(true) };val moonState=remember { mutableStateOf(true) }
    var mapMode by remember { mutableStateOf(false) }
    var picked by remember(zone) { mutableStateOf<Instant?>(null) }
    fun instant()=picked ?: Instant.ofEpochSecond(now).atZone(zone).with(date).toInstant()
    fun choose(day:LocalDate)''')
edit(';date=v;startSec=', ';picked=instant().atZone(zone).with(v).toInstant();date=v;startSec=')
edit('choose(today())','choose(today());picked=null')
edit('    SkyChart(zone,l,now,startSec,','    if(!mapMode) SkyChart(zone,l,now,startSec,')
edit('cursor,{ cursor=it },span)', '''cursor,{ cursor=it;if(it!=null) picked=Instant.ofEpochSecond(it) },span,sunState,moonState)
    else Surface(color=SkyPanel,shape=RoundedCornerShape(16.dp),border=BorderStroke(1.dp,SkyGrid)) {
        val t=instant()
        Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min=28.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(uiText(R.string.sky_map_title),Modifier.weight(1f),color=SkyText,fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(t.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm")),color=SkyBlue,fontSize=14.sp)
            }
            SkyWorld(l,t,Modifier.fillMaxWidth().height(234.dp).pointerInput(zone) {
                detectHorizontalDragGestures { _,dx ->
                    val next=instant().plusSeconds((-dx*86400.0/size.width).roundToLong())
                    val day=next.atZone(zone).toLocalDate()
                    if(day in SkyMin..SkyMax) { if(day!=date) choose(day);picked=next }
                }
            }) { m-> SkyMapSun(m) }
        }
    }''')
key='        Box(Modifier.height(48.dp).clip(pill)'
edit(key,'''        val label=uiText(if(mapMode) R.string.sky_mode_chart else R.string.sky_mode_map)
        Box(Modifier.size(48.dp).clip(pill).background(SkyPanel).border(1.dp,SkyGrid,pill).clickable(role=Role.Button,onClickLabel=label) {
            if(!mapMode) { val d=instant().atZone(zone).toLocalDate();if(d!=date) choose(d) }
            mapMode=!mapMode
        },contentAlignment=Alignment.Center) { Icon(if(mapMode) PerunIcons.Chart else PerunIcons.Map,label,Modifier.size(22.dp),tint=SkyBlue) }
'''+key)
art=ui/'OverviewArt.kt'
math=ui/'SunMoonMath.kt'
files={ui/'SunMoonScreen.kt':s,math:transform(math.read_text()),ui/'SunMoonMap.kt':Path('tools/p81/SunMoonMap.kt.in').read_text(),art:art.read_text()+'''
@androidx.compose.runtime.Composable internal fun SkyMapSun(m:androidx.compose.ui.Modifier) {
    androidx.compose.foundation.Canvas(m) {
        val k=size.minDimension/100f
        drawContext.canvas.save()
        try { drawContext.canvas.scale(k,k);sunShape(0f,1f) } finally { drawContext.canvas.restore() }
    }
}
'''}
for folder,title,show,chart in [('values','Mapa dňa a noci','Zobraziť mapu dňa a noci','Zobraziť graf výšky na oblohe'),('values-en','Day and night map','Show day and night map','Show altitude chart')]:
    files[base/'res'/folder/'sky_world.xml']=f'''<resources>
    <string name="sky_map_title" formatted="false">"{title}"</string>
    <string name="sky_mode_map" formatted="false">"{show}"</string>
    <string name="sky_mode_chart" formatted="false">"{chart}"</string>
</resources>
'''
out=base/'assets/sky/ne_110m_land.bin'
out.parent.mkdir(exist_ok=True,parents=True)
out.write_bytes(land)
for p,text in files.items():
    p.write_text(text,encoding='utf-8')
    print(p)
