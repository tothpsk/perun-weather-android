import re, subprocess, pathlib
UI = pathlib.Path('app/src/main/java/sk/perun/weather/ui')
out = []
def p(*a): out.append(' '.join(str(x) for x in a))
def grep(pattern, files, before=2, after=12, limit=12):
    n = 0
    for f in files:
        lines = f.read_text(encoding='utf-8').split('\n')
        for i, l in enumerate(lines):
            if re.search(pattern, l):
                p('=== %s:%d  /%s/' % (f.name, i + 1, pattern))
                for j in range(max(0, i - before), min(len(lines), i + after)):
                    p('%5d| %s' % (j + 1, lines[j][:400]))
                n += 1
                if n >= limit: return
kt = sorted(UI.glob('*.kt'))
for pat, a in [('enum class OverviewTileId', 40), ('OverviewTileId.FireDanger', 25), ('fun rememberOverviewTiles', 30),
               ('TkSpec\\(OverviewTileId.FireDanger', 30), ('specs\\.filter|specs\\.forEach|TileRows\\(', 30), ('OverviewTileId.Sun ->', 20),
               ('fun loadDanger', 40), ('object NetCache', 40), ('fun httpGet|fun fetchText|fun getText', 25),
               ('enum class ForecastParam|enum class ForecastMetric|enum class ForecastKind', 50), ('openForecast\\(', 10),
               ('"temperature" ->|"humidity" ->', 25), ('fun Astro\\.|fun sunAltitude|fun position\\(', 15)]:
    grep(pat, kt, after=a)
for f in ['app/src/main/res/values/overview_tile_strings.xml']:
    s = pathlib.Path(f).read_text(encoding='utf-8'); p('=== ' + f); p(s[:6000])
p('=== files'); p(' '.join(x.name for x in kt))
r = subprocess.run(['curl', '-s', '-m', '20', '-w', '\nHTTP %{http_code} %{size_download} B %{time_total} s', 'https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json'], capture_output=True, text=True)
p('=== NOAA'); p(r.stdout[:600]); p('...'); p(r.stdout[-900:])
pathlib.Path('tools/patches/p47_aurora_probe.txt').write_text('\n'.join(out), encoding='utf-8')
print('probe lines', len(out))
