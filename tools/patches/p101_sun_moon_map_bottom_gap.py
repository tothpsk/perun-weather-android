import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/SunMoonMap.kt')
s=p.read_text(encoding='utf-8')
old='padding(top=6.dp,bottom=28.dp)'
assert s.count(old)==1,s.count(old)
p.write_text(s.replace(old,'padding(top=6.dp,bottom=23.5.dp)'),encoding='utf-8')
print('patched SunMoonMap.kt')
