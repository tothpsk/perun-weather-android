import pathlib
p=pathlib.Path('app/src/main/java/sk/perun/weather/ui/AlertEvents.kt')
s=p.read_text(encoding='utf-8')
for old,new in [('GdacsType.Cyclone ->5 }; else ->6 }','GdacsType.Cyclone ->5; GdacsType.Tsunami ->5 }; else ->6 }'),
                ('GdacsType.Cyclone ->6 }; else ->9 }','GdacsType.Cyclone ->6; GdacsType.Tsunami ->6 }; else ->9 }')]:
    assert s.count(old)==1,(s.count(old),old)
    s=s.replace(old,new)
p.write_text(s,encoding='utf-8')
print('patched AlertEvents.kt')
