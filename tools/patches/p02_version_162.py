import re
from pathlib import Path
OLD,NEW,DATE='1.6.1','1.6.2','2026-12-10'
p=Path('app/build.gradle.kts');s=p.read_text(encoding='utf-8')
if s.count(f'versionName = "{OLD}"')!=1: raise SystemExit('versionName: not found once')
p.write_text(s.replace(f'versionName = "{OLD}"',f'versionName = "{NEW}"'),encoding='utf-8')
p=Path('CHANGELOG.md');s=p.read_text(encoding='utf-8')
head='## [Unreleased]\n\n'
if s.count(head)!=1 or f'## [{NEW}]' in s: raise SystemExit('CHANGELOG: unexpected state')
i=s.index(head)+len(head)
if not s[i:].startswith('### '): raise SystemExit('CHANGELOG: Unreleased is empty')
p.write_text(s[:i]+f'## [{NEW}] - {DATE}\n\n'+s[i:],encoding='utf-8')
p=Path('README.md');s=p.read_text(encoding='utf-8')
s,n=re.subn(r'(\*\*Current version:\*\* )\d+\.\d+\.\d+',lambda m:m.group(1)+NEW,s)
if n!=1: raise SystemExit(f'README: version line matched {n} times')
p.write_text(s,encoding='utf-8')
print(f'applied p02_version_{NEW}: build.gradle.kts, CHANGELOG.md, README.md')
