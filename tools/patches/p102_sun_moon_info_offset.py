import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/SunMoonMap.kt')
s=p.read_text(encoding='utf-8')
old='Modifier.align(Alignment.BottomEnd).offset(y=34.dp)'
assert s.count(old)==1,s.count(old)
p.write_text(s.replace(old,'Modifier.align(Alignment.BottomEnd).offset(y=29.5.dp)'),encoding='utf-8')
print('patched SunMoonMap.kt')
