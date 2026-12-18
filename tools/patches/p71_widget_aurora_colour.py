import sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new,n=1):
    s=load(path)
    if new in s: return
    k=s.count(old)
    if k!=n: errors.append('%s: expected %d, found %d: %s'%(path,n,k,old[:100])); return
    files[path]=s.replace(old,new)
D='app/src/main/java/sk/perun/weather/ui/DayWidget.kt'
edit(D,r'''val tone=if(chance || k>=5) kpColor(k).toArgb() else Muted''',r'''val tone=kpColor(k).toArgb()''')
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
