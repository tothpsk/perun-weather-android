import sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,n=1):
    s=load(path)
    if new and new in s and old not in new: return
    k=s.count(old)
    if k!=n: errors.append('%s: expected %d, found %d: %s'%(path,n,k,old[:100])); return
    files[path]=s.replace(old,new)
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","                    SourceCheckRow(uiText(R.string.tile_aurora),auroraOn,uiText(R.string.aurora_source_info)) {aurora=if(auroraOn) \"off\" else \"on\"}\n                    SourceCheckRow(uiText(R.string.ui_morske_udaje_931b71bd),marineOn,uiText(R.string.marine_source_info)) {marine=if(marineOn) \"off\" else \"on\"}","                    SourceSwitchRow(uiText(R.string.tile_aurora),auroraOn,uiText(R.string.aurora_source_info)) {aurora=if(auroraOn) \"off\" else \"on\"}\n                    HorizontalDivider(color=EditorEdge.copy(alpha=.6f))\n                    SourceSwitchRow(uiText(R.string.ui_morske_udaje_931b71bd),marineOn,uiText(R.string.marine_source_info)) {marine=if(marineOn) \"off\" else \"on\"}")
edit("app/src/main/java/sk/perun/weather/ui/LocationSourceEditor.kt","@Composable private fun SourceChoiceRow(","// A switch as in Settings (for example Notifications): the label, the info and the switch at the end; the whole row toggles.\n@Composable private fun SourceSwitchRow(label:String,checked:Boolean,info:String?,onToggle:()->Unit) {\n    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clickable(role=Role.Switch,onClick=onToggle),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {\n        Text(label,Modifier.weight(1f),color=EditorText)\n        if(info!=null) SettingsInfo(info)\n        Switch(checked=checked,onCheckedChange=null)\n    }\n}\n@Composable private fun SourceChoiceRow(")
edit("app/src/main/java/sk/perun/weather/ui/MarineScreen.kt","Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {\n                SeaMetric.entries.forEach {m->","// The graph buttons on the left and Custom at the right edge, in line with Now below; the row scrolls when it does not fit.\n            BoxWithConstraints(Modifier.fillMaxWidth()) {val rowMin=maxWidth;Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min=rowMin),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {Row(Modifier.padding(end=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {\n                SeaMetric.entries.forEach {m->")
edit("app/src/main/java/sk/perun/weather/ui/MarineScreen.kt","\n                SeaCustomControls(custom) {graphs->store.edit().putString(\"customGraphsV1\",seaEncode(graphs)).apply();custom=graphs}\n            }","}\n                SeaCustomControls(custom) {graphs->store.edit().putString(\"customGraphsV1\",seaEncode(graphs)).apply();custom=graphs}\n            }}")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for x in errors: print(' -',x)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)

