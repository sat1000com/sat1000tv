import glob,re
for f in glob.glob('app/build/test-results/**/*.xml',recursive=True):
    s=open(f,encoding='utf8').read()
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*>\s*<failure message="([^"]*)"[^>]*>([^<]*)',s): print('TESTFAIL',m[1],m[2][:300],[l.strip() for l in m[3].splitlines() if 'SiteTest.kt' in l][:2])
