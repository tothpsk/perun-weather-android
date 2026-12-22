from pathlib import Path
u=Path('app/src/main/java/sk/perun/weather/ui')
def sub(p,a,b):
    s=p.read_bytes().decode('utf8')
    assert s.count(a)==1,(p.name,a)
    p.write_bytes(s.replace(a,b).encode('utf8'))
sub(u/'Overview.kt','FeelsRow(w.apparent,w.temperature,u,{ navigation.openForecast("apparent") },onHelp)','FeelsRow(w.apparent,w.temperature,u,{ navigation.openForecast("temperature") },onHelp)')
sub(u/'ForecastScreen.kt',';"apparent"->FV.Feels','')
sub(u/'PerunApp.kt','chart in setOf("temperature","apparent",','chart in setOf("temperature",')
sub(Path('CHANGELOG.md'),'- Now: a tap on the temperature opens the Forecast screen on the temperature, and a tap on the feels-like temperature on the feels-like temperature. Before, both opened the parameter shown last.','- Now: a tap on the temperature or on the feels-like temperature opens the Forecast screen with the temperature parameter active.')
