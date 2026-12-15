package dev.opentvlab.home;
import android.app.*;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.UserManager;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;

public class Main extends Activity {
    private static final int VISION_PICTURE_MODE_KEY = 1029;
    private static final int VISION_SOUND_MODE_KEY = 1030;
    private static final int VISION_ASPECT_KEY = 1040;
    private static final int VISION_SLEEP_TIMER_KEY = 1046;
    static final int INK=0xff0a141b, LIGHT=0xffeef6f4, ACCENT=0xff9af5d5, MUTED=0xffa3bbc4;
    static final String COMMON_HOME="android.intent.category.COMMON_HOME";
    // Vision / CVTE stock + Zeasn variants seen on these boards
    static final String[] FACTORY={
        "com.cvte.tv.launcher.space",
        "cn.zeasn.launcher.vstoresubclient.cvte",
        "cn.zeasn.launcher.cultraview.msd358"
    };
    static final String ZEASN_WELCOME="com.zeasn.smart.tv.ui.WelcomeActivity";
    TextView tip;
    AlertDialog liveFailure;
    boolean waitingUnlock;
    BroadcastReceiver unlockReceiver;
    int dp(int i){return (int)(getResources().getDisplayMetrics().density*i+.5);}
    SharedPreferences prefs(){
        return createDeviceProtectedStorageContext().getSharedPreferences("home",MODE_PRIVATE);
    }
    boolean smart(){return prefs().getBoolean("smart",false);}
    String pinCode(){return prefs().getString("pin","0000");}
    boolean unlocked(){
        UserManager um=(UserManager)getSystemService(USER_SERVICE);
        return um==null||um.isUserUnlocked();
    }
    boolean requireSmart(){
        if(smart())return true;
        tip.setText(tr("Locked    /    Setări → Smart mode","Blocat    /    Setări → Mod Smart"));
        help(tr(
            "Smart mode is off.\n\nThe SOURCE button on the remote is locked (HDMI / inputs).\nPicture, sound and TV settings stay locked too.\nOpen Settings → Smart mode and enter the PIN (default 0000).",
            "Mod Smart este oprit.\n\nButonul SOURCE de pe telecomandă este blocat (HDMI / intrări).\nImaginea, sunetul și setările TV rămân blocate.\nDeschide Setări → Mod Smart și introdu PIN-ul (implicit 0000)."
        ));
        return false;
    }
    // TV remotes: no soft keyboard. Digits 0-9, Backspace deletes, OK/Enter confirms.
    void pinDialog(String title,String helpLine,final int minLen,final int maxLen,final PinDone done){
        final StringBuilder typed=new StringBuilder();
        final TextView dots=label("○ ○ ○ ○",28,ACCENT);
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(dp(12),dp(18),dp(12),dp(8));
        final TextView hint=label(helpLine,14,MUTED);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(12),0,dp(12),dp(8));
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(1);
        box.setPadding(dp(16),dp(8),dp(16),dp(8));
        box.addView(dots,new LinearLayout.LayoutParams(-1,-2));
        box.addView(hint,new LinearLayout.LayoutParams(-1,-2));
        final Runnable refresh=new Runnable(){
            public void run(){
                StringBuilder s=new StringBuilder();
                int n=typed.length();
                int show=Math.max(maxLen,4);
                for(int i=0;i<show;i++){
                    if(i>0)s.append(' ');
                    s.append(i<n?'●':'○');
                }
                dots.setText(s.toString());
            }
        };
        refresh.run();
        final AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setNegativeButton(tr("Cancel","Anulează"),null)
            .setPositiveButton("OK",null)
            .create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener(){
            public void onShow(DialogInterface di){
                final Button ok=dialog.getButton(DialogInterface.BUTTON_POSITIVE);
                ok.setOnClickListener(new View.OnClickListener(){
                    public void onClick(View v){
                        if(typed.length()<minLen){
                            tip.setText(tr("Enter PIN with 0-9 on the remote","Introdu PIN-ul cu 0-9 pe telecomandă"));
                            return;
                        }
                        dialog.dismiss();
                        done.onPin(typed.toString());
                    }
                });
                dialog.setOnKeyListener(new DialogInterface.OnKeyListener(){
                    public boolean onKey(DialogInterface d,int keyCode,KeyEvent e){
                        if(e.getAction()!=KeyEvent.ACTION_DOWN||e.getRepeatCount()!=0)return false;
                        int digit=-1;
                        if(keyCode>=KeyEvent.KEYCODE_0&&keyCode<=KeyEvent.KEYCODE_9)digit=keyCode-KeyEvent.KEYCODE_0;
                        else if(keyCode>=KeyEvent.KEYCODE_NUMPAD_0&&keyCode<=KeyEvent.KEYCODE_NUMPAD_9)digit=keyCode-KeyEvent.KEYCODE_NUMPAD_0;
                        if(digit>=0){
                            if(typed.length()<maxLen){typed.append(digit);refresh.run();}
                            if(typed.length()==maxLen&&maxLen==minLen)ok.performClick();
                            return true;
                        }
                        if(keyCode==KeyEvent.KEYCODE_DEL||keyCode==KeyEvent.KEYCODE_BACK){
                            if(typed.length()>0){typed.deleteCharAt(typed.length()-1);refresh.run();return true;}
                            return keyCode==KeyEvent.KEYCODE_DEL;
                        }
                        if(keyCode==KeyEvent.KEYCODE_ENTER||keyCode==KeyEvent.KEYCODE_DPAD_CENTER||keyCode==KeyEvent.KEYCODE_NUMPAD_ENTER){
                            ok.performClick();
                            return true;
                        }
                        return false;
                    }
                });
                tip.setText(tr("Type PIN with number keys    /    OK confirms","Tastează PIN-ul cu cifrele    /    OK confirmă"));
            }
        });
        dialog.show();
    }
    interface PinDone{void onPin(String pin);}
    void askPin(final boolean turnOn){
        pinDialog(
            turnOn?tr("Enter Smart mode","Intră în Mod Smart"):tr("Exit Smart mode","Ieși din Mod Smart"),
            tr("Remote 0-9 only    /    default 0000","Doar telecomanda 0-9    /    implicit 0000"),
            4,4,
            new PinDone(){
                public void onPin(String typed){
                    if(!typed.equals(pinCode())){
                        help(tr("Wrong PIN","PIN greșit"));
                        return;
                    }
                    prefs().edit().putBoolean("smart",turnOn).apply();
                    tip.setText(turnOn?tr("Smart mode ON","Mod Smart PORNIT"):tr("Smart mode OFF    /    sources locked","Mod Smart OPRIT    /    surse blocate"));
                    recreate();
                }
            }
        );
    }
    void changePin(){
        if(!requireSmart())return;
        pinDialog(
            tr("Set Smart mode PIN","Setează PIN Mod Smart"),
            tr("Choose 4-8 digits    /    then OK","Alege 4-8 cifre    /    apoi OK"),
            4,8,
            new PinDone(){
                public void onPin(String typed){
                    prefs().edit().putString("pin",typed).apply();
                    tip.setText(tr("PIN saved","PIN salvat"));
                }
            }
        );
    }
    boolean isHomeIntent(Intent i){
        return i!=null && Intent.ACTION_MAIN.equals(i.getAction())
            && (i.hasCategory(Intent.CATEGORY_HOME)||i.hasCategory(COMMON_HOME));
    }
    TextView label(String s,int size,int colour){
        TextView t=new TextView(this); t.setText(s);t.setTextSize(size);t.setTextColor(colour);
        t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    void tile(LinearLayout row,String name,String hint,int kind,Runnable action){
        final LinearLayout box=new LinearLayout(this);
        box.setOrientation(1);box.setGravity(Gravity.CENTER);box.setFocusable(true);box.setClickable(true);
        box.setPadding(dp(18),dp(10),dp(18),dp(14));
        final TileIcon icon=new TileIcon(this,kind,box);
        box.addView(icon,new LinearLayout.LayoutParams(dp(96),dp(84)));
        final TextView title=label(name,44,LIGHT);title.setGravity(Gravity.CENTER);title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleLayout=new LinearLayout.LayoutParams(-1,-2);
        titleLayout.topMargin=dp(12);
        box.addView(title,titleLayout);
        final String tipText=hint;
        final Runnable paint=new Runnable(){
            public void run(){
                boolean f=box.isFocused();GradientDrawable d=new GradientDrawable();
                d.setCornerRadius(dp(14));d.setColor(f?ACCENT:0xff182b36);
                box.setBackground(d);title.setTextColor(f?INK:LIGHT);icon.invalidate();
                if(f)tip.setText(tipText);
            }
        };
        paint.run();
        box.setOnFocusChangeListener(new View.OnFocusChangeListener(){
            public void onFocusChange(View v,boolean f){paint.run();}
        });
        box.setOnClickListener(new View.OnClickListener(){
            public void onClick(View v){action.run();}
        });
        box.setContentDescription(name);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
        lp.setMargins(dp(6),dp(6),dp(6),dp(6));row.addView(box,lp);
    }
    void waitForUnlock(){
        waitingUnlock=true;
        View blank=new View(this);blank.setBackgroundColor(INK);setContentView(blank);
        unlockReceiver=new UnlockReceiver();
        registerReceiver(unlockReceiver,new IntentFilter(Intent.ACTION_USER_UNLOCKED));
    }
    final class UnlockReceiver extends BroadcastReceiver {
        public void onReceive(Context c,Intent i){
            waitingUnlock=false;
            try{unregisterReceiver(this);}catch(RuntimeException ignored){}
            unlockReceiver=null;
            recreate();
        }
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);
        BluetoothOff.ensureOff();
        if(!unlocked()){waitForUnlock();return;}
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);
        root.setBackgroundColor(INK);root.setPadding(dp(44),dp(18),dp(44),dp(16));
        LinearLayout top=new LinearLayout(this);
        TextView brand=label(brandText(),19,ACCENT);
        top.addView(brand,new LinearLayout.LayoutParams(0,-1,1));
        TextClock clock=new TextClock(this);clock.setTextSize(19);clock.setTextColor(LIGHT);clock.setGravity(16);
        top.addView(clock,new LinearLayout.LayoutParams(-2,-1));root.addView(top,-1,dp(52));
        tip=label(smart()
            ?tr("Smart ON    /    Home×7 opens Zeasn","Mod Smart ON    /    Home×7 deschide Zeasn")
            :tr("Locked    /    SOURCE blocked    /    Setări → Mod Smart","Blocat    /    SOURCE blocat    /    Setări → Mod Smart"),15,MUTED);
        tip.setGravity(Gravity.CENTER);
        LinearLayout mainRow=new LinearLayout(this);
        root.addView(mainRow,new LinearLayout.LayoutParams(-1,0,1));
        tile(mainRow,tr("Back to TV","Înapoi la TV"),
            tr("Press OK to return to your channel","Apasă OK pentru a reveni la canal"),0,this::live);
        LinearLayout controls=new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.addView(tip,new LinearLayout.LayoutParams(0,dp(50),1));
        Button settings=new Button(this);
        settings.setText(tr("Settings","Setări"));
        settings.setOnClickListener(v->tools());
        controls.addView(settings,new LinearLayout.LayoutParams(-2,-2));
        root.addView(controls,-1,dp(56));
        setContentView(root);
        mainRow.getChildAt(0).requestFocus();
        if(isDebuggable())tryEnableDeveloper();
    }
    String brandText(){
        String base=tr("OpenTV    /    HOME","OpenTV    /    ACASĂ");
        if(smart())base=base+tr("  ·  SMART","  ·  SMART");
        else base=base+tr("  ·  LOCK","  ·  BLOCAT");
        if(isDebuggable())base=base+"  ·  DEV";
        return base;
    }
    boolean isDebuggable(){
        return (getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0;
    }
    boolean putGlobal(String key,int value){
        try{return Settings.Global.putInt(getContentResolver(),key,value);}
        catch(SecurityException e){return false;}
    }
    boolean tryEnableDeveloper(){
        boolean ok=putGlobal(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,1);
        ok|=putGlobal(Settings.Global.ADB_ENABLED,1);
        ok|=putGlobal("adb_wifi_enabled",1);
        return ok;
    }
    @Override protected void onDestroy(){
        if(unlockReceiver!=null){
            try{unregisterReceiver(unlockReceiver);}catch(RuntimeException ignored){}
            unlockReceiver=null;
        }
        super.onDestroy();
    }
    void help(String s){new AlertDialog.Builder(this).setTitle(isDebuggable()?"OpenTV Home 1.8-dev":"OpenTV Home 1.8").setMessage(s).setPositiveButton("OK",null).show();}
    Intent app(String pkg){
        Intent i=getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        return i==null?getPackageManager().getLaunchIntentForPackage(pkg):i;
    }
    boolean open(Intent i){
        if(i==null)return false;
        try{startActivity(i);return true;}catch(RuntimeException e){return false;}
    }
    // Android can start Home on boot. Only count deliveries to an existing instance.
    private CharSequence normalTip;
    private final SevenPress sequence=new SevenPress();
    private final Runnable clearCount=()->{
        sequence.reset();
        if(tip!=null && normalTip!=null){tip.setText(normalTip);normalTip=null;}
    };
    @Override protected void onNewIntent(Intent incoming){
        super.onNewIntent(incoming);
        setIntent(incoming);
        if(isHomeIntent(incoming) && liveFailure!=null){
            liveFailure.dismiss();
            liveFailure=null;
        }
        if(waitingUnlock||tip==null)return;
        if(!isHomeIntent(incoming)){
            resetCount();return;
        }
        if(!smart()){
            if(homeVisible)live();
            return;
        }
        int count=sequence.hit(android.os.SystemClock.elapsedRealtime());
        tip.removeCallbacks(clearCount);
        if(count==7){
            resetCount();
            // Only escape to Zeasn: seven Home presses. Not from Settings.
            returnToFactory();
            return;
        }
        if(normalTip==null)normalTip=tip.getText();
        tip.setText("HOME    "+count+" / 7");
        tip.postDelayed(clearCount,SevenPress.GAP+1);
    }
    void resetCount(){if(tip!=null)tip.removeCallbacks(clearCount);clearCount.run();}
    private boolean homeVisible;
    @Override protected void onStart(){
        super.onStart();
        homeVisible=true;
    }
    @Override protected void onStop(){
        homeVisible=false;
        stopLearning();
        resetCount();
        super.onStop();
    }
    boolean learning;
    final Runnable timeout=()->{
        learning=false;
        if(tip!=null)tip.setText(tr("No key received. Try SOURCE while watching a channel.","Niciun semnal. Încearcă SOURCE pe un canal TV."));
    };
    void stopLearning(){
        learning=false;if(tip!=null)tip.removeCallbacks(timeout);
    }
    void exitSmart(){
        if(!smart()){
            tip.setText(tr("Already locked    /    Setări → Mod Smart","Deja blocat    /    Setări → Mod Smart"));
            return;
        }
        prefs().edit().putBoolean("smart",false).apply();
        tip.setText(tr("Smart mode OFF    /    sources locked","Mod Smart OPRIT    /    surse blocate"));
        recreate();
    }
    void live(){
        Intent tvHome = new Intent(Intent.ACTION_MAIN)
            .addCategory("android.intent.category.TV_HOME")
            .setClassName("com.cvte.tv.androidsetting","com.cvte.tv.androidsetting.TvSettingActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if(open(tvHome))return;
        if(liveFailure!=null && liveFailure.isShowing())return;
        liveFailure=new AlertDialog.Builder(this)
            .setTitle(tr("Live TV unavailable","TV în direct indisponibil"))
            .setMessage(tr(
                "Open a channel using the original TV source menu.",
                "Deschide un canal din meniul original de surse al televizorului."
            ))
            .setPositiveButton("OK",null)
            .show();
    }
    boolean reserved(int k){
        switch(k){
            case KeyEvent.KEYCODE_BACK:case KeyEvent.KEYCODE_HOME:case KeyEvent.KEYCODE_POWER:
            case KeyEvent.KEYCODE_VOLUME_UP:case KeyEvent.KEYCODE_VOLUME_DOWN:case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_DPAD_LEFT:case KeyEvent.KEYCODE_DPAD_RIGHT:case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:return true;
            default:return false;
        }
    }
    static boolean settingsKey(int k){
        switch(k){
            case VISION_PICTURE_MODE_KEY:
            case VISION_SOUND_MODE_KEY:
            case VISION_ASPECT_KEY:
            case VISION_SLEEP_TIMER_KEY:
            case KeyEvent.KEYCODE_MEDIA_RECORD:
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_SETTINGS:
            case KeyEvent.KEYCODE_TV_CONTENTS_MENU:
            case KeyEvent.KEYCODE_TV_MEDIA_CONTEXT_MENU:
            case KeyEvent.KEYCODE_TV_ZOOM_MODE:
            case KeyEvent.KEYCODE_TV_AUDIO_DESCRIPTION:
            case KeyEvent.KEYCODE_TV_AUDIO_DESCRIPTION_MIX_UP:
            case KeyEvent.KEYCODE_TV_AUDIO_DESCRIPTION_MIX_DOWN:
            case KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK:
            case KeyEvent.KEYCODE_TV_TELETEXT:
            case KeyEvent.KEYCODE_TV_RADIO_SERVICE:
            case KeyEvent.KEYCODE_CAPTIONS:
                return true;
            default:
                return false;
        }
    }
    static boolean isSourceKey(int k,int scan,SharedPreferences store){
        if(k==KeyEvent.KEYCODE_TV_INPUT)return true;
        int saved=store.getInt("key",-1);
        return saved>=0 && k==saved && scan==store.getInt("scan",-1);
    }
    void learnSourceKey(){
        if(!requireSmart())return;
        stopLearning();
        learning=true;
        tip.setText(tr("Press SOURCE on the remote now…","Apasă acum SOURCE pe telecomandă…"));
        tip.removeCallbacks(timeout);
        tip.postDelayed(timeout,8000);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(waitingUnlock||tip==null)return super.dispatchKeyEvent(e);
        int k=e.getKeyCode(),scan=e.getScanCode();
        boolean down=e.getAction()==KeyEvent.ACTION_DOWN;
        if(down && k!=KeyEvent.KEYCODE_HOME)resetCount();
        SharedPreferences store=prefs();
        if(learning && down && e.getRepeatCount()==0){
            stopLearning();
            if(reserved(k)||(k==0&&scan==0)){
                tip.setText(tr("No change    /    ","Nicio modificare    /    ")+KeyEvent.keyCodeToString(k)+"    scan "+scan);
                return true;
            }
            tip.setText("SOURCE    /    "+KeyEvent.keyCodeToString(k)+"    scan "+scan);
            new AlertDialog.Builder(this).setTitle(tr("Use this key for Source?","Folosești acest buton pentru surse?"))
                .setMessage(KeyEvent.keyCodeToString(k)+"  /  "+k+"  /  scan "+scan+tr("\nOnly while OpenTV Home is visible.","\nDoar când OpenTV Home este vizibil."))
                .setNegativeButton(tr("Cancel","Anulează"),null).setPositiveButton(tr("Save","Salvează"),(d,which)->{
                    store.edit().putInt("key",k).putInt("scan",scan).apply();
                    tip.setText(tr("Saved    /    Press SOURCE to test","Salvat    /    Apasă SOURCE pentru test"));
                }).show();
            return true;
        }
        // Block SOURCE while locked; allow firmware handling in Smart Mode.
        if(!smart() && isSourceKey(k,scan,store)){
            if(down && e.getRepeatCount()==0){
                tip.setText(tr("SOURCE locked    /    Setări → Mod Smart","SOURCE blocat    /    Setări → Mod Smart"));
                requireSmart();
            }
            return true;
        }
        if(k==KeyEvent.KEYCODE_TV){
            if(down && e.getRepeatCount()==0)live();
            return true;
        }
        // Swallow common settings / picture / sound / menu keys while locked and focused here
        if(!smart() && RemoteGuard.isRestricted(k,scan,store)){
            if(down && e.getRepeatCount()==0){
                tip.setText(tr("Settings locked    /    Smart mode required","Setări blocate    /    Necesită Mod Smart"));
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed(){
        if(!isHomeIntent(getIntent())) super.onBackPressed();
    }
    Intent homeQuery(){
        return new Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addCategory(Intent.CATEGORY_DEFAULT);
    }
    Intent homeQueryCommon(){
        return homeQuery().addCategory(COMMON_HOME);
    }
    boolean openAppDetails(String pkg){
        try{
            return open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)));
        }catch(RuntimeException e){return false;}
    }
    String currentHomePackage(){
        try{
            ResolveInfo ri=getPackageManager().resolveActivity(homeQuery(),PackageManager.MATCH_DEFAULT_ONLY);
            if(ri!=null&&ri.activityInfo!=null)return ri.activityInfo.packageName;
        }catch(RuntimeException ignored){}
        return "";
    }
    void chooseDefaultHome(){
        final String current=currentHomePackage();
        final boolean weAreHome=getPackageName().equals(current);
        ArrayList<String> labels=new ArrayList<>();
        ArrayList<Runnable> runs=new ArrayList<>();
        labels.add(tr(
            weAreHome?"Status: OpenTV is already default Home":"Status: default Home is "+(current.isEmpty()?"unknown":current),
            weAreHome?"Status: OpenTV este deja Home implicit":"Status: Home implicit = "+(current.isEmpty()?"necunoscut":current)
        ));
        runs.add(new Runnable(){public void run(){
            tip.setText(weAreHome
                ?tr("OpenTV is default Home","OpenTV este Home implicit")
                :tr("Default Home: ","Home implicit: ")+current);
        }});
        labels.add(tr("1. Open system Home settings","1. Deschide setările Home din sistem"));
        runs.add(new Runnable(){public void run(){
            if(open(new Intent(Settings.ACTION_HOME_SETTINGS)))return;
            if(open(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)))return;
            if(open(app("com.cvte.settings"))){
                tip.setText(tr("In CVTE settings look for Home / Launcher","În setările CVTE caută Home / Launcher"));
                return;
            }
            help(tr("Home settings screen missing on this firmware.","Ecranul setări Home lipsește pe acest firmware."));
        }});
        labels.add(tr("2. Clear Zeasn / Vision launcher defaults","2. Șterge implicitele Zeasn / Vision"));
        runs.add(new Runnable(){public void run(){
            ArrayList<String> pkgs=new ArrayList<>();
            for(String p:FACTORY)pkgs.add(p);
            pkgs.add("com.cvte.tv.launcher");
            pkgs.add("com.cvte.tv.launcher.saturn");
            boolean any=false;
            for(String p:pkgs){
                try{
                    getPackageManager().getPackageInfo(p,0);
                    if(openAppDetails(p)){any=true;break;}
                }catch(Exception ignored){}
            }
            if(any){
                help(tr(
                    "In the app page: Open by default / Defaults → Clear defaults.\nThen press Back and use step 3.",
                    "În pagina aplicației: Deschis implicit / Implicite → Șterge implicitele.\nApoi Back și pasul 3."
                ));
            }else{
                help(tr("Could not open Zeasn app details.","Nu am putut deschide detaliile Zeasn."));
            }
        }});
        labels.add(tr("3. Show Home picker (choose Always)","3. Arată alegerea Home (Always)"));
        runs.add(new Runnable(){public void run(){
            // Prefer a plain HOME intent so Android shows Just once / Always when no preferred app remains
            if(open(homeQuery())||open(homeQueryCommon())){
                tip.setText(tr("Pick OpenTV Home → Always","Alege OpenTV Home → Always"));
                return;
            }
            help(tr("Home picker did not open. Retry step 2 then press the remote Home key.","Selectorul Home nu s-a deschis. Refă pasul 2, apoi apasă Home pe telecomandă."));
        }});
        labels.add(tr("4. How to finish on Vision Touch","4. Cum termini pe Vision Touch"));
        runs.add(new Runnable(){public void run(){
            help(tr(
                "Order that works on Vision / Zeasn:\n\n1) Clear defaults on the stock launcher (step 2).\n2) Press Home on the remote.\n3) Choose OpenTV Home → Always (not Just once).\n\nIf Home never asks, firmware is forcing Zeasn — keep both installed; Home×7 still opens Zeasn when needed.",
                "Ordinea pe Vision / Zeasn:\n\n1) Șterge implicitele launcherului original (pasul 2).\n2) Apasă Home pe telecomandă.\n3) Alege OpenTV Home → Always (nu Doar o dată).\n\nDacă Home nu întreabă, firmware-ul forțează Zeasn — păstrează ambele; Home×7 deschide Zeasn când trebuie."
            ));
        }});
        new AlertDialog.Builder(this)
            .setTitle(tr("Replace default Home","Înlocuiește Home implicit"))
            .setItems(labels.toArray(new String[0]),new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int k){runs.get(k).run();}
            })
            .setNegativeButton(tr("Close","Închide"),null)
            .show();
    }
    void returnToFactory(){
        tip.setText(tr("Opening Zeasn…","Se deschide Zeasn…"));
        for(String pkg:FACTORY){
            if(open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setClassName(pkg,ZEASN_WELCOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)))return;
            if(open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addCategory(COMMON_HOME).setPackage(pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)))return;
            if(open(app(pkg)))return;
        }
        help(tr("The original dashboard is unavailable on this TV.","Meniul original nu este disponibil pe acest televizor."));
    }
    String tr(String en,String ro){return prefs().getBoolean("ro",true)?ro:en;}
    void languages(){
        new AlertDialog.Builder(this).setTitle("Limbă / Language").setItems(new String[]{"Română","English"},(d,i)->{
            prefs().edit().putBoolean("ro",i==0).apply();
            recreate();
        }).show();
    }
    boolean openClass(String pkg,String cls){
        return open(new Intent().setClassName(pkg,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    boolean openFactoryAdb(){
        String svc="com.cvte.fac.menu.app.TvMenuWindowManagerService";
        String[] cmds={
            "com.cvte.fac.menu.commmand.factory_menu",
            "com.cvte.fac.menu.commmand.factory",
            "com.cvte.fac.menu.command.factory_menu",
            "factory_menu"
        };
        for(String pkg:new String[]{"com.cvte.fac.menu","com.cvte.factorymenu","com.cvte.factory.menu"}){
            for(String cmd:cmds){
                Intent i=new Intent().setClassName(pkg,svc);
                i.putExtra("com.cvte.fac.menu.commmand",cmd);
                i.putExtra("com.cvte.fac.menu.command",cmd);
                try{
                    if(startService(i)!=null){
                        tip.setText(tr("Factory menu open    /    only DEBUG > ADB ENABLE","Meniu fabrică deschis    /    doar DEBUG > ADB ENABLE"));
                        return true;
                    }
                }catch(RuntimeException ignored){}
            }
            if(open(app(pkg)))return true;
            if(openClass(pkg,"com.cvte.fac.menu.app.MainActivity"))return true;
            if(openClass(pkg,"com.cvte.fac.menu.MainActivity"))return true;
        }
        return open(app("mstar.factorymenu.ui"))||open(app("com.stb.factorymenu"));
    }
    String adbHowTo(){
        return tr(
            "On the TV\n"
            +"1. Turn on Smart Mode in OpenTV Settings, then select Back to TV.\n"
            +"2. While watching a channel, press MENU and quickly enter 1 1 4 7. "
            +"If that does not open the factory menu, try Picture → Contrast, then 9 7 3 5.\n"
            +"3. In the factory menu open DEBUG → ADB ENABLE and set it to ON. Press Back to exit.\n"
            +"4. Find the TV's current IP address in its network settings or the router's device list.\n\n"
            +"On the Mac (same local network)\n"
            +"adb connect TV_IP:5555\n"
            +"adb devices -l\n\n"
            +"Replace TV_IP with the address from step 4. Accept the debugging prompt on the TV if shown. "
            +"Once the TV is listed as device, install an update with adb install -r followed by the signed APK path. "
            +"Drag the APK into Terminal to insert the path.",
            "Pe televizor\n"
            +"1. Activează Mod Smart din Setări OpenTV, apoi alege Înapoi la TV.\n"
            +"2. Cu un canal pe ecran, apasă MENU şi tastează rapid 1 1 4 7. "
            +"Dacă nu se deschide meniul de fabrică, încearcă Imagine → Contrast, apoi 9 7 3 5.\n"
            +"3. În meniul de fabrică, intră la DEBUG → ADB ENABLE şi setează ON. Apasă Back pentru a ieşi.\n"
            +"4. Află adresa IP actuală a televizorului din setările de reţea sau din lista de dispozitive a routerului.\n\n"
            +"Pe Mac (în aceeaşi reţea locală)\n"
            +"adb connect TV_IP:5555\n"
            +"adb devices -l\n\n"
            +"Înlocuieşte TV_IP cu adresa de la pasul 4. Acceptă solicitarea de depanare dacă apare pe televizor. "
            +"După ce televizorul apare ca device, instalează actualizarea cu adb install -r urmat de calea APK-ului semnat. "
            +"Trage APK-ul în Terminal pentru a introduce calea."
        );
    }

    void showAdbGuide(){
        new AlertDialog.Builder(this)
            .setTitle(tr("Connect to ADB on Vision","Conectare ADB pe Vision"))
            .setMessage(adbHowTo())
            .setPositiveButton("OK",null)
            .show();
    }

    void adbSettings(){
        if(!requireSmart())return;
        tryEnableDeveloper();
        new AlertDialog.Builder(this)
            .setTitle(tr("ADB on Vision","ADB pe Vision"))
            .setItems(new String[]{
                tr("1. Try factory menu now","1. Încearcă meniul de fabrică acum"),
                tr("2. Developer options (if any)","2. Opțiuni dezvoltator (dacă există)"),
                tr("3. CVTE settings","3. Setări CVTE")
            },(d,k)->{
                if(k==0){
                    if(!openFactoryAdb())help(tr(
                        "Factory menu app not reachable from the launcher.\nOpen HDMI first if needed, then MENU 1 1 4 7 on the remote.",
                        "Meniul de fabrică nu se deschide din launcher.\nDeschide HDMI dacă e nevoie, apoi MENU 1 1 4 7 pe telecomandă."
                    ));
                    return;
                }
                if(k==1){
                    if(open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)))return;
                    if(openClass("com.android.settings","com.android.settings.DevelopmentSettings"))return;
                    if(openClass("com.android.settings","com.android.settings.Settings$DevelopmentSettingsActivity"))return;
                    if(openClass("com.android.tv.settings","com.android.tv.settings.about.DevelopmentActivity"))return;
                    if(openClass("com.android.tv.settings","com.android.tv.settings.system.DevelopmentActivity"))return;
                    tip.setText(tr("No Developer options on this firmware","Nu există Opțiuni dezvoltator pe acest firmware"));
                    return;
                }
                if(k==2){
                    if(!open(app("com.cvte.settings"))&&!open(new Intent(Settings.ACTION_SETTINGS)))
                        tip.setText(tr("CVTE settings unavailable","Setările CVTE nu sunt disponibile"));
                }
            })
            .setNegativeButton(tr("Close","Închide"),null)
            .show();
    }
    void teachRemoteButtons(){
        if(!requireSmart())return;
        String[] names={"Index","Cancel TTX","Sub PG","Reveal","Mix","CAP","Subtitle",
            "TV / Radio","FAV","Size / Mouse","Hold / Refresh","MTS"};
        new AlertDialog.Builder(this)
            .setTitle(tr("Choose a remote button","Alege un buton de pe telecomandă"))
            .setItems(names,(d,i)->teachRemoteButton(names[i],i))
            .setNegativeButton(tr("Close","Închide"),null)
            .show();
    }

    void teachRemoteButton(String name,int slot){
        String pref="restricted_remote_"+slot;
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle(name)
            .setMessage(tr("Press this button on the remote once.","Apasă o dată acest buton pe telecomandă."))
            .setNegativeButton(tr("Cancel","Anulează"),null)
            .setNeutralButton(tr("Reset","Resetează"),(d,w)->prefs().edit().remove(pref).apply())
            .create();
        RemoteGuard.KeyLearner learner=event->{
            int code=event.getKeyCode(), scan=event.getScanCode();
            if(event.getAction()!=KeyEvent.ACTION_DOWN || event.getRepeatCount()!=0 ||
                reserved(code) || (code==0 && scan==0) ||
                code==KeyEvent.KEYCODE_CHANNEL_UP || code==KeyEvent.KEYCODE_CHANNEL_DOWN ||
                code==KeyEvent.KEYCODE_MUTE || code==KeyEvent.KEYCODE_TV_POWER ||
                code==KeyEvent.KEYCODE_TV || code==KeyEvent.KEYCODE_TV_INPUT ||
                (code>=KeyEvent.KEYCODE_0 && code<=KeyEvent.KEYCODE_9) ||
                (code>=KeyEvent.KEYCODE_NUMPAD_0 && code<=KeyEvent.KEYCODE_NUMPAD_9))return false;
            prefs().edit().putString(pref,code+":"+scan).apply();
            dialog.dismiss();
            tip.setText(tr("Saved: ","Salvat: ")+name);
            return true;
        };
        dialog.setOnKeyListener((d,code,event)->learner.record(event));
        dialog.setOnDismissListener(d->{
            if(RemoteGuard.learner==learner)RemoteGuard.learner=null;
        });
        RemoteGuard.learner=learner;
        dialog.show();
    }

    void tools(){
        final ArrayList<String> labels=new ArrayList<>();
        final ArrayList<Runnable> runs=new ArrayList<>();
        labels.add(smart()
            ?tr("Smart mode   /   ON  (tap to lock)","Mod Smart   /   PORNIT  (apasă pentru blocare)")
            :tr("Smart mode   /   OFF  (tap to unlock)","Mod Smart   /   OPRIT  (apasă pentru deblocare)"));
        runs.add(new Runnable(){public void run(){askPin(!smart());}});
        labels.add(tr("Change Smart PIN","Schimbă PIN Smart"));
        runs.add(new Runnable(){public void run(){changePin();}});
        labels.add(tr("Network settings","Setări de rețea"));
        runs.add(new Runnable(){public void run(){
            if(!open(new Intent(Settings.ACTION_WIFI_SETTINGS))&&!open(new Intent(Settings.ACTION_SETTINGS)))
                help(tr("Network settings unavailable","Setările de rețea nu sunt disponibile"));
        }});
        labels.add("Limbă / Language");
        runs.add(new Runnable(){public void run(){languages();}});
        labels.add(tr("OpenTV Lab   /   Diagnostics","OpenTV Lab   /   Diagnosticare"));
        runs.add(new Runnable(){public void run(){
            if(!requireSmart())return;
            if(!open(app("dev.opentvlab.tv")))help(tr("OpenTV Lab is not installed","OpenTV Lab nu este instalat"));
        }});
        labels.add(tr("TV settings (picture / sound)","Setări TV (imagine / sunet)"));
        runs.add(new Runnable(){public void run(){
            if(!requireSmart())return;
            if(!open(new Intent(Settings.ACTION_SETTINGS))&&!open(app("com.cvte.settings")))
                help(tr("TV settings unavailable","Setările TV nu sunt disponibile"));
        }});
        labels.add(tr("How to connect to ADB","Cum te conectezi la ADB"));
        runs.add(this::showAdbGuide);
        labels.add(tr("ADB settings","Setări ADB"));
        runs.add(new Runnable(){public void run(){adbSettings();}});
        labels.add(tr("Zeasn only via Home×7","Zeasn doar cu Home×7"));
        runs.add(new Runnable(){public void run(){
            help(tr(
                "OpenTV Home stays the default launcher.\n\nTo open Zeasn once without changing that: press Home seven times within seven seconds (gaps under 1.5s).\n\nSet OpenTV Home as Always default under Choose default home.",
                "OpenTV Home rămâne launcherul implicit.\n\nPentru Zeasn o singură dată, fără să schimbi asta: apasă Home de șapte ori în șapte secunde (pauze sub 1,5s).\n\nAlege OpenTV Home ca Always la Alege ecranul principal."
            ));
        }});
        if(app("com.termux")!=null){
            labels.add("Termux   /   Terminal");
            runs.add(new Runnable(){public void run(){
                if(!requireSmart())return;
                open(app("com.termux"));
            }});
        }
        labels.add(tr("Replace default Home (Zeasn)","Înlocuiește Home implicit (Zeasn)"));
        runs.add(new Runnable(){public void run(){chooseDefaultHome();}});
        labels.add(tr("Teach remote buttons","Învață butoanele telecomenzii"));
        runs.add(this::teachRemoteButtons);
        labels.add(tr("Teach SOURCE remote key","Învață butonul SOURCE"));
        runs.add(new Runnable(){public void run(){learnSourceKey();}});
        labels.add(tr("Exit Smart mode (lock)","Ieșire Mod Smart (blochează)"));
        runs.add(new Runnable(){public void run(){exitSmart();}});
        labels.add(tr("Remove OpenTV Home…","Dezinstalează OpenTV Home…"));
        runs.add(new Runnable(){public void run(){
            if(!requireSmart())return;
            new AlertDialog.Builder(Main.this).setTitle(tr("Remove OpenTV Home?","Dezinstalezi OpenTV Home?"))
                .setMessage(tr("Keep the Vision / Zeasn launcher installed. Android will ask you to confirm removal.","Păstrează launcherul Vision / Zeasn instalat. Android îți va cere să confirmi dezinstalarea."))
                .setNegativeButton(tr("Cancel","Anulează"),null)
                .setPositiveButton(tr("Continue","Continuă"),new DialogInterface.OnClickListener(){
                    public void onClick(DialogInterface x,int y){
                        if(!open(new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+getPackageName()))))
                            help(tr("Use OpenTV Lab > User app controls.","Deschide OpenTV Lab > User app controls."));
                    }
                }).show();
        }});
        new AlertDialog.Builder(this).setTitle(tr("Settings   /   1.8-dev","Setări   /   1.8-dev"))
            .setItems(labels.toArray(new String[0]),new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int k){runs.get(k).run();}
            }).show();
    }
}

