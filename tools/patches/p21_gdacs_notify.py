import os,re,sys
UI='app/src/main/java/sk/perun/weather/ui/'
RES='app/src/main/res/'
TESTS='app/src/test/java/sk/perun/weather/ui/'
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,count=1):
    s=load(path); n=s.count(old)
    if n!=count: errors.append('%s: expected %d, found %d: %s'%(path,count,n,old[:90].replace('\n','\\n'))); return
    files[path]=s.replace(old,new)
def after(path,anchor,add): edit(path,anchor,anchor+add)
def before(path,anchor,add): edit(path,anchor,add+anchor)

G=UI+'Gdacs.kt'
# 1. No "Sila" row; the pill falls back to the type.
edit(G,'        gdacsSeverityCell(e),\n    )\n    val right=listOf(','    )\n    val right=listOf(')
edit(G,'    GdacsType.Cyclone ->gdacsCategory(e) ?: uiText(if (list) gdacsLevelName(e.level) else gdacsTypeName(e.type))',
    '    GdacsType.Cyclone ->gdacsCategory(e) ?: uiText(gdacsTypeName(e.type))')
edit(G,'    GdacsType.Volcano ->if (list) detail?.vei?.let { "VEI $it" } ?: uiText(gdacsLevelName(e.level)) else uiText(gdacsTypeName(e.type))',
    '    GdacsType.Volcano ->(if (list) detail?.vei?.let { "VEI $it" } else null) ?: uiText(gdacsTypeName(e.type))')
edit(G,'/** The pill. A cyclone its category; a volcano its VEI in the list, its type in the detail; a flood its type. */',
    '/** The pill. A cyclone its category, a volcano its VEI in the list; otherwise (and while it is not known) the type. */')

N=UI+'NearbyNotify.kt'
# 2. GDACS rules in the group Nearby events: one rule per type; threshold = minimum level (1 orange, 2 red) + 10 x category of a cyclone (0 off), extra = km.
edit(N,'    fun isNearby(metric: String)=metric==Quake || metric==Lightning || metric==Fire\n}',
'''    const val GdacsVolcano="nb_gdacs_vo"
    const val GdacsFlood="nb_gdacs_fl"
    const val GdacsCyclone="nb_gdacs_tc"
    val GdacsMetrics=listOf(GdacsVolcano,GdacsFlood,GdacsCyclone)
    val GdacsKm=listOf(300,500,1000,2000)
    const val DefaultGdacsKm=1000
    const val DefaultGdacsCategory=3
    /** Events that ended longer ago than this are not announced. */
    const val GdacsWindowHours=48L
    const val MaxGdacsPerRun=3
    /** A GDACS notification goes away this long after the end of its event. */
    const val GdacsKeepHours=24L
    fun isNearby(metric: String)=metric==Quake || metric==Lightning || metric==Fire || metric in GdacsMetrics
}''')
edit(N,'    NearbyRules.Fire ->uiText(R.string.nt_nb_fire_title)+" · "+uiText(R.string.nt_nb_within_km,r.threshold.roundToInt())\n',
    '    NearbyRules.Fire ->uiText(R.string.nt_nb_fire_title)+" · "+uiText(R.string.nt_nb_within_km,r.threshold.roundToInt())\n    NearbyRules.GdacsVolcano,NearbyRules.GdacsFlood,NearbyRules.GdacsCyclone ->gdacsRuleLabel(r)\n')
edit(N,'    val fires: List<FireFinding> = emptyList())','    val fires: List<FireFinding> = emptyList(),val gdacs: List<GdacsFinding> = emptyList())')
edit(N,'    fireAnnounced: Map<String,Instant> = emptyMap(),hideLow: Boolean=true): NearbyFindings {',
    '    fireAnnounced: Map<String,Instant> = emptyMap(),hideLow: Boolean=true,gdacsAnnounced: Map<String,Pair<Int,Int>> = emptyMap()): NearbyFindings {')
