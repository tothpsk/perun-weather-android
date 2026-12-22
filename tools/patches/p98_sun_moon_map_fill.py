import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/SunMoonMap.kt')
s=p.read_text(encoding='utf-8')
old='BoxWithConstraints(Modifier.aspectRatio(2f).clipToBounds())'
assert s.count(old)==1,s.count(old)
p.write_text(s.replace(old,'BoxWithConstraints(Modifier.fillMaxSize().clipToBounds())'),encoding='utf-8')
print('patched SunMoonMap.kt')
