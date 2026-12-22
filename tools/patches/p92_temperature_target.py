from pathlib import Path
u=Path('app/src/main/java/sk/perun/weather/ui')
def sub(p,a,b):
    s=p.read_bytes().decode('utf8')
    assert s.count(a)==1,(p.name,a)
    p.write_bytes(s.replace(a,b).encode('utf8'))
sub(u/'ForecastScreen.kt','"aurora"->FV.Aurora;else->LastForecastMode','"aurora"->FV.Aurora;"temperature"->FV.Temp;"apparent"->FV.Feels;else->LastForecastMode')
sub(u/'PerunApp.kt','chart in setOf("temperature","uv",','chart in setOf("temperature","apparent","uv",')
sub(u/'Overview.kt','FeelsRow(w.apparent,w.temperature,u,{ navigation.openForecast("temperature") },onHelp)','FeelsRow(w.apparent,w.temperature,u,{ navigation.openForecast("apparent") },onHelp)')
sub(Path('CHANGELOG.md'),'- Day by hours widget: it shows how old','''- Now: a tap on the temperature opens the Forecast screen on the temperature, and a tap on the feels-like temperature on the feels-like temperature. Before, both opened the parameter shown last.
- Day by hours widget: it shows how old''')
