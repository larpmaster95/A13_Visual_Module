from pathlib import Path
import sys, zipfile, hashlib
root=Path(__file__).resolve().parents[1]
apk,out=map(Path,sys.argv[1:])
with zipfile.ZipFile(apk) as z:
    assert z.testzip() is None and 'AndroidManifest.xml' in z.namelist() and 'classes.dex' in z.namelist()
out.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
    for name in ('module.prop','customize.sh','patch.awk','visual.conf','README.md'):
        z.write(root/'module'/name,name)
    z.write(apk,'system/app/A13VisualExtras/A13VisualExtras.apk')
with zipfile.ZipFile(out) as z: assert z.testzip() is None
print(out,hashlib.sha256(out.read_bytes()).hexdigest())
