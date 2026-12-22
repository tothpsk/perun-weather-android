from pathlib import Path
u=Path('app/src/main/java/sk/perun/weather/ui')
r=Path('app/src/main/res')
def sub(p,a,b):
    s=p.read_bytes().decode('utf8')
    assert s.count(a)==1,(p.name,a)
    p.write_bytes(s.replace(a,b).encode('utf8'))
sub(r/'values/ui_strings.xml','<string name="data_age_note">','<string name="wg_age">"pred %1$s"</string>\n    <string name="data_age_note">')
sub(r/'values-en/ui_strings.xml','<string name="data_age_note">','<string name="wg_age">"%1$s ago"</string>\n    <string name="data_age_note">')
n=u/'NetCache.kt'
sub(n,'    fun write(url:String,data:ByteArray) {','    /** When the stored response of [url] was written (epoch seconds); null when there is none. */\n    fun writtenAt(url:String):Long? = file(url)?.takeIf { it.isFile }?.lastModified()?.div(1000)\n    fun write(url:String,data:ByteArray) {')
sub(n,'cached for the fresh period only, like alerts, so an old list is not shown as current. */','shown stale for [StaleEvents] when the network fails. */')
d=u/'DayWidget.kt'
sub(d,'    suspend fun download(c:Context,id:Int,l:Location) {','    suspend fun download(c:Context,id:Int,l:Location) {\n        var dataAt=0L')
sub(d,'            fun request(extra:String):JSONObject = JSONObject(String(fetchBytes("https://api.open-meteo.com/v1/forecast?$q$extra"),Charsets.UTF_8))','''            var mainUrl:String?=null
            fun request(extra:String):JSONObject {
                val url="https://api.open-meteo.com/v1/forecast?$q$extra"
                if(mainUrl==null) mainUrl=url
                return JSONObject(String(fetchBytes(url),Charsets.UTF_8))
            }''')
sub(d,'            file(c,id).writeText(text)','''            file(c,id).writeText(text)
            dataAt=mainUrl?.let { NetCache.writtenAt(it) } ?: (System.currentTimeMillis()/1000)''')
sub(d,'putLong("at_$id",System.currentTimeMillis()/1000)','putLong("at_$id",dataAt)')
sub(d,'    fun stale(c:Context,id:Int,l:Location):Boolean {','''    fun ageSeconds(c:Context,id:Int):Long = System.currentTimeMillis()/1000-prefs(c).getLong("at_$id",0L)
    fun stale(c:Context,id:Int,l:Location):Boolean {''')
sub(d,'        if(prefs(c).getString("key_$id","")!=stamp(c,l)) return null','''        if(prefs(c).getString("key_$id","")!=stamp(c,l)) return null
        if(ageSeconds(c,id)>NetCache.StaleOpenMeteo) return null''')
sub(d,'        v.setTextViewText(R.id.wg_day_name,dayLabel(date,today))','''        val age=ageSeconds(c,id)
        v.setTextViewText(R.id.wg_day_name,dayLabel(date,today)+if(age>=3*3600) " · "+uiText(R.string.wg_age,"${age/3600} h") else "")''')
sub(Path('CHANGELOG.md'),'- Now: when the data shown are older than 2 hours','''- Day by hours widget: it shows how old its data are (from 3 hours), tries again every 15 minutes while the data are old, and hides data older than 48 hours.
- Now: when the data shown are older than 2 hours''')
