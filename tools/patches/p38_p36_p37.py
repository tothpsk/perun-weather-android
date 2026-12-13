import subprocess,sys
for p in ('tools/patches/p36_track_timeline.py','tools/patches/p37_applocale.py'):
    print('==',p,flush=True)
    r=subprocess.run([sys.executable,p])
    if r.returncode!=0: sys.exit(r.returncode)
