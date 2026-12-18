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
S="app/src/main/res/values/strings_aurora.xml"
E="app/src/main/res/values-en/strings_aurora.xml"
edit(A,"val c=if(chance) kpColor(i) else AuroraScaleOff","val c=if(chance || i>=5) kpColor(i) else AuroraScaleOff")
edit(A,"Without a chance the glyph and the scale are grey.","Without a chance the glyph and the Kp 0 to 4 part of the scale are grey; G1 to G5 keep their colours.")
string(S,"aurora_help","Planet\u00e1rny index Kp (0 a\u017e 9) z NOAA SWPC v aktu\u00e1lnom 3-hodinovom \u00faseku, zaokr\u00fahlen\u00fd na cel\u00e9 \u010d\u00edslo. Biela ryska na stupnici je Kp potrebn\u00e9 pre toto miesto: odhad z geomagnetickej \u0161\u00edrky, asi (66 \u2212 geomagnetick\u00e1 \u0161\u00edrka) / 2; biela bodka je Kp teraz. \u017diaru mo\u017eno vidie\u0165, ke\u010f Kp dosiahne potrebn\u00fa hodnotu, je tma (slnko aspo\u0148 6\u00b0 pod obzorom) a nie je zamra\u010den\u00e9. Ke\u010f nie\u010do z toho ch\u00fdba, je bez \u0161ance: bodka, \u010d\u00edslo, \u017eiara a zelen\u00e1 \u010das\u0165 stupnice (Kp 0\u20134) s\u00fa siv\u00e9 a pod \u010d\u00edslom je d\u00f4vod; farby b\u00farok G1 a\u017e G5 zost\u00e1vaj\u00fa. Pri \u0161anci maj\u00fa \u010d\u00edslo a stupnica farby NOAA a \u017eiara sa roz\u017eiari zeleno a\u017e fialovo.")
string(E,"aurora_help","The planetary Kp index (0 to 9) of NOAA SWPC in the current 3-hour block, rounded to a whole number. The white mark on the scale is the Kp this place needs: an estimate from the geomagnetic latitude, about (66 \u2212 geomagnetic latitude) / 2; the white dot is the Kp now. The aurora can be seen when Kp reaches that value, it is dark (the Sun at least 6\u00b0 below the horizon) and it is not overcast. When any of this is missing there is no chance: the dot, the number, the aurora and the green part of the scale (Kp 0\u20134) are grey and the reason is under the number; the storm colours G1 to G5 stay. With a chance the number and the scale have the NOAA colours and the aurora lights up green to violet.")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
