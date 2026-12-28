import pathlib
def edit(path,pairs):
    p=pathlib.Path(path)
    s=p.read_text(encoding='utf-8')
    for old,new in pairs:
        n=s.count(old)
        assert n==1,(path,n,old[:70])
        s=s.replace(old,new)
    p.write_text(s,encoding='utf-8')
edit('app/src/main/java/sk/perun/weather/ui/AlertEvents.kt',[
    ('is NearbyItem.Disaster ->5; else ->6 }','is NearbyItem.Disaster ->when (this.event.type) { GdacsType.Volcano ->8; GdacsType.Flood ->7; GdacsType.Cyclone ->5 }; else ->6 }'),
    ('is NearbyItem.Disaster ->6; else ->9 }','is NearbyItem.Disaster ->when (this.event.type) { GdacsType.Volcano ->10; GdacsType.Flood ->9; GdacsType.Cyclone ->6 }; else ->9 }'),
])
edit('app/src/main/java/sk/perun/weather/ui/SkyWidget.kt',[
    ('dot(sx,sy,(0x55 shl 24) or (SwSun and 0xFFFFFF),d*1.9f);dot(sx,sy,SwSun,d)',
     '// The Sun comes up from behind the horizon, as on the tile of Now: only the part above it is drawn, the horizon stays in front.\n            cv.save();cv.clipRect(0f,0f,w,base)\n            dot(sx,sy,(0x55 shl 24) or (SwSun and 0xFFFFFF),d*1.9f);dot(sx,sy,SwSun,d)\n            cv.restore()\n            stroke(muted,1*dn);cv.drawLine(cx-r-side,base,cx+r+side,base,p)\n            dot(cx-r,base,SwRise,2.5f*dn);dot(cx+r,base,SwSet,2.5f*dn)'),
])
edit('app/src/main/java/sk/perun/weather/ui/Notifications.kt',[
    ('Notifier.writeRules(p,list);Notifier.syncRuleNotifications(context,rule.id);adding=false;',
     'Notifier.writeRules(p,list);Notifier.syncRuleNotifications(context,rule.id);if(Notifier.isNearby(rule.metric)) BackgroundRefresh.refreshNow(context);adding=false;'),
])
edit('CHANGELOG.md',[
    ('## [Unreleased]\n\n## [1.7.1]','## [Unreleased]\n\n### Changed\n\n- Nearby events, GDACS: Zoom in on the map and a tap on a card fly closer to a volcano and a flood; a tropical cyclone keeps the wide view of its track.\n- Notifications, Nearby events: a rule that is added or changed is checked at once, so an event that already fulfils it is announced without waiting for the next background refresh.\n\n### Fixed\n\n- Sun and Moon widget: at sunrise and sunset the Sun comes up from behind the horizon, as on the tile of Now, instead of showing its lower half under it.\n\n## [1.7.1]'),
])
print('patched AlertEvents.kt, SkyWidget.kt, Notifications.kt, CHANGELOG.md')
