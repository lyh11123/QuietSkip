package io.github.lyh11123.quietskip;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;

/** A partial search can never establish that a target is unique. */
@SuppressWarnings("deprecation")
final class Targets {
    private final String pkg;
    private final int id;
    private final Rect frame = new Rect();
    private int remaining = 96;
    private AccessibilityNodeInfo found;
    static boolean fresh(AccessibilityNodeInfo n, AccessibilityNodeInfo root, String pkg, int id, Rect before) {
        if (!n.refresh() || n.getWindowId() != id || !pkg.equals(n.getPackageName())
                || !n.isVisibleToUser() || !n.isClickable() || n.isEditable() || n.isPassword()
                || !Policy.label(n.getText(), n.getContentDescription())) return false;
        Rect frame = new Rect(), after = new Rect();
        root.getBoundsInScreen(frame);
        n.getBoundsInScreen(after);
        return before.equals(after) && safe(n, frame);
    }

    private Targets(AccessibilityNodeInfo root, String pkg, int id) {
        this.pkg = pkg;
        this.id = id;
        root.getBoundsInScreen(frame);
    }

    static AccessibilityNodeInfo find(AccessibilityNodeInfo root, String pkg, int id) {
        Targets search = new Targets(root, pkg, id);
        boolean complete = false;
        try {
            complete = !search.frame.isEmpty() && search.visit(root, 0);
            return complete ? search.found : null;
        } finally {
            if (!complete && search.found != null) search.found.recycle();
        }
    }

    private boolean visit(AccessibilityNodeInfo n, int depth) {
        if (--remaining < 0 || depth > 16 || n.getWindowId() != id
                || !pkg.equals(n.getPackageName())) return false;
        if (n.isVisibleToUser() && n.isClickable() && !n.isEditable() && !n.isPassword()
                && Policy.label(n.getText(), n.getContentDescription())) {
            if (found != null || !safe(n, frame)) return false;
            found = AccessibilityNodeInfo.obtain(n);
        }
        int size = n.getChildCount();
        if (size > remaining) return false;
        for (int i = 0; i < size; ++i) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child == null) return false;
            try {
                if (!visit(child, depth + 1)) return false;
            } finally {
                child.recycle();
            }
        }
        return true;
    }

    private static boolean safe(AccessibilityNodeInfo n, Rect frame) {
        Rect rect = new Rect();
        n.getBoundsInScreen(rect);
        return n.isEnabled() && n.getChildCount() == 0
                && ("android.widget.Button".equals(n.getClassName()) || "android.widget.TextView".equals(n.getClassName()))
                && n.getActionList().contains(AccessibilityAction.ACTION_CLICK)
                && frame.contains(rect) && Policy.corner(frame.width(), frame.height(),
                    rect.left - frame.left, rect.top - frame.top, rect.right - frame.left, rect.bottom - frame.top);
    }
}
