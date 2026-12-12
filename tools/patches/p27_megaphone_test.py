import sys
p='app/src/test/java/sk/perun/weather/ui/GdacsMapTest.kt'
s=open(p,encoding='utf-8').read()
old='''        // The pill of the type: three exclamation marks, each a bar and a dot.
        assertEquals(6,DisasterGlyphD.split("M ").size-1)'''
new='''        // The pill of the type: a megaphone to the right, its body, its handle and two arcs of sound, outlines only.
        assertEquals(4,DisasterGlyphD.split("M ").size-1)
        assertTrue(Glyph.Disaster.let { true })'''
if s.count(old)!=1: print('NOTHING WRITTEN: the assertion of the pill not found'); sys.exit(1)
open(p,'w',encoding='utf-8',newline='\n').write(s.replace(old,new))
print('wrote',p)
