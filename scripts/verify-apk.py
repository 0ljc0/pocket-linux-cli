"""Verify a locally built APK. Put apksigner, zipalign and aapt on PATH."""
import hashlib, subprocess, sys, zipfile
from pathlib import Path
apk=Path(sys.argv[1])
base=Path(__file__).resolve().parents[1]/'android/app/src/main'
def run(*args):
    return subprocess.check_output([*args,str(apk)],text=True)
sig=run('apksigner','verify','--verbose','--print-certs')
print('\n'.join(row for row in sig.splitlines() if 'certificate SHA-256' in row or 'true' in row or 'public key SHA-256' in row or 'key size' in row))
print(run('zipalign','-c','-P','16','4').strip() or "ZIP alignment OK")
meta=run('aapt','dump','badging')
for line in meta.splitlines():
    if line.startswith(('package:','native-code:','launchable-activity:','sdkVersion:', 'targetSdkVersion:','uses-permission:')): print(line)
assert "native-code: 'arm64-v8a'" in meta and "targetSdkVersion:'36'" in meta
assert 'application-debuggable' not in meta
with zipfile.ZipFile(apk) as z:
    assert not z.testzip()
    for local in [*sorted((base/'assets').glob('*')),*sorted((base/'jniLibs/arm64-v8a').glob('*.so'))]:
        rel=local.relative_to(base).as_posix()
        data=z.read(rel.replace('jniLibs/','lib/'))
        assert local.read_bytes()==data,rel
        if rel.endswith('.so') or rel.endswith('wechat-arm64'):
            assert data[:6]==b'\x7fELF\x02\x01' and data[18:20]==b'\xb7\x00'
        print(hashlib.sha256(data).hexdigest(),rel)
    assert not any(n.endswith(('.keystore','.jks','.p12','state.json','login.json','code.png','.pass')) for n in z.namelist())
print('APK SHA-256',hashlib.sha256(apk.read_bytes()).hexdigest())
