import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/AppSettingsScreen.kt')
s=p.read_text(encoding='utf-8')
old=r'''        GdacsSwitch(stringResource(R.string.events_gdacs_cyclone),g.cyclone) { GdacsSettings.write(prefs,g.copy(cyclone=it)) }'''
new=r'''        GdacsSwitch(stringResource(R.string.alert_hazard_tsunami),g.tsunami) { GdacsSettings.write(prefs,g.copy(tsunami=it)) }
        if (g.tsunami) SettingsChoices(minLevel,levels,g.tsunamiLevel) { GdacsSettings.write(prefs,g.copy(tsunamiLevel=it)) }
'''+old
assert s.count(old)==1,s.count(old)
p.write_text(s.replace(old,new),encoding='utf-8')
print('p124 applied')