edit(N,'    return NearbyFindings(quakes,strikes,fires)\n','''    val gdacsRules=rules.filter { it.metric in NearbyRules.GdacsMetrics }
    val gdacs=if (gdacsRules.isEmpty()) emptyList() else runCatching {
        val types=gdacsRules.mapNotNull { gdacsRuleType(it.metric) }.toSet()
        val km=gdacsRules.maxOf { it.extra.roundToInt() }.coerceAtLeast(1)
        loadGdacs(l,GdacsSettings(km,3,GdacsType.Volcano in types,GdacsType.Flood in types,GdacsType.Cyclone in types)).all
    }.getOrNull()?.let { gdacsToNotify(it,gdacsRules,gdacsAnnounced,now) }.orEmpty()
    return NearbyFindings(quakes,strikes,fires,gdacs)
''')
files[N]=load(N)+r'''
/** The type of a GDACS rule. */
internal fun gdacsRuleType(metric: String): GdacsType? = when (metric) {
    NearbyRules.GdacsVolcano ->GdacsType.Volcano; NearbyRules.GdacsFlood ->GdacsType.Flood; NearbyRules.GdacsCyclone ->GdacsType.Cyclone; else ->null }
internal fun gdacsThreshold(level: Int,category: Int): Double = (level.coerceIn(1,2)+10*category.coerceIn(0,5)).toDouble()
/** Minimum level of a rule: 1 orange, 2 red. */
internal fun gdacsRuleLevel(r: NotifyRule): Int = (r.threshold.roundToInt()%10).coerceIn(1,2)
/** Category of a cyclone rule, 0 when off. */
internal fun gdacsRuleCategory(r: NotifyRule): Int = (r.threshold.roundToInt()/10).coerceIn(0,5)
/** The category of a cyclone as a number (Saffir-Simpson from km/h), 0 below the first one or without the wind. */
internal fun gdacsCategoryNumber(e: GdacsEvent): Int =
    e.severityValue?.takeIf { e.type==GdacsType.Cyclone && e.severityUnit.equals("km/h",ignoreCase=true) }?.let { k ->
        when { k<119 ->0; k<154 ->1; k<178 ->2; k<209 ->3; k<252 ->4; else ->5 } } ?: 0
/** An event fulfils a rule: its type, within extra km, the level at least the minimum, OR (a cyclone) the category at least the one of the rule. */
internal fun gdacsMatches(e: GdacsEvent,r: NotifyRule): Boolean {
    if (gdacsRuleType(r.metric)!=e.type || e.distanceKm>r.extra) return false
    if (e.level.ordinal>=gdacsRuleLevel(r)) return true
    val cat=gdacsRuleCategory(r)
    return e.type==GdacsType.Cyclone && cat>0 && gdacsCategoryNumber(e)>=cat
}
/** A GDACS event to announce: its level and category now, raised when it was announced before at a lower one. */
internal data class GdacsFinding(val event: GdacsEvent,val rule: NotifyRule,val level: Int,val category: Int,val raised: Boolean)
/**
 * Events to announce: lasting into the last [NearbyRules.GdacsWindowHours], matching a rule, new or with a level or a
 * category higher than announced before ([announced]: the highest announced level and category per event); newest first,
 * at most [NearbyRules.MaxGdacsPerRun].
 */
internal fun gdacsToNotify(events: List<GdacsEvent>,rules: List<NotifyRule>,announced: Map<String,Pair<Int,Int>>,now: Instant): List<GdacsFinding> {
    val gr=rules.filter { it.metric in NearbyRules.GdacsMetrics }
    if (gr.isEmpty()) return emptyList()
    val from=now.minus(Duration.ofHours(NearbyRules.GdacsWindowHours))
    return events.distinctBy { it.id }.filter { !it.to.isBefore(from) }.mapNotNull { e ->
        val rule=gr.firstOrNull { gdacsMatches(e,it) } ?: return@mapNotNull null
        val level=e.level.ordinal; val cat=gdacsCategoryNumber(e)
        val prev=announced[e.id]
        if (prev!=null && level<=prev.first && cat<=prev.second) return@mapNotNull null
        GdacsFinding(e,rule,level,cat,prev!=null)
    }.sortedByDescending { it.event.from }.take(NearbyRules.MaxGdacsPerRun)
}
/** Entries "place|TC:123|level|category|epoch": the highest announced level and category per event of a place. */
internal fun gdacsAnnounced(entries: Collection<String>,placeKey: String): Map<String,Pair<Int,Int>> =
    notifiedIds(entries,placeKey).mapNotNull { s ->
        val p=s.split('|'); if (p.size<3) return@mapNotNull null
        val lv=p[p.size-2].toIntOrNull() ?: return@mapNotNull null; val ct=p.last().toIntOrNull() ?: return@mapNotNull null
        p.dropLast(2).joinToString("|") to (lv to ct)
    }.groupBy({ it.first },{ it.second }).mapValues { (_,v) -> v.maxOf { it.first } to v.maxOf { it.second } }
internal fun gdacsEntry(placeKey: String,g: GdacsFinding,previous: Pair<Int,Int>?,now: Instant): String =
    notifiedEntry(placeKey,g.event.id+"|"+maxOf(g.level,previous?.first ?: 0)+"|"+maxOf(g.category,previous?.second ?: 0),now)
/** "Tropicky cyklon · od oranzovej alebo Kat. 3 · do 1000 km". */
internal fun gdacsRuleLabel(r: NotifyRule): String {
    val t=gdacsRuleType(r.metric) ?: return ""
    val level=uiText(if (gdacsRuleLevel(r)>=2) R.string.nt_nb_gdacs_red else R.string.nt_nb_gdacs_orange)
    val cat=gdacsRuleCategory(r).takeIf { it>0 && t==GdacsType.Cyclone }?.let { " "+uiText(R.string.nt_nb_gdacs_or_category,it) }.orEmpty()
    return uiText(gdacsTypeName(t))+" · "+level+cat+" · "+uiText(R.string.nt_nb_within_km,r.extra.roundToInt())
}
/** "Tropicky cyklon Kat. 1 · KAANI-26"; expanded "1082 km JZ · Uroven GDACS: Oranzova · 8. 12. 06:00", raised, the source. */
internal fun gdacsNotice(g: GdacsFinding,place: QuakePlace?,zone: ZoneId,direction: (Double)->String=::cardinal): NearbyNotice {
    val e=g.event
    val head=listOfNotNull(uiText(gdacsTypeName(e.type)),gdacsCategory(e)).joinToString(" ")
    val title=head+" · "+notifyEventPlace(gdacsTitle(e,place),gdacsCountry(e,place))
    val facts=listOf(km(e.distanceKm)+" "+direction(e.bearing),uiText(R.string.nt_nb_gdacs_level_line,uiText(gdacsLevelName(e.level))),e.from.atZone(zone).format(dayTime())).joinToString(" · ")
    return NearbyNotice(title,listOfNotNull(facts,uiText(R.string.nt_nb_gdacs_raised).takeIf { g.raised },uiText(R.string.nt_nb_gdacs_source)).joinToString("\n"))
}
internal fun gdacsTimeout(e: GdacsEvent,now: Instant): Long =
    Duration.between(now,maxOf(e.to,now).plusSeconds(NearbyRules.GdacsKeepHours*3600)).toMillis().coerceAtLeast(60_000L)
internal fun gdacsGlyph(t: GdacsType): Glyph = when (t) { GdacsType.Volcano ->Glyph.Volcano; GdacsType.Flood ->Glyph.Flood; GdacsType.Cyclone ->Glyph.Cyclone }
'''

