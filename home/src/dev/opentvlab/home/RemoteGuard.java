package dev.opentvlab.home;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;
import java.util.HashSet;
import java.util.Set;

public class RemoteGuard extends AccessibilityService {
    interface KeyLearner {
        boolean record(KeyEvent event);
    }

    static KeyLearner learner;

    static boolean isRestricted(int code,int scan,SharedPreferences store){
        if(Main.settingsKey(code))return true;
        String key=code+":"+scan;
        for(int i=0;i<12;i++){
            if(key.equals(store.getString("restricted_remote_"+i,"")))return true;
        }
        return false;
    }

    private final Set<String> blockedKeys = new HashSet<>();

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override public void onInterrupt() {}

    @Override protected boolean onKeyEvent(KeyEvent event) {
        String key = event.getDeviceId() + ":" + event.getKeyCode() + ":" + event.getScanCode();
        if (event.getAction() == KeyEvent.ACTION_UP) {
            return blockedKeys.remove(key);
        }
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (event.getRepeatCount() != 0) return blockedKeys.contains(key);
        blockedKeys.remove(key);

        SharedPreferences store = createDeviceProtectedStorageContext()
                .getSharedPreferences("home", MODE_PRIVATE);
        int code = event.getKeyCode();
        boolean smart=store.getBoolean("smart", false);
        if(smart && learner!=null && learner.record(event)){
            blockedKeys.add(key);
            return true;
        }
        if (smart ||
                (!isRestricted(code, event.getScanCode(), store) && !Main.isSourceKey(code, event.getScanCode(), store))) {
            return false;
        }

        blockedKeys.add(key);
        Toast.makeText(this, "Smart mode required / Necesită Mod Smart", Toast.LENGTH_SHORT).show();
        return true;
    }
}
