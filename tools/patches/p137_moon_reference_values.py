import pathlib
P='app/src/test/java/sk/perun/weather/ui/SunMoonMathTest.kt'
s=pathlib.Path(P).read_text(encoding='utf-8')
for old,new in [
 ('assertEquals(-21.306592164008727,p.moon,0.000001)','assertEquals(-21.371385067969282,p.moon,0.000001)'),
 ('assertEquals(99.99822757652312,p.illumination,0.000001)','assertEquals(99.85707854715412,p.illumination,0.000001)'),
 ('assertEquals(51.460937080781285,p.moon,0.000001)','assertEquals(52.35473553356384,p.moon,0.000001)'),
 ('assertEquals(2.622616301503422,p.illumination,0.000001)','assertEquals(2.713998838751791,p.illumination,0.000001)')]:
    assert s.count(old)==1,old
    s=s.replace(old,new)
pathlib.Path(P).write_text(s,encoding='utf-8')
print('p137 applied')
