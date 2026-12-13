import json,re,glob,urllib.request
OUT='tools/patches/p30_temp_probe.txt'
out=[]
def w(s=''): out.append(str(s))
CUR='temperature_2m,apparent_temperature,is_day,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation,rain,showers,snowfall,uv_index,precipitation_probability'
HOUR='temperature_2m,apparent_temperature,weather_code,precipitation,relative_humidity_2m,dew_point_2m'
points={'Diego Garcia':(-7.31,72.41),'BERTRAND area':(-13.14,70.44),'Chagos north':(-5.3,72.0)}
models=['best_match','ecmwf_ifs025','gfs_seamless','icon_seamless','meteofrance_seamless','jma_seamless','ukmo_seamless','gem_seamless']
for nm,(la,lo) in points.items():
    w('\n== %s %.2f,%.2f'%(nm,la,lo))
    for m in models:
        q='https://api.open-meteo.com/v1/forecast?latitude=%s&longitude=%s&timezone=auto'%(la,lo)+('' if m=='best_match' else '&models='+m)
        q+='&forecast_days=2&temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm&current='+CUR+'&hourly='+HOUR+'&daily=sunrise,sunset'
        try:
            r=json.loads(urllib.request.urlopen(urllib.request.Request(q,headers={'User-Agent':'PerunWeather-probe'}),timeout=30).read())
            c=r.get('current',{}); h=r.get('hourly',{})
            w('%-22s elev=%s cur T=%s app=%s code=%s | hourly T %s | app %s | RH %s | dew %s'%(m,r.get('elevation'),c.get('temperature_2m'),c.get('apparent_temperature'),c.get('weather_code'),
                h.get('temperature_2m',[])[:8],h.get('apparent_temperature',[])[:8],h.get('relative_humidity_2m',[])[:4],h.get('dew_point_2m',[])[:4]))
        except Exception as e: w('%-22s %r'%(m,e))
w('\n== code: temperature conversion and feels like')
for p in sorted(glob.glob('app/src/main/java/**/*.kt',recursive=True)):
    L=open(p,encoding='utf-8').read().split('\n')
    for i,l in enumerate(L):
        if re.search(r'fun temp\(|Fahrenheit|fun FeelsRow|apparent',l) and ('fun ' in l or 'Fahrenheit' in l):
            w('-- %s:%d'%(p.split('/')[-1],i+1))
            for j in range(max(0,i-2),min(len(L),i+10)): w('%5d|%s'%(j+1,L[j]))
open(OUT,'w',encoding='utf-8').write('\n'.join(out[:1500])+'\n')
print('wrote',OUT)
