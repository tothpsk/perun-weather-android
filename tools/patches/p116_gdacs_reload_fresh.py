import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit('app/src/main/java/sk/perun/weather/ui/Gdacs.kt',[
    ('/** The detail of an opened event from the network: a flood or a volcano is complete once stored, so it is dropped first. A failed load keeps what the memory had. */','/** The detail of an opened event from the network, unless it was stored less than 10 minutes ago. A flood or a volcano is complete once stored, so it is dropped first; a failed load keeps what the memory had. */'),
    ('        if (e.type==GdacsType.Cyclone) return load(e,true)\n        val key=e.id+":"+e.episode\n        val old=memory.remove(key)\n','        val key=e.id+":"+e.episode\n        if (NetCache.read(diskKey(key),600L)?.isNotEmpty()==true) cached(e)?.let { return it }\n        if (e.type==GdacsType.Cyclone) return load(e,true)\n        val old=memory.remove(key)\n'),
])
p.write_text(s,encoding='utf-8')
print('patched Gdacs.kt')
