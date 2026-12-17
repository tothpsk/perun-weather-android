import re,sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
U='app/src/main/java/sk/perun/weather/ui/'
out=['=== Widgets.kt from 28000 ===',load(U+'Widgets.kt')[28000:]]
out.append('=== ClockWidgets.kt lines with extra/param ===')
for i,l in enumerate(load(U+'ClockWidgets.kt').split('\n')):
    if 'extra' in l or 'param' in l or 'CurrentOptions' in l: out.append('%d: %s'%(i,l[:300]))
out.append('=== DayWidget.kt lines with fun/RowKey/rows ===')
for i,l in enumerate(load(U+'DayWidget.kt').split('\n')):
    if 'fun ' in l or 'RowKey' in l or 'rows' in l or 'Meteo' in l: out.append('%d: %s'%(i,l[:300]))
g=load(U+'PerunGlyphs.kt');i=g.find('enum class Glyph')
out+=['=== PerunGlyphs.kt ===',g[max(0,i-200):i+3000]]
files['tools/patches/p65_widgets_probe.txt']='\n'.join(out)
with open('tools/patches/p65_widgets_probe.txt','w',encoding='utf-8',newline='\n') as fh: fh.write(files['tools/patches/p65_widgets_probe.txt'])
print('wrote probe',len(files['tools/patches/p65_widgets_probe.txt']))
