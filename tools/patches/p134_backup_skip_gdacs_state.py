import pathlib
def sub(path,old,new):
    p=pathlib.Path(path);s=p.read_text(encoding='utf-8')
    assert s.count(old)==1,(path,old,s.count(old))
    p.write_text(s.replace(old,new),encoding='utf-8')
A='app/src/main/java/sk/perun/weather/ui/AppSettingsScreen.kt'
sub(A,'setOf("sentAlerts","nearbyQuakes","nearbyFires")','setOf("sentAlerts","nearbyQuakes","nearbyFires","nearbyGdacs")')
sub(A,'the warnings, earthquakes and fires already announced','the warnings, earthquakes, fires and disasters already announced')
sub('app/src/test/java/sk/perun/weather/ui/BackupScopeTest.kt','        assertFalse(backupKeeps("perun_notifications","nearbyFires"))\n','        assertFalse(backupKeeps("perun_notifications","nearbyFires"))\n        assertFalse(backupKeeps("perun_notifications","nearbyGdacs"))\n')
print('p134 applied')