T=UI+'Notifications.kt'
after(T,'        RuleMetric(NearbyRules.Fire,K_NEARBY,G_NEARBY,0,0.0) {uiText(R.string.nt_nb_fire_title)},\n',
'''        RuleMetric(NearbyRules.GdacsVolcano,K_NEARBY,G_NEARBY,0,0.0) {uiText(R.string.events_gdacs_volcano)},
        RuleMetric(NearbyRules.GdacsFlood,K_NEARBY,G_NEARBY,0,0.0) {uiText(R.string.events_gdacs_flood)},
        RuleMetric(NearbyRules.GdacsCyclone,K_NEARBY,G_NEARBY,0,0.0) {uiText(R.string.events_gdacs_cyclone)},
''')
after(T,'    private const val NearbyFires="nearbyFires"\n','    /** Announced GDACS events (\"place|TC:id|level|category|epoch\"). */\n    private const val NearbyGdacs="nearbyGdacs"\n')
after(T,'        val fireEntries=p.getStringSet(NearbyFires,null)?.toSet() ?: emptySet()\n',
    '        val gdacsEntries=p.getStringSet(NearbyGdacs,null)?.toSet() ?: emptySet()\n        val gdacsPrev=gdacsAnnounced(gdacsEntries,key)\n')
edit(T,'announcedDetections(fireEntries,key),hideLow) }','announcedDetections(fireEntries,key),hideLow,gdacsPrev) }')
edit(T,'if(found.quakes.isNotEmpty() || found.strikes.isNotEmpty() || found.fires.isNotEmpty()) {','if(found.quakes.isNotEmpty() || found.strikes.isNotEmpty() || found.fires.isNotEmpty() || found.gdacs.isNotEmpty()) {')
m=re.search(r'NearbyRules\.KeepFireIds\)\)\n[ \t]*\}\n',load(T))
if not m or load(T).count('NearbyRules.KeepFireIds))\n')!=1: errors.append(T+': fire block end not found')
else: files[T]=load(T)[:m.end()]+'''              // GDACS: one notification per event, again (with a sound) when its level or category rises.
              if(found.gdacs.isNotEmpty()) {
                  found.gdacs.forEach { g ->
                      val id=nearbyId(key,"G|"+g.event.id)
                      val n=withContext(Dispatchers.IO) { gdacsNotice(g,place(g.event.latitude,g.event.longitude),zone) }
                      val color=gdacsLevelArgb(g.event.level).toInt();val icon=glyphPicture(gdacsGlyph(g.event.type),color,72,24f)
                      show(c,ChNearby,id,n.title,"",alertView(c,icon,n.title,null),alertView(c,icon,n.title,n.detail),target="alerts",location=key,detail=n.detail,
                          alert=NearbyFocusPrefix+g.event.id,color=color,group=group,sortKey="2"+(Long.MAX_VALUE-g.event.from.epochSecond),timeout=gdacsTimeout(g.event,now),
                          silent=false,subText=notifyPlace(l))
                      posted[id]=n.title
                  }
                  ed.putStringSet(NearbyGdacs,trimNotified(gdacsEntries+found.gdacs.map { gdacsEntry(key,it,gdacsPrev[it.event.id],now) },now))
              }
'''+load(T)[m.end():]
after(T,'    var fireKm by remember { mutableStateOf(nearbyStart?.takeIf { it.metric==NearbyRules.Fire }?.threshold?.roundToInt() ?: NearbyRules.DefaultFireKm) }\n',
'''    val gdacsStart=nearbyStart?.takeIf { it.metric in NearbyRules.GdacsMetrics }
    var gdacsKm by remember { mutableStateOf(gdacsStart?.extra?.roundToInt() ?: NearbyRules.DefaultGdacsKm) }
    var gdacsLevel by remember { mutableStateOf(gdacsStart?.let { gdacsRuleLevel(it) } ?: 1) }
    var gdacsCat by remember { mutableStateOf(gdacsStart?.takeIf { it.metric==NearbyRules.GdacsCyclone }?.let { gdacsRuleCategory(it) } ?: NearbyRules.DefaultGdacsCategory) }
''')
edit(T,'} else if(metric==NearbyRules.Fire) {','''} else if(metric in NearbyRules.GdacsMetrics) {
                          Text(uiText(R.string.nt_nb_gdacs_level),style=muted,color=DialogMuted)
                          PerunChips(listOf(uiText(R.string.events_gdacs_level_orange),uiText(R.string.events_gdacs_level_red)),(gdacsLevel-1).coerceIn(0,1),{ gdacsLevel=it+1 })
                          if(metric==NearbyRules.GdacsCyclone) {
                              Text(uiText(R.string.nt_nb_gdacs_category),style=muted,color=DialogMuted)
                              PerunChips(listOf(uiText(R.string.nt_nb_gdacs_category_off))+(1..5).map { uiText(R.string.events_tc_category,it) },gdacsCat.coerceIn(0,5),{ gdacsCat=it })
                          }
                          Text(uiText(R.string.nt_nb_distance),style=muted,color=DialogMuted)
                          PerunChips(NearbyRules.GdacsKm.map { uiText(R.string.ui_value_km_d66a9de4,it) },NearbyRules.GdacsKm.indexOf(gdacsKm),{ gdacsKm=NearbyRules.GdacsKm[it] })
} else if(metric==NearbyRules.Fire) {''')
edit(T,'Text(uiText(when(metric) { NearbyRules.Fire->R.string.nt_nb_fire_note;else->R.string.nt_nb_note })',
    'Text(uiText(when(metric) { NearbyRules.Fire->R.string.nt_nb_fire_note;in NearbyRules.GdacsMetrics->R.string.nt_nb_gdacs_note;else->R.string.nt_nb_note })')
