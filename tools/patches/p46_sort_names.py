import re
import sys

NAMES = {
    'app/src/main/res/values/strings_events.xml': {
        'events_sort_newest': '\u010cas',
        'events_sort_nearest': 'Vzdialenos\u0165',
        'events_sort_strength': 'Sila / po\u010det',
        'events_sort_az': 'Abecedne',
    },
    'app/src/main/res/values-en/strings_events.xml': {
        'events_sort_newest': 'Time',
        'events_sort_nearest': 'Distance',
        'events_sort_strength': 'Strength / Count',
        'events_sort_az': 'Alphabetically',
    },
}
files = {}
errors = []
for path, names in NAMES.items():
    with open(path, encoding='utf-8') as fh:
        s = fh.read()
    for name, value in names.items():
        pattern = r'(<string name="%s">)[^<]*(</string>)' % name
        if len(re.findall(pattern, s)) != 1:
            errors.append('%s: %s not found once' % (path, name))
            continue
        s = re.sub(pattern, lambda m: m.group(1) + value + m.group(2), s)
    files[path] = s
if errors:
    print('NOTHING WRITTEN:')
    for e in errors:
        print(' -', e)
    sys.exit(1)
for path, s in files.items():
    with open(path, 'w', encoding='utf-8', newline='\n') as fh:
        fh.write(s)
    print('wrote', path)
