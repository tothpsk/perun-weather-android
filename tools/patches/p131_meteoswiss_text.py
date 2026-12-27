import pathlib
U='app/src/main/java/sk/perun/weather/ui/'
R='app/src/main/res/'
def sub(path,old,new):
    p=pathlib.Path(path);s=p.read_text(encoding='utf-8')
    assert s.count(old)==1,(path,old,s.count(old))
    p.write_text(s.replace(old,new),encoding='utf-8')
sub(U+'ModelSpecs.kt','"meteoswiss_icon_ch2" to r(2.0,120,Alps)','"meteoswiss_icon_ch2" to r(2.1,120,Alps)')
sub(R+'values/strings_models.xml','MeteoSwiss ICON CH1 (1 km) a ICON CH2 (2 km).','MeteoSwiss ICON CH1 (1 km, 33 h) a ICON CH2 (2,1 km, 120 h).')
sub(R+'values-en/strings_models.xml','MeteoSwiss ICON CH1 (1 km) and ICON CH2 (2 km).','MeteoSwiss ICON CH1 (1 km, 33 h) and ICON CH2 (2.1 km, 120 h).')
print('p131 applied')
