import os,re,sys
UI='app/src/main/java/sk/perun/weather/ui/'
RES='app/src/main/res/'
TESTS='app/src/test/java/sk/perun/weather/ui/'
files={}
errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,count=1):
    s=load(path); n=s.count(old)
    if n!=count: errors.append('%s: expected %d, found %d: %s'%(path,count,n,old[:90].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)
def after(path,anchor,add,count=1):
    edit(path,anchor,anchor+add,count)

GLYPH_Volcano=r"""M 2.9,19.6 L 8.1,10.6 L 10.1,12.4 L 13.9,12.4 L 15.9,10.6 L 21.1,19.6 M 12,9.4 C 9.9,7.7 14.1,6.1 12,3.9"""
GLYPH_Flood=r"""M 6.5,12.3 L 12,6.6 L 17.5,12.3 M 2.9,16.2 C 4.54,15.1 5.81,15.1 7.45,16.2 C 9.09,17.3 10.36,17.3 12,16.2 C 13.64,15.1 14.91,15.1 16.55,16.2 C 18.19,17.3 19.46,17.3 21.1,16.2 M 2.9,20.1 C 4.54,19 5.81,19 7.45,20.1 C 9.09,21.2 10.36,21.2 12,20.1 C 13.64,19 14.91,19 16.55,20.1 C 18.19,21.2 19.46,21.2 21.1,20.1"""
GLYPH_Cyclone=r"""M 11.15,11.69 L 10.95,11.2 L 11.05,10.64 L 11.41,10.13 L 12,9.74 L 12.76,9.57 L 13.61,9.68 L 14.45,10.11 L 15.15,10.84 L 15.61,11.83 L 15.74,12.98 L 15.49,14.19 L 14.83,15.33 L 13.79,16.25 L 12.46,16.83 L 10.94,16.98 L 9.37,16.63 L 7.93,15.79 L 6.77,14.5 L 6.04,12.84 L 5.83,10.98 L 6.22,9.07 L 7.21,7.31 L 8.73,5.9 L 10.67,4.98 L 12.87,4.68 L 15.11,5.08 L 17.19,6.17 L 18.89,7.89 L 20.02,10.1 L 20.43,12.61 L 20.06,15.19 L 18.89,17.59 L 17.01,19.58 L 14.56,20.94"""
GLYPH_Disaster=r"""M 12,3.4 L 20.6,12 L 12,20.6 L 3.4,12 Z M 12,8.2 L 12,12.8 M 12,15.8 L 12,15.85"""

for name,d in (('Volcano',GLYPH_Volcano),('Flood',GLYPH_Flood),('Cyclone',GLYPH_Cyclone),('Disaster',GLYPH_Disaster)):
    p=UI+'PerunGlyphs.kt'; s=load(p)
    s2,n=re.subn(r'^internal const val '+name+r'GlyphD=".*"$','internal const val '+name+'GlyphD="'+d+'"',s,flags=re.M)
    if n!=1: errors.append('PerunGlyphs.kt: '+name+'GlyphD found '+str(n))
    else: files[p]=s2
edit(UI+'PerunGlyphs.kt','// GDACS disasters: a volcano, a flooded house, a tropical cyclone; the triangle is the pill of the type.','// GDACS disasters, one continuous line each: a volcano with a wisp of smoke, a roof above two waves, a spiral and the diamond of the pill.')

L=UI+'Lightning.kt'
edit(L,'internal enum class NearbyType { Earthquake, Lightning, Fire }','internal enum class NearbyType { Earthquake, Lightning, Fire, Disaster }')
edit(L,'internal val EnabledTypes=setOf(NearbyType.Earthquake,NearbyType.Lightning,NearbyType.Fire)','internal val EnabledTypes=setOf(NearbyType.Earthquake,NearbyType.Lightning,NearbyType.Fire,NearbyType.Disaster)')
after(L,'private const val FiresKey="showFires"','\nprivate const val DisastersKey="showDisasters"')
after(L,'        if (p.getBoolean(FiresKey,true)) add(NearbyType.Fire)\n','        if (p.getBoolean(DisastersKey,true)) add(NearbyType.Disaster)\n')
edit(L,'.putBoolean(FiresKey,NearbyType.Fire in t).apply()','.putBoolean(FiresKey,NearbyType.Fire in t).putBoolean(DisastersKey,NearbyType.Disaster in t).apply()')
after(L,'    data class Fire(val fire: sk.perun.weather.ui.Fire) : NearbyItem() { override val id get()=fire.id; override val time get()=fire.last }\n','    data class Disaster(val event: GdacsEvent) : NearbyItem() { override val id get()=event.id; override val time get()=event.from }\n')
edit(L,'fires: List<Fire>?=null): List<NearbyItem> =','fires: List<Fire>?=null,disasters: List<GdacsEvent>?=null): List<NearbyItem> =')
edit(L,'(if (NearbyType.Fire in types) fires.orEmpty().map { NearbyItem.Fire(it) } else emptyList()))\n','(if (NearbyType.Fire in types) fires.orEmpty().map { NearbyItem.Fire(it) } else emptyList())+\n        (if (NearbyType.Disaster in types) disasters.orEmpty().map { NearbyItem.Disaster(it) } else emptyList()))\n')

S=UI+'EventSort.kt'
edit(S,'is NearbyItem.Lightning ->NearbyType.Lightning; is NearbyItem.Fire ->NearbyType.Fire\n','is NearbyItem.Lightning ->NearbyType.Lightning; is NearbyItem.Fire ->NearbyType.Fire\n    is NearbyItem.Disaster ->NearbyType.Disaster\n')
edit(S,'is NearbyItem.Lightning ->storm.nearestKm; is NearbyItem.Fire ->fire.nearestKm\n','is NearbyItem.Lightning ->storm.nearestKm; is NearbyItem.Fire ->fire.nearestKm\n    is NearbyItem.Disaster ->event.distanceKm\n')
edit(S,'is NearbyItem.Lightning ->storm.count.toDouble(); is NearbyItem.Fire ->fire.count.toDouble()\n','is NearbyItem.Lightning ->storm.count.toDouble(); is NearbyItem.Fire ->fire.count.toDouble()\n    is NearbyItem.Disaster ->(event.level.ordinal+1).toDouble()\n')
edit(S,'/** Magnitude, strike count or detection count; null for an earthquake without a magnitude. */','/** Magnitude, strike count, detection count or the GDACS alert level (1 green to 3 red); null for an earthquake without a magnitude. */')

G=UI+'Gdacs.kt'
s=load(G); files[G]=s.rstrip('\n')+r"""

/** The tab refreshes disasters every 30 minutes while it is on the screen; the cache keeps a response as long. */
internal const val GdacsRefreshMs=30*60_000L
/** The publisher shown in the detail, in English as its owners word it. */
internal const val GdacsIssuer="GDACS \u2013 Global Disaster Alert and Coordination System"
"""

A=UI+'AlertEvents.kt'
edit(A,'internal fun periodName(days: Int)=uiText(when (days) { 1 ->R.string.events_period_1; 3 ->R.string.events_period_3; else ->R.string.events_period_7 })','internal fun periodName(days: Int)=uiText(when (days) { 1 ->R.string.events_period_1; 3 ->R.string.events_period_3; 14 ->R.string.events_period_14; else ->R.string.events_period_7 })')
edit(A,'    EffisSource to EffisSite,FirmsSource to FirmsSite)','    EffisSource to EffisSite,FirmsSource to FirmsSite,GdacsSource to GdacsSite)')
after(A,'@Composable internal fun rememberFireSettings(): FireSettings = rememberEventsPref { FireSettings.read(it) }\n','/** Period and types of disasters (Settings > Nearby events), the radius is the shared area. */\n@Composable internal fun rememberGdacsSettings(): GdacsSettings = rememberEventsPref { GdacsSettings.read(it) }\n')
after(A,'    is NearbyItem.Fire ->firePlacePoint(fire)\n','    is NearbyItem.Disaster ->event.latitude to event.longitude\n')
after(A,'    is NearbyItem.Fire ->MapTarget(id,fire.latitude,fire.longitude,8.0)\n','    is NearbyItem.Disaster ->MapTarget(id,event.latitude,event.longitude,10.0)\n')
edit(A,'private fun NearbyItem.cardZoom()=when (this) { is NearbyItem.Lightning ->8; is NearbyItem.Fire ->9; else ->6 }','private fun NearbyItem.cardZoom()=when (this) { is NearbyItem.Lightning ->8; is NearbyItem.Fire ->9; is NearbyItem.Disaster ->5; else ->6 }')
edit(A,'private fun NearbyItem.detailZoom()=when (this) { is NearbyItem.Lightning ->10; is NearbyItem.Fire ->12; else ->9 }','private fun NearbyItem.detailZoom()=when (this) { is NearbyItem.Lightning ->10; is NearbyItem.Fire ->12; is NearbyItem.Disaster ->6; else ->9 }')
edit(A,'fireData: FireData?=null,targetTick: Long=0L) {','fireData: FireData?=null,targetTick: Long=0L,disasterData: GdacsData?=null) {')
OLD3='\n'.join(['    val quakesOn=NearbyType.Earthquake in types; val lightOn=NearbyType.Lightning in types; val firesOn=NearbyType.Fire in types',
 '    val quakes=data.takeIf { quakesOn }; val storms=light.takeIf { lightOn }; val fires=fireData.takeIf { firesOn }',
 '    val items=nearbyItems(quakes?.events,storms?.storms,types,fires?.fires)'])
NEW3='\n'.join(['    val quakesOn=NearbyType.Earthquake in types; val lightOn=NearbyType.Lightning in types; val firesOn=NearbyType.Fire in types; val disastersOn=NearbyType.Disaster in types',
 '    val quakes=data.takeIf { quakesOn }; val storms=light.takeIf { lightOn }; val fires=fireData.takeIf { firesOn }; val disasters=disasterData.takeIf { disastersOn }',
 '    val items=nearbyItems(quakes?.events,storms?.storms,types,fires?.fires,disasters?.nearby)'])
edit(A,OLD3,NEW3)
after(A,'        is NearbyItem.Fire ->resolver.place(item.placePoint())?.let { fireTitle(it) }\n','        is NearbyItem.Disaster ->gdacsTitle(item.event)\n')
edit(A,'        else ->quakes?.mapEvents?.firstOrNull { it.id==id }?.let { NearbyItem.Quake(it) }\n','        id.startsWith("VO:") || id.startsWith("FL:") || id.startsWith("TC:") ->disasters?.event(id)?.let { NearbyItem.Disaster(it) }\n        else ->quakes?.mapEvents?.firstOrNull { it.id==id }?.let { NearbyItem.Quake(it) }\n')
edit(A,'LaunchedEffect(focusId,quakes,storms,fires,targetTick) {','LaunchedEffect(focusId,quakes,storms,fires,disasters,targetTick) {')
edit(A,'(!lightOn || storms!=null) && (!firesOn || fires!=null)) onFocusUsed()','(!lightOn || storms!=null) && (!firesOn || fires!=null) && (!disastersOn || disasters!=null)) onFocusUsed()')
edit(A,'TypePills(types,quakes?.events?.size,storms?.storms?.size,fires?.fires?.size,onTypes)','TypePills(types,quakes?.events?.size,storms?.storms?.size,fires?.fires?.size,disasters?.nearby?.size,onTypes)')
edit(A,'@Composable private fun TypePills(types: Set<NearbyType>,quakes: Int?,storms: Int?,fires: Int?,onTypes: (Set<NearbyType>)->Unit) {','@Composable private fun TypePills(types: Set<NearbyType>,quakes: Int?,storms: Int?,fires: Int?,disasters: Int?,onTypes: (Set<NearbyType>)->Unit) {')
after(A,'            Triple(NearbyType.Fire,Glyph.Fire,fires),\n','            Triple(NearbyType.Disaster,Glyph.Disaster,disasters),\n')
edit(A,'NearbyType.Fire ->R.string.events_type_fires }','NearbyType.Fire ->R.string.events_type_fires; NearbyType.Disaster ->R.string.events_type_disasters }')
edit(A,'NearbyType.Fire ->Glyph.Fire }','NearbyType.Fire ->Glyph.Fire; NearbyType.Disaster ->Glyph.Disaster }')
edit(A,'quakes,storms,fires,onClose={ open(null,null) }','quakes,storms,fires,disasters,onClose={ open(null,null) }',2)
edit(A,'@Composable private fun ItemDetail(item: NearbyItem,place: QuakePlace?,quakes: NearbyData?,light: LightningData?,fires: FireData?,onClose: ()->Unit,onZoom: ()->Unit) {','@Composable private fun ItemDetail(item: NearbyItem,place: QuakePlace?,quakes: NearbyData?,light: LightningData?,fires: FireData?,disasters: GdacsData?,onClose: ()->Unit,onZoom: ()->Unit) {')
after(A,'        is NearbyItem.Fire ->fires?.let { FireDetail(item.fire,place,it,onClose,onZoom) }\n','        is NearbyItem.Disaster ->disasters?.let { DisasterDetail(item.event,it,onClose,onZoom) }\n')
after(A,'                    is NearbyItem.Fire ->fires?.let { f -> FireCard(item.fire,place,f) { open(item,item.cardZoom()) } }\n','                    is NearbyItem.Disaster ->disasters?.let { d -> DisasterCard(item.event,d) { open(item,item.cardZoom()) } }\n')
after(A,'            fires?.let { Text(uiText(R.string.events_empty_fires,it.settings.radiusKm,periodName(it.settings.days)),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold) }\n','            disasters?.let { Text(uiText(R.string.events_empty_disasters,it.settings.radiusKm,periodName(it.settings.days)),color=EvText,fontSize=16.sp,fontWeight=FontWeight.SemiBold) }\n')
after(A,'        fires?.takeIf { it.capped }?.let { Text(uiText(R.string.events_fire_capped,FireLimit),color=ForecastMuted,fontSize=12.sp) }\n','        disasters?.takeIf { it.capped }?.let { Text(uiText(R.string.events_gdacs_capped),color=ForecastMuted,fontSize=12.sp) }\n        disasters?.takeIf { it.missing.isNotEmpty() }?.let { d -> Text(uiText(R.string.events_gdacs_missing,d.missing.joinToString(", ") { uiText(gdacsTypeName(it)) }),color=ForecastMuted,fontSize=12.sp) }\n')
edit(A,'FirmsSource.takeIf { fires!=null })','FirmsSource.takeIf { fires!=null },GdacsSource.takeIf { disasters!=null })')
edit(A,'FirmsAcknowledgement.takeIf { fires!=null }).joinToString("\\n\\n")','FirmsAcknowledgement.takeIf { fires!=null },uiText(R.string.events_note_disasters).takeIf { disasters!=null }).joinToString("\\n\\n")')
edit(A,'@Composable internal fun EventCard(icon: @Composable ()->Unit,color: Color,title: String,subtitle: String,value: String,onClick: ()->Unit) {','@Composable internal fun EventCard(icon: @Composable ()->Unit,color: Color,title: String,subtitle: String,value: String,onClick: ()->Unit,pill: Boolean=false) {')
edit(A,'                Text(value,fontSize=17.sp,fontWeight=FontWeight.Bold,color=color)\n','                if (pill) LevelPill(value,color) else Text(value,fontSize=17.sp,fontWeight=FontWeight.Bold,color=color)\n')
edit(A,'// Credit for the place name; the map itself links the OpenStreetMap copyright.\n',r"""/** The alert level of GDACS as a label, as the pill of the detail: the level colour on its own tint. */
@Composable private fun LevelPill(text: String,c: Color) {
    val shape=RoundedCornerShape(50)
    Text(text,Modifier.clip(shape).background(c.copy(alpha=.18f)).border(1.dp,c,shape).padding(horizontal=10.dp,vertical=3.dp),fontSize=12.sp,fontWeight=FontWeight.Bold,color=c)
}

/** A disaster: the icon of its type, the title and one line, the alert level as the label on the right, all in the colour of the level. */
@Composable private fun DisasterCard(e: GdacsEvent,d: GdacsData,onClick: ()->Unit) {
    val color=Color(gdacsLevelArgb(e.level))
    EventCard({ GlyphIcon(gdacsIcon(e.type).glyph,color,24.dp) },color,gdacsTitle(e),gdacsSubtitle(e,d.fetched),uiText(gdacsLevelName(e.level)),onClick,pill=true)
}

/** The opened disaster: same layout, the level as the pill, the button to the GDACS report, GDACS as the issuer. */
@Composable private fun DisasterDetail(e: GdacsEvent,d: GdacsData,onClose: ()->Unit,onZoom: ()->Unit) {
    val c=Color(gdacsLevelArgb(e.level))
    EventDetail(e.id,c,{ GlyphIcon(gdacsIcon(e.type).glyph,c,22.dp) },gdacsTitle(e),uiText(gdacsLevelName(e.level)),null,
        gdacsCells(e,{ DetailTime.format(it.atZone(d.zone)) }),e.url?.let { GdacsSource+" \u2197" to it },
        GdacsIssuer,GdacsSite,listOf(GdacsSource),e.modified?.let { DetailTime.format(it.atZone(d.zone)) },onClose,onZoom)
}

// Credit for the place name; the map itself links the OpenStreetMap copyright.
""")

C=UI+'AlertsScreen.kt'
after(C,'    val fireSettings=rememberFireSettings()\n','    val gdacsSettings=rememberGdacsSettings()\n')
edit(C,'val firesOn=NearbyType.Fire in types\n','val firesOn=NearbyType.Fire in types; val disastersOn=NearbyType.Disaster in types\n')
edit(C,'    // Fire danger of the place (Alerts tab, whatever the Nearby types are)',r"""    // Disasters (GDACS): loaded when the tab opens and every 30 minutes while it is on the screen (cached as long).
    var disasters by remember(location) { mutableStateOf<GdacsData?>(null) }
    var disastersLoading by remember(location) { mutableStateOf(false) }
    var disastersFailed by remember(location) { mutableStateOf(false) }
    LaunchedEffect(location,tab==1,disastersOn,gdacsSettings,eventsReload) {
        if (tab!=1 || !disastersOn) return@LaunchedEffect
        var first=true
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                if (first) disastersLoading=true
                try { disasters=withContext(Dispatchers.IO) { loadGdacs(location,gdacsSettings) }; disastersFailed=false } catch (e: CancellationException) { throw e } catch (e: Exception) { disastersFailed=true } finally { disastersLoading=false; first=false }
                delay(GdacsRefreshMs)
            }
        }
    }
    // Fire danger of the place (Alerts tab, whatever the Nearby types are)""")
edit(C,'val count=nearbyItems(events?.events,light?.storms,types,fires?.fires).size','val count=nearbyItems(events?.events,light?.storms,types,fires?.fires,disasters?.nearby).size')
edit(C,'(quakesOn && eventsFailed) || (lightOn && lightFailed) || (firesOn && firesFailed),','(quakesOn && eventsFailed) || (lightOn && lightFailed) || (firesOn && firesFailed) || (disastersOn && disastersFailed),')
edit(C,'loading=eventsLoading || lightLoading || firesLoading,','loading=eventsLoading || lightLoading || firesLoading || disastersLoading,')
edit(C,'fireData=fires,targetTick=targetTick)','fireData=fires,targetTick=targetTick,disasterData=disasters)')

def strings(path,rows):
    s=load(path); i=s.rfind('</resources>')
    if i<0: errors.append(path+': no resources end'); return
    for n in ('events_type_disasters','events_period_14'):
        if 'name="'+n+'"' in s: errors.append(path+': '+n+' exists'); return
    files[path]=s[:i]+rows+s[i:]
strings(RES+'values/strings_events.xml',r'''    <string name="events_type_disasters">Katastrofy</string>
    <string name="events_period_14">14 dní</string>
    <string name="events_empty_disasters">V okruhu %1$s km nebola za zvolené obdobie (%2$s) zaznamenaná žiadna katastrofa.</string>
    <string name="events_note_disasters">Katastrofy (sopky, povodne a tropické cyklóny) zhromažďuje GDACS, systém OSN a Európskej komisie; úroveň zelená, oranžová alebo červená určuje GDACS. Údaje sú orientačné a nenahrádzajú úradné výstrahy; riaď sa pokynmi miestnych úradov a záchranných služieb.</string>
    <string name="events_gdacs_capped">GDACS vrátil maximálny počet udalostí, niektoré môžu chýbať.</string>
    <string name="events_gdacs_missing">Niektoré katastrofy sa nepodarilo načítať: %1$s.</string>
''')
strings(RES+'values-en/strings_events.xml',r'''    <string name="events_type_disasters">Disasters</string>
    <string name="events_period_14">14 days</string>
    <string name="events_empty_disasters">No disaster was recorded within %1$s km in the chosen period (%2$s).</string>
    <string name="events_note_disasters">Disasters (volcanoes, floods and tropical cyclones) are collected by GDACS, a system of the United Nations and the European Commission; the green, orange or red level is set by GDACS. The data are indicative and do not replace official warnings; follow the instructions of local authorities and rescue services.</string>
    <string name="events_gdacs_capped">GDACS returned the maximum number of events, some may be missing.</string>
    <string name="events_gdacs_missing">Some disasters could not be loaded: %1$s.</string>
''')

T=TESTS+'GdacsListTest.kt'
if os.path.exists(T): errors.append(T+' exists')
else: files[T]=r"""package sk.perun.weather.ui

import sk.perun.weather.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

class GdacsListTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-11T14:00:00Z")
    private fun ev(n: Long,level: GdacsLevel,hoursAgo: Long,km: Double=500.0)=
        GdacsEvent(GdacsType.Flood,"FL:$n",1,level,"","",0.0,0.0,now.minusSeconds(hoursAgo*3600),now.plusSeconds(3600),null,null,true,null,km,0.0)
    private val collator=titleCollator(Locale.ENGLISH)

    @Test fun disastersJoinTheListWhenSelected() {
        val list=listOf(ev(1,GdacsLevel.Green,5),ev(2,GdacsLevel.Red,2))
        assertEquals(listOf("FL:2","FL:1"),nearbyItems(null,null,setOf(NearbyType.Disaster),null,list).map { it.id })
        assertTrue(nearbyItems(null,null,setOf(NearbyType.Earthquake),null,list).isEmpty())
        assertEquals(NearbyType.Disaster,NearbyItem.Disaster(list[0]).itemType)
        assertEquals(list[0].from,NearbyItem.Disaster(list[0]).time)
    }

    @Test fun strengthIsTheLevelThenTheNewest() {
        val list=listOf(ev(1,GdacsLevel.Green,1),ev(2,GdacsLevel.Red,9),ev(3,GdacsLevel.Orange,3),ev(4,GdacsLevel.Red,4))
        val items=nearbyItems(null,null,setOf(NearbyType.Disaster),null,list)
        val strongest=sortNearby(items,EventOrder(EventSort.Strength),{ null },collator)
        assertEquals(listOf(NearbyType.Disaster),strongest.map { it.type })
        assertEquals(listOf("FL:4","FL:2","FL:3","FL:1"),strongest.single().items.map { it.id })
        val weakest=sortNearby(items,EventOrder(EventSort.Strength,reversed=true),{ null },collator)
        assertEquals(listOf("FL:1","FL:3","FL:4","FL:2"),weakest.single().items.map { it.id })
        val nearest=sortNearby(nearbyItems(null,null,setOf(NearbyType.Disaster),null,listOf(ev(5,GdacsLevel.Green,1,km=900.0),ev(6,GdacsLevel.Green,2,km=300.0))),EventOrder(EventSort.Nearest),{ null },collator)
        assertEquals(listOf("FL:6","FL:5"),nearest.single().items.map { it.id })
    }

    @Test fun typeSetting() {
        val p=FakePrefs()
        assertTrue(NearbyType.Disaster in readTypes(p)); assertTrue(NearbyType.Disaster in EnabledTypes)
        writeTypes(p,setOf(NearbyType.Earthquake)); assertEquals(setOf(NearbyType.Earthquake),readTypes(p))
        writeTypes(p,setOf(NearbyType.Disaster)); assertEquals(setOf(NearbyType.Disaster),readTypes(p))
        assertEquals(setOf(NearbyType.Earthquake,NearbyType.Disaster),toggleType(setOf(NearbyType.Earthquake),NearbyType.Disaster))
        assertEquals(setOf(NearbyType.Earthquake),toggleType(setOf(NearbyType.Earthquake,NearbyType.Disaster),NearbyType.Disaster))
        assertEquals(setOf(NearbyType.Disaster),toggleType(setOf(NearbyType.Disaster),NearbyType.Disaster))
    }

    @Test fun texts() {
        assertEquals("Katastrofy",uiText(R.string.events_type_disasters))
        assertEquals("Katastrofy: 3",typeDescription(uiText(R.string.events_type_disasters),3))
        assertEquals("14 dní",periodName(14)); assertEquals("7 dní",periodName(7)); assertEquals("3 dni",periodName(3))
        assertEquals("V okruhu 500 km nebola za zvolené obdobie (14 dní) zaznamenaná žiadna katastrofa.",uiText(R.string.events_empty_disasters,500,periodName(14)))
        assertEquals("Niektoré katastrofy sa nepodarilo načítať: Sopka.",uiText(R.string.events_gdacs_missing,"Sopka"))
    }
}
"""
if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
