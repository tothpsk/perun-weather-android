from pathlib import Path
import re
files=list(Path('tools/patches').iterdir())
assert all(p.is_file() and re.fullmatch(r'p[0-9]{2}_.+[.](py|txt)',p.name) for p in files)
for p in files: p.unlink()
