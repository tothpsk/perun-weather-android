from pathlib import Path
import runpy
runpy.run_path(str(Path(__file__).with_name('p81_world.py')))
p=Path('app/src/main/java/sk/perun/weather/ui/SunMoonMap.kt')
s=p.read_text()
old='''val land by produceState<Path?>(null,assets) {
        value=withContext'''
new='''var land by remember(assets) { mutableStateOf<Path?>(null) }
    LaunchedEffect(assets) {
        land = withContext'''
assert s.count(old)==1
p.write_text(s.replace(old,new),encoding='utf-8')
