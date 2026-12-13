import sys
T='app/src/test/java/sk/perun/weather/ui/GdacsDetailTest.kt'
old='assertEquals("500 km S \\u00b7 pred 1 h",gdacsSubtitle('
new='assertEquals("500 km S \\u00b7 Brazil \\u00b7 pred 1 h",gdacsSubtitle('
with open(T,encoding='utf-8') as fh: s=fh.read()
if s.count(old)!=1:
    print('NOTHING WRITTEN: expected once, found',s.count(old)); sys.exit(1)
with open(T,'w',encoding='utf-8',newline='\n') as fh: fh.write(s.replace(old,new))
print('wrote',T)