final class TileIcon extends View {
    final Paint p=new Paint(1);
    final int kind;
    final View focusHost;
    TileIcon(Context c,int kind,View focusHost){
        super(c);this.kind=kind;this.focusHost=focusHost;
    }
    protected void onDraw(Canvas c){
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(focusHost.isFocused()?Main.INK:Main.ACCENT);
        float z=Math.min(getResources().getDisplayMetrics().density*76f+.5f,Math.min(getWidth(),getHeight())*.9f)/36f;
        c.save();c.translate((getWidth()-36*z)/2,(getHeight()-36*z)/2);c.scale(z,z);
        if(kind==0){c.drawRoundRect(2,5,34,26,3,3,p);c.drawLine(12,31,24,31,p);c.drawLine(18,26,18,31,p);}
        if(kind==1){c.drawRoundRect(12,5,33,31,3,3,p);c.drawLine(2,18,24,18,p);c.drawLine(18,12,24,18,p);c.drawLine(18,24,24,18,p);}
        if(kind==2){c.drawRoundRect(9,13,27,33,3,3,p);c.drawRect(12,3,24,13,p);c.drawLine(15,7,15,9,p);c.drawLine(21,7,21,9,p);}
        if(kind==3)for(int j=0;j<3;j++){int y=7+j*11,x=j==1?24:12;c.drawLine(3,y,x-4,y,p);c.drawCircle(x,y,4,p);c.drawLine(x+4,y,33,y,p);}
        c.restore();
    }
}

final class SevenPress {
    static final long GAP=1500;
    private long first,last;
    private int count;
    void reset(){count=0;}
    int hit(long now){
        if(count>0 && now-last<100)return count;
        if(count==0 || now-last>GAP || now-first>7000){first=now;count=0;}
        last=now;
        int result=++count;
        if(result==7)reset();
        return result;
    }
}
