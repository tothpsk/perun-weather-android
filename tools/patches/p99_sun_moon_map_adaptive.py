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
FIT='BoxWithConstraints(Modifier.layout { m,c -> val mw=c.maxWidth;val mh=if(c.hasBoundedHeight) c.maxHeight else (mw/2f).roundToInt();val r=(mw.toFloat()/mh).coerceIn(1.8f,2f);var w=mw;var h=(w/r).roundToInt();if(h>mh) { h=mh;w=(h*r).roundToInt() };val p=m.measure(Constraints.fixed(w,h));layout(w,h) { p.place(0,0) } }.clipToBounds())'
rep('SunMoonMap.kt',[
 ('import androidx.compose.ui.unit.dp\n','import androidx.compose.ui.layout.layout\nimport androidx.compose.ui.unit.Constraints\nimport androidx.compose.ui.unit.dp\n'),
 ('BoxWithConstraints(Modifier.fillMaxSize().clipToBounds())',FIT),
])
rep('SunMoonScreen.kt',[
 ('Modifier.fillMaxWidth().heightIn(min=234.dp).pointerInput(zone) {','Modifier.fillMaxWidth().height(234.dp).pointerInput(zone) {'),
])
