import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
edit('app/build.gradle.kts',[('versionName = "1.7.1"','versionName = "1.8.0"')])
HEAD="""## [Unreleased]

## [1.8.0] - 2026-12-28

### Added

- Location sources: the weather model list shows the grid and the forecast length of every model. Regional models that have data for the place come first, then the global models, and Best match has a short note.
- Location sources: the NCEP RRFS models and the GeoSphere C-LAEF are in the list of models.

### Changed

- Location sources: MeteoSwiss ICON CH2 is described with its 2.1 km grid, and the seamless model with the forecast lengths of CH1 and CH2.
- Sun and Moon: one corrected calculation of the Moon for the screen, the Now tile and the map. The phases were up to 5 hours off, the illumination 1 to 2 percentage points and the moonrise up to 15 minutes. Moonrise and moonset allow for parallax and refraction.
"""
FIXED="""
### Fixed

- Now: stale data are no longer loaded again and again.
- Background refresh: a refresh that fails is tried again.
- Settings, backup: the GDACS events that were already announced are no longer exported.

## [1.7.1] - 2026-12-23"""
edit('CHANGELOG.md',[
    ('## [Unreleased]\n\n### Changed\n\n',HEAD),
    ('\n## [1.7.1] - 2026-12-23',FIXED),
])
edit('ROADMAP.md',[
    ('Plans after 1.7.1 may change','Plans after 1.8.0 may change'),
    ('## Completed in 1.7.1\n','## Completed in 1.8.0\n\n- Tsunami warnings in Nearby events and in the notification rules.\n- Storms nearby: the movement and the arrival of the cell on a lower tile.\n- Weather models in the location sources with their grid and forecast length.\n- A corrected calculation of the Moon.\n\n## Completed in 1.7.1\n'),
])
print('patched build.gradle.kts, CHANGELOG.md, ROADMAP.md')
