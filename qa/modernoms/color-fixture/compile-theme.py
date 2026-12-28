#!/usr/bin/env python3
"""Compile an authorized CRONCH public color RRO using the modern resource map.
This proof-of-concept is host-side; no device commands, root, or policy bypass.
SPDX-License-Identifier: GPL-3.0-or-later
"""
import argparse, os, pathlib, re, secrets, subprocess, tempfile, zipfile
import xml.etree.ElementTree as ET
TARGET="org.cronch.fixtures.colorpreview"
THEME="org.cronch.fixtures.purpletheme"
OVERLAY="org.cronch.fixtures.purpletheme.overlay"
NS='xmlns:android="http://schemas.android.com/apk/res/android"'
def write(p,s):
    p.parent.mkdir(parents=True,exist_ok=True);p.write_text(s)
def main():
    a=argparse.ArgumentParser();a.add_argument("--build-tools",type=pathlib.Path,required=True);a.add_argument("--android-jar",type=pathlib.Path,required=True);a.add_argument("--java-home",type=pathlib.Path,required=True);a.add_argument("--out",type=pathlib.Path,required=True);a.add_argument("--color",default="#C59BFF");q=a.parse_args()
    if not re.fullmatch(r"#[0-9a-fA-F]{6}",q.color):raise ValueError("Expected RGB color")
    bt=q.build_tools.resolve(); jar=q.android_jar.resolve(); j=q.java_home.resolve();out=q.out.resolve();out.mkdir(parents=True,exist_ok=True)
    env=dict(os.environ,JAVA_HOME=str(j),PATH=str(j/"bin")+os.pathsep+os.environ.get("PATH",""),FIXTURE_PASSWORD=secrets.token_urlsafe(32))
    def call(*args):
        return subprocess.run(list(map(str,args)),check=True,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,env=env,timeout=120).stdout
    with tempfile.TemporaryDirectory() as tmp:
        w=pathlib.Path(tmp);ks=w/"fixture.p12"
        call(j/"bin/keytool","-genkeypair","-alias","fixture","-keystore",ks,"-storetype","PKCS12","-keyalg","RSA","-keysize","2048","-validity","365","-dname","CN=CRONCH QA Fixture","-storepass:env","FIXTURE_PASSWORD","-keypass:env","FIXTURE_PASSWORD")
        def pack(name,manifest,res,java,assets=None,target=None):
            d=w/name;write(d/"AndroidManifest.xml",manifest)
            for f,s in res.items():write(d/"res"/f,s)
            if assets:
                for f,s in assets.items():write(d/"assets"/f,s)
            call(bt/"aapt2","compile","--dir",d/"res","-o",d/"res.zip")
            args=[bt/"aapt2","link","-I",jar,"--manifest",d/"AndroidManifest.xml","--java",d/"generated","--no-resource-removal","--no-resource-deduping","-o",d/"unsigned.apk"]
            if target:args.extend(["-I",target])
            if assets:args.extend(["-A",d/"assets"])
            args.append(d/"res.zip");call(*args)
            if java:
                src=d/"Main.java";write(src,java);classes=d/"classes";classes.mkdir();dex=d/"dex";dex.mkdir()
                call(j/"bin/javac","-source","8","-target","8","-classpath",jar,"-d",classes,src,*list((d/"generated").rglob("*.java")))
                call(bt/"d8","--lib",jar,"--min-api","31","--output",dex,*list(classes.rglob("*.class")))
                with zipfile.ZipFile(d/"unsigned.apk","a") as z:z.write(dex/"classes.dex","classes.dex")
            call(bt/"zipalign","-p","-f","4",d/"unsigned.apk",d/"aligned.apk")
            apk=out/(name+".apk")
            call(bt/"apksigner","sign","--ks",ks,"--ks-key-alias","fixture","--ks-pass","env:FIXTURE_PASSWORD","--key-pass","env:FIXTURE_PASSWORD","--out",apk,d/"aligned.apk")
            print(name,call(bt/"aapt2","dump","packagename",apk).strip())
            assert "Verifies" in call(bt/"apksigner","verify","--verbose","--print-certs",apk)
            call(bt/"zipalign","-c","-p","4",apk)
            return apk
        target=pack("CRONCH-Color-Preview",f'<manifest {NS} package="{TARGET}" android:versionCode="1" android:versionName="1"><uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35"/><application android:label="CRONCH Color Preview" android:theme="@android:style/Theme.Material.NoActionBar"><activity android:name=".Main" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>',{"values/colors.xml":'<resources><color name="preview_accent">#777777</color></resources>',"values/overlayable.xml":'<resources><overlayable name="CronchPublic"><policy type="public"><item type="color" name="preview_accent"/></policy></overlayable></resources>'},f'''package {TARGET};
import android.app.Activity;import android.os.Bundle;import android.widget.*;import android.view.Gravity;
public class Main extends Activity {{ @Override public void onResume(){{super.onResume();LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER);l.setOrientation(1);TextView icon=new TextView(this);icon.setText("🐔");icon.setTextSize(80);icon.setBackgroundColor(getColor(R.color.preview_accent));l.addView(icon);TextView label=new TextView(this);label.setText(String.format("CRONCH accent: #%06X",getColor(R.color.preview_accent)&0xffffff));label.setTextSize(22);l.addView(label);setContentView(l);}} }}''')
        assert "preview_accent" in call(bt/"aapt2","dump","overlayable",target)
        value_xml=f'<resources><color name="preview_accent">{q.color}</color></resources>'
        assets={f"overlays/{TARGET}/res/values/colors.xml":value_xml}
        theme=pack("CRONCH-Purple-Theme",f'<manifest {NS} package="{THEME}" android:versionCode="1" android:versionName="1"><uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35"/><application android:label="CRONCH Purple" android:theme="@android:style/Theme.Material.NoActionBar"><meta-data android:name="Substratum_Name" android:value="CRONCH Purple"/><meta-data android:name="Substratum_Author" android:value="CRONCH Labs / crabcakes97"/><meta-data android:name="Substratum_Plugin" android:value="1023"/><activity android:name=".Main" android:exported="true"><intent-filter><action android:name="projekt.substratum.THEME"/><category android:name="android.intent.category.DEFAULT"/></intent-filter></activity></application></manifest>',{"values/strings.xml":"<resources><string name='theme_label'>CRONCH Purple</string></resources>"},f'package {THEME};import android.app.Activity;import android.os.Bundle;import android.widget.TextView;public class Main extends Activity{{public void onCreate(Bundle b){{super.onCreate(b);TextView t=new TextView(this);t.setText("CRONCH Purple — open Substratum to view the theme.");setContentView(t);}}}}',assets)
        # Read actual theme APK asset and validate against the declared target.
        with zipfile.ZipFile(theme) as z: raw=z.read("assets/overlays/"+TARGET+"/res/values/colors.xml")
        if len(raw)>8192 or b"<!DOCTYPE" in raw:raise ValueError("Invalid resource")
        xml=ET.fromstring(raw);items=list(xml)
        if xml.tag!="resources" or len(items)!=1 or items[0].tag!="color" or items[0].attrib!={"name":"preview_accent"} or not re.fullmatch("#[0-9a-fA-F]{6}",items[0].text or ""):raise ValueError("Only target-declared fixture color allowed")
        overlay=pack("CRONCH-Purple-Overlay",f'<manifest {NS} package="{OVERLAY}" android:versionCode="1" android:versionName="1"><uses-sdk android:minSdkVersion="31" android:targetSdkVersion="35"/><overlay android:targetPackage="{TARGET}" android:targetName="CronchPublic" android:category="org.cronch.fixtures.colors" android:isStatic="false" android:resourcesMap="@xml/overlays"/><application android:hasCode="false" android:allowBackup="false" android:label="CRONCH Purple overlay"><meta-data android:name="Substratum_Parent" android:value="{THEME}"/></application></manifest>',{"values/colors.xml":f'<resources><color name="new_accent">{items[0].text}</color></resources>',"xml/overlays.xml":'<overlay><item target="color/preview_accent" value="@color/new_accent"/></overlay>'},None,target=target)
        assert "color/preview_accent" in call(bt/"aapt2","dump","xmltree","--file","res/xml/overlays.xml",overlay)
        assert "CronchPublic" in call(bt/"aapt2","dump","xmltree","--file","AndroidManifest.xml",overlay)
        print("PASS: target, actual template theme and mapped RRO compiled and signed; phone tests pending")
if __name__=="__main__":main()
