package io.github.lyh11123.quietskip;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;

/** Short-lived view of one complete, unambiguous foreground window. */
@SuppressWarnings("deprecation")
final class FeedTargets {
    enum Action { NONE, SKIP, SWIPE, MENU, REASON }
    final Rect frame = new Rect(), badge = new Rect(), prompt = new Rect(), button = new Rect();
    private final Rect options = new Rect(), reason = new Rect();
    private final String pkg;
    private final int id;
    private int left = 160;
    private AccessibilityNodeInfo skipNode, menuNode, reasonNode;
    private boolean genericMenu, title;
    boolean clean;
    Action action = Action.NONE;

    private FeedTargets(AccessibilityNodeInfo root, String pkg, int id) {
        this.pkg = pkg;
        this.id = id;
        root.getBoundsInScreen(frame);
    }

    static FeedTargets read(AccessibilityNodeInfo root, String pkg, int id, boolean feedback, boolean pending) {
        return read(root, pkg, id, feedback, pending, false);
    }

    static FeedTargets read(AccessibilityNodeInfo root, String pkg, int id, boolean feedback, boolean pending, boolean launch) {
        FeedTargets f = new FeedTargets(root, pkg, id);
        try {
            if (f.frame.isEmpty() || !root.isVisibleToUser() || !f.visit(root, 0)) return f;
            f.clean = f.badge.isEmpty() && f.prompt.isEmpty() && f.skipNode == null
                    && !f.title && f.reasonNode == null && f.menuNode == null;
            if (pending) {
                if (feedback && f.title && f.reasonNode != null && f.skipNode == null && f.prompt.isEmpty()) {
                    f.button.set(f.reason);
                    f.action = Action.REASON;
                }
            } else if (launch && f.badge.isEmpty() && f.skipNode != null && !f.title && f.reasonNode == null
                    && Policy.corner(f.frame.width(), f.frame.height(), f.button.left - f.frame.left,
                    f.button.top - f.frame.top, f.button.right - f.frame.left, f.button.bottom - f.frame.top)) {
                f.action = Action.SKIP;
            } else if (!f.badge.isEmpty() && !f.title && f.reasonNode == null) {
                if (f.skipNode != null) f.action = Action.SKIP;
                else if (!f.prompt.isEmpty() && f.frame.height() > f.frame.width()) f.action = Action.SWIPE;
                else if (feedback && f.menuNode != null && (!f.genericMenu || f.adjacent())) {
                    f.button.set(f.options);
                    f.action = Action.MENU;
                }
            }
            return f;
        } catch (RuntimeException e) {
            f.release();
            throw e;
        }
    }

    private boolean adjacent() {
        int gap = Math.max(options.left - badge.right, badge.left - options.right);
        return gap >= 0 && gap <= frame.width() / 12
                && Math.abs(options.centerY() - badge.centerY()) <= Math.max(badge.height(), options.height()) / 2;
    }

    boolean same(FeedTargets other) {
        return action != Action.NONE && action == other.action && frame.equals(other.frame)
                && button.equals(other.button) && prompt.equals(other.prompt) && badge.equals(other.badge)
                && (target() == null || target().equals(other.target()));
    }

    AccessibilityNodeInfo target() {
        return action == Action.MENU ? menuNode : action == Action.REASON ? reasonNode
                : action == Action.SKIP ? skipNode : null;
    }

    void release() {
        if (skipNode != null) skipNode.recycle();
        if (menuNode != null) menuNode.recycle();
        if (reasonNode != null) reasonNode.recycle();
        skipNode = menuNode = reasonNode = null;
    }

    private boolean visit(AccessibilityNodeInfo n, int depth) {
        if (--left < 0 || depth > 20 || n.getWindowId() != id || !pkg.equals(n.getPackageName())) return false;
        if (n.isVisibleToUser() && !accept(n)) return false;
        int count = n.getChildCount();
        if (count > left) return false;
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child == null) return false;
            try {
                if (!visit(child, depth+1)) return false;
            } finally { child.recycle(); }
        }
        return true;
    }

    private static boolean unsafe(String s) {
        return (s.contains("跳过") && !s.equals("跳过广告"))
                || s.contains("倒计时") || s.contains("秒后") || s.contains("支付") || s.contains("购买")
                || s.contains("领奖") || s.contains("奖励") || s.contains("开通会员") || s.contains("解锁")
                || s.contains("充值") || s.contains("验证码") || s.contains("授权") || s.contains("登录");
    }

    private static boolean role(String s) {
        return "广告".equals(s) || "上滑继续看短剧".equals(s) || "上滑继续观看短剧".equals(s)
                || "广告反馈".equals(s) || "广告密集".equals(s) || "广告太密集".equals(s)
                || "广告选项".equals(s) || "更多广告选项".equals(s)
                || "更多".equals(s) || "…".equals(s) || "...".equals(s) || "⋮".equals(s)
                || Policy.label(s, null);
    }

    private boolean accept(AccessibilityNodeInfo n) {
        if (n.isEditable() || n.isPassword() || "android.webkit.WebView".equals(n.getClassName())) return false;
        CharSequence t = n.getText(), d = n.getContentDescription();
        if ((t != null && t.length() > 512) || (d != null && d.length() > 512)) return false;
        String a = t == null ? "" : t.toString(), b = d == null ? "" : d.toString();
        if (unsafe(a) || unsafe(b)) return false;
        if (!role(a) && !role(b)) return true;
        if (!a.isEmpty() && !b.isEmpty() && !a.equals(b) && !Policy.label(t,d)) return false;
        String s = a.isEmpty() ? b : a;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (r.isEmpty() || !frame.contains(r) || r.height() > frame.height() * .16) return false;
        if ("广告".equals(s)) {
            if (!badge.isEmpty() || r.width() > frame.width() * .32) return false;
            badge.set(r);
        } else if ("广告反馈".equals(s) && !n.isClickable()) {
            if (title) return false;
            title = true;
        } else if (s.startsWith("上滑")) {
            if (!prompt.isEmpty() || r.top < frame.top + frame.height() * .58) return false;
            prompt.set(r);
        } else {
            if (!n.isEnabled() || !n.isClickable() || n.getChildCount() != 0
                    || !n.getActionList().contains(AccessibilityAction.ACTION_CLICK)) return false;
            boolean standard = "android.widget.Button".equals(n.getClassName())
                    || "android.widget.TextView".equals(n.getClassName());
            if (Policy.label(t,d)) {
                if (!standard || skipNode != null || r.width() > frame.width() * .42) return false;
                skipNode = AccessibilityNodeInfo.obtain(n);
                button.set(r);
            } else if ("广告密集".equals(s) || "广告太密集".equals(s)) {
                if (!standard || reasonNode != null || r.width() > frame.width() * .85) return false;
                reasonNode = AccessibilityNodeInfo.obtain(n);
                reason.set(r);
            } else {
                if (menuNode != null || r.width() > frame.width() * .38 || (!standard
                        && !"android.widget.ImageButton".equals(n.getClassName())
                        && !"android.widget.ImageView".equals(n.getClassName()))) return false;
                genericMenu = !s.contains("广告");
                options.set(r);
                menuNode = AccessibilityNodeInfo.obtain(n);
            }
        }
        return true;
    }
}
