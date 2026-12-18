from pathlib import Path
root=Path('app/src/main')
p=root/'java/sk/perun/weather/ui/SunMoonScreen.kt'
s=p.read_text()
menu='    var menu by remember { mutableStateOf(false) }'+chr(10)
assert s.count(menu)==1
s=s.replace(menu,'')
a=s.index('                Box {'+chr(10)+'                    Text(labels[step]')
b=s.index('                Text(t.atZone(zone)',a)
assert 'DropdownMenu(' in s[a:b]
s=s[:a]+'''                val shape=RoundedCornerShape(50)
                Row(Modifier.padding(end=8.dp).height(28.dp).clip(shape).background(SkyPanel).border(1.dp,SkyGrid,shape),verticalAlignment=Alignment.CenterVertically) {
                    for(delta in listOf(-1,1)) {
                        if(delta==1) Box(contentAlignment=Alignment.Center) {
                            Text(labels.first(),Modifier.padding(horizontal=2.dp).alpha(0f).clearAndSetSemantics {},color=SkyText,fontSize=13.sp,fontWeight=FontWeight.SemiBold,softWrap=false)
                            Text(labels[step],color=SkyText,fontSize=13.sp,fontWeight=FontWeight.SemiBold,softWrap=false)
                        }
                        val desc=uiText(if(delta<0) R.string.sky_step_prev else R.string.sky_step_next)
                        Box(Modifier.size(28.dp).clickable(role=Role.Button) { step=(step+delta+labels.size)%labels.size },contentAlignment=Alignment.Center) {
                            Icon(PerunIcons.Back,contentDescription=desc,tint=SkyBlue,modifier=Modifier.size(17.dp).rotate(if(delta<0) 0f else 180f))
                        }
                    }
                }
'''+s[b:]
imp='import androidx.compose.ui.semantics.clearAndSetSemantics'
if imp not in s:s=s.replace('import sk.perun.weather.R',imp+chr(10)+'import sk.perun.weather.R',1)
files={p:s}
for folder,prev,nxt in [('values','Predchádzajúci časový krok','Nasledujúci časový krok'),('values-en','Previous time step','Next time step')]:
 q=root/'res'/folder/'sky_world.xml'
 xml=q.read_text()
 assert xml.count('</resources>')==1 and 'sky_step_prev' not in xml
 files[q]=xml.replace('</resources>',f'''    <string name="sky_step_prev" formatted="false">"{prev}"</string>
    <string name="sky_step_next" formatted="false">"{nxt}"</string>
</resources>''');files[p] if False else None
for q,text in files.items():q.write_text(text,encoding='utf-8')
