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

# 1. The icon of disasters: a megaphone to the right with two sound arcs (outline), instead of the three exclamation marks.
P=UI+'PerunGlyphs.kt'
s=load(P); m=re.search(r'internal const val DisasterGlyphD="[^"]*"',s)
if not m: errors.append(P+': DisasterGlyphD not found')
else: files[P]=s[:m.start()]+'internal const val DisasterGlyphD="M 3.5,10 L 6.5,10 L 14,5.5 L 14,18.5 L 6.5,14 L 3.5,14 Z M 6.8,14.2 L 8.3,19 L 10.6,19 L 9.6,15.4 M 16.6,9.2 A 3.6,3.6 0 0,1 16.6,14.8 M 18.9,6.9 A 6.8,6.8 0 0,1 18.9,17.1"'+s[m.end():]
edit(P,'Disaster(1f,{ listOf(L(DisasterGlyphD,fill=true)) }),','Disaster(1f,{ listOf(L(DisasterGlyphD)) }),')

# 2. GDACS settings per type.
G=UI+'Gdacs.kt'
edit(G,'''/** Period (key gdacsDays, 3/7/14 days, default 7) and the types (keys gdacsVolcano, gdacsFlood, gdacsCyclone, default on); the radius is the shared area. */
internal data class GdacsSettings(val radiusKm: Int=1000,val days: Int=7,val volcano: Boolean=true,val flood: Boolean=true,val cyclone: Boolean=true) {
    val types: Set<GdacsType> get()=setOfNotNull(GdacsType.Volcano.takeIf { volcano },GdacsType.Flood.takeIf { flood },GdacsType.Cyclone.takeIf { cyclone })
    companion object {
        val Days=listOf(3,7,14)
        const val DaysKey="gdacsDays"
        const val VolcanoKey="gdacsVolcano"
        const val FloodKey="gdacsFlood"
        const val CycloneKey="gdacsCyclone"
        fun read(p: SharedPreferences)=GdacsSettings(
            NearbySettings.read(p).radiusKm,
            p.getInt(DaysKey,7).takeIf { it in Days } ?: 7,
            p.getBoolean(VolcanoKey,true),p.getBoolean(FloodKey,true),p.getBoolean(CycloneKey,true),
        )
        /** Only the GDACS keys: the radius is written by NearbySettings. */
        fun write(p: SharedPreferences,s: GdacsSettings) {
            p.edit().putInt(DaysKey,s.days).putBoolean(VolcanoKey,s.volcano).putBoolean(FloodKey,s.flood).putBoolean(CycloneKey,s.cyclone).apply()
        }
    }
}''','''/**
 * Period (key gdacsDays, 3/7/14 days, default 7), the types (keys gdacsVolcano, gdacsFlood, gdacsCyclone, default on) and
 * per type: the minimum level (gdacsVolcanoLevel, gdacsFloodLevel, gdacsCycloneLevel; 0 green, 1 orange, 2 red; default
 * 0), floods only ongoing ones (gdacsFloodCurrent, default off: a flood of GDACS can be a forecast), cyclones from a
 * category (gdacsCycloneCategory, 0 all, 1-5) and their track on the map (gdacsCycloneTrack, default on: the largest
 * request). The radius is the shared area.
 */
internal data class GdacsSettings(val radiusKm: Int=1000,val days: Int=7,val volcano: Boolean=true,val flood: Boolean=true,val cyclone: Boolean=true,
    val volcanoLevel: Int=0,val floodLevel: Int=0,val cycloneLevel: Int=0,val floodCurrent: Boolean=false,val cycloneCategory: Int=0,val track: Boolean=true) {
    val types: Set<GdacsType> get()=setOfNotNull(GdacsType.Volcano.takeIf { volcano },GdacsType.Flood.takeIf { flood },GdacsType.Cyclone.takeIf { cyclone })
    /** The filters of the type of the event. */
    fun shows(e: GdacsEvent,now: Instant): Boolean = when (e.type) {
        GdacsType.Volcano ->e.level.ordinal>=volcanoLevel
        GdacsType.Flood ->e.level.ordinal>=floodLevel && (!floodCurrent || !e.from.isAfter(now))
        GdacsType.Cyclone ->e.level.ordinal>=cycloneLevel && (cycloneCategory==0 || gdacsCategoryNumber(e)>=cycloneCategory)
    }
    companion object {
        val Days=listOf(3,7,14)
        const val DaysKey="gdacsDays"
        const val VolcanoKey="gdacsVolcano"
        const val FloodKey="gdacsFlood"
        const val CycloneKey="gdacsCyclone"
        const val VolcanoLevelKey="gdacsVolcanoLevel"
        const val FloodLevelKey="gdacsFloodLevel"
        const val CycloneLevelKey="gdacsCycloneLevel"
        const val FloodCurrentKey="gdacsFloodCurrent"
        const val CycloneCategoryKey="gdacsCycloneCategory"
        const val TrackKey="gdacsCycloneTrack"
        fun read(p: SharedPreferences)=GdacsSettings(
            NearbySettings.read(p).radiusKm,
            p.getInt(DaysKey,7).takeIf { it in Days } ?: 7,
            p.getBoolean(VolcanoKey,true),p.getBoolean(FloodKey,true),p.getBoolean(CycloneKey,true),
            p.getInt(VolcanoLevelKey,0).coerceIn(0,2),p.getInt(FloodLevelKey,0).coerceIn(0,2),p.getInt(CycloneLevelKey,0).coerceIn(0,2),
            p.getBoolean(FloodCurrentKey,false),p.getInt(CycloneCategoryKey,0).coerceIn(0,5),p.getBoolean(TrackKey,true),
        )
        /** Only the GDACS keys: the radius is written by NearbySettings. */
        fun write(p: SharedPreferences,s: GdacsSettings) {
            p.edit().putInt(DaysKey,s.days).putBoolean(VolcanoKey,s.volcano).putBoolean(FloodKey,s.flood).putBoolean(CycloneKey,s.cyclone)
                .putInt(VolcanoLevelKey,s.volcanoLevel).putInt(FloodLevelKey,s.floodLevel).putInt(CycloneLevelKey,s.cycloneLevel)
                .putBoolean(FloodCurrentKey,s.floodCurrent).putInt(CycloneCategoryKey,s.cycloneCategory).putBoolean(TrackKey,s.track).apply()
        }
    }
}''')
edit(G,'return byId.values.filter { it.type in s.types && !it.to.isBefore(start) }','return byId.values.filter { it.type in s.types && !it.to.isBefore(start) && s.shows(it,now) }')
# 3. GDACS down or too slow: the last answer of the last 6 hours instead of \"could not be loaded\".
edit(G,'    return try { String(fetchBytes(url),Charsets.UTF_8) } catch (e: Exception) { if (gdacsNoContent(e)) "" else throw e }',
       '    return try { String(fetchBytes(url),Charsets.UTF_8) } catch (e: Exception) {\n        if (gdacsNoContent(e)) "" else NetCache.read(url,GdacsStaleSeconds)?.let { String(it,Charsets.UTF_8) } ?: throw e\n    }')
