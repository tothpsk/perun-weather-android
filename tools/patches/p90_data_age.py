from pathlib import Path
u=Path('app/src/main/java/sk/perun/weather/ui')
r=Path('app/src/main/res')
def sub(p,a,b):
    s=p.read_bytes().decode('utf8')
    assert s.count(a)==1,(p.name,a)
    p.write_bytes(s.replace(a,b).encode('utf8'))
sub(r/'values/ui_strings.xml','<string name="long_fallback_note">"Doplnené z Best match: %1$s"</string>','<string name="long_fallback_note">"Doplnené z Best match: %1$s"</string>\n    <string name="data_age_note">"Zobrazené údaje sú staré %1$s. Potiahni nadol pre obnovenie."</string>')
sub(r/'values-en/ui_strings.xml','<string name="long_fallback_note">"Filled in from Best match: %1$s"</string>','<string name="long_fallback_note">"Filled in from Best match: %1$s"</string>\n    <string name="data_age_note">"The data shown are %1$s old. Pull down to refresh."</string>')
o=u/'Overview.kt'
sub(o,'private fun finite0(v:Double)=if(v.isFinite()) v else 0.0','''private fun finite0(v:Double)=if(v.isFinite()) v else 0.0
// The age of the data shown: hours up to two days, then days.
private fun ageText(d:java.time.Duration):String = if(d.toHours()<48) "${d.toHours()} h" else "${d.toDays()} d"''')
sub(o,'                val marineCells=rememberMarineCells(marine,units) { help=it }','''                data?.let { w ->
                    val age=java.time.Duration.between(w.time.atZone(w.zone).toInstant(),Instant.now())
                    if(age>=java.time.Duration.ofHours(2)) Text(uiText(R.string.data_age_note,ageText(age)),color=Color(0xFFFFB74D))
                }
                val marineCells=rememberMarineCells(marine,units) { help=it }''')
sub(Path('CHANGELOG.md'),'- Now: the screen shows the last loaded data at once','''- Now: when the data shown are older than 2 hours (the network is down and the last load is used), a note says how old they are.
- Now: the screen shows the last loaded data at once''')
