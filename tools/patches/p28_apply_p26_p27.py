import runpy
# p26 (megaphone, GDACS settings) did not land: its build failed on the old pill test, so the bot did not commit it.
# p27 alone then fixed the test against the old icon. Both together, in order; each writes nothing when it fails.
runpy.run_path('tools/patches/p26_gdacs_settings.py',run_name='__main__')
runpy.run_path('tools/patches/p27_megaphone_test.py',run_name='__main__')
