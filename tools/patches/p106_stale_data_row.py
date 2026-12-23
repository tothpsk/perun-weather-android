import pathlib
B='app/src/main/java/sk/perun/weather/ui/'
R='app/src/main/res/'
p=pathlib.Path(B+'Overview.kt')
s=p.read_text(encoding='utf-8')
OLD=r'''data?.let { w ->
                    val age=java.time.Duration.between(w.time.atZone(w.zone).toInstant(),Instant.now())
                    if(age>=java.time.Duration.ofHours(2)) Text(uiText(R.string.data_age_note,ageText(age)),color=Color(0xFFFFB74D))
                }
                LastKnown.ageMillis(fireKey)?.takeIf { fireShown && it>=12*3600_000L }?.let { Text(uiText(R.string.tile_fire_danger)+": "+uiText(R.string.data_age_note,ageText(java.time.Duration.ofMillis(it))),color=Color(0xFFFFB74D)) }
                LastKnown.ageMillis("kp")?.takeIf { auroraShown && it>=2*3600_000L }?.let { Text(uiText(R.string.tile_aurora)+": "+uiText(R.string.data_age_note,ageText(java.time.Duration.ofMillis(it))),color=Color(0xFFFFB74D)) }
                val marineCells=rememberMarineCells(marine,units) { help=it }'''
NEW=r'''StaleDataRow(buildList {
                    data?.let { w -> java.time.Duration.between(w.time.atZone(w.zone).toInstant(),Instant.now()).takeIf { it>=java.time.Duration.ofHours(2) }?.let { add(StaleItem(R.string.stale_weather,it)) } }
                    if(fireShown) LastKnown.ageMillis(fireKey)?.takeIf { it>=12*3600_000L }?.let { add(StaleItem(R.string.tile_fire_danger,java.time.Duration.ofMillis(it))) }
                    if(auroraShown) LastKnown.ageMillis("kp")?.takeIf { it>=2*3600_000L }?.let { add(StaleItem(R.string.tile_aurora,java.time.Duration.ofMillis(it))) }
                })
                val marineCells=rememberMarineCells(marine,units) { help=it }'''
COMP=r'''
private class StaleItem(val label:Int,val age:java.time.Duration)

/** One calm row above the tiles when shown data is old; a tap names what is old, in the dialog style of the other info icons. */
@Composable
private fun StaleDataRow(items:List<StaleItem>) {
    if(items.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val amber=Color(0xFFFFB74D)
    val shape=RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(Color(0xFF2D2619)).border(1.dp,Color(0xFF6B5428),shape).clickable { open=true }.padding(horizontal=12.dp,vertical=9.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(18.dp)) {
            val sw=1.6.dp.toPx(); val r=size.minDimension/2-sw/2
            drawCircle(color=amber,radius=r,style=Stroke(sw))
            drawLine(amber,center,androidx.compose.ui.geometry.Offset(center.x,center.y-r*0.55f),sw,androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(amber,center,androidx.compose.ui.geometry.Offset(center.x+r*0.4f,center.y+r*0.25f),sw,androidx.compose.ui.graphics.StrokeCap.Round)
        }
        Text(uiText(R.string.stale_data_title)+" \u00B7 "+ageText(items.maxOf { it.age }),color=amber,fontSize=13.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
        Canvas(Modifier.size(16.dp)) {
            val sw=1.4.dp.toPx(); val r=size.minDimension/2-sw/2
            drawCircle(color=amber,radius=r,style=Stroke(sw))
            drawCircle(color=amber,radius=1.1.dp.toPx(),center=androidx.compose.ui.geometry.Offset(center.x,center.y-r*0.45f))
            drawLine(amber,androidx.compose.ui.geometry.Offset(center.x,center.y-r*0.08f),androidx.compose.ui.geometry.Offset(center.x,center.y+r*0.5f),sw,androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
    if(open) AlertDialog(onDismissRequest={ open=false },containerColor=TileBackground,titleContentColor=OverviewText,textContentColor=ForecastMuted,
        title={ Text(uiText(R.string.stale_data_title)) },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(uiText(R.string.stale_data_body))
                items.forEach { item ->
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(amber))
                        Text(uiText(item.label),color=OverviewText,modifier=Modifier.weight(1f))
                        Text(ageText(item.age),color=amber,fontWeight=FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton={ TextButton(onClick={ open=false }) { Text(uiText(R.string.events_close),color=amber) } })
}
'''
assert s.count(OLD)==1,s.count(OLD)
s=s.replace(OLD,NEW)
s=s.rstrip('\n')+'\n'+COMP
p.write_text(s,encoding='utf-8')
SK='<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <string name="stale_data_title">Neaktu\u00e1lne \u00fadaje</string>\n    <string name="stale_data_body">Niektor\u00e9 \u00fadaje sa nepodarilo obnovi\u0165, preto sa zobrazuj\u00fa posledn\u00e9 zn\u00e1me hodnoty. Potiahni nadol pre obnovenie.</string>\n    <string name="stale_weather">Po\u010dasie</string>\n</resources>\n'
EN='<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <string name="stale_data_title">Outdated data</string>\n    <string name="stale_data_body">Some data could not be refreshed, so the last known values are shown. Pull down to refresh.</string>\n    <string name="stale_weather">Weather</string>\n</resources>\n'
for d,body in (('values',SK),('values-en',EN)):
    pathlib.Path(R+d+'/strings_stale.xml').write_text(body,encoding='utf-8')
print('patched')
