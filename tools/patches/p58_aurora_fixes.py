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
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","FV.Aurora->\"Kp\";FV.Aurora->\"Kp\";","FV.Aurora->\"Kp\";")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","AuroraMeteogramMarks(day,bundle,rowHeight.value)\n                AuroraMeteogramMarks(day,bundle,rowHeight.value)","AuroraMeteogramMarks(day,bundle,rowHeight.value)")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","// The hours with a chance under the Kp row of the meteogram, as the precipitation marks under its row: the small aurora\n// in its colours under every such hour. Nothing under the hours without a chance.\n@Composable private fun AuroraMeteogramMarks(day:ForecastDay,bundle:ForecastBundle,rowDp:Float) {\n    val info=auroraDayInfo(day,bundle)\n    if(info.chanceAt.isEmpty()) return\n    val rows=ForecastPlotRows.size\n    val bottom=(68+rows*rowDp).dp\n    BoxWithConstraints(Modifier.fillMaxWidth().height((98+rows*rowDp).dp)) {\n        val left=36.dp;val width=(maxWidth-48.dp).coerceAtLeast(1.dp);val span=(day.end-day.start).toFloat().coerceAtLeast(1f)\n        val mark=(width/24).coerceIn(8.dp,12.dp)\n        fun x(t:Long)=left+width*((t+1800-day.start)/span).coerceIn(0f,1f)\n        info.chanceAt.sorted().forEach { t ->\n            Box(Modifier.offset(x=x(t)-mark/2,y=bottom-mark-2.dp).size(mark)) { AuroraGlyph(Brush.verticalGradient(AuroraGlow),mark) }\n        }\n    }\n}\n// The hours with a chance under the Kp row of the meteogram, as the precipitation marks under its row: the small aurora\n// in its colours under every such hour. Nothing under the hours without a chance.\n@Composable private fun AuroraMeteogramMarks(day:ForecastDay,bundle:ForecastBundle,rowDp:Float) {\n    val info=auroraDayInfo(day,bundle)\n    if(info.chanceAt.isEmpty()) return\n    val rows=ForecastPlotRows.size\n    val bottom=(68+rows*rowDp).dp\n    BoxWithConstraints(Modifier.fillMaxWidth().height((98+rows*rowDp).dp)) {\n        val left=36.dp;val width=(maxWidth-48.dp).coerceAtLeast(1.dp);val span=(day.end-day.start).toFloat().coerceAtLeast(1f)\n        val mark=(width/24).coerceIn(8.dp,12.dp)\n        fun x(t:Long)=left+width*((t+1800-day.start)/span).coerceIn(0f,1f)\n        info.chanceAt.sorted().forEach { t ->\n            Box(Modifier.offset(x=x(t)-mark/2,y=bottom-mark-2.dp).size(mark)) { AuroraGlyph(Brush.verticalGradient(AuroraGlow),mark) }\n        }\n    }\n}\n","// The hours with a chance under the Kp row of the meteogram, as the precipitation marks under its row: the small aurora\n// in its colours under every such hour. Nothing under the hours without a chance.\n@Composable private fun AuroraMeteogramMarks(day:ForecastDay,bundle:ForecastBundle,rowDp:Float) {\n    val info=auroraDayInfo(day,bundle)\n    if(info.chanceAt.isEmpty()) return\n    val rows=ForecastPlotRows.size\n    val bottom=(68+rows*rowDp).dp\n    BoxWithConstraints(Modifier.fillMaxWidth().height((98+rows*rowDp).dp)) {\n        val left=36.dp;val width=(maxWidth-48.dp).coerceAtLeast(1.dp);val span=(day.end-day.start).toFloat().coerceAtLeast(1f)\n        val mark=(width/24).coerceIn(8.dp,12.dp)\n        fun x(t:Long)=left+width*((t+1800-day.start)/span).coerceIn(0f,1f)\n        info.chanceAt.sorted().forEach { t ->\n            Box(Modifier.offset(x=x(t)-mark/2,y=bottom-mark-2.dp).size(mark)) { AuroraGlyph(Brush.verticalGradient(AuroraGlow),mark) }\n        }\n    }\n}\n// \"may be visible at 21:00\u201324:00, 03:00\u201306:00\": on one line as many windows of the day as fit, the rest as +N. Measured with\n// the style the line is drawn in (LocalTextStyle with 12 sp), so the +N comes before the line would run out.\n@Composable private fun AuroraChanceLineFit(info:AuroraDayInfo,zone:ZoneId) {\n    val f=DateTimeFormatter.ofPattern(\"HH:mm\")\n    val windows=mutableListOf<Pair<Long,Long>>()\n    for(t in info.chanceAt.sorted()) { val l=windows.lastOrNull(); if(l!=null && l.second==t) windows[windows.lastIndex]=l.first to t+3600 else windows+=t to t+3600 }\n    fun clock(t:Long,end:Boolean)=Instant.ofEpochSecond(t).atZone(zone).format(f).let { if(end && it==\"00:00\") \"24:00\" else it }\n    val parts=windows.map { (a,b) -> clock(a,false)+\"\u2013\"+clock(b,true) }\n    val lead=uiText(R.string.aurora_day_chance)\n    val tm=rememberTextMeasurer()\n    val style=LocalTextStyle.current.merge(TextStyle(fontSize=12.sp))\n    BoxWithConstraints(Modifier.fillMaxWidth()) {\n        val max=constraints.maxWidth\n        val text=(parts.size downTo 1).asSequence().map { n -> lead+\" \"+parts.take(n).joinToString(\", \")+(if(n<parts.size) \" +${parts.size-n}\" else \"\") }\n            .firstOrNull { tm.measure(it,style,maxLines=1,softWrap=false).size.width<=max } ?: (lead+if(parts.isNotEmpty()) \" +${parts.size}\" else \"\")\n        ForecastLine(text,info.lineColor)\n    }\n}\n")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","AuroraChanceLine(aurora,bundle.zone)","AuroraChanceLineFit(aurora,bundle.zone)")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","if(v==FV.Direction) return number(h)","if(v==FV.Aurora && lat.isFinite() && lon.isFinite()) {\n            // At the cursor an hour with a chance says so after its Kp.\n            val k=h.v(FV.Aurora.key)\n            val sun=runCatching { SunMoonMath.position(Instant.ofEpochSecond(h.time),lat,lon).sun }.getOrDefault(0.0)\n            if(k.isFinite() && auroraBlock(kpInt(k),neededKp(lat,lon),sun,h.v(FV.Cloud.key))==null) return value(v,k,u).trim()+\" \u00b7 \"+uiText(R.string.aurora_state_chance).lowercase(appLocale)\n        }\n        if(v==FV.Direction) return number(h)")
string("app/src/main/res/values/strings_aurora.xml","aurora_day_chance","môže byť viditeľná o")
string("app/src/main/res/values-en/strings_aurora.xml","aurora_day_chance","may be visible at")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
