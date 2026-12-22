from pathlib import Path
u=Path('app/src/main/java/sk/perun/weather/ui')
def sub(p,a,b):
    s=p.read_text(encoding='utf8')
    assert s.count(a)==1,(p.name,a)
    p.write_text(s.replace(a,b),encoding='utf8')
n=u/'NetCache.kt'
sub(n,'    @Volatile var staleSeconds:Long=6*3600\n','''    @Volatile var staleSeconds:Long=6*3600
    const val StaleOpenMeteo=48*3600L
    const val StaleEvents=24*3600L
    const val StaleSpace=48*3600L
    const val StaleGdacs=48*3600L
    private const val KeepDays=7L
    private const val MaxBytes=60L*1024*1024
    /** The one place that says how long a response is shown when the network fails; alert feeds never (0), an old list is not shown as current. */
    fun staleFor(url:String):Long = when {
        alertUrl(url) -> 0L
        eventUrl(url) -> StaleEvents
        else -> maxOf(staleSeconds,StaleOpenMeteo)
    }
''')
sub(n,'''    fun install(cacheDir:File) { dir=File(cacheDir,"net").apply { mkdirs() };runCatching { val limit=System.currentTimeMillis()-2*86400_000L;dir?.listFiles()?.forEach { if(it.lastModified()<limit) it.delete() } } }''','''    fun install(cacheDir:File) {
        dir=File(cacheDir,"net").apply { mkdirs() }
        runCatching { val limit=System.currentTimeMillis()-KeepDays*86400_000L;dir?.listFiles()?.forEach { if(it.lastModified()<limit) it.delete() } }
        runCatching { var total=0L;dir?.listFiles()?.sortedByDescending { it.lastModified() }?.forEach { total+=it.length();if(total>MaxBytes) it.delete() } }
    }''')
sub(u/'OverviewData.kt','''        if (cacheable && !NetCache.alertUrl(url) && !NetCache.eventUrl(url)) NetCache.read(url, NetCache.staleSeconds)?.let { return it }''','''        val stale = NetCache.staleFor(url)
        if (cacheable && stale > 0) NetCache.read(url, stale)?.let { return it }''')
sub(u/'Aurora.kt','private const val KpStaleSeconds=6*3600L','private const val KpStaleSeconds=NetCache.StaleSpace')
sub(u/'Gdacs.kt','internal const val GdacsStaleSeconds=6*3600L','internal const val GdacsStaleSeconds=NetCache.StaleGdacs')
sub(Path('CHANGELOG.md'),'## [Unreleased]\n','''## [Unreleased]

### Changed

- Offline: one retention policy for all cached data. The forecast, aurora and GDACS can be shown up to 48 hours after the last successful load when the network fails, earthquakes, fires and fire danger up to 24 hours (before 6 hours, and none for earthquakes, fires and fire danger). Alert feeds are still never shown stale. The cache is kept for 7 days and limited to 60 MB.
''')