edit(G,'internal const val GdacsCacheSeconds=30*60L\n','internal const val GdacsCacheSeconds=30*60L\n/** GDACS often answers slowly or not at all: an answer this old is shown rather than nothing. */\ninternal const val GdacsStaleSeconds=6*3600L\n')
A=UI+'AlertEvents.kt'
edit(A,'disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano || it.type==GdacsType.Cyclone }',
       'disasters?.nearby.orEmpty().filter { it.type==GdacsType.Volcano || (it.type==GdacsType.Cyclone && disasters?.settings?.track!=false) }')

S2=UI+'AppSettingsScreen.kt'
s=load(S2); m=re.search(r'Switch\(checked\s*=\s*f\.hideLow\s*,\s*onCheckedChange\s*=\s*null\)\s*\n[ \t]*\}[ \t]*\n',s)
if not m or len(re.findall(r'Switch\(checked\s*=\s*f\.hideLow',s))!=1: errors.append(S2+': the switch of low-confidence fires not found once')
else:
    files[S2]=s[:m.end()]+'''        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.5f))
        // Disasters (GDACS): the period, then each type with its own filters; the radius is the shared area.
        val g=rememberGdacsSettings()
        Text(stringResource(R.string.events_type_disasters),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
        SettingsChoices(stringResource(R.string.events_period),listOf(stringResource(R.string.events_gdacs_set_days_3),stringResource(R.string.events_gdacs_set_days_7),stringResource(R.string.events_gdacs_set_days_14)),GdacsSettings.Days.indexOf(g.days)) { GdacsSettings.write(prefs,g.copy(days=GdacsSettings.Days[it])) }
        val levels=listOf(stringResource(R.string.events_gdacs_level_green),stringResource(R.string.events_gdacs_level_orange),stringResource(R.string.events_gdacs_level_red))
        val minLevel=stringResource(R.string.events_gdacs_set_min_level)
        GdacsSwitch(stringResource(R.string.events_gdacs_volcano),g.volcano) { GdacsSettings.write(prefs,g.copy(volcano=it)) }
        if (g.volcano) SettingsChoices(minLevel,levels,g.volcanoLevel) { GdacsSettings.write(prefs,g.copy(volcanoLevel=it)) }
        GdacsSwitch(stringResource(R.string.events_gdacs_flood),g.flood) { GdacsSettings.write(prefs,g.copy(flood=it)) }
        if (g.flood) {
            SettingsChoices(minLevel,levels,g.floodLevel) { GdacsSettings.write(prefs,g.copy(floodLevel=it)) }
            GdacsSwitch(stringResource(R.string.events_gdacs_set_current_only),g.floodCurrent) { GdacsSettings.write(prefs,g.copy(floodCurrent=it)) }
        }
        GdacsSwitch(stringResource(R.string.events_gdacs_cyclone),g.cyclone) { GdacsSettings.write(prefs,g.copy(cyclone=it)) }
        if (g.cyclone) {
            SettingsChoices(minLevel,levels,g.cycloneLevel) { GdacsSettings.write(prefs,g.copy(cycloneLevel=it)) }
            SettingsChoices(stringResource(R.string.events_gdacs_set_min_category),listOf(stringResource(R.string.events_gdacs_set_category_all))+(1..5).map { stringResource(R.string.events_tc_category,it) },g.cycloneCategory) { GdacsSettings.write(prefs,g.copy(cycloneCategory=it)) }
            GdacsSwitch(stringResource(R.string.events_gdacs_set_track),g.track) { GdacsSettings.write(prefs,g.copy(track=it)) }
        }
'''+s[m.end():]
    files[S2]=files[S2].rstrip('\n')+'''

/** A switch row of the disaster settings, as the one of low-confidence fires. */
@Composable private fun GdacsSwitch(label: String,value: Boolean,onChange: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value=value,role=Role.Switch,onValueChange=onChange),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
        Switch(checked=value,onCheckedChange=null)
    }
}
'''
SK=[('events_gdacs_set_days_3','3 dni'),('events_gdacs_set_days_7','7 dní'),('events_gdacs_set_days_14','14 dní'),
    ('events_gdacs_set_min_level','Minimálna úroveň'),('events_gdacs_set_current_only','Iba prebiehajúce, bez predpovedí'),
    ('events_gdacs_set_min_category','Minimálna kategória'),('events_gdacs_set_category_all','Všetky'),('events_gdacs_set_track','Trasa na mape')]
