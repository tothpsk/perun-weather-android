import re,time,glob,gzip,datetime,urllib.request,urllib.parse
OUT='tools/patches/p25_sources_probe.txt'
U='app/src/main/java/sk/perun/weather/ui/'
out=[]
def w(s=''): out.append(str(s))
def get(url,timeout=40,gz=True):
    t=time.time()
    h={'User-Agent':'PerunWeather-probe (https://github.com/tothpsk/perun-weather-android)','Accept':'*/*'}
    if gz: h['Accept-Encoding']='gzip'
    try:
        r=urllib.request.urlopen(urllib.request.Request(url,headers=h),timeout=timeout)
        raw=r.read(); enc=r.headers.get('Content-Encoding') or '-'
        body=gzip.decompress(raw) if enc=='gzip' else raw
        return time.time()-t,len(raw),len(body),r.status,enc,r.headers.get('Cache-Control') or '-',body
    except Exception as e: return time.time()-t,0,0,repr(e)[:110],'-','-',b''
def run(name,url,n=2):
    for i in range(n):
        s,wire,size,st,enc,cc,b=get(url)
        w('%-34s run%d %6.2fs  wire %8d B  body %8d B  %s  enc=%s  cache=%s'%(name,i+1,s,wire,size,st,enc,cc[:40]))
    return b
now=datetime.datetime.utcnow()
def iso(d): return (now-datetime.timedelta(days=d)).strftime('%Y-%m-%dT%H:%M:%S')
places={'Bratislava':(48.15,17.11),'Papua New Guinea':(-6.3,147.0)}
w('== 1. Earthquakes (radius 1000 km, M2.0, 7 days, as the app asks)')
for nm,(la,lo) in places.items():
    run('EMSC '+nm,'https://www.seismicportal.eu/fdsnws/event/1/query?format=json&lat=%.3f&lon=%.3f&maxradius=%.3f&minmag=2.0&starttime=%s&limit=200'%(la,lo,1000/111.2,iso(7)))
    run('USGS '+nm,'https://earthquake.usgs.gov/fdsnws/event/1/query?format=geojson&latitude=%.3f&longitude=%.3f&maxradiuskm=1000&minmagnitude=2.0&starttime=%s&orderby=time&limit=200'%(la,lo,iso(7)))
run('EMSC Europe box','https://www.seismicportal.eu/fdsnws/event/1/query?format=json&minlat=27&maxlat=72&minlon=-25&maxlon=45&minmag=2.0&starttime=%s'%iso(7))
run('USGS world feed','https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/4.5_week.geojson')
w('\n== 2. Lightning (LibreWXR)')
for nm,(la,lo) in places.items():
    for km in (100,1000,2000):
        run('LibreWXR %s %d km'%(nm,km),'https://api.librewxr.net/v2/lightning?lat=%.4f&lon=%.4f&radius_km=%d&minutes=15&limit=5000'%(la,lo,km),1)
w('\n== 3. Fires (GWIS WFS), box of 1000 km, 3 days, without low confidence')
def fire(la,lo,km,days,count=1000):
    import math
    dla=km/111.2; dlo=km/(111.2*max(.1,math.cos(math.radians(la))))
    b=(max(-90,la-dla),max(-180,lo-dlo),min(90,la+dla),min(180,lo+dlo))
    n=lambda x:'%.4f'%x
    f=('<fes:Filter xmlns:fes="http://www.opengis.net/fes/2.0" xmlns:gml="http://www.opengis.net/gml/3.2"><fes:And>'
       '<fes:BBOX><fes:ValueReference>msGeometry</fes:ValueReference><gml:Envelope srsName="urn:ogc:def:crs:EPSG::4326">'
       '<gml:lowerCorner>%s %s</gml:lowerCorner><gml:upperCorner>%s %s</gml:upperCorner></gml:Envelope></fes:BBOX>'
       '<fes:PropertyIsGreaterThanOrEqualTo><fes:ValueReference>acq_at</fes:ValueReference><fes:Literal>%s</fes:Literal></fes:PropertyIsGreaterThanOrEqualTo>'
       '<fes:PropertyIsNotEqualTo><fes:ValueReference>confidence</fes:ValueReference><fes:Literal>Low</fes:Literal></fes:PropertyIsNotEqualTo>'
       '</fes:And></fes:Filter>')%(n(b[0]),n(b[1]),n(b[2]),n(b[3]),(now-datetime.timedelta(days=days)).strftime('%Y-%m-%d %H:%M:%S'))
    return ('https://maps.effis.emergency.copernicus.eu/gwis?service=WFS&version=2.0.0&request=GetFeature&typeNames=ms:all.hs&count=%d&outputFormat=geojson'
            '&propertyName=id,acq_at,frp,confidence,satellite&sortBy=acq_at%%20DESC&filter='%count)+urllib.parse.quote(f).replace('+','%20')
for nm,(la,lo) in places.items():
    for km,days in ((1000,3),(300,3),(1000,7)):
        b=run('GWIS %s %d km %d d'%(nm,km,days),fire(la,lo,km,days),1)
        m=re.search(rb'"numberMatched"\s*:\s*(\d+)',b); w('    numberMatched %s, features %d'%(m.group(1).decode() if m else '?',b.count(b'"Feature"')))
w('\n== 4. Place names (Nominatim, 1 per second)')
for nm,(la,lo) in places.items():
    run('Nominatim '+nm,'https://nominatim.openstreetmap.org/reverse?lat=%.4f&lon=%.4f&format=jsonv2&zoom=10&addressdetails=1&accept-language=sk'%(la,lo),1); time.sleep(1.2)
w('\n== 5. The code: URLs, caching, timeouts and the order of the loads')
def dump(p,a,b):
    try: L=open(p,encoding='utf-8').read().split('\n')
    except Exception as e: w('!! %s %r'%(p,e)); return
    w('\n==== %s %d-%d (of %d)'%(p,a,min(b,len(L)),len(L)))
    for i in range(a-1,min(b,len(L))): w('%5d|%s'%(i+1,L[i]))
def around(p,pat,before=3,after=20,limit=6):
    try: L=open(p,encoding='utf-8').read().split('\n')
    except Exception as e: w('!! %s %r'%(p,e)); return
    n=0
    for i,l in enumerate(L):
        if re.search(pat,l):
            n+=1
            if n>limit: return
            dump(p,max(1,i+1-before),i+1+after)
around(U+'Lightning.kt',r'LightningBase|fun loadLightning|CacheSeconds',2,14)
around(U+'NearbyEvents.kt',r'fun loadNearby|fun quakeUrl|CacheSeconds|WorldUrl',2,22)
around(U+'Fires.kt',r'FireCacheSeconds|FireLimit *=|fun fireQueryStart',1,6)
around(U+'QuakePlaces.kt',r'fun resolve|Thread.sleep|delay\(|1100|1000L',3,25,3)
around(U+'AlertsScreen.kt',r'LaunchedEffect\(location|loadNearby\(|loadLightning\(|loadFires\(|loadGdacs\(',4,18,8)
around(U+'OverviewData.kt',r'fun fetchBytes|private fun fetchNetwork|NetCache\.',3,18,4)
open(OUT,'w',encoding='utf-8').write('\n'.join(out)+'\n')
print('wrote',OUT,len(out))
