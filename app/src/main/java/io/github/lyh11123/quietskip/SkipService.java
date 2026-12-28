package io.github.lyh11123.quietskip;

import android.accessibilityservice.GestureDescription;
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
        leaveFeed();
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
            if (mask != 0 && feedApp != null)
                mask |= TYPE_WINDOW_CONTENT_CHANGED | AccessibilityEvent.TYPE_VIEW_SCROLLED;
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
                if (id >= 0 && when <= now && now - when <= 1000
                        && pkg.equals(prefs.getString("feedPackage", "")) && permitted(pkg) && unlocked()) {
                    clearSample();
                    feedApp = pkg;
                    feedId = id;
                    feed.focus(pkg, id, now);
                    CharSequence entry = event.getClassName();
                    gate.window(pkg, id, launcher(pkg, entry), entry, when, now);
                    if (gate.active()) handler.postAtTime(expire, gate.deadline());
                    schedule(now + 160);
                    return;
                }
                leaveFeed();
                CharSequence name = permitted(pkg) ? event.getClassName() : null;
                gate.window(pkg, id, launcher(pkg, name), name, when, now);
                if (gate.active()) handler.postAtTime(expire, gate.deadline());
            } else if (feedApp != null && (type == TYPE_WINDOW_CONTENT_CHANGED
                    || type == AccessibilityEvent.TYPE_VIEW_SCROLLED)) {
                if (!feed.matches(pkg,id) || when > now || now - when > 1000) return;
                if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) clearSample();
                schedule(Math.max(now + 120, nextScan));
                return;
            } else if (type != TYPE_WINDOW_CONTENT_CHANGED) return;
            if (!gate.active() || !gate.scan(pkg, id, when, now)) return;
            if (!permitted(pkg) || !unlocked()) { gate.cancel(); return; }
            inspect(pkg, id);
        } catch (RuntimeException failure) {
            reset();
        } finally {
            if (!gate.active()) handler.removeCallbacks(expire);
            subscribe();
        }
    }

    // Framework rebinds must not reset the per-process feedback cooldown.
    private static final FeedSession feed = new FeedSession();
    private String feedApp;
    private int feedId;
    private boolean scheduled;
    private FeedTargets candidate;
    private long nextScan, sampled;

    private void clearSample() {
        handler.removeCallbacks(scanFeed);
        scheduled = false;
        if (candidate != null) candidate.release();
        candidate = null;
    }

    private void leaveFeed() {
        clearSample();
        feed.leave();
        feedApp = null;
    }

    private void schedule(long at) {
        if (scheduled) return;
        scheduled = true;
        handler.postAtTime(scanFeed, at);
    }

    private final Runnable scanFeed = this::inspectFeed;

    private void inspectFeed() {
        scheduled = false;
        long now = SystemClock.uptimeMillis();
        nextScan = now + 400;
        FeedTargets prior = candidate;
        candidate = null;
        AccessibilityNodeInfo root = null;
        FeedTargets page = null;
        try {
            if (feedApp == null || prefs == null || !feed.matches(feedApp,feedId)
                    || !feedApp.equals(prefs.getString("feedPackage",""))
                    || !permitted(feedApp) || !unlocked()) { leaveFeed(); return; }
            root = getRootInActiveWindow();
            if (root == null || !feedApp.equals(root.getPackageName()) || root.getWindowId() != feedId) return;
            boolean pending = feed.pending(now);
            boolean feedback = prefs.getBoolean("feedback", false) && (pending || feed.menuReady(now));
            boolean splash = gate.active() && gate.scan(feedApp, feedId, now, now);
            page = FeedTargets.read(root, feedApp, feedId, feedback, pending, splash);
            if (page.clean) {
                feed.clean(now);
                return;
            }
            if (page.action == FeedTargets.Action.NONE) {
                feed.dirty();
                return;
            }
            if (!pending && !feed.allowed(feedApp, feedId, now)) { feed.dirty(); return; }
            if (prior == null || !prior.same(page) || now - sampled > 800) {
                candidate = page;
                page = null;
                sampled = now;
                schedule(now + 240);
                return;
            }
            // Revalidate the active node after two matching samples. Never retry a failed action.
            AccessibilityNodeInfo button = page.target();
            if (button != null) {
                Rect bounds = new Rect();
                CharSequence text = button.getText(), desc = button.getContentDescription();
                if (!button.refresh() || !button.isVisibleToUser() || !button.isEnabled()
                        || !button.isClickable() || button.isEditable() || button.isPassword()
                        || !android.text.TextUtils.equals(text,button.getText())
                        || !android.text.TextUtils.equals(desc,button.getContentDescription())
                        || !feedApp.equals(button.getPackageName()) || button.getWindowId() != feedId) return;
                button.getBoundsInScreen(bounds);
                if (!bounds.equals(page.button)) return;
            }
            if (!unlocked() || !permitted(feedApp) || !root.refresh()
                    || !feedApp.equals(root.getPackageName()) || root.getWindowId() != feedId) return;
            now = SystemClock.uptimeMillis();
            if (now - sampled > 800 || pending != feed.pending(now)) return;
            boolean observe = prefs.getBoolean("observe", true);
            boolean menu = page.action == FeedTargets.Action.MENU;
            if (menu || pending) {
                if (!prefs.getBoolean("feedback",false) || (pending && observe)) return;
            }
            if (page.badge.isEmpty() && !pending && !gate.claim(feedApp,feedId,now)) return;
            if (pending) feed.finish();
            else feed.claim(menu && !observe, now);
            if (observe) { ++observed; return; }
            if (button == null) {
                if (swipe(root, page.frame)) ++sent;
            } else {
                ++sent;
                boolean ok = button.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                if (menu && !ok) feed.finish();
                if (menu && ok) schedule(now + 400);
            }
        } catch (RuntimeException failure) {
            leaveFeed();
        } finally {
            if (root != null) root.recycle();
            if (prior != null) prior.release();
            if (page != null) page.release();
            subscribe();
        }
    }

    private boolean swipe(AccessibilityNodeInfo root, Rect frame) {
        // A gesture is display-relative. Refuse split windows, external displays and landscape.
        android.graphics.Point size = new android.graphics.Point();
        getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealSize(size);
        Rect screen = new Rect();
        root.getBoundsInScreen(screen);
        if (!frame.equals(screen) || size.x >= size.y || frame.left != 0 || frame.right != size.x
                || frame.top < 0 || frame.bottom > size.y || frame.height() < size.y * .85) return false;
        if (getSystemService(android.hardware.display.DisplayManager.class).getDisplays().length != 1) return false;
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            android.view.accessibility.AccessibilityWindowInfo window = root.getWindow();
            if (window != null) {
                try {
                    if (window.getDisplayId() != android.view.Display.DEFAULT_DISPLAY
                            || !window.isActive() || !window.isFocused()) return false;
                } finally { window.recycle(); }
            }
        }
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(frame.centerX(), frame.top + frame.height() * .72f);
        path.lineTo(frame.centerX(), frame.top + frame.height() * .27f);
        GestureDescription gesture = new GestureDescription.Builder().addStroke(
                new GestureDescription.StrokeDescription(path, 0, 320)).build();
        return dispatchGesture(gesture, null, null);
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