EN=[('events_gdacs_set_days_3','3 days'),('events_gdacs_set_days_7','7 days'),('events_gdacs_set_days_14','14 days'),
    ('events_gdacs_set_min_level','Minimum level'),('events_gdacs_set_current_only','Ongoing only, no forecasts'),
    ('events_gdacs_set_min_category','Minimum category'),('events_gdacs_set_category_all','All'),('events_gdacs_set_track','Track on the map')]
for path,rows in ((RES+'values/strings_events.xml',SK),(RES+'values-en/strings_events.xml',EN)):
    s=load(path); i=s.rfind('</resources>')
    if i<0 or 'name="events_gdacs_set_min_level"' in s: errors.append(path+': cannot add the strings')
    else: files[path]=s[:i]+''.join('    <string name="%s">%s</string>\n'%r for r in rows)+s[i:]
NT=TESTS+'GdacsSettingsTest.kt'
if os.path.exists(NT): errors.append(NT+' exists')
else: files[NT]='''package sk.perun.weather.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GdacsSettingsTest {
    private val now=Instant.parse("2026-12-12T12:00:00Z")
    private fun ev(type: GdacsType,level: GdacsLevel,from: Instant=now.minusSeconds(3600),kmh: Double?=null)=
        GdacsEvent(type,type.code+":1",1,level,"X","",0.0,0.0,from,now,null,null,true,null,100.0,0.0,kmh,kmh?.let { "km/h" })

    @Test fun eachTypeHasItsFilters() {
        val all=GdacsSettings()
        assertTrue(all.shows(ev(GdacsType.Volcano,GdacsLevel.Green),now)); assertTrue(all.shows(ev(GdacsType.Flood,GdacsLevel.Green,now.plusSeconds(86400)),now))
        val s=GdacsSettings(volcanoLevel=1,floodCurrent=true,cycloneCategory=3)
        assertFalse(s.shows(ev(GdacsType.Volcano,GdacsLevel.Green),now)); assertTrue(s.shows(ev(GdacsType.Volcano,GdacsLevel.Orange),now))
        assertFalse(s.shows(ev(GdacsType.Flood,GdacsLevel.Red,now.plusSeconds(86400)),now)); assertTrue(s.shows(ev(GdacsType.Flood,GdacsLevel.Green),now))
        assertFalse(s.shows(ev(GdacsType.Cyclone,GdacsLevel.Red,kmh=150.0),now)); assertTrue(s.shows(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=190.0),now))
        assertEquals(listOf("TC:1"),selectGdacs(listOf(ev(GdacsType.Cyclone,GdacsLevel.Green,kmh=190.0)),s,now).map { it.id })
        assertTrue(selectGdacs(listOf(ev(GdacsType.Cyclone,GdacsLevel.Red,kmh=150.0)),s,now).isEmpty())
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
