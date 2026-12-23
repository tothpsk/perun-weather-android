import pathlib
B='app/src/main/java/sk/perun/weather/ui/'
def rep(name,pairs):
    p=pathlib.Path(B+name)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(name,n,old[:80])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
    print('patched',name)
rep('LastKnown.kt',[
    ('fun put(key:String,value:Any) { values[key]=value }',
     'private val times=ConcurrentHashMap<String,Long>()\n    fun put(key:String,value:Any) { values[key]=value;times[key]=System.currentTimeMillis() }\n    /** Milliseconds since the value was stored, null when there is none. */\n    fun ageMillis(key:String):Long? = times[key]?.let { System.currentTimeMillis()-it }'),
])
NOTE=(
    'LastKnown.ageMillis(fireKey)?.takeIf { fireShown && it>=12*3600_000L }?.let { Text(uiText(R.string.tile_fire_danger)+": "+uiText(R.string.data_age_note,ageText(java.time.Duration.ofMillis(it))),color=Color(0xFFFFB74D)) }\n'
    '                LastKnown.ageMillis("kp")?.takeIf { auroraShown && it>=2*3600_000L }?.let { Text(uiText(R.string.tile_aurora)+": "+uiText(R.string.data_age_note,ageText(java.time.Duration.ofMillis(it))),color=Color(0xFFFFB74D)) }\n'
    '                '
)
anchor='val marineCells=rememberMarineCells(marine,units) { help=it }'
rep('Overview.kt',[(anchor,NOTE+anchor)])
