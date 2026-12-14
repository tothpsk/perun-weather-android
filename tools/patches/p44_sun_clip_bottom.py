import sys
G='app/src/main/java/sk/perun/weather/ui/OverviewTileGraphics.kt'
with open(G,encoding='utf-8') as fh: s=fh.read()
old='                clipRect(0f,0f,w,base) {\n'
new='                // Only the horizon cuts the Sun off: the glow at the ends of the arc reaches past the sides of the drawing.\n                clipRect(-w,-size.height,2*w,base) {\n'
if s.count(old)!=1:
    print('NOTHING WRITTEN: expected 1, found %d'%s.count(old)); sys.exit(1)
with open(G,'w',encoding='utf-8',newline='\n') as fh: fh.write(s.replace(old,new))
print('wrote',G)
