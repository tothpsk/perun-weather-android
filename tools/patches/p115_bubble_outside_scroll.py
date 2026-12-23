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
    ('ItemDetail(item,resolver.place(item.placePoint()),quakes,storms,fires,disasters,onClose={ open(null,null) },onZoom={ zoomTo(item) },gdacsDetail=gdacsDetails[item.id])','Box(Modifier.bringIntoViewRequester(detailViews.getOrPut(item.id) { BringIntoViewRequester() })) {\n                ItemDetail(item,resolver.place(item.placePoint()),quakes,storms,fires,disasters,onClose={ open(null,null) },onZoom={ zoomTo(item) },gdacsDetail=gdacsDetails[item.id])\n            }'),
])
p.write_text(s,encoding='utf-8')
print('patched AlertEvents.kt')
