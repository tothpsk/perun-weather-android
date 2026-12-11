import os,sys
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

# Flood: the type and the note are the line under the title of the detail, the type cell goes away.
# Cyclone: the text of GDACS (with the wind speed) is that line, the type and severity cells go away. A volcano keeps its cells.
G=UI+'Gdacs.kt'
edit(G,'/** The note of a flood: GDACS gives one point for an area. */\ninternal fun gdacsDetailNote(e: GdacsEvent): String? = if (e.type==GdacsType.Flood) uiText(R.string.events_gdacs_flood_note) else null',
r"""/** The wind speed of a cyclone from the number and the unit of GDACS, in the language of the app; null without them. */
internal fun gdacsWindText(e: GdacsEvent): String? =
    e.severityValue?.takeIf { e.type==GdacsType.Cyclone && e.severityUnit.equals("km/h",ignoreCase=true) }?.let { uiText(R.string.events_detail_wind)+": "+it.roundToInt()+" km/h" }
/** A cyclone: the text of GDACS (English), the wind speed added only when the text does not have it. */
internal fun gdacsCycloneLine(e: GdacsEvent): String? {
    val text=e.severity
    val speed=e.severityValue?.roundToInt()?.toString()
    return listOfNotNull(text,gdacsWindText(e)?.takeIf { text==null || speed==null || !text.contains(speed) }).joinToString(" \u00B7 ").ifBlank { null }
}
/** The line under the title of the detail: a flood says its position is a point in an area, a cyclone gives its severity and wind. */
internal fun gdacsDetailNote(e: GdacsEvent): String? = when (e.type) {
    GdacsType.Flood ->uiText(R.string.events_gdacs_flood_note)
    GdacsType.Cyclone ->gdacsCycloneLine(e)
    GdacsType.Volcano ->null
}""")
edit(G,'/** The wind speed of a cyclone from the number and the unit of GDACS, in the language of the app; the English text of GDACS for the rest. */','/** The severity text of GDACS (English) of a volcano; a cyclone has it under the title of the detail. */')
edit(G,'    val wind=e.severityValue?.takeIf { e.type==GdacsType.Cyclone && e.severityUnit.equals("km/h",ignoreCase=true) }\n    return if (wind!=null) EventCell(EventIcon.Level,uiText(R.string.events_detail_wind),wind.roundToInt().toString()+" km/h")\n    else e.severity?.let { EventCell(EventIcon.Level,uiText(R.string.events_detail_severity),it) }',
        '    if (e.type==GdacsType.Cyclone) return null\n    return e.severity?.let { EventCell(EventIcon.Level,uiText(R.string.events_detail_severity),it) }')
edit(G,'        EventCell(gdacsIcon(e.type),uiText(R.string.events_detail_type),uiText(gdacsTypeName(e.type))),','        EventCell(gdacsIcon(e.type),uiText(R.string.events_detail_type),uiText(gdacsTypeName(e.type))).takeIf { e.type==GdacsType.Volcano },')

edit(RES+'values/strings_events.xml','>Poloha je pribli\u017en\u00e1:','>Povode\u0148 \u2013 poloha je pribli\u017en\u00e1:')
edit(RES+'values-en/strings_events.xml','>The position is approximate','>Flood \u2013 the position is approximate')

