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
edit("app/src/main/java/sk/perun/weather/ui/PerunGlyphs.kt","internal const val DisasterGlyphD=\"M 3.5,10 L 6.5,10 L 14,5.5 L 14,18.5 L 6.5,14 L 3.5,14 Z M 6.8,14.2 L 8.3,19 L 10.6,19 L 9.6,15.4 M 16.6,9.2 A 3.6,3.6 0 0,1 16.6,14.8 M 18.9,6.9 A 6.8,6.8 0 0,1 18.9,17.1\"","internal const val DisasterGlyphD=\"M 4,9.5 L 9,9.5 L 20,4.5 L 20,19.5 L 9,14.5 L 4,14.5 Z M 9.2,14.8 L 11,20.5 L 13.8,20.5 L 12.5,16.2\"")
edit("app/src/test/java/sk/perun/weather/ui/GdacsMapTest.kt","        // The pill of the type: a megaphone to the right, its body, its handle and two arcs of sound, outlines only.\n        assertEquals(4,DisasterGlyphD.split(\"M \").size-1)","        // The pill of the type: an enlarged megaphone to the right, its body and its handle without sound arcs, outlines only.\n        assertEquals(2,DisasterGlyphD.split(\"M \").size-1)")
edit("app/src/main/assets/map/events_map.html","$('bHome').addEventListener('click',()=>{touched=false;home(true)});","$('bHome').addEventListener('click',()=>{touched=false;home(true);call('home')});")
edit("app/src/main/java/sk/perun/weather/ui/EventsMap.kt","private class EventsBridge(private val view: ()->WebView?,private val onReady: ()->Unit,private val onTap: (String)->Unit,private val onOpen: (String)->Unit,\n    private val onRefresh: ()->Unit) {","private class EventsBridge(private val view: ()->WebView?,private val onReady: ()->Unit,private val onTap: (String)->Unit,private val onOpen: (String)->Unit,\n    private val onRefresh: ()->Unit,private val onHome: ()->Unit = {}) {")
edit("app/src/main/java/sk/perun/weather/ui/EventsMap.kt","    @JavascriptInterface fun open(id: String) { view()?.post { onOpen(id) } }\n}","    @JavascriptInterface fun open(id: String) { view()?.post { onOpen(id) } }\n    @JavascriptInterface fun home() { view()?.post { onHome() } }\n}")
edit("app/src/main/java/sk/perun/weather/ui/EventsMap.kt","@Composable internal fun EventsMap(location: Location,model: MapModel,focus: MapFocus,popup: String?,onTap: (String)->Unit,onOpen: (String)->Unit,heightDp: Int,\n    loading: Boolean=false,onRefresh: ()->Unit={},modifier: Modifier=Modifier) {","@Composable internal fun EventsMap(location: Location,model: MapModel,focus: MapFocus,popup: String?,onTap: (String)->Unit,onOpen: (String)->Unit,heightDp: Int,\n    loading: Boolean=false,onRefresh: ()->Unit={},onHome: ()->Unit={},modifier: Modifier=Modifier) {")
edit("app/src/main/java/sk/perun/weather/ui/EventsMap.kt","val tap by rememberUpdatedState(onTap); val openDetail by rememberUpdatedState(onOpen); val refresh by rememberUpdatedState(onRefresh)","val tap by rememberUpdatedState(onTap); val openDetail by rememberUpdatedState(onOpen); val refresh by rememberUpdatedState(onRefresh); val goHome by rememberUpdatedState(onHome)")
edit("app/src/main/java/sk/perun/weather/ui/EventsMap.kt","addJavascriptInterface(EventsBridge({ views[0] },{ ready=true },{ tap(it) },{ openDetail(it) },{ refresh() }),\"PerunEvents\")","addJavascriptInterface(EventsBridge({ views[0] },{ ready=true },{ tap(it) },{ openDetail(it) },{ refresh() },{ goHome() }),\"PerunEvents\")")
edit("app/src/main/java/sk/perun/weather/ui/AlertEvents.kt","heightDp=MapHeightDp,loading=loading,onRefresh=onRefresh,modifier=Modifier.fillMaxWidth()","heightDp=MapHeightDp,loading=loading,onRefresh=onRefresh,onHome={ selected=null; outside=null; focus=MapFocus(null,null,focus.tick+1) },modifier=Modifier.fillMaxWidth()")
edit("app/src/main/java/sk/perun/weather/ui/AlertEvents.kt","TypePill(glyph,count,typeDescription(uiText(type.label()),count),type in types,type in EnabledTypes,Modifier.weight(1f).fillMaxHeight()) { onTypes(toggleType(types,type)) }","TypePill(glyph,count,typeDescription(uiText(type.label()),count),type in types,type in EnabledTypes,Modifier.weight(1f).fillMaxHeight()) { val next=toggleType(types,type); if (type !in next) { selected?.let { id -> itemFor(id)?.let { if (it.itemType==type) { selected=null; outside=null; focus=MapFocus(null,null,focus.tick+1) } } } }; onTypes(next) }")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for x in errors: print(' -',x)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
