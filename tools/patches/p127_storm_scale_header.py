import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/OverviewNowcast.kt')
s=p.read_text(encoding='utf-8')
def rep(old,new):
    global s
    n=s.count(old)
    assert n==1,(n,old[:70])
    s=s.replace(old,new)
rep(r'''    val maxD=max(main?.dist ?: 0.0,shown.maxOfOrNull { it.dist } ?: 0.0)
    val range=listOf(25.0,50.0,100.0).firstOrNull { maxD*1.2<=it } ?: 100.0
''',r'''    val range=ncRange(cells,strikes)
''')
rep(r'''@Composable private fun NcRadarCanvas(''',r'''/** The range of the outer ring of the radar: 25, 50 or 100 km, with room around the farthest shown cell or strike. */
internal fun ncRange(cells:List<NcCell>,strikes:List<NcStrike>):Double {
    val maxD=max(cells.firstOrNull()?.dist ?: 0.0,strikes.take(80).maxOfOrNull { it.dist } ?: 0.0)
    return listOf(25.0,50.0,100.0).firstOrNull { maxD*1.2<=it } ?: 100.0
}

@Composable private fun NcRadarCanvas(''')
a=s.index(r'''        val scale=measurer.measure(''')
b=s.index(r'''drawText(half,''',a)
b=s.index('\n',b)+1
s=s[:a]+s[b:]
i=s.index('internal fun StormTile(')
head=s[:i]; tail=s[i:]
old_row=r'''            Row(Modifier.padding(start=2.dp),verticalAlignment=Alignment.CenterVertically) {'''
assert tail.count(old_row)==1
tail=tail.replace(old_row,r'''            val radarShown=s.cells?.firstOrNull()!=null || !s.strikes.isNullOrEmpty()
            Row(Modifier.fillMaxWidth().padding(start=2.dp),verticalAlignment=Alignment.CenterVertically) {''')
old_title=r'''                TileTitle(uiText(R.string.ui_burky_v_okoli_60c0371d))
            }'''
assert tail.count(old_title)==1
tail=tail.replace(old_title,r'''                TileTitle(uiText(R.string.ui_burky_v_okoli_60c0371d))
                Spacer(Modifier.weight(1f))
                // The scale of the radar's outer ring, above its right edge: inside the radar it took room.
                if(radarShown) Text(uiText(R.string.ui_value_km_d66a9de4,ncRange(s.cells.orEmpty(),s.strikes.orEmpty()).toInt()),Modifier.padding(end=12.dp),color=ForecastMuted,fontSize=12.sp,maxLines=1)
            }''')
s=head+tail
p.write_text(s,encoding='utf-8')
print('p127 applied')