after(T,'                NearbyRules.Fire->NotifyRule(id,metric,true,fireKm.toDouble(),loc,0.0)\n',
    '                NearbyRules.GdacsVolcano,NearbyRules.GdacsFlood,NearbyRules.GdacsCyclone->NotifyRule(id,metric,true,gdacsThreshold(gdacsLevel,if(metric==NearbyRules.GdacsCyclone) gdacsCat else 0),loc,gdacsKm.toDouble())\n')

SK=[('nt_nb_gdacs_level','Minimálna úroveň GDACS'),('nt_nb_gdacs_category','Alebo kategória cyklónu od'),('nt_nb_gdacs_category_off','Vypnuté'),
    ('nt_nb_gdacs_orange','od oranžovej'),('nt_nb_gdacs_red','len červená'),('nt_nb_gdacs_or_category','alebo Kat. %1$d'),
    ('nt_nb_gdacs_level_line','Úroveň GDACS: %1$s'),('nt_nb_gdacs_raised','Úroveň alebo kategória sa zvýšila'),
    ('nt_nb_gdacs_source','Orientačné údaje GDACS, nie oficiálna výstraha'),
    ('nt_nb_gdacs_note','Upozorní na novú udalosť a znova, keď sa zvýši jej úroveň alebo kategória. Kontroluje sa pri obnove na pozadí.')]
