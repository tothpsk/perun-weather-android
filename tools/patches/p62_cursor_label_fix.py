import re,sys
files={}; errors=[]
def load(p):
    if p not in files:
        with open(p,encoding='utf-8') as fh: files[p]=fh.read()
    return files[p]
def edit(path,old,new):
    s=load(path); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:100])); return
    files[path]=s.replace(old,new)
def tail(path,start,new):
    s=load(path)
    if s.count(start)!=1: errors.append('%s: start not found once'%path); return
    files[path]=s[:s.find(start)]+new
def string(path,name,value):
    s=load(path);pat=r'(<string name="%s">)[^<]*(</string>)'%name
    if len(re.findall(pat,s))!=1: errors.append('%s: %s not found'%(path,name)); return
    files[path]=re.sub(pat,lambda m:m.group(1)+value+m.group(2),s)
def append(path,text):
    files[path]=load(path)+text
def before_last(path,marker,text):
    s=load(path);i=s.rfind(marker)
    if i<0: errors.append('%s: %s not found'%(path,marker)); return
    files[path]=s[:i]+text+s[i:]
def append(path,text):
    files[path]=load(path)+text
P="app/src/main/java/sk/perun/weather/ui/ForecastScreen.kt"
s=load(P)
n=s.count(".lowercase(appLocale)")
s=s.replace(".lowercase(appLocale)",".lowercase(appLocale())")
print("appLocale fixed:",n)
lines=s.split("\n")
for i,l in enumerate(lines):
    if "if(v==FV.Direction) return number(h)" in l and i+1<len(lines) and "return value(v,h.v(row.key),u).trim()" in lines[i+1]:
        nxt=lines[i+1];lines[i]=nxt[:len(nxt)-len(nxt.lstrip())]+l.strip();print("indent fixed at line",i+1)
for i in range(555,min(572,len(lines))): print(i+1,repr(lines[i][:200]))
files[P]="\n".join(lines)
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
