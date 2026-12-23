import pathlib
B='app/src/main/java/sk/perun/weather/ui/'
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit(B+'NearbyNotify.kt',[
    ('(level.coerceIn(1,2)+10*category.coerceIn(0,5)).toDouble()','(level.coerceIn(0,2)+10*category.coerceIn(0,5)).toDouble()'),
    ('/** Minimum level of a rule: 1 orange, 2 red. */','/** Minimum level of a rule: 0 green, 1 orange, 2 red. */'),
    ('(r.threshold.roundToInt()%10).coerceIn(1,2)','(r.threshold.roundToInt()%10).coerceIn(0,2)'),
])
p.write_text(s,encoding='utf-8')
print('patched NearbyNotify.kt')
p,s=edit(B+'Notifications.kt',[
    ('PerunChips(listOf(uiText(R.string.events_gdacs_level_orange),uiText(R.string.events_gdacs_level_red)),(gdacsLevel-1).coerceIn(0,1),{ gdacsLevel=it+1 })','PerunChips(listOf(uiText(R.string.events_gdacs_level_green),uiText(R.string.events_gdacs_level_orange),uiText(R.string.events_gdacs_level_red)),gdacsLevel.coerceIn(0,2),{ gdacsLevel=it })'),
])
p.write_text(s,encoding='utf-8')
print('patched Notifications.kt')
