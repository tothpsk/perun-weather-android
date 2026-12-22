from pathlib import Path
u=Path('app/src/main/java/sk/perun/weather/ui')
r=Path('app/src/main/res')
def sub(p,a,b):
    s=p.read_bytes().decode('utf8')
    assert s.count(a)==1,(p.name,a)
    p.write_bytes(s.replace(a,b).encode('utf8'))
n=u/'NetCache.kt'
sub(n,'    const val StaleGdacs=48*3600L\n','    const val StaleGdacs=48*3600L\n    const val StaleAlerts=24*3600L\n')
sub(n,'''    fun staleFor(url:String):Long = when {
        alertUrl(url) -> 0L
        eventUrl(url) -> StaleEvents
        else -> maxOf(staleSeconds,StaleOpenMeteo)
    }''','''    fun staleFor(url:String):Long = when {
        alertUrl(url) -> StaleAlerts
        eventUrl(url) -> StaleEvents
        else -> maxOf(staleSeconds,StaleOpenMeteo)
    }''')
sub(n,'    /** Alert feeds are cached only for the fresh period; a stale alert list is never shown when the network fails. */','    /** Alert feeds are kept fresh briefly; stale entries up to [StaleAlerts] serve as offline fallback until expired. */')
sub(Path('CHANGELOG.md'),'- Now: a tap on the temperature or on the feels-like temperature','''- Alerts: when network fails, active warnings loaded in the last 24 hours remain visible until their expiry time instead of disappearing completely.
- Now: a tap on the temperature or on the feels-like temperature''')