X=TESTS+'GdacsTextTest.kt'
edit(X,'        assertEquals(listOf("Typ","Krajina","Poloha","Sila"),left.map { it.label })\n'
 '        assertEquals(listOf(EventIcon.Cyclone,EventIcon.Region,EventIcon.Position,EventIcon.Level),left.map { it.icon })\n'
 '        assertEquals("Tropick\u00fd cykl\u00f3n",left[0].value); assertEquals("\u2013",left[1].value)\n'
 '        assertEquals("Intense Tropical Cyclone (maximum wind speed of 243 km/h)",left[3].value)\n',
 '        // The type is the icon and the title of the card; a cyclone has its severity text under the title of the detail.\n'
 '        assertEquals(listOf("Krajina","Poloha"),left.map { it.label })\n'
 '        assertEquals(listOf(EventIcon.Region,EventIcon.Position),left.map { it.icon })\n'
 '        assertEquals("\u2013",left[0].value)\n'
 '        assertEquals("Intense Tropical Cyclone (maximum wind speed of 243 km/h)",gdacsDetailNote(ev(GdacsType.Cyclone,name="BERTRAND-27",severity="Intense Tropical Cyclone (maximum wind speed of 243 km/h)")))\n')
edit(X,'        // Without a severity text there is no severity cell.\n        assertEquals(listOf("Typ","Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood','        // A flood has no type cell either.\n        assertEquals(listOf("Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood')
P=TESTS+'GdacsPlaceTest.kt'
edit(P,'assertEquals(listOf("Typ","Krajina","Lokalita","Poloha"),left.map { it.label })\n        assertEquals("Filip\\u00edny",left[1].value); assertEquals("Legazpi, Bicol",left[2].value)',
        'assertEquals(listOf("Krajina","Lokalita","Poloha"),left.map { it.label })\n        assertEquals("Filip\\u00edny",left[0].value); assertEquals("Legazpi, Bicol",left[1].value)')
edit(P,'assertEquals(listOf("Typ","Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters).first.map { it.label })','assertEquals(listOf("Krajina","Poloha"),gdacsCells(ev(GdacsType.Flood,country="Philippines"),{ it.toString() },letters).first.map { it.label })')
edit(P,'        val wind=gdacsCells(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h",severity="Intense Tropical Cyclone (maximum wind speed of 243 km/h)"),{ it.toString() },letters).first.last()\n'
 '        assertEquals("Max. vietor",wind.label); assertEquals("243 km/h",wind.value)\n'
 '        // Another unit: the text of GDACS as before.\n'
 '        assertEquals("Sila",gdacsCells(ev(GdacsType.Cyclone,name="X",value=67.5,unit="m/s",severity="Storm"),{ it.toString() },letters).first.last().label)\n'
 '        assertNull(gdacsSeverityCell(ev(GdacsType.Cyclone,name="X")))\n',
 '        // A cyclone: the text of GDACS is the line under the title, the wind speed is added only when the text does not have it.\n'
 '        val text="Intense Tropical Cyclone (maximum wind speed of 243 km/h)"\n'
 '        assertEquals(text,gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h",severity=text)))\n'
 '        assertEquals("Storm \\u00b7 Max. vietor: 243 km/h",gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h",severity="Storm")))\n'
 '        assertEquals("Max. vietor: 243 km/h",gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=243.4,unit="km/h")))\n'
 '        assertEquals("Storm",gdacsDetailNote(ev(GdacsType.Cyclone,name="X",value=67.5,unit="m/s",severity="Storm")))\n'
 '        assertNull(gdacsDetailNote(ev(GdacsType.Cyclone,name="X"))); assertNull(gdacsSeverityCell(ev(GdacsType.Cyclone,name="X",severity="Storm")))\n'
 '        // A volcano keeps the type cell and its severity.\n'
 '        assertEquals(listOf("Typ","Krajina","Poloha","Sila"),gdacsCells(ev(GdacsType.Volcano,name="Mayon",country="Philippines",severity="Eruption"),{ it.toString() },letters).first.map { it.label })\n')
edit(P,'assertEquals("Poloha je pribli\\u017en\\u00e1: ide o okolie','assertEquals("Povode\\u0148 \\u2013 poloha je pribli\\u017en\\u00e1: ide o okolie')
if errors:
    print('NOTHING WRITTEN, '+str(len(errors))+' problems:')
    for e in errors: print(' -',e)
    sys.exit(1)
for p,s in files.items():
    with open(p,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',p)