EN=[('nt_nb_gdacs_level','Minimum GDACS level'),('nt_nb_gdacs_category','Or cyclone category from'),('nt_nb_gdacs_category_off','Off'),
    ('nt_nb_gdacs_orange','orange and above'),('nt_nb_gdacs_red','red only'),('nt_nb_gdacs_or_category','or Cat. %1$d'),
    ('nt_nb_gdacs_level_line','GDACS level: %1$s'),('nt_nb_gdacs_raised','The level or category has risen'),
    ('nt_nb_gdacs_source','Indicative GDACS data, not an official warning'),
    ('nt_nb_gdacs_note','Notifies a new event and again when its level or category rises. Checked in the background refresh.')]
for path,rows in ((RES+'values/strings_events.xml',SK),(RES+'values-en/strings_events.xml',EN)):
    s=load(path); i=s.rfind('</resources>')
    if i<0 or 'name="nt_nb_gdacs_level"' in s: errors.append(path+': cannot add the strings')
    else: files[path]=s[:i]+''.join('    <string name="%s">%s</string>\n'%r for r in rows)+s[i:]

# 3. Tests: no "Sila", the pill falls back to the type, the new rules.
for t in ('GdacsTextTest.kt','GdacsPlaceTest.kt','GdacsDetailTest.kt'):
    p=TESTS+t; s=load(p); files[p]=re.sub(r',\s*"Sila"\)',')',s)
