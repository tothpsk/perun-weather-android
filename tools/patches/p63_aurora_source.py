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
edit("app/src/main/java/sk/perun/weather/ui/LocationSourcePreferences.kt","    val nowcastSource:String=\"libre\",\n)","    val nowcastSource:String=\"libre\",\n    // \"auto\": on where the aurora can be seen (needed Kp 6 or less), \"on\" and \"off\" are the choice of the user.\n    val aurora:String=\"auto\",\n)")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourcePreferences.kt","o.optString(\"nowcastSource\",\"libre\").takeIf {it in setOf(\"libre\",\"openmeteo\")} ?: \"libre\",","o.optString(\"nowcastSource\",\"libre\").takeIf {it in setOf(\"libre\",\"openmeteo\")} ?: \"libre\",\n                o.optString(\"aurora\",\"auto\").takeIf {it in setOf(\"auto\",\"on\",\"off\")} ?: \"auto\",")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourcePreferences.kt","require(value.nowcastSource in setOf(\"libre\",\"openmeteo\"))","require(value.nowcastSource in setOf(\"libre\",\"openmeteo\"))\n        require(value.aurora in setOf(\"auto\",\"on\",\"off\"))")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourcePreferences.kt",".put(\"nowcastSource\",value.nowcastSource).toString()",".put(\"nowcastSource\",value.nowcastSource).put(\"aurora\",value.aurora).toString()")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","private enum class SourceSection { Weather,Ensemble,Nowcast,Alerts }","private enum class SourceSection { Weather,Ensemble,Nowcast,Alerts,Aurora }")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","var nowcast by remember(key,saved) {mutableStateOf(saved.nowcastSource)}","var nowcast by remember(key,saved) {mutableStateOf(saved.nowcastSource)}\n    var aurora by remember(key,saved) {mutableStateOf(saved.aurora)}")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","val choices=LocationSourcePreferences(weather,ensemble,alerts,nowcast)","val choices=LocationSourcePreferences(weather,ensemble,alerts,nowcast,aurora)")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","fun nowcastLabel()=NowcastChoices.firstOrNull {it.id==nowcast}?.label ?: nowcast","fun nowcastLabel()=NowcastChoices.firstOrNull {it.id==nowcast}?.label ?: nowcast\n    val auroraOn=auroraEnabled(location,choices)")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","SourceSection.Alerts->uiText(R.string.ui_vystrahy_d88f15ec)","SourceSection.Alerts->uiText(R.string.ui_vystrahy_d88f15ec)\n        SourceSection.Aurora->uiText(R.string.tile_aurora)")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","SourceHubRow(uiText(R.string.ui_vystrahy_d88f15ec),alertsLabel(),false) {section=SourceSection.Alerts}","SourceHubRow(uiText(R.string.ui_vystrahy_d88f15ec),alertsLabel(),false) {section=SourceSection.Alerts}\n                    HorizontalDivider(color=EditorEdge.copy(alpha=.6f))\n                    SourceHubRow(uiText(R.string.tile_aurora),uiText(if(auroraOn) R.string.aurora_source_on else R.string.aurora_source_off),false) {section=SourceSection.Aurora}")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","SourceSection.Nowcast->NowcastChoices.forEach {c->SourceChoiceRow(c.label,nowcast==c.id,false) {nowcast=c.id}}","SourceSection.Nowcast->NowcastChoices.forEach {c->SourceChoiceRow(c.label,nowcast==c.id,false) {nowcast=c.id}}\n                SourceSection.Aurora->SourceCheckRow(uiText(R.string.tile_aurora),auroraOn,uiText(R.string.aurora_source_info)) {aurora=if(auroraOn) \"off\" else \"on\"}")
edit("app/src/main/java/sk/perun/weather/ui/Overview.kt","val auroraShown=OverviewTileId.Aurora in selected","val auroraShown=OverviewTileId.Aurora in selected && auroraEnabled(location,rememberLocationSourcePreferences(location))")
edit("app/src/main/java/sk/perun/weather/ui/Overview.kt","Tiles(w,extra,units,selected,marineCells,fireBand,auroraKp) { help=it }","Tiles(w,extra,units,if(auroraShown) selected else selected-OverviewTileId.Aurora,marineCells,fireBand,auroraKp) { help=it }")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","val prefs=rememberForecastPreferences();val u=prefs.units","val prefs=rememberForecastPreferences();val u=prefs.units\n    // The Aurora data, button and row only where the source is on for the place.\n    val locSources=rememberLocationSourcePreferences(location);val auroraOn=auroraEnabled(location,locSources)\n    val modes=if(auroraOn) ForecastModes else (ForecastModes-FV.Aurora)\n    ForecastAuroraRow=auroraOn")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","LaunchedEffect(mode) { LastForecastMode=mode }","LaunchedEffect(mode) { LastForecastMode=mode }\n    LaunchedEffect(auroraOn) { if(!auroraOn && mode==FV.Aurora) mode=FV.Temp }")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","LaunchedEffect(location,prefs.model,refresh) {","LaunchedEffect(location,prefs.model,refresh,auroraOn) {")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","data=forecastLoad(location,prefs.model)","data=forecastLoad(location,prefs.model,auroraOn)")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","private suspend fun forecastLoad(l:Location,model:String):ForecastBundle=withContext(Dispatchers.IO) {","private suspend fun forecastLoad(l:Location,model:String,aurora:Boolean=true):ForecastBundle=withContext(Dispatchers.IO) {")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","val kp=runCatching { loadKp() }.getOrNull()","val kp=if(aurora) runCatching { loadKp() }.getOrNull() else null")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","val outlook=runCatching { loadKpOutlook() }.getOrDefault(emptyMap())","val outlook=if(aurora) runCatching { loadKpOutlook() }.getOrDefault(emptyMap()) else emptyMap<LocalDate,Int>()")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","ForecastModes.forEach { v->","modes.forEach { v->")
edit("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt","mode=ForecastModes[(ForecastModes.indexOf(mode)+step).coerceIn(0,ForecastModes.lastIndex)]","mode=modes[(modes.indexOf(mode)+step).coerceIn(0,modes.lastIndex)]")
edit("app/src/main/res/values/strings_aurora.xml","</resources>","    <string name=\"aurora_source_on\">Zapnuté</string>\n    <string name=\"aurora_source_off\">Vypnuté</string>\n    <string name=\"aurora_source_info\">Zapnuté stiahne Kp z NOAA SWPC a ukáže dlaždicu Polárna žiara a graf Kp v Predpovedi. Predvolene je zapnuté tam, kde môže byť žiara viditeľná (potrebné Kp najviac 6).</string>\n</resources>")
edit("app/src/main/res/values-en/strings_aurora.xml","</resources>","    <string name=\"aurora_source_on\">On</string>\n    <string name=\"aurora_source_off\">Off</string>\n    <string name=\"aurora_source_info\">On downloads Kp from NOAA SWPC and shows the Aurora tile and the Kp chart in Forecast. It is on by default where the aurora can be seen (needed Kp 6 or less).</string>\n</resources>")
append("app/src/main/java/sk/perun/weather/ui/LocationSourcePreferences.kt","\ninternal fun auroraEnabled(location:Location,p:LocationSourcePreferences):Boolean=when(p.aurora) {\n    \"on\"->true\n    \"off\"->false\n    else->location.latitude.isFinite() && location.longitude.isFinite() && neededKp(location.latitude,location.longitude)<=6\n}\n")
s=load("app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt")
m=re.search(r'private val ForecastPlotRows\s*=\s*FV\.entries\.filter\s*\{[^}]*\}\s*\.map\s*\{[^}]*\}',s)
if not m: errors.append('ForecastScreen.kt: ForecastPlotRows not found')
else:
    block=m.group(0).replace('private val ForecastPlotRows','private val ForecastPlotRowsAll',1)
    add="\n// The Kp row only where the aurora is on for the place.\nprivate var ForecastAuroraRow=true\nprivate val ForecastPlotRows get()=if(ForecastAuroraRow) ForecastPlotRowsAll else ForecastPlotRowsAll.filter { it.v!=FV.Aurora }"
    files["app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt"]=s[:m.start()]+block+add+s[m.end():]
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
