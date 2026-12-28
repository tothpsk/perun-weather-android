import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/OverviewNowcast.kt')
s=p.read_text(encoding='utf-8')
pairs=[
(r'''Modifier.fillMaxWidth().height(192.dp),shape=''',r'''Modifier.fillMaxWidth(),shape='''),
(r'''        Column(Modifier.fillMaxSize()) {''',r'''        Column(Modifier.fillMaxWidth()) {'''),
(r'''            Row(
                Modifier.weight(1f).fillMaxWidth().padding(start=12.dp,end=12.dp,bottom=10.dp),
                verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f).align(Alignment.CenterVertically),verticalArrangement=Arrangement.spacedBy(4.dp)) {''',
r'''            // The text is always as tall as its four rows (an invisible template), fewer rows are centred on it; the radar is that tall.
            var textHeight by remember { mutableStateOf(0.dp) }
            val density=androidx.compose.ui.platform.LocalDensity.current
            Row(
                Modifier.fillMaxWidth().padding(start=12.dp,end=12.dp,bottom=10.dp),
                verticalAlignment=Alignment.Top,horizontalArrangement=Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f).then(androidx.compose.ui.layout.onSizeChanged.let { Modifier }).onSizeChangedDp(density) { textHeight=it },contentAlignment=Alignment.CenterStart) {
                Column(Modifier.then(androidx.compose.ui.draw.AlphaZero).semantics(mergeDescendants=false) {},verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text("00",fontSize=24.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) { Spacer(Modifier.size(18.dp));Text("00",fontSize=15.sp,maxLines=1) }
                    Text("00",Modifier.padding(horizontal=8.dp,vertical=2.dp),fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) { Spacer(Modifier.size(18.dp));Text("00",fontSize=14.sp,maxLines=1) }
                }
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {'''),
(r'''                }
                // The radar below the title fills the rest of the height: 12 dp from the right and 10 dp from the bottom, as the bars of the nowcast.
                if(main!=null || !s.strikes.isNullOrEmpty()) BoxWithConstraints(Modifier.fillMaxHeight()) { NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),maxHeight) }''',
r'''                }
                }
                // The radar as tall as the text: 12 dp from the right and 10 dp from the bottom, as the bars of the nowcast.
                if((main!=null || !s.strikes.isNullOrEmpty()) && textHeight>0.dp) NcRadar(s.cells.orEmpty(),s.strikes.orEmpty(),textHeight)'''),
]
for old,new in pairs:
    n=s.count(old)
    assert n==1,(n,old[:60])
    s=s.replace(old,new)
s=s.replace(r'''.then(androidx.compose.ui.layout.onSizeChanged.let { Modifier }).onSizeChangedDp(density) { textHeight=it }''',r'''.onSizeChanged { textHeight=with(density) { it.height.toDp() } }''')
s=s.replace(r'''Modifier.then(androidx.compose.ui.draw.AlphaZero).semantics(mergeDescendants=false) {}''',r'''Modifier.alpha(0f).clearAndSetSemantics {}''')
for imp in ['import androidx.compose.ui.draw.alpha','import androidx.compose.ui.layout.onSizeChanged','import androidx.compose.ui.semantics.clearAndSetSemantics']:
    if imp not in s:
        s=s.replace('import androidx.compose.ui.Modifier\n','import androidx.compose.ui.Modifier\n'+imp+'\n',1)
p.write_text(s,encoding='utf-8')
print('p126 applied')
