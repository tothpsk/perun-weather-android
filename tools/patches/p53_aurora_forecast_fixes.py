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
append("app/src/main/java/sk/perun/weather/ui/Aurora.kt","\n/** The Kp scale 0 to 9 of the tile, as high as the modifier: the white mark at the Kp the place needs, the dot at [kp]. */\n@Composable internal fun AuroraKpScale(kp:Int,needed:Int,chance:Boolean,modifier:Modifier,alpha:Float=1f) {\n    Canvas(modifier) {\n        val r=size.height/2f\n        val stops=(0..9).flatMap { i -> val c=(if(chance || i>=5) kpColor(i) else AuroraScaleOff).copy(alpha=alpha);listOf(i/10f to c,(i+1)/10f-0.0001f to c) }.toTypedArray()\n        drawRoundRect(brush=Brush.horizontalGradient(*stops),cornerRadius=CornerRadius(r,r))\n        val w=size.width-2*r\n        if(needed<=9) { val nx=r+w*needed/9f;drawLine(Color.White,Offset(nx,-1.dp.toPx()),Offset(nx,size.height+1.dp.toPx()),1.5.dp.toPx(),StrokeCap.Round) }\n        val x=r+w*kp/9f\n        drawCircle(Color.White.copy(alpha=alpha),r+1.dp.toPx(),Offset(x,r))\n        drawCircle((if(chance) kpColor(kp) else AuroraOff).copy(alpha=alpha),r-.5.dp.toPx(),Offset(x,r))\n    }\n}\n")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","@Composable private fun AuroraDayBar(day:ForecastDay,info:AuroraDayInfo) {\n    Canvas(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))) {\n        drawRect(FEdge)\n        val span=(day.end-day.start).toFloat().coerceAtLeast(1f)\n        if(info.outlook) { info.kp?.let { k -> drawRect(kpColor(k).copy(alpha=.5f),size=Size(size.width*(k/9f).coerceAtLeast(.06f),size.height)) };return@Canvas }\n        day.hours.forEach { h ->\n            val kp=h.v(\"aurora_kp\");if(!kp.isFinite()) return@forEach\n            val k=kpInt(kp);if(h.time !in info.chanceAt && k<5) return@forEach\n            val x0=(h.time-day.start)/span*size.width\n            drawRect(kpColor(k),Offset(x0,0f),Size(size.width*3600f/span+.5f,size.height))\n        }\n    }\n}","@Composable private fun AuroraDayBar(info:AuroraDayInfo) {\n    val k=info.kp\n    if(k==null) Canvas(Modifier.fillMaxWidth().height(8.dp)) { drawRoundRect(FEdge,cornerRadius=CornerRadius(size.height/2f,size.height/2f)) }\n    else AuroraKpScale(k,info.need,info.chance,Modifier.fillMaxWidth().height(8.dp),if(info.outlook) .5f else 1f)\n}\n// \"may be visible 21:00\u201324:00, 03:00\u201306:00\" on one line: as many windows of the day as fit, the rest as +N.\n@Composable private fun AuroraChanceLine(info:AuroraDayInfo,zone:ZoneId) {\n    val f=DateTimeFormatter.ofPattern(\"HH:mm\")\n    val windows=mutableListOf<Pair<Long,Long>>()\n    for(t in info.chanceAt.sorted()) { val l=windows.lastOrNull();if(l!=null && l.second==t) windows[windows.lastIndex]=l.first to t+3600 else windows+=t to t+3600 }\n    fun clock(t:Long,end:Boolean)=Instant.ofEpochSecond(t).atZone(zone).format(f).let { if(end && it==\"00:00\") \"24:00\" else it }\n    val parts=windows.map { (a,b) -> clock(a,false)+\"\u2013\"+clock(b,true) }\n    val lead=uiText(R.string.aurora_day_chance)\n    val tm=rememberTextMeasurer();val style=TextStyle(fontSize=12.sp)\n    BoxWithConstraints(Modifier.fillMaxWidth()) {\n        val max=constraints.maxWidth\n        val text=(parts.size downTo 1).asSequence()\n            .map { n -> lead+\" \"+parts.take(n).joinToString(\", \")+(if(n<parts.size) \" +\"+(parts.size-n) else \"\") }\n            .firstOrNull { tm.measure(it,style).size.width<=max } ?: (lead+(if(parts.isNotEmpty()) \" +\"+parts.size else \"\"))\n        ForecastLine(text,info.lineColor)\n    }\n}")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","scaleBar={ if(aurora!=null) AuroraDayBar(day,aurora) else","scaleBar={ if(aurora!=null) AuroraDayBar(aurora) else")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","FV.Aurora->ForecastLine(aurora?.line.orEmpty(),aurora?.lineColor ?: ForecastMuted)","FV.Aurora->if(aurora!=null && aurora.chance) AuroraChanceLine(aurora,bundle.zone) else ForecastLine(aurora?.line.orEmpty(),aurora?.lineColor ?: ForecastMuted)")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","\"aurora\"->FV.Aurora;else->FV.Temp","\"aurora\"->FV.Aurora;else->LastForecastMode")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","private val ForecastModes=","// The last chosen button, kept while the app runs: the screen is created anew for every location.\nprivate var LastForecastMode=FV.Temp\nprivate val ForecastModes=")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","LaunchedEffect(location,prefs.model,refresh) {","LaunchedEffect(mode) { LastForecastMode=mode }\n    LaunchedEffect(location,prefs.model,refresh) {")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","AttributionFooter(bundle?.filledNote)","AttributionFooter(bundle?.filledNote,noaa=mode==FV.Aurora)")
edit("app/src/main/java/sk/perun/weather/ui/PerunApp.kt","\"humidity\",\"visibility\")) nav.navigate(\"forecast?chart=$chart\")","\"humidity\",\"visibility\",\"aurora\")) nav.navigate(\"forecast?chart=$chart\")")
edit("app/src/main/java/sk/perun/weather/ui/AttributionFooter.kt","internal fun footerSources(openMeteo:Boolean,meteoAlarm:Boolean,effis:Boolean):List<FooterSource> = listOfNotNull(","internal fun footerSources(openMeteo:Boolean,meteoAlarm:Boolean,effis:Boolean,noaa:Boolean=false):List<FooterSource> = listOfNotNull(")
edit("app/src/main/java/sk/perun/weather/ui/AttributionFooter.kt","    FooterSource(\"EFFIS\",EffisLicence).takeIf { effis },\n","    FooterSource(\"EFFIS\",EffisLicence).takeIf { effis },\n    FooterSource(\"NOAA SWPC\",\"https://www.swpc.noaa.gov/\").takeIf { noaa },\n")
edit("app/src/main/java/sk/perun/weather/ui/AttributionFooter.kt","openMeteo:Boolean=true,effis:Boolean=false) {","openMeteo:Boolean=true,effis:Boolean=false,noaa:Boolean=false) {")
edit("app/src/main/java/sk/perun/weather/ui/AttributionFooter.kt","val sources=footerSources(openMeteo,meteoAlarm,effis)","val sources=footerSources(openMeteo,meteoAlarm,effis,noaa)")
edit("app/src/main/java/sk/perun/weather/ui/AttributionFooter.kt","            SourceEntry(uiText(R.string.sources_effis),","            SourceEntry(uiText(R.string.tile_aurora),\"NOAA Space Weather Prediction Center\",\"https://www.swpc.noaa.gov/\")\n            SourceEntry(uiText(R.string.sources_effis),")
edit("app/src/main/java/sk/perun/weather/ui/Overview.kt","effis=fireShown","effis=fireShown,noaa=auroraShown")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)

