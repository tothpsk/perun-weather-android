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
U='app/src/main/java/sk/perun/weather/ui/'
D=U+'DayWidget.kt'; A=U+'WidgetAurora.kt'
edit(A,r'''"Kp "+it.kp''',r'''it.kp.toString()+" Kp"''')
edit(D,r'''val barW=(x(day.start+3600)-x(day.start))*.7f''',r'''val high=day.hours.mapNotNull { h -> kp?.at(Instant.ofEpochSecond(h.time))?.let { kpInt(it.kp) } }.maxOrNull()?.coerceAtLeast(1) ?: 1
                var prevX=Float.NaN;var prevY=Float.NaN''')
edit(D,r'''                    val bh=(room*k/9f).coerceAtLeast(dn)
                    rect(tone,(x(h.time)-barW/2).coerceAtLeast(left),base-bh,(x(h.time)+barW/2).coerceAtMost(right),base)''',r'''                    val lx=x(h.time);val ly=base-room*k/high
                    p.style=Paint.Style.STROKE;p.strokeWidth=1.4f*dn;p.color=tone
                    if(!prevX.isNaN()) cv.drawLine(prevX,prevY,lx,ly,p)
                    p.style=Paint.Style.FILL;cv.drawCircle(lx,ly,1.3f*dn,p)
                    prevX=lx;prevY=ly''')
edit(D,r'''                }
                return@forEachIndexed
            }
            if(row=="direction") {''',r'''                }
                p.style=Paint.Style.FILL
                return@forEachIndexed
            }
            if(row=="direction") {''')
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
