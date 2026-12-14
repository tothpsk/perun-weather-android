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
O="app/src/main/java/sk/perun/weather/ui/Overview.kt"
S="app/src/main/res/values/strings_aurora.xml"
E="app/src/main/res/values-en/strings_aurora.xml"
edit(A,"import androidx.compose.ui.graphics.Color\n","import androidx.compose.ui.geometry.CornerRadius\nimport androidx.compose.ui.graphics.Brush\nimport androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.SolidColor\n")
tail(A,"/** The aurora of the tile, variant A","/** The aurora colours of the glyph when there is a chance: green at the ribbon, through teal to violet at the tips of the rays. */\ninternal val AuroraGlow=listOf(Color(0xFFB47CFF),Color(0xFF3FD8D0),Color(0xFF5CF2A0))\nprivate val AuroraOff=Color(0xFF8A94A6)\nprivate val AuroraScaleOff=Color(0xFF4B586C)\n\n/** The aurora of the tile, variant A: a wavy ribbon in the 24 grid with rays of different lengths rising from it; in one brush. */\n@Composable internal fun AuroraGlyph(brush:Brush,size:Dp) {\n    Canvas(Modifier.size(size)) {\n        val k=this.size.minDimension/24f\n        val line=GlyphLine*k\n        val ribbon=Path()\n        fun y(x:Float)=17f-2.2f*sin(((x-3f)/18f)*1.6f*PI.toFloat())\n        var x=3f\n        ribbon.moveTo(x*k,y(x)*k)\n        while(x<21f) { x=minOf(21f,x+0.5f);ribbon.lineTo(x*k,y(x)*k) }\n        drawPath(ribbon,brush,style=Stroke(line,cap=StrokeCap.Round,join=StrokeJoin.Round))\n        val rays=listOf(4.4f to 9f,7.6f to 7f,10.8f to 10f,13.9f to 6f,17f to 8f,19.9f to 5f)\n        for((rx,len) in rays) drawLine(brush,Offset(rx*k,(y(rx)-line/k/2f)*k),Offset(rx*k,(y(rx)-len)*k),line,StrokeCap.Round)\n    }\n}\n\n/**\n * 64 x 40 dp as the UV and air quality tiles: the aurora 26 dp high, 4 dp, the Kp scale 0 to 9, 10 dp high with round ends, in the NOAA colours.\n * The white mark is the Kp the place needs, the dot the Kp now. Without a chance the glyph and the scale are grey.\n */\n@Composable internal fun TkAuroraGraphic(kp:Int,needed:Int,chance:Boolean) {\n    Column(Modifier.width(64.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {\n        AuroraGlyph(if(chance) Brush.verticalGradient(AuroraGlow) else SolidColor(AuroraOff),26.dp)\n        Canvas(Modifier.fillMaxWidth().height(10.dp)) {\n            val r=size.height/2f\n            val stops=(0..9).flatMap { i -> val c=if(chance) kpColor(i) else AuroraScaleOff;listOf(i/10f to c,(i+1)/10f-0.0001f to c) }.toTypedArray()\n            drawRoundRect(brush=Brush.horizontalGradient(*stops),cornerRadius=CornerRadius(r,r))\n            val x=(r+(size.width-2*r)*kp/9f)\n            if(needed<=9) { val nx=r+(size.width-2*r)*needed/9f;drawLine(Color.White,Offset(nx,-1.dp.toPx()),Offset(nx,size.height+1.dp.toPx()),1.5.dp.toPx(),StrokeCap.Round) }\n            drawCircle(Color.White,r,Offset(x,size.height/2f))\n            drawCircle(if(chance) kpColor(kp) else AuroraOff,r-1.5.dp.toPx(),Offset(x,size.height/2f))\n        }\n    }\n}\n")
edit(O,"TkAuroraGraphic(k,need,if(block==null) kpColor(k) else ForecastMuted)","TkAuroraGraphic(k,need,block==null)")
edit(O,"Text(k.toString(),fontSize=24.sp,fontWeight=FontWeight.SemiBold,color=kpColor(k),","Text(k.toString(),fontSize=24.sp,fontWeight=FontWeight.SemiBold,color=if(block==null) kpColor(k) else ForecastMuted,")
string(S,"aurora_state_weak","Bez \u0161ance pre toto miesto")
string(E,"aurora_state_weak","No chance for this place")
string(S,"aurora_state_day","Bez \u0161ance pre toto miesto")
string(E,"aurora_state_day","No chance for this place")
string(S,"aurora_state_clouds","Bez \u0161ance pre toto miesto")
string(E,"aurora_state_clouds","No chance for this place")
string(S,"aurora_help","Planet\u00e1rny index Kp (0 a\u017e 9) z NOAA SWPC v aktu\u00e1lnom 3-hodinovom \u00faseku, zaokr\u00fahlen\u00fd na cel\u00e9 \u010d\u00edslo. Biela ryska na stupnici je Kp potrebn\u00e9 pre toto miesto: odhad z geomagnetickej \u0161\u00edrky, asi (66 \u2212 geomagnetick\u00e1 \u0161\u00edrka) / 2; biela bodka je Kp teraz. \u017diaru mo\u017eno vidie\u0165, ke\u010f Kp dosiahne potrebn\u00fa hodnotu, je tma (slnko aspo\u0148 6\u00b0 pod obzorom) a nie je zamra\u010den\u00e9. Ke\u010f nie\u010do z toho ch\u00fdba, je bez \u0161ance: bodka, \u010d\u00edslo, stupnica aj \u017eiara s\u00fa siv\u00e9 a pod \u010d\u00edslom je d\u00f4vod. Pri \u0161anci maj\u00fa \u010d\u00edslo a stupnica farby NOAA a \u017eiara sa roz\u017eiari zeleno a\u017e fialovo.")
string(E,"aurora_help","The planetary Kp index (0 to 9) of NOAA SWPC in the current 3-hour block, rounded to a whole number. The white mark on the scale is the Kp this place needs: an estimate from the geomagnetic latitude, about (66 \u2212 geomagnetic latitude) / 2; the white dot is the Kp now. The aurora can be seen when Kp reaches that value, it is dark (the Sun at least 6\u00b0 below the horizon) and it is not overcast. When any of this is missing there is no chance: the dot, the number, the scale and the aurora are grey and the reason is under the number. With a chance the number and the scale have the NOAA colours and the aurora lights up green to violet.")
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
