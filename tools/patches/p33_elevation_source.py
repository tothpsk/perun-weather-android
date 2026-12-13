import sys
UI='app/src/main/java/sk/perun/weather/ui/'
files={}; errors=[]
def edit(path,old,new):
    s=files.get(path) or open(path,encoding='utf-8').read(); n=s.count(old)
    if n!=1: errors.append('%s: expected 1, found %d: %s'%(path,n,old[:90])); return
    files[path]=s.replace(old,new)
# The search of Open-Meteo (GeoNames) can give a place at sea, such as British Indian Ocean Territory, the depth of the sea
# floor (-10 000 m) as its elevation; Open-Meteo then lifts 28 C to 93 C. Dropped when found and when a saved place is read.
edit(UI+'Geocoding.kt','if (r.has("elevation") && !r.isNull("elevation")) r.getDouble("elevation") else null,',
     'if (r.has("elevation") && !r.isNull("elevation")) r.getDouble("elevation").takeIf { it.isFinite() && it in PlausibleElevation } else null,')
edit(UI+'Location.kt','if (o.has("elevation") && !o.isNull("elevation")) o.getDouble("elevation") else null,',
     'if (o.has("elevation") && !o.isNull("elevation")) o.getDouble("elevation").takeIf { it.isFinite() && it in PlausibleElevation } else null,')
if errors:
    print('NOTHING WRITTEN:'); [print(' -',e) for e in errors]; sys.exit(1)
for p,s in files.items():
    open(p,'w',encoding='utf-8',newline='\n').write(s); print('wrote',p)
