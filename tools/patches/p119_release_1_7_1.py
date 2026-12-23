import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    return p,s
p,s=edit('app/build.gradle.kts',[
    ('versionName = "1.7.0"','versionName = "1.7.1"'),
])
p.write_text(s,encoding='utf-8')
NEW='''## [Unreleased]

## [1.7.1] - 2026-12-23

### Added

- Nearby events, GDACS: the affected area of a flood and the circle of a volcano are drawn on the map when the detail of the event is opened. The detail of a volcano says that its circle is indicative, not a modelled impact zone.
- Nearby events: a tap on the bubble of an event on the map scrolls to its detail in the list, also for an event outside the area.
- Notifications, Nearby events: the GDACS rule can start at the green level; a new rule stays at orange.
- Maps: the legend shows how old the latest radar and satellite frames are.

### Changed

- Alerts: LibreWXR alerts are requested in the language of the app. The text of an alert keeps the language that the server returned, and the note of the source says so.
- Nearby events, GDACS: the detail of an event is refreshed when it is opened, unless it was loaded less than 10 minutes ago. The note about the position of a flood goes away once its area is shown.
- Alerts: when network fails'''
p,s=edit('CHANGELOG.md',[
    ('## [Unreleased]\n\n### Changed\n\n- Alerts: when network fails',NEW),
])
p.write_text(s,encoding='utf-8')
p,s=edit('README.md',[
    ('Nearby strikes are grouped into storms and nearby fire detections into fires.','Nearby strikes are grouped into storms and nearby fire detections into fires. The affected area of a flood and the circle of a volcano from GDACS are drawn when the report is opened.'),
    ('with animation and a time slider.','with animation and a time slider. The legend shows how old the latest radar and satellite frames are.'),
])
p.write_text(s,encoding='utf-8')
p,s=edit('ROADMAP.md',[
    ('Plans after 1.7.0 may change','Plans after 1.7.1 may change'),
    ('## Completed in 1.7.0\n','## Completed in 1.7.1\n\n- Areas of floods and volcanoes from GDACS on the map.\n- GDACS notification rules from the green level.\n- LibreWXR alerts in the language of the app.\n- Age of radar and satellite frames in the legend of the map.\n\n## Completed in 1.7.0\n'),
])
p.write_text(s,encoding='utf-8')
print('patched build.gradle.kts, CHANGELOG.md, README.md, ROADMAP.md')
