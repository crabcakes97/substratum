#!/usr/bin/env python3
"""Compile and verify controlled resource APK fixtures; no device or root actions.
CRONCH Labs / crabcakes97; SPDX-License-Identifier: GPL-3.0-or-later.
"""
import argparse, json, os, re, secrets, subprocess, tempfile
from pathlib import Path
TARGET="org.cronch.fixtures.target"
CATEGORY="org.cronch.fixtures.qa"
ANDROID='xmlns:android="http://schemas.android.com/apk/res/android"'
def write(p,s):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(s,encoding="utf-8")
def invoke(argv, *, env=None):
    return subprocess.run([str(a) for a in argv],check=True,timeout=60,
                     stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,env=env).stdout
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--build-tools",type=Path,required=True)
    parser.add_argument("--android-jar",type=Path,required=True)
    parser.add_argument("--java-home",type=Path,required=True)
    parser.add_argument("--report",type=Path,required=True)
    args=parser.parse_args()
    bt=args.build_tools.resolve(); android=args.android_jar.resolve()
    jhome=args.java_home.resolve(); report=args.report.resolve()
    aapt=bt/"aapt2"; signer=bt/"apksigner"; align=bt/"zipalign"
    env=os.environ.copy();env["JAVA_HOME"]=str(jhome);env["PATH"]=str(jhome/"bin")+os.pathsep+env.get("PATH","")
    with tempfile.TemporaryDirectory(prefix="cronch-rro-qa-") as tmp:
        w=Path(tmp);env["FIXTURE_QA_PASSWORD"]=secrets.token_urlsafe(32)
        for alias in ("target","public"):
            invoke([jhome/"bin/keytool","-genkeypair","-alias",alias,"-storetype","PKCS12",
                "-keyalg","RSA","-keysize","2048","-validity","30","-dname",
                "CN=CRONCH temporary fixture QA only","-keystore",w/(alias+".p12"),
                "-storepass:env","FIXTURE_QA_PASSWORD","-keypass:env","FIXTURE_QA_PASSWORD"],env=env)
        def package(name, manifest, res, alias, target=None):
            d=w/name;d.mkdir();write(d/"AndroidManifest.xml",manifest)
            for file,body in res.items(): write(d/"res"/file,body)
            invoke([aapt,"compile","--dir",d/"res","-o",d/"compiled.zip"])
            includes=["-I",android]
            if target: includes += ["-I",target]
            invoke([aapt,"link","--manifest",d/"AndroidManifest.xml",*includes,
                "--no-resource-removal","--no-resource-deduping","-o",d/"unsigned.apk",d/"compiled.zip"])
            invoke([align,"-p","-f","4",d/"unsigned.apk",d/"aligned.apk"])
            out=d/"signed.apk"
            invoke([signer,"sign","--ks",w/(alias+".p12"),"--ks-key-alias",alias,
                "--ks-pass","env:FIXTURE_QA_PASSWORD","--key-pass","env:FIXTURE_QA_PASSWORD",
                "--out",out,d/"aligned.apk"],env=env)
            verified=invoke([signer,"verify","--verbose","--print-certs",out],env=env)
            certs=re.findall(r"Signer #1 certificate SHA-256 digest: ([a-f0-9]{64})",verified)
            assert len(certs)==1 and "Verifies" in verified
            invoke([align,"-c","-p","4",out])
            assert invoke([aapt,"dump","packagename",out]).strip()==name
            return out,certs[0],verified
        target_manifest=f'''<manifest {ANDROID} package="{TARGET}" android:versionCode="1" android:versionName="fixture-1">
        <uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35"/>
        <application android:hasCode="false" android:allowBackup="false" android:label="CRONCH fixture"/>
        </manifest>'''
        target_res={
            "values/colors.xml":'''<resources><color name="fixture_public">#123456</color>
            <color name="fixture_same_signer">#654321</color>
            <color name="private_resource">#112233</color></resources>''',
            "values/overlayable.xml":'''<resources>
            <overlayable name="CronchPublic"><policy type="public"><item type="color" name="fixture_public"/></policy></overlayable>
            <overlayable name="CronchSignature"><policy type="signature"><item type="color" name="fixture_same_signer"/></policy></overlayable>
            </resources>'''
        }
        target,tc,target_verify=package(TARGET,target_manifest,target_res,"target")
        declaration=invoke([aapt,"dump","overlayable",target])
        for text in ("CronchPublic","CronchSignature","fixture_public","fixture_same_signer"):
            assert text in declaration
        assert "private_resource" not in declaration
        results=[]
        for suffix,group,resource,color,alias in [
                ("publicoverlay","CronchPublic","fixture_public","#a883df","public"),
                ("signatureoverlay","CronchSignature","fixture_same_signer","#d891c7","target")]:
            name="org.cronch.fixtures."+suffix
            manifest=f'''<manifest {ANDROID} package="{name}" android:versionCode="1" android:versionName="fixture-1">
            <uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35"/>
            <overlay android:targetPackage="{TARGET}" android:targetName="{group}"
                android:category="{CATEGORY}" android:isStatic="false" android:resourcesMap="@xml/overlays"/>
            <application android:hasCode="false" android:allowBackup="false"/>
            </manifest>'''
            resources={"values/colors.xml":f'<resources><color name="overlay_value">{color}</color></resources>',
                "xml/overlays.xml":f'<overlay><item target="color/{resource}" value="@color/overlay_value"/></overlay>'}
            out,cert,verify=package(name,manifest,resources,alias,target)
            manifest_tree=invoke([aapt,"dump","xmltree","--file","AndroidManifest.xml",out])
            map_tree=invoke([aapt,"dump","xmltree","--file","res/xml/overlays.xml",out])
            for expect in (TARGET,group,"resourcesMap",CATEGORY):
                assert expect in manifest_tree
            assert "color/"+resource in map_tree
            assert (cert==tc)==(alias=="target")
            results.append({"package":name,"target":TARGET,"group":group,
                "mapped_resource":"color/"+resource,"target_signer_match":cert==tc,
                "signer":cert,"manifest_dump":manifest_tree,"map_dump":map_tree,
                "signature_verification":verify})
        report.parent.mkdir(parents=True,exist_ok=True)
        report.write_text(json.dumps({"status":"host fixture APK build/inspection only",
            "target_package":TARGET,"target_signer":tc,
            "target_overlayable_dump":declaration,"target_signature_verification":target_verify,
            "fixtures":results,"runtime_idmap_or_android_device_test":False,
            "notes":"Keys and fixture APKs are temporary. No device installation or overlay policy bypass occurred."},indent=2)+"\n")
        print("PASS: target + two controlled AAPT2 RRO fixtures signed, aligned, manifests/maps/overlayable declarations and signer relation checked")
        print("Native idmap, installation and resource resolution NOT run; no device or system overlays changed")
if __name__=="__main__": main()
