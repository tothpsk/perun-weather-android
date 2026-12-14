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
A="app/src/main/java/sk/perun/weather/ui/Aurora.kt"
H="app/src/main/java/sk/perun/weather/ui/OverviewHelp.kt"
S="app/src/main/res/values/strings_aurora.xml"
E="app/src/main/res/values-en/strings_aurora.xml"
edit(A,"private val AuroraOff=","internal val AuroraOff=")
edit(H,"HelpRow(kpColor(k),label)\n","HelpRow(kpColor(k),label)\n            HelpRow(AuroraOff,uiText(R.string.aurora_state_weak))\n")
string(S,"aurora_day","pr\u00edli\u0161 svetlo")
string(E,"aurora_day","too much light")
string(S,"aurora_state_chance","M\u00f4\u017ee by\u0165 vidite\u013en\u00e1")
string(E,"aurora_state_chance","May be visible")
string(S,"aurora_state_weak","Teraz nie je vidite\u013en\u00e1")
string(E,"aurora_state_weak","Not visible now")
string(S,"aurora_state_day","Teraz nie je vidite\u013en\u00e1")
string(E,"aurora_state_day","Not visible now")
string(S,"aurora_state_clouds","Teraz nie je vidite\u013en\u00e1")
string(E,"aurora_state_clouds","Not visible now")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
