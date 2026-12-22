import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/SunMoonMap.kt')
s=p.read_text(encoding='utf-8')
old='Box(modifier.padding(bottom=28.dp),contentAlignment'
assert s.count(old)==1,s.count(old)
p.write_text(s.replace(old,'Box(modifier.padding(top=6.dp,bottom=28.dp),contentAlignment'),encoding='utf-8')
print('patched SunMoonMap.kt')
