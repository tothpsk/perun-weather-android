import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/BackgroundRefresh.kt')
s=p.read_text(encoding='utf-8')
def sub(old,new):
    global s
    assert s.count(old)==1,(old,s.count(old))
    s=s.replace(old,new)
sub('import androidx.work.Constraints\n','import androidx.work.BackoffPolicy\nimport androidx.work.Constraints\n')
sub('val request=PeriodicWorkRequestBuilder<RefreshWorker>(minutes.toLong(),TimeUnit.MINUTES).setConstraints(constraints).build()','val request=PeriodicWorkRequestBuilder<RefreshWorker>(minutes.toLong(),TimeUnit.MINUTES).setConstraints(constraints).setBackoffCriteria(BackoffPolicy.LINEAR,10,TimeUnit.MINUTES).build()')
sub('putString("lastSkipReason",it).apply();return Result.success() }','putString("lastSkipReason",it).apply();return Result.retry() }')
sub('                    val overview=loadOverview(l,src.alertSource,src.weatherModel)\n','                    val overview=loadOverview(l,src.alertSource,src.weatherModel)\n                    // Offline, the old copy from the disk comes instead of the network: not a refresh, so no success and no notices over old data.\n                    check(java.time.Duration.between(overview.time.atZone(overview.zone).toInstant(),java.time.Instant.now())<java.time.Duration.ofHours(2)) { "stale" }\n')
p.write_text(s,encoding='utf-8')
print('p133 applied')
