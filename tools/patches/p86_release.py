from pathlib import Path
g,c,r=map(Path,['app/build.gradle.kts','CHANGELOG.md','ROADMAP.md'])
a,b,d=[p.read_text() for p in (g,c,r)]
v='versionName = "1.6.2"'
h='## [1.6.2]'
assert a.count(v)==b.count(h)==1 and '## [1.7.0]' not in b
plans=d[d.index('### Nearby events'):d.index('### GDACS')].rstrip()
assert 'tsunami' not in plans.lower()
g.write_text(a.replace(v,v.replace('1.6.2','1.7.0')))
c.write_text(b.replace(h,'''## [1.7.0] - 2026-12-18

### Added

- Nearby events: view disaster reports from GDACS on the map and in the event list.
- Aurora: explore geomagnetic activity using NOAA Space Weather Prediction Center data.
- Location settings: choose aurora and sea data sources separately for each place.
- Sun and Moon: explore daylight and darkness on a world map with the Sun, Moon and selected location. Drag to move through time or step by 15 minutes, 1 hour, 1 day or 7 days. Tap Now to return to the present. Map data: Natural Earth.

### Changed

- Nearby events: updated map popups and enlarged the disaster icon.

### Fixed

- Nearby events: fixed unintended refocusing when zooming the map.

'''+h))
r.write_text('''# Roadmap

Plans after 1.7.0 may change as we test them. We keep app permissions to a minimum.

## Completed in 1.7.0

- GDACS disaster reports in Nearby events.
- Aurora and geomagnetic activity from NOAA SWPC.
- Per-place source settings for aurora and sea data.
- Interactive day and night world map on Sun and Moon.

## Later

'''+plans+chr(10))
Path(__file__).unlink()
