/* CRONCH Labs / crabcakes97; SPDX-License-Identifier: GPL-3.0-or-later */
package projekt.substratum.activities.modernoms;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.widget.Toast;
import java.security.MessageDigest;
import java.util.Locale;
import projekt.substratum.modernoms.LegacyMigrationPolicy;
import projekt.substratum.modernoms.OmsInventory;

/** Read-only handoff for the 1026 per-device signer. Never adopts old ownership. */
public final class LegacyFixtureMigration {
    private LegacyFixtureMigration(){}
    private static int user(){return android.os.Process.myUid()/100000;}
    public static boolean isKnownPrior(OmsInventory.Entry e){return LegacyMigrationPolicy.exactPrior(e,user());}
    public static boolean canDisablePinnedFixture(Context c,OmsInventory.Entry e){
        return LegacyMigrationPolicy.exactEnabledFixture(e,user(),FixtureActions.ready(c));
    }
    private static String hex(byte[] bytes){
        StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
    }
    public static boolean hasTrustedOldManager(Context c){
        try{
            PackageInfo p=c.getPackageManager().getPackageInfo(LegacyMigrationPolicy.OLD_1026_APP,PackageManager.GET_SIGNING_CERTIFICATES);
            if(p.applicationInfo==null||p.signingInfo==null||p.signingInfo.hasMultipleSigners())return false;
            Signature[] ss=p.signingInfo.getApkContentsSigners();
            if(ss==null||ss.length!=1)return false;
            String signer=hex(MessageDigest.getInstance("SHA-256").digest(ss[0].toByteArray()));
            return LegacyMigrationPolicy.canOpenOldManager(p.packageName,p.getLongVersionCode(),signer,ss.length,
                (p.applicationInfo.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0);
        }catch(Exception ex){return false;}
    }
    private static void openOriginal(Activity host){
        if(!hasTrustedOldManager(host)){Toast.makeText(host,"Original 1026 manager is missing or its signer does not verify.",Toast.LENGTH_LONG).show();return;}
        Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        i.setComponent(new android.content.ComponentName(LegacyMigrationPolicy.OLD_1026_APP,"projekt.substratum.MainActivity"));
        if(i.resolveActivity(host.getPackageManager())==null){Toast.makeText(host,"Cannot open the verified 1026 manager.",Toast.LENGTH_LONG).show();return;}
        i.putExtra("launch_manager_fragment",true);
        try{host.startActivity(i);}catch(Exception e){Toast.makeText(host,"Cannot open original manager.",Toast.LENGTH_LONG).show();}
    }
    public static void showPriorHelp(Activity host,OmsInventory.Entry e){
        if(!isKnownPrior(e))return;
        String message="Only the exact earlier CRONCH Color Preview test overlay is recognized: "+e.packageName+
            "\n\nIts device-generated signing key and ownership record belong to the original 1026 app. This version does not inherit that key or record and cannot independently verify the old overlay's signer. No direct change will be made. "+
            "Open the verified 1026 manager, select this exact overlay, and disable it. Return to Foundry to refresh its native state. Do not uninstall the original manager or disable unrelated overlays.";
        AlertDialog.Builder d=new AlertDialog.Builder(host).setTitle("Previous QA overlay • safe handoff").setMessage(message);
        if(hasTrustedOldManager(host))d.setPositiveButton("Open verified 1026 Manager",(dialog,w)->openOriginal(host)).setNegativeButton(android.R.string.cancel,null);
        else d.setPositiveButton(android.R.string.ok,null);
        d.show();
    }
    /** The precompiled fixture is an independently pinned exact package. */
    public static void disablePinnedFixture(Activity host,OmsInventory.Entry e,Runnable refreshed){
        if(!canDisablePinnedFixture(host,e)){
            new AlertDialog.Builder(host).setTitle("Fixture not verified")
                .setMessage("Only the exact enabled, signed original Color Preview fixture for this Android user can be disabled here.")
                .setPositiveButton(android.R.string.ok,null).show();return;
        }
        // Existing confirmation and fresh signature/native-state checks; disable
        // only, no adoption, enable, package update or uninstallation.
        FixtureActions.changeDialog(host,false,refreshed);
    }
}
