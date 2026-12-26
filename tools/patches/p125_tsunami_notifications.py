import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:80])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
U='app/src/main/java/sk/perun/weather/ui/'
edit(U+'NearbyNotify.kt',[
(r'''    const val GdacsCyclone="nb_gdacs_tc"''',r'''    const val GdacsCyclone="nb_gdacs_tc"
    const val GdacsTsunami="nb_gdacs_tw"'''),
(r'''    val GdacsMetrics=listOf(GdacsVolcano,GdacsFlood,GdacsCyclone)''',r'''    val GdacsMetrics=listOf(GdacsVolcano,GdacsFlood,GdacsCyclone,GdacsTsunami)'''),
(r'''NearbyRules.GdacsVolcano,NearbyRules.GdacsFlood,NearbyRules.GdacsCyclone ->gdacsRuleLabel(r)''',r'''NearbyRules.GdacsVolcano,NearbyRules.GdacsFlood,NearbyRules.GdacsCyclone,NearbyRules.GdacsTsunami ->gdacsRuleLabel(r)'''),
(r'''GdacsType.Cyclone in types,tsunami=false)''',r'''GdacsType.Cyclone in types,tsunami=GdacsType.Tsunami in types)'''),
(r'''NearbyRules.GdacsCyclone ->GdacsType.Cyclone; else ->null }''',r'''NearbyRules.GdacsCyclone ->GdacsType.Cyclone; NearbyRules.GdacsTsunami ->GdacsType.Tsunami; else ->null }'''),
(r'''uiText(R.string.nt_nb_gdacs_level_line,uiText(gdacsLevelName(e.level)))''',r'''(e.tsunami?.event?.ifBlank { null } ?: uiText(R.string.nt_nb_gdacs_level_line,uiText(gdacsLevelName(e.level))))'''),
(r'''uiText(R.string.nt_nb_gdacs_source)''',r'''(e.tsunami?.issuer?.ifBlank { null } ?: if (e.tsunami!=null) LibreWxrSource else uiText(R.string.nt_nb_gdacs_source))'''),
])
edit(U+'Notifications.kt',[
(r'''        RuleMetric(NearbyRules.GdacsCyclone,K_NEARBY,G_NEARBY,0,0.0) {uiText(R.string.events_gdacs_cyclone)},''',r'''        RuleMetric(NearbyRules.GdacsCyclone,K_NEARBY,G_NEARBY,0,0.0) {uiText(R.string.events_gdacs_cyclone)},
        RuleMetric(NearbyRules.GdacsTsunami,K_NEARBY,G_NEARBY,0,0.0) {uiText(R.string.alert_hazard_tsunami)},'''),
(r'''NearbyRules.GdacsVolcano,NearbyRules.GdacsFlood,NearbyRules.GdacsCyclone->NotifyRule(''',r'''NearbyRules.GdacsVolcano,NearbyRules.GdacsFlood,NearbyRules.GdacsCyclone,NearbyRules.GdacsTsunami->NotifyRule('''),
])
print('p125 applied')
