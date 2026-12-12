import sys
UI='app/src/main/java/sk/perun/weather/ui/'
files={}; errors=[]
def edit(path,old,new):
    if path not in files:
        with open(path,encoding='utf-8') as fh: files[path]=fh.read()
    n=files[path].count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:80])); return
    files[path]=files[path].replace(old,new)
# 1. A flood in the list: its type in the pill, not the colour of its level.
edit(UI+'Gdacs.kt','    GdacsType.Flood ->uiText(if (list) gdacsLevelName(e.level) else gdacsTypeName(e.type))','    GdacsType.Flood ->uiText(gdacsTypeName(e.type))')
edit(UI+'Gdacs.kt','/** The pill. List: a cyclone its category, a volcano its VEI, otherwise the level. Detail: a cyclone its category, the others their type. */',
    '/** The pill. A cyclone its category; a volcano its VEI in the list, its type in the detail; a flood its type. */')
A=UI+'AlertEvents.kt'
# 2. The detail of every cyclone in the radius too, so its track is on the map without opening it.
edit(A,'disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano }','disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano || it.type==GdacsType.Cyclone }')
edit(A,'    // The detail of GDACS is slow: the volcanoes of the radius (their VEI is the pill) and the opened disaster, one after another.',
    '    // The detail of GDACS is slow: the opened disaster, then the volcanoes (their VEI is the pill) and cyclones (their track) of the radius, one after another.')
# 3. The type pills keep one height while some counts are still loading.
edit(A,'    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {\n        listOf(\n            Triple(NearbyType.Earthquake',
    '    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(8.dp)) {\n        listOf(\n            Triple(NearbyType.Earthquake')
edit(A,'type in EnabledTypes,Modifier.weight(1f)) {','type in EnabledTypes,Modifier.weight(1f).fillMaxHeight()) {')
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
