import sys
p='app/src/main/java/sk/perun/weather/ui/EventsMap.kt'
s=open(p,encoding='utf-8').read()
old='.put("lang",appLocale.toLanguageTag())'
if s.count(old)!=1:
    print('NOTHING WRITTEN: found %d'%s.count(old)); sys.exit(1)
open(p,'w',encoding='utf-8',newline='\n').write(s.replace(old,'.put("lang",appLocale().toLanguageTag())'))
print('wrote',p)
