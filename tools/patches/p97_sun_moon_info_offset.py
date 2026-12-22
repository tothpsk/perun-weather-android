import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/SunMoonMap.kt')
s=p.read_text(encoding='utf-8')
old='offset(y=38.dp)) { info() }'
assert s.count(old)==1,s.count(old)
p.write_text(s.replace(old,'offset(y=34.dp)) { info() }'),encoding='utf-8')
print('patched SunMoonMap.kt')
