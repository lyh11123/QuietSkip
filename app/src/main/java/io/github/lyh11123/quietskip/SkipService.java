package io.github.lyh11123.quietskip;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Collections;

import static android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
import static android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;

/** All state, settings notifications and actions are serialized by the main looper. */
@SuppressWarnings("deprecation")
public final class SkipService extends AccessibilityService
        implements SharedPreferences.OnSharedPreferenceChangeListener {
    private final Policy gate = new Policy();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable expire = () -> { gate.cancel(); subscribe(); };
    private SharedPreferences prefs;
    static int observed, sent;
    static boolean bound(SharedPreferences p, String pkg, long installed) {
        return installed > 0 && p.getStringSet("packages", Collections.emptySet()).contains(pkg)
                && p.getLong("installed." + pkg, -1) == installed;
    }

    static long installedAt(PackageManager pm, String pkg) {
        try {
            return pm.getPackageInfo(pkg, 0).firstInstallTime;
        } catch (PackageManager.NameNotFoundException | SecurityException absent) {
            return -1;
        }
    }

    private boolean permitted(String pkg) {
        return accepts(prefs, pkg) && bound(prefs, pkg, installedAt(getPackageManager(), pkg));
    }
    static boolean connected;

    static boolean accepts(SharedPreferences p, String pkg) {
        return pkg != null && p.getBoolean("enabled", false)
                && p.getStringSet("packages", Collections.emptySet()).contains(pkg);
    }

    @Override protected void onServiceConnected() {
        prefs = getSharedPreferences("policy", MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(this);
        connected = true;
        reset();
    }

    private void reset() {
        handler.removeCallbacks(expire);
        gate.reset();
        subscribe();
    }

    private void subscribe() {
        if (prefs == null) return;
        try {
            AccessibilityServiceInfo info = getServiceInfo();
            if (info == null) return;
            int mask = !prefs.getBoolean("enabled", false)
                    || prefs.getStringSet("packages", Collections.emptySet()).isEmpty()
                    ? 0 : TYPE_WINDOW_STATE_CHANGED;
            if (mask != 0 && gate.active()) mask |= TYPE_WINDOW_CONTENT_CHANGED;
            if (info.eventTypes != mask) {
                info.eventTypes = mask;
                setServiceInfo(info);
            }
        } catch (RuntimeException e) {
            gate.reset();
        }
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) { reset(); }
    @Override public void onInterrupt() { reset(); }
    @Override public boolean onUnbind(Intent intent) {
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        prefs = null;
        connected = false;
        reset();
        return super.onUnbind(intent);
    }

    static boolean selectable(ActivityInfo info, String self) {
        return info != null && info.enabled && info.exported && info.applicationInfo != null
                && info.applicationInfo.enabled && !self.equals(info.packageName)
                && (info.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0;
    }

    private boolean launcher(String pkg, CharSequence name) {
        if (name == null) return false;
        PackageManager manager = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg);
        for (android.content.pm.ResolveInfo item : manager.queryIntentActivities(main, 0)) {
            ActivityInfo info = item.activityInfo;
            if (selectable(info, getPackageName()) && pkg.equals(info.packageName)
                    && (info.name.equals(name) || name.equals(info.targetActivity))) return true;
        }
        return false;
    }

    private boolean unlocked() {
        return getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (prefs == null || !prefs.getBoolean("enabled", false)) return;
        try {
            if (event.getPackageName() == null) { reset(); return; }
            int type = event.getEventType();
            int id = event.getWindowId();
            String pkg = event.getPackageName().toString();
            long when = event.getEventTime();
            long now = SystemClock.uptimeMillis();
            if (type == TYPE_WINDOW_STATE_CHANGED) {
                handler.removeCallbacks(expire);
                CharSequence name = permitted(pkg) ? event.getClassName() : null;
                gate.window(pkg, id, launcher(pkg, name), name, when, now);
                if (gate.active()) handler.postAtTime(expire, gate.deadline());
            } else if (type != TYPE_WINDOW_CONTENT_CHANGED) return;
            if (!gate.active() || !gate.scan(pkg, id, when, now)) return;
            if (!permitted(pkg) || !unlocked()) { gate.cancel(); return; }
            inspect(pkg, id);
        } catch (RuntimeException failure) {
            gate.reset();
        } finally {
            if (!gate.active()) handler.removeCallbacks(expire);
            subscribe();
        }
    }

    private void inspect(String pkg, int id) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        AccessibilityNodeInfo target = null;
        try {
            if (root.getWindowId() != id || !pkg.equals(root.getPackageName())) {
                gate.cancel();
                return;
            }
            target = Targets.find(root, pkg, id);
            if (target == null) return;
            // Re-read the active window. A moved, replaced or newly ambiguous button is stale.
            Rect before = new Rect();
            target.getBoundsInScreen(before);
            AccessibilityNodeInfo current = getRootInActiveWindow();
            if (current == null) { gate.cancel(); return; }
            AccessibilityNodeInfo check = null;
            try {
                check = Targets.find(current, pkg, id);
                if (check == null || !target.equals(check)) { gate.cancel(); return; }
                if (!unlocked() || !permitted(pkg) || !Targets.fresh(check, current, pkg, id, before)) {
                    gate.cancel();
                    return;
                }
                if (!gate.claim(pkg, id, SystemClock.uptimeMillis())) return;
                if (prefs.getBoolean("observe", true)) ++observed;
                else {
                    ++sent;
                    check.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                }
            } finally {
                if (check != null) check.recycle();
                current.recycle();
            }
        } finally {
            if (target != null) target.recycle();
            root.recycle();
        }
    }
}
