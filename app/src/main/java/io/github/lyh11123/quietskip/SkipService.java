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
    // Only fixed status messages and counts live in memory, never anything from another app.
    static String result = "暂无记录";
    static Runnable connectionChanged;
    private boolean countdownChecked;
    private final Runnable followUp = () -> {
        if (this.feedApp != null && !this.scheduled) schedule(SystemClock.uptimeMillis());
    };

    private void connected(boolean value) {
        connected = value;
        if (connectionChanged != null) connectionChanged.run();
    }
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
        boolean requested = prefs.getBoolean("enabled",false);
        Startup.onConnect(prefs,Startup.boot(this));
        if (requested) result = prefs.getBoolean("enabled",false)
                ? "服务已恢复，等待新的应用画面" : "服务重新连接，已暂停，请手动开始";
        prefs.registerOnSharedPreferenceChangeListener(this);
        connected(true);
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
            int windows = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            int flags = mask != 0 && feedApp != null ? info.flags | windows : info.flags & ~windows;
            if (info.eventTypes != mask || info.flags != flags) {
                info.eventTypes = mask;
                info.flags = flags;
                setServiceInfo(info);
            }
        } catch (RuntimeException e) {
            gate.reset();
        }
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (!"deviceHelp".equals(key) && !"onBoot".equals(key) && !"onReconnect".equals(key)) reset();
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        clearSample();
        feed.finish();
        feed.dirty();
        countdownChecked = false;
        if (feedApp != null && prefs != null && prefs.getBoolean("enabled",false))
            schedule(SystemClock.uptimeMillis()+300);
    }

    @Override public void onInterrupt() { reset(); }
    @Override public boolean onUnbind(Intent intent) {
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
        prefs = null;
        connected(false);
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
                    if (feedApp == null || feedId != id) {
                        clearSample();
                        countdownChecked = false;
                    } else if (!feed.pending(now)) clearCandidate();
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
                if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                    clearSample();
                    feed.finish();
                    feed.dirty();
                }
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
        handler.removeCallbacks(followUp);
        clearCandidate();
    }

    private void clearCandidate() {
        handler.removeCallbacks(scanFeed);
        scheduled = false;
        if (candidate != null) candidate.release();
        candidate = null;
    }

    private void leaveFeed() {
        clearSample();
        feed.leave();
        feedApp = null;
        countdownChecked = false;
    }

    private void schedule(long at) {
        if (scheduled) return;
        scheduled = true;
        handler.postAtTime(scanFeed, at);
    }

    private void followOnce(long delay) {
        handler.removeCallbacks(followUp);
        handler.postDelayed(followUp,delay);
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
            if (root == null || !feedApp.equals(root.getPackageName()) || root.getWindowId() != feedId) {
                feed.finish();
                feed.dirty();
                result = "未读到目标窗口，已停手";
                return;
            }
            boolean pending = feed.pending(now);
            boolean feedback = prefs.getBoolean("feedback", false) && (pending || feed.menuReady(now));
            boolean splash = gate.active() && gate.scan(feedApp, feedId, now, now);
            page = FeedTargets.read(root, feedApp, feedId, feedback, pending, splash);
            if (!page.waiting) countdownChecked = false;
            if (page.clean) {
                feed.finish();
                if (feed.clean(now)) followOnce(1050);
                return;
            }
            if (page.action == FeedTargets.Action.NONE) {
                feed.dirty();
                feed.finish();
                if (page.waiting) {
                    result = "倒计时中，等明确的上滑或跳过提示";
                    if (!countdownChecked) {
                        countdownChecked = true;
                        followOnce(1150);
                    }
                } else if (page.hasAdHint() || prior != null || pending) {
                    result = "提示不完整或存在风险，已停手";
                } else if ("暂无记录".equals(result)) {
                    result = "没有可确认的控件，未操作";
                }
                return;
            }
            if (!pending && !feed.allowed(feedApp, feedId, now)) { feed.dirty(); return; }
            if (pending) {
                if (prior != null && (!prior.continuesPanel(page) || now - sampled > 900)) {
                    result = "菜单已变化，未提交反馈";
                    feed.finish();
                    feed.dirty();
                    return;
                }
                feed.panelSeen();
            }
            if (prior == null || !prior.same(page) || now - sampled > 900
                    || (page.action == FeedTargets.Action.REASON && !feed.settled(now))) {
                candidate = page;
                page = null;
                sampled = now;
                schedule(now + 240);
                return;
            }
            // The old root can still refresh after a dialog opened. Get the current one again.
            AccessibilityNodeInfo active = getRootInActiveWindow();
            if (active == null) { feed.finish(); return; }
            FeedTargets fresh = null;
            try {
                if (!active.refresh() || !feedApp.equals(active.getPackageName())
                        || active.getWindowId() != feedId) { feed.finish(); return; }
                fresh = FeedTargets.read(active, feedApp, feedId, feedback, pending, splash);
                if (!page.same(fresh) || !unlocked() || !permitted(feedApp)) { feed.finish(); return; }
                try { performFeed(active, fresh, pending); }
                finally { if (pending) feed.finish(); }
            } finally {
                if (fresh != null) fresh.release();
                active.recycle();
            }
        } catch (RuntimeException failure) {
            result = "窗口发生变化，未继续操作";
            leaveFeed();
        } finally {
            if (root != null) root.recycle();
            if (prior != null) prior.release();
            if (page != null) page.release();
            subscribe();
        }
    }

    private void performFeed(AccessibilityNodeInfo root, FeedTargets page, boolean pending) {
        AccessibilityNodeInfo button = page.target();
        if (button != null) {
            Rect bounds = new Rect();
            CharSequence text = button.getText(), desc = button.getContentDescription();
            if (!button.refresh() || !button.isVisibleToUser() || !button.isEnabled()
                    || !button.isClickable() || button.isEditable() || button.isPassword()
                    || button.getChildCount() != 0
                    || !button.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
                    || !android.text.TextUtils.equals(text,button.getText())
                    || !android.text.TextUtils.equals(desc,button.getContentDescription())
                    || !feedApp.equals(button.getPackageName()) || button.getWindowId() != feedId) return;
            button.getBoundsInScreen(bounds);
            if (!bounds.equals(page.button)) return;
        }
        if ((button == null && page.action != FeedTargets.Action.SWIPE) || !safeScreen(root,page)) {
            result = button == null ? "无法确认全屏或滑动路径，未上滑" : "控件被遮挡或失去焦点，未点击";
            return;
        }
        boolean observe = prefs.getBoolean("observe",true);
        boolean menu = page.action == FeedTargets.Action.MENU;
        if ((menu || pending) && (!prefs.getBoolean("feedback",false) || (pending && observe))) return;
        long now = SystemClock.uptimeMillis();
        if (now - sampled > 900 || pending != feed.pending(now) || !unlocked()
                || !feedApp.equals(prefs.getString("feedPackage","")) || !permitted(feedApp)) return;
        if (page.action == FeedTargets.Action.SKIP && page.badge.isEmpty()
                && !gate.claim(feedApp,feedId,now)) return;
        if (pending) feed.finish();
        else feed.claim(menu && !observe,now);
        handler.removeCallbacks(followUp);
        String name = actionName(page.action);
        if (observe) {
            ++observed;
            result = "观察到可" + name + "，未操作";
            return;
        }
        boolean ok = button == null ? swipe(page) : button.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        if (ok) ++sent;
        result = name + (ok ? " · 请求已发送" : " · 系统未接受，已停手");
        if (menu && !ok) feed.finish();
        if (menu && ok) schedule(now + 400);
    }

    private static String actionName(FeedTargets.Action action) {
        switch (action) {
            case SWIPE: return "上滑继续观看";
            case MENU: return "打开广告菜单";
            case REASON: return "反馈广告密集";
            case CLOSE: return "关闭此条广告";
            default: return "跳过广告";
        }
    }

    private boolean safeScreen(AccessibilityNodeInfo root, FeedTargets page) {
        android.graphics.Point size = new android.graphics.Point();
        getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealSize(size);
        Rect current = new Rect();
        root.getBoundsInScreen(current);
        boolean gesture = page.action == FeedTargets.Action.SWIPE;
        if (!current.equals(page.frame) || (gesture && !page.onDisplay(current,size.x,size.y))
                || getSystemService(android.hardware.display.DisplayManager.class).getDisplays().length != 1)
            return false;
        android.view.accessibility.AccessibilityWindowInfo window = root.getWindow();
        if (window == null) return false;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30
                    && window.getDisplayId() != android.view.Display.DEFAULT_DISPLAY) return false;
            if (window.getId() != feedId || !window.isActive() || !window.isFocused()
                    || window.getType() != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)
                return false;
            window.getBoundsInScreen(current);
            if (!current.contains(page.frame)) return false;
            // Only inspect window rectangles. Do not read another window's nodes.
            java.util.List<android.view.accessibility.AccessibilityWindowInfo> all = getWindows();
            boolean present = false;
            try {
                for (android.view.accessibility.AccessibilityWindowInfo other : all) {
                    if (other.getId() == feedId) { present = true; continue; }
                    if (other.getLayer() > window.getLayer()) {
                        other.getBoundsInScreen(current);
                        if (gesture ? page.crosses(current) : Rect.intersects(current,page.button)) return false;
                    }
                }
                return present;
            } finally {
                for (android.view.accessibility.AccessibilityWindowInfo item : all) item.recycle();
            }
        } finally { window.recycle(); }
    }

    private boolean swipe(FeedTargets page) {
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(page.frame.centerX(),page.swipeStart());
        path.lineTo(page.frame.centerX(),page.swipeEnd());
        GestureDescription gesture = new GestureDescription.Builder().addStroke(
                new GestureDescription.StrokeDescription(path, 0, 320)).build();
        return dispatchGesture(gesture,null,null);
    }

    static boolean sameScreen(AccessibilityNodeInfo root, String pkg, int id, Rect before) {
        if (root.getWindowId() != id || !pkg.equals(root.getPackageName()) || before.isEmpty()) return false;
        Rect frame = new Rect();
        root.getBoundsInScreen(frame);
        return before.equals(frame);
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
            Rect frame = new Rect();
            root.getBoundsInScreen(frame);
            target = Targets.find(root, pkg, id);
            if (target == null) return;
            // Re-read the active window. A moved, replaced or newly ambiguous button is stale.
            Rect before = new Rect();
            target.getBoundsInScreen(before);
            AccessibilityNodeInfo current = getRootInActiveWindow();
            if (current == null) { gate.cancel(); return; }
            AccessibilityNodeInfo check = null;
            try {
                if (!sameScreen(current, pkg, id, frame)) { gate.cancel(); return; }
                check = Targets.find(current, pkg, id);
                if (check == null || !target.equals(check)) { gate.cancel(); return; }
                if (!unlocked() || !permitted(pkg) || !Targets.fresh(check, current, pkg, id, before)) {
                    gate.cancel();
                    return;
                }
                if (!gate.claim(pkg, id, SystemClock.uptimeMillis())) return;
                if (prefs.getBoolean("observe", true)) {
                    ++observed;
                    result = "观察到开屏跳过按钮，未操作";
                } else if (check.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    ++sent;
                    result = "跳过开屏 · 请求已发送";
                } else result = "开屏请求未被接受，已停手";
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
