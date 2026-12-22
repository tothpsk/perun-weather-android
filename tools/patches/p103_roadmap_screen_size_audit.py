import pathlib
p=pathlib.Path('ROADMAP.md')
s=p.read_text(encoding='utf-8')
assert 'Screen size audit' not in s
add='\n### Screen size audit\n\n- Check the layouts on narrower, wider and tablet screens, in landscape and in split screen, including the day and night map on Sun and Moon (the map is 6 dp from the interval and 23.5 dp from the bottom; below about 368 dp or above about 409 dp of inner width the gaps change).\n'
p.write_text(s.rstrip('\n')+'\n'+add,encoding='utf-8')
print('patched ROADMAP.md')
