import re,sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new):
    s=load(path); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:100])); return
    files[path]=s.replace(old,new)
def tail(path,start,new):
    s=load(path)
    if s.count(start)!=1: errors.append('%s: start not found once'%path); return
    files[path]=s[:s.find(start)]+new
def string(path,name,value):
    s=load(path);pat=r'(<string name="%s">)[^<]*(</string>)'%name
    if len(re.findall(pat,s))!=1: errors.append('%s: %s not found'%(path,name)); return
    files[path]=re.sub(pat,lambda m:m.group(1)+value+m.group(2),s)
def append(path,text):
    files[path]=load(path)+text
def before_last(path,marker,text):
    s=load(path);i=s.rfind(marker)
    if i<0: errors.append('%s: %s not found'%(path,marker)); return
    files[path]=s[:i]+text+s[i:]
def append(path,text):
    files[path]=load(path)+text
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","FV.Temp,FV.Feels,FV.Dew->u.temperature.symbol","FV.Aurora->\"Kp\";FV.Temp,FV.Feels,FV.Dew->u.temperature.symbol")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","ForecastMeteogram(day,bundle.zone,u,rowHeight.value,next,bundle.latitude,bundle.longitude)","ForecastMeteogram(day,bundle.zone,u,rowHeight.value,next,bundle.latitude,bundle.longitude)\n                AuroraMeteogramMarks(day,bundle,rowHeight.value)")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","// As the precipitation tile of the Now screen:","// The hours with a chance under the Kp row of the meteogram, as the precipitation marks under its row: a thin band in the\n// aurora colours through those hours and the small aurora at the start of each window. Nothing when there is no chance.\n@Composable private fun AuroraMeteogramMarks(day:ForecastDay,bundle:ForecastBundle,rowDp:Float) {\n    val info=auroraDayInfo(day,bundle)\n    if(info.chanceAt.isEmpty()) return\n    val rows=ForecastPlotRows.size\n    val bottom=(68+rows*rowDp).dp\n    BoxWithConstraints(Modifier.fillMaxWidth().height((98+rows*rowDp).dp)) {\n        val left=36.dp;val width=(maxWidth-48.dp).coerceAtLeast(1.dp);val span=(day.end-day.start).toFloat().coerceAtLeast(1f)\n        fun x(t:Long)=left+width*((t-day.start)/span).coerceIn(0f,1f)\n        val hours=info.chanceAt.sorted()\n        Canvas(Modifier.fillMaxSize()) {\n            hours.forEach { t ->\n                val a=x(t).toPx();val b=x(t+3600).toPx()\n                drawRect(Brush.horizontalGradient(AuroraGlow.reversed()),Offset(a,(bottom-5.dp).toPx()),Size((b-a).coerceAtLeast(1f),3.dp.toPx()))\n            }\n        }\n        hours.filter { it-3600 !in info.chanceAt }.forEach { t ->\n            Box(Modifier.offset(x=x(t),y=bottom-19.dp).size(12.dp)) { AuroraGlyph(Brush.verticalGradient(AuroraGlow),12.dp) }\n        }\n    }\n}\n// As the precipitation tile of the Now screen:")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
