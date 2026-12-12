# The build of p06 failed on one old test, so nothing was committed: run p06 again and fix that test.
import runpy
runpy.run_path('tools/patches/p06_gdacs_list.py',run_name='__main__')
P='app/src/test/java/sk/perun/weather/ui/LightningTest.kt'
with open(P,encoding='utf-8') as f: s=f.read()
old='        assertEquals(all,readTypes(p))\n'
new='        // Disasters (GDACS) are on by default too.\n        assertEquals(all+NearbyType.Disaster,readTypes(p))\n'
assert s.count(old)==1,s.count(old)
with open(P,'w',encoding='utf-8',newline='\n') as f: f.write(s.replace(old,new))
print('edited',P)