edit(TESTS+'GdacsDetailTest.kt','assertEquals("Oran\\u017eov\\u00e1",gdacsPill(ev(GdacsType.Volcano),null,true))','assertEquals("Sopka",gdacsPill(ev(GdacsType.Volcano),null,true))')
NT=TESTS+'GdacsNotifyTest.kt'
if os.path.exists(NT): errors.append(NT+' exists')
else: files[NT]=r'''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsNotifyTest : ResourceStringsTestBase() {
    private val now=Instant.parse("2026-12-12T12:00:00Z")
    private fun ev(type: GdacsType,level: GdacsLevel,km: Double=500.0,kmh: Double?=null)=
        GdacsEvent(type,type.code+":1",1,level,"X","Brazil",10.0,20.0,now.minusSeconds(3600),now,null,null,true,null,km,0.0,kmh,kmh?.let { "km/h" })
    private val tc=NotifyRule("t",NearbyRules.GdacsCyclone,true,gdacsThreshold(1,3),"active",1000.0)
    private val fl=NotifyRule("f",NearbyRules.GdacsFlood,true,gdacsThreshold(2,0),"active",500.0)

    @Test fun rules() {
        assertEquals(1,gdacsRuleLevel(tc)); assertEquals(3,gdacsRuleCategory(tc)); assertEquals(2,gdacsRuleLevel(fl)); assertEquals(0,gdacsRuleCategory(fl))
        // A cyclone: the level OR the category.
        assertTrue(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=200.0),tc))
        assertTrue(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Orange,kmh=130.0),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=130.0),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Cyclone,GdacsLevel.Red,km=1200.0,kmh=130.0),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Flood,GdacsLevel.Red),tc))
        assertFalse(gdacsMatches(ev(GdacsType.Flood,GdacsLevel.Orange),fl)); assertTrue(gdacsMatches(ev(GdacsType.Flood,GdacsLevel.Red),fl))
        assertTrue(NearbyRules.isNearby(NearbyRules.GdacsVolcano))
        assertEquals("Tropick\u00fd cykl\u00f3n \u00b7 od oran\u017eovej alebo Kat. 3 \u00b7 do 1000 km",nearbyRuleLabel(tc))
        assertEquals("Povode\u0148 \u00b7 len \u010derven\u00e1 \u00b7 do 500 km",nearbyRuleLabel(fl))
    }

    @Test fun newAndRaised() {
        val e=ev(GdacsType.Cyclone,GdacsLevel.Orange,kmh=130.0)
        val first=gdacsToNotify(listOf(e),listOf(tc),emptyMap(),now).single()
        assertFalse(first.raised); assertEquals(1,first.level); assertEquals(1,first.category)
        val stored=setOf(gdacsEntry("home",first,null,now))
        val prev=gdacsAnnounced(stored,"home"); assertEquals(mapOf(e.id to (1 to 1)),prev)
        // The same again: nothing; a higher category or level: again, as raised.
        assertTrue(gdacsToNotify(listOf(e),listOf(tc),prev,now).isEmpty())
        assertTrue(gdacsToNotify(listOf(e.copy(severityValue=200.0)),listOf(tc),prev,now).single().raised)
        assertTrue(gdacsToNotify(listOf(e.copy(level=GdacsLevel.Red)),listOf(tc),prev,now).single().raised)
        // Ended more than two days ago: nothing; another place has its own entries.
        assertTrue(gdacsToNotify(listOf(e.copy(to=now.minusSeconds(3*86400))),listOf(tc),emptyMap(),now).isEmpty())
        assertTrue(gdacsAnnounced(stored,"other").isEmpty())
    }
}
'''
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)

