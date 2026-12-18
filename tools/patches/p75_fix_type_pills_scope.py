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
edit("app/src/main/java/sk/perun/weather/ui/AlertEvents.kt","TypePill(glyph,count,typeDescription(uiText(type.label()),count),type in types,type in EnabledTypes,Modifier.weight(1f).fillMaxHeight()) { val next=toggleType(types,type); if (type !in next) { selected?.let { id -> itemFor(id)?.let { if (it.itemType==type) { selected=null; outside=null; focus=MapFocus(null,null,focus.tick+1) } } } }; onTypes(next) }","TypePill(glyph,count,typeDescription(uiText(type.label()),count),type in types,type in EnabledTypes,Modifier.weight(1f).fillMaxHeight()) { onTypes(toggleType(types,type)) }")
edit("app/src/main/java/sk/perun/weather/ui/AlertEvents.kt","TypePills(types,quakes?.events?.size,storms?.storms?.size,fires?.fires?.size,disasters?.nearby?.size,onTypes)","TypePills(types,quakes?.events?.size,storms?.storms?.size,fires?.fires?.size,disasters?.nearby?.size) { next -> if (selected!=null) { val itm=itemFor(selected!!); if (itm!=null && itm.itemType !in next) { selected=null; outside=null; focus=MapFocus(null,null,focus.tick+1) } }; onTypes(next) }")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for x in errors: print(' -',x)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
