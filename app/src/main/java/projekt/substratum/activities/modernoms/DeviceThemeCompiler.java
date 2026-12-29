/* CRONCH Labs / crabcakes97. SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.activities.modernoms;
import android.content.Context;
import android.content.pm.*;
import android.security.keystore.*;
import android.os.Build;
import com.android.apksig.ApkSigner;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.concurrent.TimeUnit;
import projekt.substratum.modernoms.PublicScalarCompiler;
import projekt.substratum.modernoms.LegacyThemeVariants;

/** Real device-side AAPT2 for literal public resource-map overlays; no root or package-manager writes during compilation. */
public final class DeviceThemeCompiler {
    private DeviceThemeCompiler(){}
    private static final String PREFIX="org.cronch.foundry1028.o";
    private static final String KEY_ALIAS="foundry_public_overlays_v1";
    public static final String CAT="org.cronch.generated.public_resources";
    private static void require(boolean v,String why){if(!v)throw new IllegalArgumentException(why);}
    private static boolean pkg(String p){return p!=null&&p.matches("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+");}
    private static ApplicationInfo ordinaryTarget(Context c,String target) throws Exception {
        require(pkg(target)&&!target.equals("com.android.systemui")&&!target.equals("com.android.settings"),"System targets are not supported in this QA compiler");
        ApplicationInfo a=c.getPackageManager().getApplicationInfo(target,0);
        require((a.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0,"Compiler requires an ordinary user-installed target");
        require(a.splitSourceDirs==null||a.splitSourceDirs.length==0,"Split target resource tables are not yet supported");
        return a;
    }
    private static String hex(byte[] bytes){StringBuilder b=new StringBuilder();for(byte v:bytes)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();}
    public static String packageFor(String theme,String target) throws Exception {
        require(pkg(theme)&&pkg(target),"Invalid package");
        return PREFIX+hex(MessageDigest.getInstance("SHA-256").digest((theme+"\n"+target).getBytes(StandardCharsets.UTF_8))).substring(0,24);
    }
    private static String exec(Context c,String... args) throws Exception {
        File bin=new File(c.getApplicationInfo().nativeLibraryDir,"libcronch_aapt2.so");
        if(!bin.isFile()||!bin.canExecute())throw new IOException("Bundled native AAPT2 unavailable for this ABI");
        ArrayList<String> cmd=new ArrayList<>();cmd.add(bin.getAbsolutePath());Collections.addAll(cmd,args);
        ProcessBuilder pb=new ProcessBuilder(cmd);pb.redirectErrorStream(true);
        pb.environment().put("LD_LIBRARY_PATH",bin.getParent());pb.environment().put("TMPDIR",c.getCacheDir().getAbsolutePath());
        java.lang.Process p=pb.start();ByteArrayOutputStream buffer=new ByteArrayOutputStream();final boolean[] overflow={false};
        Thread read=new Thread(()->{try(InputStream in=p.getInputStream()){byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;){if(buffer.size()+n>1024*1024){overflow[0]=true;p.destroyForcibly();return;}buffer.write(b,0,n);}}catch(IOException e){overflow[0]=true;}});
        read.start();p.getOutputStream().close();
        if(!p.waitFor(90,TimeUnit.SECONDS)){p.destroyForcibly();throw new IOException("AAPT2 timed out");}
        read.join(4000);if(read.isAlive()||overflow[0])throw new IOException("AAPT2 output unavailable or exceeded bound");
        String output=new String(buffer.toByteArray(),StandardCharsets.UTF_8);
        if(p.exitValue()!=0)throw new IOException("AAPT2: "+output.substring(0,Math.min(4000,output.length()))+" (exit "+p.exitValue()+")");
        return output;
    }
    public static String version(Context c)throws Exception{return exec(c,"version").trim();}
    private static void write(File f,String text)throws IOException{File parent=f.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create staging directory");try(OutputStream out=new FileOutputStream(f)){out.write(text.getBytes(StandardCharsets.UTF_8));}}
    private static String read(InputStream in)throws IOException{try(InputStream s=in;ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[4096];for(int n;(n=s.read(b))!=-1;){if(o.size()+n>65536)throw new IOException("Scalar resource file too large");o.write(b,0,n);}return new String(o.toByteArray(),StandardCharsets.UTF_8);}}
    static LegacyThemeVariants.Assets themeAssets(Context c,String theme)throws Exception {
        require(pkg(theme),"Invalid theme package");
        android.content.res.AssetManager assets=c.getPackageManager().getResourcesForApplication(theme).getAssets();
        android.content.pm.ApplicationInfo info=c.getPackageManager().getApplicationInfo(theme,android.content.pm.PackageManager.GET_META_DATA);
        final boolean locked=info.metaData!=null&&info.metaData.containsKey("Substratum_Encryption");
        return new LegacyThemeVariants.Assets(){
            @Override public boolean encrypted(){return locked;}
            @Override public String[] list(String path)throws IOException{return assets.list(path);}
            @Override public String read(String path)throws IOException{if(locked||path.endsWith(".enc"))throw new IOException(LegacyThemeVariants.LOCKED);return DeviceThemeCompiler.read(assets.open(path));}
        };
    }
    static String targetLimitation(Context c,String target){
        try{ordinaryTarget(c,target);return "";}catch(Exception e){return e.getMessage()==null?"Unsupported or unavailable target":e.getMessage();}
    }
    public static Map<String,String> themeResources(Context c,String theme,String target)throws Exception{
        return themeResources(c,theme,target,LegacyThemeVariants.Selection.defaults());
    }
    public static Map<String,String> themeResources(Context c,String theme,String target,LegacyThemeVariants.Selection selection)throws Exception{
        ordinaryTarget(c,target);
        return LegacyThemeVariants.assemble(themeAssets(c,theme),target,selection);
    }
    private static KeyStore.Entry signingKey()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(KEY_ALIAS)){
            KeyPairGenerator g=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA,"AndroidKeyStore");
            g.initialize(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
                .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA512)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1,KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                .setCertificateSubject(new javax.security.auth.x500.X500Principal("CN=CRONCH Public Theme"))
                .setCertificateNotBefore(new Date(0L)).setCertificateNotAfter(new Date(4102444800000L)).build());g.generateKeyPair();
        }
        return ks.getEntry(KEY_ALIAS,null);
    }
    public static final class Compilation {
        public final File apk; public final String id,theme,target,group,certSha,apkSha;
        public final Map<String,String> values; public final long version;
        Compilation(File apk,String id,String theme,String target,String group,String certSha,String apkSha,Map<String,String> values,long version){
            this.apk=apk;this.id=id;this.theme=theme;this.target=target;this.group=group;this.certSha=certSha;this.apkSha=apkSha;
            this.values=Collections.unmodifiableMap(new LinkedHashMap<>(values));this.version=version;
        }
    }
    public static final class InstalledRecord {
        public final String id,theme,target,group,certSha,apkSha;
        public final Map<String,String> values;public final long version;
        InstalledRecord(String id,org.json.JSONObject o)throws Exception{
            this.id=id;theme=o.getString("theme");target=o.getString("target");group=o.getString("group");certSha=o.getString("cert");apkSha=o.getString("apk");version=o.getLong("version");
            Map<String,String> copy=new LinkedHashMap<>();org.json.JSONObject v=o.getJSONObject("values");
            for(Iterator<String> keys=v.keys();keys.hasNext();){String k=keys.next();copy.put(k,v.getString(k));}values=Collections.unmodifiableMap(copy);
        }
    }
    private static android.content.SharedPreferences registry(Context c){return c.getSharedPreferences("foundry_generated",0);}
    static InstalledRecord installedRecord(Context c,String id)throws Exception{
        String raw=registry(c).getString(id,null);return raw==null?null:new InstalledRecord(id,new org.json.JSONObject(raw));
    }
    static boolean packageExists(Context c,String id){
        try{c.getPackageManager().getPackageInfo(id,0);return true;}catch(PackageManager.NameNotFoundException e){return false;}
    }
    static String digest(File file)throws Exception{
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(file)){byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;)sha.update(b,0,n);}
        return hex(sha.digest());
    }
    public static synchronized Compilation compile(Context c,String theme,String target,Map<String,String> values)throws Exception{
        ApplicationInfo application=ordinaryTarget(c,target);
        version(c);
        Map<String,String> policy=PublicScalarCompiler.publicResources(exec(c,"dump","overlayable",application.sourceDir));
        PublicScalarCompiler.Rendered r=PublicScalarCompiler.render(policy,values);
        String id=packageFor(theme,target);
        File folder=new File(c.getCacheDir(),"cronch_compiled"),dir=new File(folder,id);
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Could not create compiled cache");
        File manifest=new File(dir,"AndroidManifest.xml"),res=new File(dir,"res"),archive=new File(dir,"resources.zip"),unsigned=new File(dir,"unsigned.apk"),apk=new File(dir,id+".apk");
        long oldVersion=0;try{oldVersion=c.getPackageManager().getPackageInfo(id,0).getLongVersionCode();}catch(PackageManager.NameNotFoundException ignored){}
        long nextVersion=Math.max(oldVersion+1,System.currentTimeMillis()/1000);require(nextVersion<=Integer.MAX_VALUE,"Version code exhausted");
        int version=(int)nextVersion;
        write(manifest,"<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\""+id+"\" android:versionCode=\""+version+"\" android:versionName=\"1\"><uses-sdk android:minSdkVersion=\"31\" android:targetSdkVersion=\"35\"/><overlay android:targetPackage=\""+target+"\" android:targetName=\""+r.group+"\" android:category=\""+CAT+"\" android:isStatic=\"false\" android:resourcesMap=\"@xml/overlays\"/><application android:hasCode=\"false\" android:allowBackup=\"false\" android:label=\"Overlay Foundry public overlay\"><meta-data android:name=\"Substratum_Parent\" android:value=\""+theme+"\"/></application></manifest>");
        write(new File(res,"values/colors.xml"),r.values);write(new File(res,"xml/overlays.xml"),r.map);
        exec(c,"compile","--dir",res.getAbsolutePath(),"-o",archive.getAbsolutePath());
        exec(c,"link","-I","/system/framework/framework-res.apk","-I",application.sourceDir,"--manifest",manifest.getAbsolutePath(),"--no-resource-removal","--no-resource-deduping","-o",unsigned.getAbsolutePath(),archive.getAbsolutePath());
        require(id.equals(exec(c,"dump","packagename",unsigned.getAbsolutePath()).trim()),"Unexpected compiled package");
        KeyStore.PrivateKeyEntry entry=(KeyStore.PrivateKeyEntry)signingKey();
        X509Certificate cert=(X509Certificate)entry.getCertificate();
        ApkSigner.SignerConfig config=new ApkSigner.SignerConfig.Builder("cronch",entry.getPrivateKey(),Collections.singletonList(cert)).build();
        new ApkSigner.Builder(Collections.singletonList(config)).setInputApk(unsigned).setOutputApk(apk).setMinSdkVersion(31).setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(false).build().sign();
        android.content.pm.PackageInfo info=c.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        String digest=hex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
        require(info!=null&&id.equals(info.packageName)&&digest.equals(signer(info)),"Generated APK signature verification failed");
        return new Compilation(apk,id,theme,target,r.group,digest,digest(apk),values,nextVersion);
    }
    private static String signer(PackageInfo p)throws Exception{
        if(p.signingInfo==null||p.signingInfo.hasMultipleSigners())return "";
        android.content.pm.Signature[] s=p.signingInfo.getApkContentsSigners();
        return s.length==1?hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray())):"";
    }
    static void verifyArchive(Context c,Compilation compiled)throws Exception{
        ordinaryTarget(c,compiled.target);require(compiled.id.equals(packageFor(compiled.theme,compiled.target)),"Generated identity changed");
        File exact=new File(new File(new File(c.getCacheDir(),"cronch_compiled"),compiled.id),compiled.id+".apk");
        require(compiled.apk.getCanonicalFile().equals(exact.getCanonicalFile())&&compiled.apk.isFile()&&compiled.apk.length()>0&&compiled.apk.length()<=16L*1024*1024,"Unexpected compiler APK path or size");
        require(compiled.apkSha.equals(digest(compiled.apk)),"Compiler APK bytes changed");
        KeyStore.PrivateKeyEntry key=(KeyStore.PrivateKeyEntry)signingKey();
        String cert=hex(MessageDigest.getInstance("SHA-256").digest(key.getCertificate().getEncoded()));
        require(cert.equals(compiled.certSha),"Compiler key changed");
        PackageInfo info=c.getPackageManager().getPackageArchiveInfo(compiled.apk.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES|PackageManager.GET_META_DATA|PackageManager.GET_PERMISSIONS|PackageManager.GET_ACTIVITIES|PackageManager.GET_SERVICES|PackageManager.GET_RECEIVERS|PackageManager.GET_PROVIDERS);
        require(info!=null&&compiled.id.equals(info.packageName)&&compiled.certSha.equals(signer(info))&&info.applicationInfo!=null,"Archive signature or package mismatch");
        require((info.applicationInfo.flags&ApplicationInfo.FLAG_HAS_CODE)==0&&info.applicationInfo.metaData!=null&&compiled.theme.equals(info.applicationInfo.metaData.getString("Substratum_Parent")),"Not the expected resource-only theme APK");
        require(empty(info.requestedPermissions)&&empty(info.activities)&&empty(info.services)&&empty(info.receivers)&&empty(info.providers),"Compiler APK contains components or permissions");
        require(info.getLongVersionCode()==compiled.version,"Compiler APK version mismatch");
        com.android.apksig.ApkVerifier.Result checked=new com.android.apksig.ApkVerifier.Builder(compiled.apk).setMinCheckedPlatformVersion(31).build().verify();
        require(checked.isVerified()&&checked.isVerifiedUsingV2Scheme()&&checked.getSignerCertificates().size()==1&&compiled.certSha.equals(hex(MessageDigest.getInstance("SHA-256").digest(checked.getSignerCertificates().get(0).getEncoded()))),"Independent APK v2 signature verification failed");
        String manifest=exec(c,"dump","xmltree","--file","AndroidManifest.xml",compiled.apk.getAbsolutePath());
        require(projekt.substratum.modernoms.FoundryManifestPolicy.verify(manifest,compiled.id,compiled.target,compiled.group,CAT),"Generated APK native manifest does not match requested overlay");
        try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(compiled.apk)){
            for(Enumeration<? extends java.util.zip.ZipEntry> e=zip.entries();e.hasMoreElements();){
                String n=e.nextElement().getName();
                require(n.equals("AndroidManifest.xml")||n.equals("resources.arsc")||n.startsWith("res/"),"Unexpected generated overlay APK entry: "+n);
            }
        }
    }
    private static boolean empty(Object[] values){return values==null||values.length==0;}
    static boolean installedMatches(Context c,Compilation a){
        try{
            PackageInfo p=c.getPackageManager().getPackageInfo(a.id,PackageManager.GET_SIGNING_CERTIFICATES|PackageManager.GET_META_DATA);
            return p.applicationInfo!=null&&(p.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP|ApplicationInfo.FLAG_HAS_CODE))==0
                &&p.applicationInfo.metaData!=null&&a.theme.equals(p.applicationInfo.metaData.getString("Substratum_Parent"))
                &&a.certSha.equals(signer(p))&&p.getLongVersionCode()==a.version&&a.apkSha.equals(digest(new File(p.applicationInfo.sourceDir)));
        }catch(Exception e){return false;}
    }
    static void register(Context c,Compilation a)throws Exception{
        require(installedMatches(c,a),"Installed package bytes/signature not verified");
        org.json.JSONObject v=new org.json.JSONObject();for(Map.Entry<String,String> row:a.values.entrySet())v.put(row.getKey(),row.getValue());
        org.json.JSONObject record=new org.json.JSONObject().put("theme",a.theme).put("target",a.target).put("group",a.group).put("cert",a.certSha).put("apk",a.apkSha).put("version",a.version).put("values",v);
        require(registry(c).edit().putString(a.id,record.toString()).commit(),"Could not save installed overlay ownership");
    }
    static void forget(Context c,String id){registry(c).edit().remove(id).apply();}
    public static boolean verifiedInstalled(Context c,String pkg,String target){
        try{if(!pkg.startsWith(PREFIX)||!pkg.matches(java.util.regex.Pattern.quote(PREFIX)+"[0-9a-f]{24}"))return false;
            ordinaryTarget(c,target);
            InstalledRecord record=installedRecord(c,pkg);
            if(record==null||!target.equals(record.target)||!pkg.equals(packageFor(record.theme,target)))return false;
            PackageInfo p=c.getPackageManager().getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES|PackageManager.GET_META_DATA);
            return p.applicationInfo!=null&&(p.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP|ApplicationInfo.FLAG_HAS_CODE))==0
                &&p.applicationInfo.metaData!=null&&record.theme.equals(p.applicationInfo.metaData.getString("Substratum_Parent"))&&record.certSha.equals(signer(p))
                &&record.version==p.getLongVersionCode()&&record.apkSha.equals(digest(new File(p.applicationInfo.sourceDir)));
        }catch(Exception ex){return false;}
    }
}
