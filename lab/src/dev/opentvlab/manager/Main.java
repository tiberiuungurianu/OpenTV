package dev.opentvlab.manager;
import android.app.*;
import android.bluetooth.BluetoothAdapter;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.media.*;
import android.net.wifi.WifiManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Main extends Activity {
    LinearLayout nav;
    TextView report;
    ScrollView pane;
    boolean apps;
    static final int MINT=0xff70ead1, DARK=0xff091526;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void item(String label, Runnable action){
        Button b=new Button(this);
        b.setText(label); b.setAllCaps(false); b.setTextSize(16);
        b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
        b.setPadding(dp(16),0,0,0);
        b.setTextColor(0xffebf4ff); b.setBackgroundColor(0xff18304b);
        b.setOnFocusChangeListener((v,f)->{
            b.setBackgroundColor(f?MINT:0xff18304b);
            b.setTextColor(f?DARK:0xffebf4ff);
        });
        b.setOnClickListener(v->{try{action.run();}catch(RuntimeException e){message("Unavailable on this firmware");}});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(45));
        p.bottomMargin=dp(4); nav.addView(b,p);
    }
    void settings(String label,String action){item(label,()->startActivity(new Intent(action)));}
    public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);
        root.setBackgroundColor(DARK);root.setPadding(dp(28),dp(20),dp(28),dp(20));
        ScrollView left=new ScrollView(this);
        nav=new LinearLayout(this);nav.setOrientation(LinearLayout.VERTICAL);
        left.addView(nav);root.addView(left,new LinearLayout.LayoutParams(dp(245),-1));
        pane=new ScrollView(this);pane.setFocusable(true);
        report=new TextView(this);report.setTextSize(17);report.setTextColor(0xffe6f2ff);
        report.setLineSpacing(dp(4),1);report.setPadding(dp(24),0,dp(6),dp(20));
        pane.addView(report);root.addView(pane,new LinearLayout.LayoutParams(0,-1,1));
        item("Settings launcher",this::settingsLauncher);
        item("Scan + save to USB",()->fingerprint(true));
        item("Last USB result",()->notice(getSharedPreferences("usb",0).getString("status","No scan recorded.")));
        item("View fingerprints",()->notice(hashes));
        item("Refresh diagnostics",()->show(false));
        item("Settings access",this::menus);
        item("Review six packages",()->reviewList(true));
        item("Fingerprint APKs",this::fingerprint);
        item("User app controls",()->reviewList(false));

        item("Save to Download",()->saveDownload());
        item("View full report",()->{report.setText(audit());pane.scrollTo(0,0);});
        item("Permissions",()->notice(permissions()));
        item("Change Wi-Fi…",this::wifi);
        item("Installed apps",()->show(true));
        settings("Bluetooth settings",Settings.ACTION_BLUETOOTH_SETTINGS);
        settings("Wi-Fi settings",Settings.ACTION_WIFI_SETTINGS);
        settings("Sound settings",Settings.ACTION_SOUND_SETTINGS);
        settings("Android settings",Settings.ACTION_SETTINGS);
        item("ADB status",()->notice(debugStatus()));
        item("Developer options",()->{
            try{startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));}
            catch(ActivityNotFoundException e){notice("No Developer options handler. Try About device.");}
            catch(SecurityException e){notice("Android blocked access to Developer options.");}
        });
        settings("About device",Settings.ACTION_DEVICE_INFO_SETTINGS);
        settings("Manage apps",Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS);
        item("Save with picker",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
             .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
             .putExtra(Intent.EXTRA_TITLE,"OpenTV.txt"),7));
        item("Change Bluetooth…",this::change);
        hashes=getSharedPreferences("usb",0).getString("hashes",hashes);
        setContentView(root);nav.getChildAt(0).requestFocus();
    }
    protected void onResume(){super.onResume();show(apps);}
    void change(){
        BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
        if(a==null){message("Android exposes no Bluetooth adapter");return;}
        int state=a.getState();
        if(state!=10 && state!=12){message("Wait for Bluetooth to finish switching");return;}
        boolean off=state==12;
        AlertDialog d=new AlertDialog.Builder(this).setTitle(off?"Turn Bluetooth off?":"Turn Bluetooth on?")
        .setMessage(off?"Bluetooth remotes and speakers may stop working. Only continue with a tested infrared remote or USB keyboard.":"This enables the Bluetooth radio.")
        .setNegativeButton("Cancel",null).setPositiveButton(off?"Turn off":"Turn on",(dialog,id)->{
            try{
                boolean ok=off?a.disable():a.enable();
                message(ok?"Request sent. Check the refreshed status.":"Request declined");
                report.postDelayed(()->{if(!isDestroyed())show(false);},3000);
            }catch(RuntimeException e){message("Firmware blocked this change");}
        }).show();
        d.getButton(-2).requestFocus();
    }
    String audio(int type){
        switch(type){
            case 2:return "Built-in speaker";
            case 3:return "Wired headset";
            case 4:return "Wired headphones";
            case 7:case 8:return "Bluetooth audio";
            case 9:return "HDMI";
            case 10:return "HDMI ARC";
            case 5:return "Analogue line";
            case 6:return "Digital line";
            default:return "Output type "+type;
        }
    }
    String permissions(){
        String s="APP PERMISSIONS\n";
        for(String p:new String[]{"BLUETOOTH","BLUETOOTH_ADMIN","ACCESS_WIFI_STATE","CHANGE_WIFI_STATE","ACCESS_NETWORK_STATE","WRITE_EXTERNAL_STORAGE"})
            s+=p+"    "+(checkSelfPermission("android.permission."+p)==0?"Granted":"Not granted")+"\n";
        return s+"\nStorage is requested only for Download. USB uses an app folder.\n";
    }
    void notice(String text){
        new AlertDialog.Builder(this).setTitle("OpenTV Lab 1.3.1").setMessage(text).setPositiveButton("OK",null).show();
    }
    interface Section {String read() throws Exception;}
    void section(StringBuilder b,String label,Section fn){
        b.append("\n\n=== ").append(label).append(" ===\n");
        try{b.append(fn.read());}catch(Exception e){b.append("Unavailable: ").append(e.getClass().getSimpleName());}
    }
    String inventory(){
        android.content.pm.PackageManager pm=getPackageManager();
        ArrayList<String> rows=new ArrayList<>();
        for(ApplicationInfo a:pm.getInstalledApplications(0)){
            String line=a.packageName+" | "+(((a.flags&1)!=0)?"system":"user")+" | "+(a.enabled?"enabled":"disabled");
            try{
                android.content.pm.PackageInfo p=pm.getPackageInfo(a.packageName,android.content.pm.PackageManager.GET_PERMISSIONS);
                line+=" | "+a.loadLabel(pm)+" | "+p.versionName+" ("+p.versionCode+")";
                if(p.requestedPermissions!=null)for(int i=0;i<p.requestedPermissions.length;i++){
                    String name=p.requestedPermissions[i];
                    if(name.matches("android.permission.(RECEIVE_BOOT_COMPLETED|INTERNET|CHANGE_WIFI_STATE|BLUETOOTH_ADMIN|RECORD_AUDIO|WRITE_SETTINGS|MODIFY_AUDIO_SETTINGS|WAKE_LOCK|CHANGE_NETWORK_STATE)"))
                        line+=" "+name.substring(19)+(p.requestedPermissionsFlags!=null&&(p.requestedPermissionsFlags[i]&2)!=0?"+":"?");
                }
            }catch(Exception e){line+=" | partial";}
            rows.add(line);
        }
        Collections.sort(rows);
        return rows.size()+" packages. + granted, ? requested without confirmed grant. Permissions do not establish activity.\n"+android.text.TextUtils.join("\n",rows);
    }
    String debugStatus(){
        String s="";
        for(String key:new String[]{"adb_enabled","development_settings_enabled"}){
            try{
                int v=Settings.Global.getInt(getContentResolver(),key,-1);
                s+=key+" = "+(v==1?"On":v==0?"Off":"Unknown")+"\n";
            }catch(Exception e){s+=key+" unavailable\n";}
        }
        return s+"Developer menu handler: "+(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).resolveActivity(getPackageManager())!=null?"found":"unavailable")+"\nThese flags cannot confirm network ADB or an authorised connection.";
    }
    static final String[] CHECK={
        "io.nexus.drifter","com.siliconworks.firmware","com.dalvikengine.sdk",
        "com.android.systemdex","fyahrebrands.vpn.betavpn","com.android.media.module.services"};
    volatile String hashes="Not calculated. Choose Fingerprint APKs first.";
    boolean working;
    String hex(byte[] bytes){
        StringBuilder b=new StringBuilder();
        for(byte v:bytes)b.append(Integer.toHexString((v&255)+256).substring(1));
        return b.toString();
    }
    boolean system(ApplicationInfo a){
        return (a.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;
    }
    String inspect(String name){
        try{
            android.content.pm.PackageManager pm=getPackageManager();
            android.content.pm.PackageInfo p=pm.getPackageInfo(name,64);
            String s=name+" | "+p.versionName+" ("+p.versionCode+")"+(system(p.applicationInfo)?" system":" user")+
                "\nInstalled "+new Date(p.firstInstallTime)+"\nUpdated "+new Date(p.lastUpdateTime);
            try{s+="\nInstaller: "+pm.getInstallerPackageName(name);}catch(Exception e){s+="\nInstaller unknown";}
            if(p.signatures!=null)for(android.content.pm.Signature sig:p.signatures)
                s+="\nSigner SHA-256: "+hex(java.security.MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()));
            return s;
        }catch(android.content.pm.PackageManager.NameNotFoundException e){return name+" | not listed";}
        catch(Exception e){return name+" | details unavailable";}
    }
    String review(){
        StringBuilder s=new StringBuilder("Names are indicators only. Missing packages do not establish a clean system.\n");
        for(String n:CHECK)s.append("\n").append(inspect(n)).append("\n");
        return s.toString();
    }
    void fingerprint(){fingerprint(false);}
    void fingerprint(boolean export){
        if(working){message("Calculation in progress");return;}
        working=true; hashes="Calculating. Wait for completion before saving.";
        message(hashes);
        if(export){
            report.setText("OpenTV Lab 1.3.1\n\nScanning six packages and verifying the USB copy. Keep the drive connected.");
            getSharedPreferences("usb",0).edit().putString("status","Scan started. No verified result yet.").apply();
        }
        new Thread(()->{
            StringBuilder result=new StringBuilder("SHA-256 snapshot "+new Date()+"\n");
            byte[] buf=new byte[65536];
            for(String n:CHECK){
                result.append(n).append("\n");
                try{
                    ApplicationInfo a=getPackageManager().getApplicationInfo(n,0);
                    List<String> paths=new ArrayList<>();paths.add(a.sourceDir);
                    if(a.splitSourceDirs!=null)Collections.addAll(paths,a.splitSourceDirs);
                    int idx=0;
                    for(String path:paths){
                        java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");
                        try(java.io.InputStream in=new java.io.FileInputStream(path)){
                            int count;
                            while((count=in.read(buf))!=-1)md.update(buf,0,count);
                        }
                        result.append(idx==0?"base":"split "+idx).append(" ").append(hex(md.digest())).append("\n");idx++;
                    }
                }catch(Exception e){result.append("Unavailable: ").append(e.getClass().getSimpleName()).append("\n");}
            }
            hashes=result.toString();
            getSharedPreferences("usb",0).edit().putString("hashes",hashes).apply();
            final String outcome=export?writeUsb(): "Fingerprint check complete. Select View fingerprints.";
            if(export)getSharedPreferences("usb",0).edit().putString("status",outcome).commit();
            runOnUiThread(()->{
                working=false;
                if(!isFinishing()&&!isDestroyed()){report.setText(outcome);pane.scrollTo(0,0);notice(outcome);}
            });
        }).start();
    }
    void launch(Intent i){
        try{startActivity(i);}
        catch(RuntimeException e){notice("This firmware does not offer access through this shortcut.");}
    }
    void reviewList(boolean flagged){
        ArrayList<String> ids=new ArrayList<>(),labels=new ArrayList<>();
        if(flagged)Collections.addAll(ids,CHECK);
        else{
            for(ApplicationInfo a:getPackageManager().getInstalledApplications(0))
                if(!system(a)&&!getPackageName().equals(a.packageName))ids.add(a.packageName);
            Collections.sort(ids);
        }
        for(String n:ids){
            try{
                ApplicationInfo a=getPackageManager().getApplicationInfo(n,0);
                labels.add(a.loadLabel(getPackageManager())+"  /  "+n);
            }catch(Exception e){labels.add("[Not listed] "+n);}
        }
        new AlertDialog.Builder(this).setTitle(flagged?"Review matches • names alone are inconclusive":"User applications")
            .setItems(labels.toArray(new String[0]),(d,k)->details(ids.get(k))).setNegativeButton("Close",null).show();
    }
    void details(String name){
        android.net.Uri uri=android.net.Uri.parse("package:"+name);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("Application details")
            .setMessage(inspect(name)).setNegativeButton("Close",null)
            .setNeutralButton("App info",(d,i)->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,uri)));
        try{
            if(!system(getPackageManager().getApplicationInfo(name,0)))
                builder.setPositiveButton("Uninstall…",(d,i)->{
                    AlertDialog confirm=new AlertDialog.Builder(this).setTitle("Request removal?")
                        .setMessage(name+"\n\nRemoval may erase this app’s data. Android must confirm the uninstall.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Continue",(x,y)->{
                            hashes="Recalculate after removal.";
                            launch(new Intent(Intent.ACTION_DELETE,uri));
                        }).show();
                    confirm.getButton(-2).requestFocus();
                });
        }catch(Exception ignored){}
        builder.show().getButton(-2).requestFocus();
    }
    // Limit discovery to system settings apps and public settings screens.
    static final String[] SETTINGS_PACKAGES={"com.android.settings","com.android.tv.settings","com.cvte.tv.androidsetting"};
    static final String[] SETTINGS_ACTIONS={Settings.ACTION_SETTINGS,Settings.ACTION_DEVICE_INFO_SETTINGS,Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS};
    static final String[] SETTINGS_LABELS={"Settings","About","Developer options"};
    class Catalogue {
        ArrayList<String> labels=new ArrayList<>();
        ArrayList<ComponentName> targets=new ArrayList<>();
        String status="";
        void add(android.content.pm.ActivityInfo a,String label){
            if(a==null||!a.exported||!a.enabled||!a.applicationInfo.enabled||!system(a.applicationInfo))return;
            if(a.permission!=null&&checkSelfPermission(a.permission)!=0)return;
            ComponentName c=new ComponentName(a.packageName,a.name);
            if(targets.contains(c))return;
            targets.add(c);labels.add(label+"  /  "+c.flattenToShortString());
        }
        Catalogue(){
            android.content.pm.PackageManager pm=getPackageManager();
            for(String pkg:SETTINGS_PACKAGES){
                try{
                    android.content.pm.PackageInfo p=pm.getPackageInfo(pkg,android.content.pm.PackageManager.GET_ACTIVITIES);
                    int start=targets.size();
                    for(int i=0;i<SETTINGS_ACTIONS.length;i++){
                        Intent intent=new Intent(SETTINGS_ACTIONS[i]).setPackage(pkg);
                        for(android.content.pm.ResolveInfo x:pm.queryIntentActivities(intent,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY))
                            add(x.activityInfo,SETTINGS_LABELS[i]);
                    }
                    if(p.activities!=null)for(android.content.pm.ActivityInfo a:p.activities){
                        String name=a.name.substring(Math.max(a.name.lastIndexOf('.'),a.name.lastIndexOf('$'))+1);
                        if(name.matches("DevelopmentSettings(Activity)?|DeveloperOptions(Activity)?|DevelopmentActivity|DeveloperSettingsActivity"))
                            add(a,"Developer options");
                        else if(name.matches("About(Activity|SettingsActivity)?|DeviceInfoSettings(Activity)?|AboutDeviceActivity|AboutTvActivity"))
                            add(a,"About");
                        else if(name.matches("Settings|SettingsActivity|GlobalSettingActivity|MainSettings"))
                            add(a,"Settings");
                    }
                    status+=pkg+"  /  "+(targets.size()-start)+" accessible shortcuts\n";
                }catch(android.content.pm.PackageManager.NameNotFoundException e){status+=pkg+"  /  not listed\n";}
                catch(RuntimeException e){status+=pkg+"  /  unavailable\n";}
            }
        }
        String summary(){return status+"\n"+android.text.TextUtils.join("\n",labels);}
    }
    void settingsLauncher(){
        Catalogue c=new Catalogue();
        ArrayList<String> rows=new ArrayList<>(c.labels);
        rows.add("Show package status");
        new AlertDialog.Builder(this).setTitle("Settings launcher")
            .setItems(rows.toArray(new String[0]),(d,k)->{
                if(k==c.targets.size()){notice(c.status);return;}
                ComponentName target=c.targets.get(k);
                try{
                    startActivity(new Intent().setComponent(target));
                }catch(SecurityException ex){notice("Android denied access to "+target.flattenToShortString());}
                catch(RuntimeException ex){notice("Could not open "+target.flattenToShortString());}
            }).setNegativeButton("Close",null).show();
    }
    void menus(){
        String[] labels={"Android settings","About device","Developer options","Manage apps","Security","Wi-Fi","Bluetooth","Sound","Home","Display","Storage","Accessibility","Wireless"};
        String[] actions={Settings.ACTION_SETTINGS,Settings.ACTION_DEVICE_INFO_SETTINGS,Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,Settings.ACTION_SECURITY_SETTINGS,Settings.ACTION_WIFI_SETTINGS,Settings.ACTION_BLUETOOTH_SETTINGS,Settings.ACTION_SOUND_SETTINGS,Settings.ACTION_HOME_SETTINGS,Settings.ACTION_DISPLAY_SETTINGS,Settings.ACTION_INTERNAL_STORAGE_SETTINGS,Settings.ACTION_ACCESSIBILITY_SETTINGS,Settings.ACTION_WIRELESS_SETTINGS};
        for(int i=0;i<actions.length;i++)if(new Intent(actions[i]).resolveActivity(getPackageManager())==null)labels[i]+="  (no handler)";
        new AlertDialog.Builder(this).setTitle("Android settings shortcuts").setItems(labels,(d,k)->launch(new Intent(actions[k]))).show();
    }
    String audit(){
        StringBuilder b=new StringBuilder("OpenTV Lab 1.3.1 | Android snapshot | "+new java.util.Date());
        section(b,"Settings launcher",()->new Catalogue().summary());
        section(b,"Overview",this::diagnostics); section(b,"Debugging",this::debugStatus);
        section(b,"Package review",this::review);
        section(b,"APK fingerprints",()->hashes);
        section(b,"Permissions",this::permissions);
        section(b,"Firmware and resources",()->{
            ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();
            ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
            StatFs f=new StatFs(Environment.getDataDirectory().getPath());
            return Build.BRAND+" "+Build.PRODUCT+" "+Build.DEVICE+" "+Build.TYPE+" patch "+Build.VERSION.SECURITY_PATCH+
                "\nABI "+Arrays.toString(Build.SUPPORTED_ABIS)+" cores "+Runtime.getRuntime().availableProcessors()+
                "\nRAM available MiB "+m.availMem/1048576+" low memory "+m.lowMemory+
                "\nData partition MiB available/total "+f.getAvailableBytes()/1048576+"/"+f.getTotalBytes()/1048576;
        });
        section(b,"Framework settings (null = unknown)",()->{
            StringBuilder r=new StringBuilder();
            for(String key:new String[]{"adb_enabled","development_settings_enabled","bluetooth_on","ble_scan_always_enabled","wifi_on","wifi_scan_always_enabled","wifi_display_on","stay_on_while_plugged_in","window_animation_scale","transition_animation_scale","animator_duration_scale","hdmi_control_enabled","hdmi_control_auto_wakeup_enabled"}){
                try{r.append(key+" = "+Settings.Global.getString(getContentResolver(),key)+"\n");}
                catch(Exception e){r.append(key+" unavailable\n");}
            }
            return r.toString();
        });
        section(b,"Network transports",()->{
            android.net.ConnectivityManager c=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            String r="";
            for(android.net.Network n:c.getAllNetworks()){
                android.net.NetworkCapabilities cap=c.getNetworkCapabilities(n);
                if(cap!=null)r+="Wi-Fi="+cap.hasTransport(1)+" Ethernet="+cap.hasTransport(3)+" validated="+cap.hasCapability(16)+"\n";
            }
            return r.isEmpty()?"None reported":r;
        });
        section(b,"Audio",()->{
            AudioManager m=(AudioManager)getSystemService(AUDIO_SERVICE);
            String r="Media volume "+m.getStreamVolume(3)+"/"+m.getStreamMaxVolume(3)+" mode "+m.getMode()+"\n";
            for(AudioDeviceInfo i:m.getDevices(AudioManager.GET_DEVICES_OUTPUTS))r+=audio(i.getType())+" type "+i.getType()+"\n";
            return r;
        });
        section(b,"TV inputs (framework only)",()->{
            android.media.tv.TvInputManager t=(android.media.tv.TvInputManager)getSystemService(TV_INPUT_SERVICE);
            String r="";
            for(android.media.tv.TvInputInfo i:t.getTvInputList())r+=i.getServiceInfo().packageName+" type="+i.getType()+" state="+t.getInputState(i.getId())+"\n";
            return r.isEmpty()?"None exposed":r;
        });
        section(b,"Settings shortcuts and home",()->{
            String r="";
            for(String action:new String[]{Intent.ACTION_MAIN,Settings.ACTION_SETTINGS,Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,Settings.ACTION_BLUETOOTH_SETTINGS,Settings.ACTION_WIFI_SETTINGS,Settings.ACTION_SOUND_SETTINGS,Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS}){
                Intent i=new Intent(action);
                if(action.equals(Intent.ACTION_MAIN))i.addCategory(Intent.CATEGORY_HOME);
                ComponentName component=i.resolveActivity(getPackageManager());
                r+=action+" = "+(component==null?"no handler":component.flattenToShortString())+"\n";
            }
            return r;
        });
        section(b,"Advertised features",()->{
            TreeSet<String> names=new TreeSet<>();
            for(android.content.pm.FeatureInfo i:getPackageManager().getSystemAvailableFeatures())if(i.name!=null)names.add(i.name);
            return names.toString();
        });
        section(b,"Apps and selected permissions",this::inventory);
        return b.toString();
    }
    byte[] data(){return audit().getBytes(java.nio.charset.StandardCharsets.UTF_8);}
    String writeUsb(){
        String stage="locating USB";
        StringBuilder log=new StringBuilder();
        try{
            java.io.File dir=null;
            for(java.io.File f:getExternalFilesDirs(null)){
                if(f==null){log.append("Unavailable volume\n");continue;}
                boolean removable=Environment.isExternalStorageRemovable(f);
                String state=Environment.getExternalStorageState(f);
                log.append(f+" "+state+" removable="+removable+" writable="+f.canWrite()+"\n");
                if(removable && Environment.MEDIA_MOUNTED.equals(state)){
                    if(dir!=null)return "Connect only one removable volume.\n"+log;
                    dir=f;
                }
            }
            if(dir==null)return "No mounted removable folder. Try Save to Download.\n"+log;
            stage="creating directory";
            if(!dir.isDirectory()&&!dir.mkdirs())throw new java.io.IOException("Cannot create folder");
            stage="building report";
            byte[] expected=data();
            java.io.File file=new java.io.File(dir,"OpenTV-1.3.1-"+System.currentTimeMillis()+".txt");
            stage="creating "+file;
            if(!file.createNewFile())throw new java.io.IOException("File exists");
            stage="writing "+file;
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){
                out.write(expected);stage="syncing "+file;out.getFD().sync();
            }
            stage="checking "+file;
            try(java.io.DataInputStream in=new java.io.DataInputStream(new java.io.FileInputStream(file))){
                byte[] actual=new byte[expected.length];in.readFully(actual);
                if(in.read()!=-1||!Arrays.equals(expected,actual))throw new java.io.IOException("Content mismatch");
            }
            return "USB copy verified ("+expected.length+" bytes)\n\n"+file+"\n\nCheck View fingerprints for unavailable packages. Eject safely.";
        }catch(Exception e){return "USB failed while "+stage+"\n"+e+"\n"+log+"Try Save to Download.";}
    }
    void saveDownload(){
        try{
            java.io.File dir;
                if(checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=0){
                    requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},42);return;
                }
                dir=Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if(!dir.isDirectory()&&!dir.mkdirs())throw new java.io.IOException();
            byte[] bytes=data();
            java.io.File file=new java.io.File(dir,"OpenTV-"+System.currentTimeMillis()+".txt");
            if(!file.createNewFile())throw new java.io.IOException();
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){
                out.write(bytes);out.getFD().sync();
            }
            if(file.length()!=bytes.length)throw new java.io.IOException();
            notice("Report saved ("+bytes.length+" bytes)\n\n"+file.getAbsolutePath()+"\n\nCopy before uninstalling. Includes app names and device details.");
        }catch(Exception e){notice("Save failed: "+e.getClass().getSimpleName()+". Try the other destination.");}
    }
    public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==42){
            if(results.length>0&&results[0]==0)saveDownload();
            else notice("Storage permission declined. Try Scan + save to USB.");
        }
    }
    void wifi(){
        WifiManager w=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
        boolean enable=!w.isWifiEnabled();
        AlertDialog d=new AlertDialog.Builder(this).setTitle(enable?"Enable Wi-Fi?":"Disable Wi-Fi?")
            .setMessage(enable?"Saved networks may reconnect.":"Network remotes will disconnect. Keep a physical remote handy.")
            .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(dialog,id)->{
                try{
                    message(w.setWifiEnabled(enable)?"Request sent. Check diagnostics.":"Request declined");
                    report.postDelayed(()->{if(!isDestroyed())show(false);},3500);
                }catch(RuntimeException e){message("Wi-Fi control unavailable");}
            }).show();
        d.getButton(-2).requestFocus();
    }
    String diagnostics(){
        String s="CONNECTIONS\n";
        try{
            BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
            s+="Bluetooth    "+(a==null?"No adapter exposed":a.getState()==12?"On":a.getState()==10?"Off":"Changing")+"\n";
        }catch(RuntimeException e){s+="Bluetooth unavailable\n";}
        try{
            WifiManager w=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
            s+="Wi-Fi radio    "+(w.isWifiEnabled()?"On":"Off")+"\n";
        }catch(RuntimeException e){s+="Wi-Fi unavailable\n";}
        s+="\nAUDIO  /  available outputs\n";
        try{
            AudioManager m=(AudioManager)getSystemService(AUDIO_SERVICE);
            AudioDeviceInfo[] out=m.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            if(out.length==0)s+="None reported\n";
            for(AudioDeviceInfo i:out)s+=audio(i.getType())+"\n";
            s+="Media muted    "+m.isStreamMute(3)+"\n";
        }catch(RuntimeException e){s+="Audio unavailable\n";}
        s+="\nDEVICE\n"+Build.MANUFACTURER+"  /  "+Build.MODEL+"\nAndroid "+Build.VERSION.RELEASE+"  /  API "+Build.VERSION.SDK_INT+"\nHardware    "+Build.HARDWARE+"  /  "+Build.BOARD+"\n";
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(info);
        return s+"RAM    "+info.totalMem/1048576+" MiB\nBuild    "+Build.DISPLAY;
    }
    String packages(){
        List<String> rows=new ArrayList<>();
        for(ApplicationInfo i:getPackageManager().getInstalledApplications(0))
            rows.add(i.packageName+((i.flags&1)!=0?"  [system]":"")+(i.enabled?"":"  [disabled]"));
        Collections.sort(rows);
        return "INSTALLED APPS  /  "+rows.size()+"\n"+android.text.TextUtils.join("\n",rows);
    }
    void show(boolean list){
        apps=list;
        try{report.setText("OpenTV Lab    /    1.3.1\n\n"+(list?packages():diagnostics()));}
        catch(RuntimeException e){report.setText("Report unavailable on this firmware");}
        pane.scrollTo(0,0);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==7 && result==RESULT_OK && data!=null){
            try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){
                out.write(data());
                message("Report saved");
            }catch(Exception e){message("Could not save report");}
        }
    }
}
