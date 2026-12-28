import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/Overview.kt')
s=p.read_text(encoding='utf-8')
def sub(old,new):
    global s
    assert s.count(old)==1,(old,s.count(old))
    s=s.replace(old,new)
sub('private const val MarineWaitMillis=3000L\n','private const val MarineWaitMillis=3000L\n// A failed load, or an answer that is only the old copy from the disk, is tried again after these delays.\nprivate val RetryDelaysMillis=longArrayOf(5_000L,15_000L,45_000L)\n')
sub('    var loadedAt by remember(location,model,alertSource) { mutableLongStateOf(0L) }\n','    var loadedAt by remember(location,model,alertSource) { mutableLongStateOf(0L) }\n    var lagging by remember(location,model,alertSource) { mutableStateOf(false) }\n    var retries by remember(location,model,alertSource) { mutableIntStateOf(0) }\n')
sub('    LaunchedEffect(resumedAt) { if(!loading && loadedAt>0L && resumedAt-loadedAt>ResumeRefreshMillis) refresh++ }\n','    LaunchedEffect(resumedAt) { if(!loading && ((loadedAt>0L && resumedAt-loadedAt>ResumeRefreshMillis) || failed || lagging)) { retries=0;refresh++ } }\n')
sub('                loadedAt=System.currentTimeMillis()\n                failed=false\n','                loadedAt=System.currentTimeMillis()\n                failed=false\n                lagging=java.time.Duration.between(weather.time.atZone(weather.zone).toInstant(),Instant.now())>=java.time.Duration.ofHours(2)\n                if(!lagging) retries=0\n')
sub('    // Fire danger of the tile: the same cached days as the Alerts tab (EFFIS, per place and day).\n','    // The network may not be ready when the app opens: the load then fails, or the old copy from the disk comes (its time is old). Try again a few times.\n    LaunchedEffect(failed,lagging,loading,retries) {\n        if((failed || lagging) && !loading && retries<RetryDelaysMillis.size) {\n            delay(RetryDelaysMillis[retries])\n            retries++\n            refresh++\n        }\n    }\n    // Fire danger of the tile: the same cached days as the Alerts tab (EFFIS, per place and day).\n')
sub('onRefresh={ if(!loading) { NetCache.invalidate();loading=true;refresh++ } }','onRefresh={ if(!loading) { NetCache.invalidate();retries=0;loading=true;refresh++ } }')
p.write_text(s,encoding='utf-8')
print('p132 applied')
