import pathlib
B='app/src/main/java/sk/perun/weather/ui/'
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit(B+'Gdacs.kt',[
    ('    fun complete(e: GdacsEvent,d: GdacsDetail): Boolean = e.type!=GdacsType.Cyclone || (d.track.isNotEmpty() && d.points.isNotEmpty())',
     '    fun complete(e: GdacsEvent,d: GdacsDetail): Boolean = e.type!=GdacsType.Cyclone || (d.track.isNotEmpty() && d.points.isNotEmpty())\n    /** The detail of an opened event from the network: a flood or a volcano is complete once stored, so it is dropped first. A failed load keeps what the memory had. */\n    fun reload(e: GdacsEvent): GdacsDetail? {\n        if (e.type==GdacsType.Cyclone) return load(e,true)\n        val key=e.id+":"+e.episode\n        val old=memory.remove(key)\n        NetCache.write(diskKey(key),ByteArray(0))\n        return load(e,true) ?: old?.also { memory[key]=it }\n    }'),
    ('    val shown=androidx.compose.runtime.mutableStateMapOf<String,List<List<Pair<Double,Double>>>>()',
     '    val shown=androidx.compose.runtime.mutableStateMapOf<String,List<List<Pair<Double,Double>>>>()\n    /** The details loaded afresh when an event was opened. */\n    val details=androidx.compose.runtime.mutableStateMapOf<String,GdacsDetail>()'),
])
p.write_text(s,encoding='utf-8')
print('patched Gdacs.kt')
p,s=edit(B+'AlertEvents.kt',[
    ('        if (e.id !in GdacsAreas.shown) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsAreas.load(e) }?.let { GdacsAreas.shown[e.id]=it }\n    }',
     '        if (e.id !in GdacsAreas.shown) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsAreas.load(e) }?.let { GdacsAreas.shown[e.id]=it }\n    }\n    androidx.compose.runtime.LaunchedEffect(e.id) {\n        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GdacsDetails.reload(e) }?.let { GdacsAreas.details[e.id]=it }\n    }\n    val live=GdacsAreas.details[e.id] ?: detail'),
    ('gdacsPill(e,detail,list=false),gdacsDetailNote(e),','gdacsPill(e,live,list=false),gdacsDetailNote(e).takeUnless { e.type==GdacsType.Flood && !GdacsAreas.shown[e.id].isNullOrEmpty() },'),
    ('},place=place,detail=detail),e.url?.let','},place=place,detail=live),e.url?.let'),
])
p.write_text(s,encoding='utf-8')
print('patched AlertEvents.kt')
