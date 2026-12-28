#!/usr/bin/env python3
"""Generate optional development fixture APKs from included GPL source and
pin independently signed identities. No signing key is exported.
A developer's new fixture certificate cannot update an older fixture install.
"""
import argparse, pathlib, subprocess, hashlib, re, os
here=pathlib.Path(__file__).resolve().parent
root=here.parents[1]
parser=argparse.ArgumentParser()
parser.add_argument("--build-tools",type=pathlib.Path,required=True)
parser.add_argument("--android-jar",type=pathlib.Path,required=True)
parser.add_argument("--java-home",type=pathlib.Path,required=True)
parser.add_argument("--replace-existing",action="store_true",help="Explicitly regenerate local test fixture identities; never changes an Android device")
a=parser.parse_args()
out=root/"app/src/main/assets/cronch_fixture"
files=["CRONCH-Color-Preview.apk","CRONCH-Purple-Theme.apk","CRONCH-Purple-Overlay.apk"]
if any((out/n).exists() for n in files) and not a.replace_existing:raise SystemExit("Fixture assets already present. Do not regenerate unless intentionally changing local test signing identities.")
out.mkdir(parents=True,exist_ok=True)
subprocess.run(["python3",str(here/"color-fixture/compile-theme.py"),"--build-tools",str(a.build_tools.resolve()),"--android-jar",str(a.android_jar.resolve()),"--java-home",str(a.java_home.resolve()),"--out",str(out)],check=True)
certs=[];hashes=[]
env=dict(os.environ,JAVA_HOME=str(a.java_home.resolve()))
for name in files:
 p=out/name;hashes.append(hashlib.sha256(p.read_bytes()).hexdigest())
 detail=subprocess.check_output([str(a.build_tools.resolve()/"apksigner"),"verify","--verbose","--print-certs",str(p)],env=env,text=True)
 if "Verifies" not in detail:raise SystemExit("Fixture signature failed")
 m=re.search(r"Signer #1 certificate SHA-256 digest: ([0-9a-f]{64})",detail)
 if not m:raise SystemExit("Fixture certificate missing")
 certs.append(m.group(1))
if len(set(certs))!=1:raise SystemExit("Fixture certificate mismatch")
src=root/"app/src/main/java/projekt/substratum/activities/modernoms/FixtureActions.java"
s=src.read_text();s,n=re.subn(r'private static final String CERT="[0-9a-f]{64}";','private static final String CERT="'+certs[0]+'";',s)
assert n==1
s,n=re.subn(r'private static final String\[\] SHA=\{[^\n]+\};','private static final String[] SHA={'+','.join('"'+x+'"' for x in hashes)+'};',s)
assert n==1;src.write_text(s)
print("Generated and pinned three locally signed development fixture APKs. Existing installations signed with a different key cannot update in place.")
