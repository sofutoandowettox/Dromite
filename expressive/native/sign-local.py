"""Sign local Dromite builds with the existing preview debug identity."""
from pathlib import Path
import os, re, subprocess, sys
root=Path(__file__).resolve().parents[2]
local=root/'.local'
bt=Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/build-tools/36.0.0'
src=Path(sys.argv[1])
dst=local/sys.argv[2]
ref=local/'Dromite-0.16-arm64.apk'
if dst.resolve().parent != local.resolve() or dst.resolve() in (ref.resolve(),src.resolve()) or dst.suffix!='.apk':
    raise SystemExit('Specify a separate local APK output')
def run(tool,*args):
    return subprocess.check_output([str(bt/tool),*map(str,args)],encoding='utf8',errors='replace')
def meta(file):
    s=run('aapt2.exe','dump','badging',file)
    name,code=re.search(r"package: name='([^']+)' versionCode='(\d+)'",s).groups()
    return name,int(code)
def verify(file):
    s=run('apksigner.bat','verify','--print-certs',file)
    return re.search(r'Signer #1 certificate SHA-256 digest: (\w+)',s)[1]
name,code=meta(ref)
pkg,version=meta(src)
if pkg!='org.dromite.browser' or name!=pkg or version<code:raise SystemExit('Incompatible package or version')
cert=verify(ref)
run('apksigner.bat','sign','--ks',Path.home()/'.android/debug.keystore','--ks-key-alias','androiddebugkey',
    '--ks-pass','pass:android','--out',dst,src)
if verify(dst)!=cert:raise SystemExit('Signer mismatch')
run('zipalign.exe','-c','-P','16','4',dst)
print(pkg,version,'same certificate as 0.16, alignment verified',dst)
