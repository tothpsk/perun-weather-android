import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit('app/src/main/java/sk/perun/weather/ui/AlertEvents.kt',[
    ('val mapView=remember { BringIntoViewRequester() }; val coroutines=rememberCoroutineScope()','val mapView=remember { BringIntoViewRequester() }; val coroutines=rememberCoroutineScope()\n    val detailViews=remember { HashMap<String,BringIntoViewRequester>() }'),
    ('val shown=Modifier.onGloballyPositioned {','val shown=Modifier.bringIntoViewRequester(detailViews.getOrPut(item.id) { BringIntoViewRequester() }).onGloballyPositioned {'),
    ('                    open(item,null)\n                    if (items.none','                    open(item,null)\n                    coroutines.launch { androidx.compose.runtime.withFrameNanos {}; androidx.compose.runtime.withFrameNanos {}; detailViews[item.id]?.bringIntoView() }\n                    if (items.none'),
])
p.write_text(s,encoding='utf-8')
print('patched AlertEvents.kt')
