package io.github.lyh11123.quietskip;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import java.util.regex.Pattern;

/** One bounded inspection of the selected active window. No page text survives it. */
@SuppressWarnings("deprecation")
final class FeedTargets {
    enum Action { NONE, SKIP, SWIPE, MENU, REASON, CLOSE }
    final Rect frame = new Rect(), badge = new Rect(), prompt = new Rect(), button = new Rect();
    private final Rect options = new Rect(), reason = new Rect(), close = new Rect(), title = new Rect();
    private final Rect report = new Rect();
    private final Rect sibling = new Rect(), offer = new Rect(), corridor = new Rect();
    private static final Pattern WAIT = Pattern.compile("[0-9０-９]+[sSｓＳ秒]");
    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}]+");
    private final java.util.List<Rect> alternatives = new java.util.ArrayList<>();
    private final java.util.List<Rect> unknownControls = new java.util.ArrayList<>();
    private final String pkg;
    private final int id;
    private int left = 160;
    private AccessibilityNodeInfo skipNode, menuNode, reasonNode, closeNode, titleNode;
    private boolean genericMenu, dismiss, sheet, modern, textSeen, obstacle, blocked;
    boolean clean, waiting;
    Action action = Action.NONE;

    private FeedTargets(AccessibilityNodeInfo root, String pkg, int id) {
        this.pkg = pkg;
        this.id = id;
        root.getBoundsInScreen(frame);
        int pad = Math.max(1, Math.min(frame.width(),frame.height()) / 24);
        corridor.set(frame.centerX()-pad, swipeEnd()-pad, frame.centerX()+pad, swipeStart()+pad);
    }

    int swipeStart() { return frame.top + Math.round(frame.height() * .68f); }
    int swipeEnd() { return frame.top + Math.round(frame.height() * .30f); }

    boolean crosses(Rect area) { return Rect.intersects(corridor,area); }
    boolean hasAdHint() {
        return sheet || !badge.isEmpty() || !prompt.isEmpty() || skipNode != null || waiting || blocked;
    }

    boolean onDisplay(Rect current, int width, int height) {
        return width > 0 && height > 0 && current.equals(frame)
                && frame.left >= 0 && frame.top >= 0 && frame.right <= width && frame.bottom <= height
                && frame.width() >= width * .90 && frame.height() >= height * .85;
    }

    static FeedTargets read(AccessibilityNodeInfo root, String pkg, int id, boolean feedback, boolean pending) {
        return read(root, pkg, id, feedback, pending, false);
    }

    static FeedTargets read(AccessibilityNodeInfo root, String pkg, int id, boolean feedback, boolean pending, boolean launch) {
        FeedTargets f = new FeedTargets(root, pkg, id);
        try {
            if (!f.frame.isEmpty() && root.isVisibleToUser() && f.visit(root,0)) {
                f.decide(feedback,pending,launch);
                if (f.target() != null) {
                    for (Rect control : f.unknownControls) {
                        if (control.isEmpty() || Rect.intersects(control,f.button)) {
                            f.action = Action.NONE;
                            break;
                        }
                    }
                }
            }
            return f;
        } catch (RuntimeException e) {
            f.release();
            throw e;
        }
    }

    private void decide(boolean feedback, boolean pending, boolean launch) {
        if (waiting || blocked) return;
        if (sheet || pending) {
            // A sheet always masks background actions, even if only one heading was exposed.
            if (title.isEmpty() || skipNode != null || reason.isEmpty() || title.bottom > reason.top) return;
            boolean otherReason = !sibling.isEmpty() && sibling.top >= title.bottom;
            boolean reportRow = !report.isEmpty() && report.top >= reason.bottom;
            if (modern && !otherReason && !reportRow) return;
            if (!close.isEmpty()) {
                // A portrait sheet can stack its rows. Landscape can move the entire
                // sheet into one side of the player. Follow its own last row, not
                // a fixed fraction of display height or the order of view children.
                if (modern && closeNode != null && (pending || !badge.isEmpty() || reportRow)
                        && (report.isEmpty() || reportRow) && close.top >= reason.bottom) {
                    for (Rect choice : alternatives) if (choice.bottom > close.top) return;
                    int leftEdge = Math.min(title.left,reason.left);
                    int rightEdge = Math.max(title.right,reason.right);
                    if (close.right <= leftEdge || close.left >= rightEdge) return;
                    button.set(close);
                    action = Action.CLOSE;
                }
                return;
            }
            if (report.isEmpty() || reportRow) {
                for (Rect choice : alternatives) if (Rect.intersects(reason,choice)) return;
            } else return;
            if (!dismiss && pending && feedback && reasonNode != null && (modern || prompt.isEmpty())
                    && (offer.isEmpty() || !Rect.intersects(reason,offer))) {
                button.set(reason);
                action = Action.REASON;
            }
            return;
        }
        if (badge.isEmpty()) {
            if (prompt.isEmpty() && menuNode == null && offer.isEmpty()) {
                if (launch && skipNode != null && Policy.corner(frame.width(),frame.height(),
                        button.left-frame.left,button.top-frame.top,button.right-frame.left,button.bottom-frame.top))
                    action = Action.SKIP;
                clean = textSeen && skipNode == null;
            }
            return;
        }
        if (skipNode != null) {
            if (!Rect.intersects(button,badge) && !Rect.intersects(button,options)
                    && !Rect.intersects(button,offer)) action = Action.SKIP;
        } else if (!prompt.isEmpty()) {
            boolean lower = prompt.top >= frame.top + frame.height() * .58;
            if (!obstacle && (lower || topPair())) action = Action.SWIPE;
        } else if (offer.isEmpty() && feedback && menuNode != null && (!genericMenu || adjacent(options))) {
            button.set(options);
            action = Action.MENU;
        }
    }

    private boolean topPair() {
        // Use the visible ad badge as the anchor. The video can be letterboxed
        // and narrow screens sometimes wrap the prompt onto its own line.
        if (Math.abs(badge.centerX() - frame.centerX()) <= frame.width() * .15
                || Math.max(prompt.bottom,badge.bottom) > frame.top + frame.height() * .27) return false;
        if (adjacent(prompt)) return true;
        int gap = Math.max(prompt.top - badge.bottom, badge.top - prompt.bottom);
        return gap >= 0 && gap <= Math.min(frame.width(),frame.height()) / 14
                && prompt.left <= badge.centerX() && badge.centerX() < prompt.right;
    }

    private boolean adjacent(Rect r) {
        int gap = Math.max(r.left - badge.right, badge.left - r.right);
        return gap >= 0 && gap <= frame.width() / 12
                && Math.abs(r.centerY() - badge.centerY()) <= Math.max(badge.height(), r.height()) / 2;
    }

    // Once a menu resolves, the only permitted change is a late direct close
    // on the same sheet. Reusing the window or coordinates cannot transfer consent.
    boolean continuesPanel(FeedTargets other) {
        if (other == null || id != other.id || !pkg.equals(other.pkg)
                || !frame.equals(other.frame) || !badge.equals(other.badge)
                || !title.equals(other.title) || modern != other.modern
                || titleNode == null || !samePanelNode(titleNode, other.titleNode)
                || !reason.equals(other.reason) || !samePanelNode(reasonNode, other.reasonNode)
                || !alternatives.equals(other.alternatives) || !report.equals(other.report)
                || dismiss != other.dismiss) return false;
        if (action == Action.CLOSE)
            return other.action == Action.CLOSE && same(other);
        return action == Action.REASON && (other.action == Action.CLOSE
                || (other.action == Action.REASON && same(other)));
    }

    private static boolean samePanelNode(AccessibilityNodeInfo a, AccessibilityNodeInfo b) {
        if (a == null || b == null) return a == b;
        return a.equals(b) && android.text.TextUtils.equals(a.getText(),b.getText())
                && android.text.TextUtils.equals(a.getContentDescription(),b.getContentDescription());
    }

    boolean same(FeedTargets other) {
        return action != Action.NONE && action == other.action && id == other.id && pkg.equals(other.pkg)
                && frame.equals(other.frame)
                && button.equals(other.button) && prompt.equals(other.prompt) && badge.equals(other.badge)
                && alternatives.equals(other.alternatives) && dismiss == other.dismiss
                && report.equals(other.report) && title.equals(other.title)
                && reason.equals(other.reason) && sibling.equals(other.sibling)
                && samePanelNode(titleNode, other.titleNode) && samePanelNode(reasonNode, other.reasonNode)
                && offer.equals(other.offer) && samePanelNode(target(),other.target());
    }

    AccessibilityNodeInfo target() {
        return action == Action.MENU ? menuNode : action == Action.REASON ? reasonNode
                : action == Action.CLOSE ? closeNode : action == Action.SKIP ? skipNode : null;
    }

    void release() {
        if (titleNode != null) titleNode.recycle();
        if (skipNode != null) skipNode.recycle();
        if (menuNode != null) menuNode.recycle();
        if (reasonNode != null) reasonNode.recycle();
        if (closeNode != null) closeNode.recycle();
        titleNode = skipNode = menuNode = reasonNode = closeNode = null;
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
                if (!visit(child,depth+1)) return false;
            } finally { child.recycle(); }
        }
        return true;
    }

    private static boolean ready(String s) {
        return "上滑继续看短剧".equals(s) || "上滑继续观看短剧".equals(s) || "上滑继续观看剧集".equals(s);
    }

    static boolean unsafe(String s) {
        return (s.contains("跳过") && !s.equals("跳过广告")) || (s.contains("上滑") && !ready(s))
                || s.contains("支付") || (s.contains("购买") && !s.equals("立即购买"))
                || s.contains("确认订单") || s.contains("订单确认") || s.contains("免广告")
                || s.contains("滑动跳转") || s.contains("向上滑动") || s.equals("确定")
                || (s.contains("我不想看") && !heading(s)) || s.contains("立即领取") || s.contains("滑动查看")
                || s.contains("扭一扭") || s.contains("摇一摇") || s.contains("扭动手机") || s.contains("摇动手机")
                || s.contains("付款") || s.contains("下载") || s.contains("安装") || s.contains("领金币")
                || s.contains("领奖") || s.contains("奖励") || s.contains("开通会员") || s.contains("解锁")
                || s.contains("充值") || s.contains("验证码") || s.contains("授权") || s.contains("登录");
    }

    static boolean delayed(String s) {
        if (s.isEmpty()) return false;
        String compact = SPACE.matcher(s).replaceAll("");
        return compact.contains("倒计时") || compact.contains("秒后") || WAIT.matcher(compact).find();
    }

    private static boolean option(String s) {
        return "重复出现".equals(s) || "不感兴趣".equals(s) || "不喜欢该类型".equals(s)
                || "不相关".equals(s) || "内容质量差".equals(s);
    }

    private static boolean heading(String s) {
        return "我不想看".equals(s) || "💔 我不想看".equals(s) || "💔我不想看".equals(s);
    }

    private static boolean dismiss(String s) {
        return "×".equals(s) || "关闭".equals(s) || "取消".equals(s) || "X".equalsIgnoreCase(s)
                || "关闭弹窗".equals(s) || "关闭广告".equals(s);
    }

    private static boolean adLabel(String s) {
        return "广告".equals(s) || "广告 ⌄".equals(s) || "广告 ▼".equals(s)
                || "广告下拉".equals(s) || "广告⌄".equals(s) || "广告▼".equals(s);
    }

    private static boolean role(String s) {
        return adLabel(s) || ready(s) || option(s) || heading(s) || s.contains("举报")
                || "立即购买".equals(s) || "关闭此条广告".equals(s)
                || "广告反馈".equals(s) || "广告密集".equals(s) || "广告太密集".equals(s)
                || "广告选项".equals(s) || "更多广告选项".equals(s)
                || "更多".equals(s) || "…".equals(s) || "...".equals(s) || "⋮".equals(s)
                || Policy.label(s,null);
    }

    private boolean accept(AccessibilityNodeInfo n) {
        if (n.isEditable() || n.isPassword() || "android.webkit.WebView".equals(n.getClassName())) return false;
        CharSequence t = n.getText(), d = n.getContentDescription();
        if ((t != null && t.length() > 512) || (d != null && d.length() > 512)) return false;
        String a = t == null ? "" : t.toString().trim(), b = d == null ? "" : d.toString().trim();
        if (delayed(a) || delayed(b)) { waiting = true; return true; }
        if (unsafe(a) || unsafe(b)) { blocked = true; return true; }
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if ((n.isClickable() || n.isLongClickable()) && (r.isEmpty() || Rect.intersects(corridor,r))) obstacle = true;
        if (dismiss(a) || dismiss(b)) {
            sheet = dismiss = true;
            unknownControls.add(r);
            if (role(a) || role(b)) return false;
            return true;
        }
        if (!role(a) && !role(b)) {
            if (n.isClickable() || n.isLongClickable()) unknownControls.add(r);
            if (!r.isEmpty() && frame.contains(r) && (!a.isEmpty() || !b.isEmpty())) textSeen = true;
            return true;
        }
        if (!a.isEmpty() && !b.isEmpty() && !a.equals(b) && !Policy.label(t,d) && !(adLabel(a) && adLabel(b))) return false;
        String s = a.isEmpty() ? b : a;
        if (r.isEmpty() || !frame.contains(r) || r.height() > frame.height() * ("关闭此条广告".equals(s) ? .23 : .18)) return false;
        boolean standard = "android.widget.Button".equals(n.getClassName())
                || "android.widget.TextView".equals(n.getClassName());
        boolean click = n.isEnabled() && n.isClickable() && n.getChildCount() == 0
                && n.getActionList().contains(AccessibilityAction.ACTION_CLICK);
        if (adLabel(s)) {
            if (!badge.isEmpty() || r.width() > frame.width() * .32) return false;
            badge.set(r);
        } else if ("立即购买".equals(s)) {
            if (!offer.isEmpty() || r.top < frame.top + frame.height() * .78
                    || r.width() > frame.width() * .48 || !standard || n.getChildCount() != 0) return false;
            offer.set(r);
        } else if (heading(s) || ("广告反馈".equals(s) && !n.isClickable())) {
            if (!title.isEmpty() || n.isClickable()) return false;
            sheet = true;
            title.set(r);
            titleNode = AccessibilityNodeInfo.obtain(n);
            modern = heading(s);
        } else if (option(s) || s.contains("举报")) {
            sheet = true;
            alternatives.add(r);
            if (option(s) && sibling.isEmpty()) sibling.set(r);
            if ("我要举报".equals(s) || "⚠ 我要举报".equals(s) || "⚠️ 我要举报".equals(s)) {
                if (!report.isEmpty()) return false;
                report.set(r);
            }
        } else if ("关闭此条广告".equals(s)) {
            if (!close.isEmpty()) return false;
            sheet = true;
            close.set(r);
            if (standard && click) closeNode = AccessibilityNodeInfo.obtain(n);
        } else if ("广告密集".equals(s) || "广告太密集".equals(s)) {
            if (!reason.isEmpty()) return false;
            sheet = true;
            reason.set(r);
            // A full-width choice can identify the sheet, never authorize a wider feedback target.
            if (standard && click && r.width() <= frame.width() * .85) reasonNode = AccessibilityNodeInfo.obtain(n);
        } else if (ready(s)) {
            if (!prompt.isEmpty() || n.isClickable() || r.width() > frame.width() * .90) return false;
            prompt.set(r);
        } else if (Policy.label(t,d)) {
            if (!click || !standard || skipNode != null || r.width() > frame.width() * .42) return false;
            skipNode = AccessibilityNodeInfo.obtain(n);
            button.set(r);
        } else {
            if (!click || menuNode != null || r.width() > frame.width() * .38 || (!standard
                    && !"android.widget.ImageButton".equals(n.getClassName())
                    && !"android.widget.ImageView".equals(n.getClassName()))) return false;
            genericMenu = !s.contains("广告");
            options.set(r);
            menuNode = AccessibilityNodeInfo.obtain(n);
        }
        return true;
    }
}
