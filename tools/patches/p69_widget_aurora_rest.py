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
W=U+'Widgets.kt'; C=U+'ClockWidgets.kt'; D=U+'DayWidget.kt'; M=U+'MeteogramChart.kt'
edit(W,r'''val extras=listOf("none")+(if(kind.endsWith(".ClockWidget")) Notifier.CurrentOptions else options)''',r'''val extras=listOf("none")+options''')
edit(C,r'''val extra=w.extra.takeIf { it!="none" && it in Notifier.CurrentOptions }''',r'''val extra=w.extra.takeIf { it!="none" && it in PerunWidgets.ParamOptions }''')
edit(C,r'''Notifier.paramLabel(extraKey)''',r'''widgetParamLabel(extraKey)''',2)
edit(C,r'''val icon=if(key=="rain" && WidgetRender.snowing(d)) "snow" else key''',r'''val icon=widgetCellKey(key,d)''')
edit(D,r'''internal val DayWidgetRows=listOf("temp","rain","prob","wind","gust","direction","cloud","uv","humidity","dew","visibility","pressure")''',r'''internal val DayWidgetRows=listOf("temp","rain","prob","wind","gust","direction","cloud","uv","humidity","dew","visibility","pressure","aurora")''')
edit(D,r'''?: return DayWidgetRows).split(",")''',r'''?: return DayWidgetRows.filter { it!="aurora" }).split(",")''')
edit(D,r'''val chosen=rows(c,id)''',r'''val chosen=rows(c,id).filter { it!="aurora" || (l!=null && auroraEnabled(l,LocationSourceStore(c).read(l))) }''')
edit(D,r'''val key=RowKey.getValue(row)''',r'''val key=RowKey[row] ?: ""''')
edit(D,r'''if(row=="direction") {''',r'''if(row=="aurora") {
                // The Kp of NOAA for every hour: a bar up to Kp 9 in the colour of the scale where there is a chance to see the aurora or the Kp is 5 and more, grey otherwise; the aurora under the hours with a chance.
                val kp=cachedAuroraKp()
                val known=lat.isFinite() && lon.isFinite()
                val need=if(known) neededKp(lat,lon) else 10
                val ms=min(10*dn,rh*.32f).roundToInt().coerceAtLeast(6)
                val base=y1-ms-2*dn;val topY=y0+11*dn;val room=(base-topY).coerceAtLeast(1f)
                val barW=(x(day.start+3600)-x(day.start))*.7f
                day.hours.forEach { h ->
                    val k=kp?.at(Instant.ofEpochSecond(h.time))?.let { kpInt(it.kp) } ?: return@forEach
                    val sun=if(known) runCatching { SunMoonMath.position(Instant.ofEpochSecond(h.time),lat,lon).sun }.getOrDefault(0.0) else 0.0
                    val chance=auroraBlock(k,need,sun,h.v("cloud_cover"))==null
                    val tone=if(chance || k>=5) kpColor(k).toArgb() else Muted
                    val bh=(room*k/9f).coerceAtLeast(dn)
                    rect(tone,(x(h.time)-barW/2).coerceAtLeast(left),base-bh,(x(h.time)+barW/2).coerceAtMost(right),base)
                    if(chance) cv.drawBitmap(auroraIconBitmap(true,0,ms),(x(h.time)-ms/2f).coerceIn(left,(right-ms).coerceAtLeast(left)),y1-ms-dn,null)
                    if(hourOf(h)%3==0) { val s=k.toString();p.style=Paint.Style.FILL;p.color=tone;cv.drawText(s,x(h.time).coerceIn(left,(right-p.measureText(s)).coerceAtLeast(left)),y0+10*dn,p) }
                }
                return@forEachIndexed
            }
            if(row=="direction") {''')
edit(D,r'''"dew"->R.string.ui_rosny_bod_6caea4c6;"visibility"->R.string.ui_viditelnost_7f90db41;else->R.string.ui_tlak_vzduchu_cc4c1846''',r'''"dew"->R.string.ui_rosny_bod_6caea4c6;"visibility"->R.string.ui_viditelnost_7f90db41;"aurora"->R.string.tile_aurora;else->R.string.ui_tlak_vzduchu_cc4c1846''')
edit(D,r'''try { DayWidgets.draw(c,id) } catch(e:CancellationException) { throw e } catch(e:Exception) { }''',r'''if(l!=null && "aurora" in DayWidgets.rows(c,id) && auroraEnabled(l,LocationSourceStore(c).read(l))) withContext(Dispatchers.IO) { runCatching { loadKp() } }
                try { DayWidgets.draw(c,id) } catch(e:CancellationException) { throw e } catch(e:Exception) { }''')
edit(W,r'''"gust","direction","pressure","uv","visibility")''',r'''"gust","direction","pressure","uv","visibility","aurora")''')
edit(W,r'''"direction"->uiText(R.string.wg_param_direction)''',r'''"direction"->uiText(R.string.wg_param_direction)
    "aurora"->uiText(R.string.tile_aurora)''')
edit(W,r'''if("aurora" in cfg.params || cfg.extra=="aurora") WidgetAurora.prepare(l,auroraEnabled(l,sources.read(l)),data.first)''',r'''if("aurora" in cfg.params || cfg.extra=="aurora") WidgetAurora.prepare(l,auroraEnabled(l,sources.read(l)),data.first)
                if("aurora" in cfg.meteo && auroraEnabled(l,sources.read(l))) withContext(Dispatchers.IO) { runCatching { loadKp() } }''')
edit(W,r'''meteogramBitmap(c,d,u,w.hours,w.meteo,pal.muted,pal.dark,cw,ch,more)''',r'''meteogramBitmap(c,d,u,w.hours,w.meteo.filter { it!="aurora" || auroraEnabled(l,LocationSourceStore(c).read(l)) },pal.muted,pal.dark,cw,ch,more)''')
edit(M,r'''own.forEach { if(left.size<=right.size) left+=it else right+=it }''',r'''// The Kp of NOAA on an axis of its own, 0 to 12 in steps of 3, from the cache only; the widget worker keeps the cache fresh.
    if("aurora" in show) {
        val kp=cachedAuroraKp()
        if(kp!=null) {
            val values=s.map { h -> kp.at(h.time.atZone(d.zone).toInstant())?.kp ?: Double.NaN }
            if(values.any { it.isFinite() }) own+=MeteoAxis("aurora",0xFF5CF2A0.toInt(),0.0,3.0,0,"",listOf(MeteoLine("aurora",0xFF5CF2A0.toInt(),values,false,1.8f*dn)))
        }
    }
    own.forEach { if(left.size<=right.size) left+=it else right+=it }''')
files[U+'DayAurora.kt']=r'''package sk.perun.weather.ui

import java.time.Instant

/** The Kp list from the cache only, without the network: the Day by hours widget is drawn also where the network is not allowed (the day arrows); the worker keeps the cache fresh. */
internal fun cachedAuroraKp():AuroraKp? =
    NetCache.read(KpUrl,6*3600L)?.let { b -> runCatching { AuroraKp(parseKp(String(b,Charsets.UTF_8)),Instant.now()) }.getOrNull() }?.takeIf { it.points.isNotEmpty() }
'''
if errors:
    print('NOTHING WRITTEN, %d problems:'%len(errors))
    for e in errors: print(' -',e)
    sys.exit(1)
for path,s in files.items():
    with open(path,'w',encoding='utf-8',newline='\n') as fh: fh.write(s)
    print('wrote',path)
