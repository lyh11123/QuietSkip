package io.github.lyh11123.quietskip;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
@SuppressWarnings("deprecation")
public class AndroidTest {
    @Test public void noClicksByDefaultAndPauseWorks() {
        try (org.robolectric.android.controller.ActivityController<MainActivity> a =
                 org.robolectric.Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = a.get();
            android.content.SharedPreferences prefs = activity.getSharedPreferences("policy", 0);
            android.widget.Switch toggle = activity.getWindow().getDecorView().findViewWithTag("observe");
            android.widget.Button run = activity.getWindow().getDecorView().findViewWithTag("run");
            assertNotNull(toggle);
            assertTrue(toggle.isChecked());
            assertTrue(run.isEnabled());
            assertEquals("选择应用",run.getText().toString());
            run.performClick();
            org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().dismiss();
            assertFalse(prefs.getBoolean("enabled", false));
            prefs.edit().putBoolean("enabled", true).apply();
            activity = a.recreate().get();
            run = activity.getWindow().getDecorView().findViewWithTag("run");
            assertTrue(run.isEnabled());
            run.performClick();
            assertFalse(prefs.getBoolean("enabled", false));
        }
    }

    @Test public void refusesToInspectUnselectedOrPausedApps() {
        android.content.SharedPreferences p = org.robolectric.RuntimeEnvironment.getApplication()
            .getSharedPreferences("policy", 0);
        p.edit().clear().apply();
        assertFalse(SkipService.accepts(p, "sample"));
        p.edit().putStringSet("packages", java.util.Collections.singleton("sample")).apply();
        assertFalse(SkipService.accepts(p, "sample"));
        p.edit().putBoolean("enabled", true).apply();
        assertFalse(SkipService.accepts(p, "another"));
        assertTrue(SkipService.accepts(p, "sample"));
    }
    private AccessibilityNodeInfo button() {
        AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain();
        node.setPackageName("sample");
        node.setClassName("android.widget.Button");
        node.setText("跳过广告");
        node.setBoundsInScreen(new Rect(420, 32, 520, 80));
        node.setVisibleToUser(true);
        node.setClickable(true);
        node.setEnabled(true);
        node.addAction(AccessibilityAction.ACTION_CLICK);
        return node;
    }

    private AccessibilityNodeInfo find(AccessibilityNodeInfo... children) {
        AccessibilityNodeInfo root = AccessibilityNodeInfo.obtain();
        root.setBoundsInScreen(new Rect(0, 0, 540, 960));
        root.setPackageName("sample");
        root.setClassName("android.widget.FrameLayout");
        root.setVisibleToUser(true);
        for (AccessibilityNodeInfo n : children) shadowOf(root).addChild(n);
        return Targets.find(root, "sample", root.getWindowId());
    }

    @Test public void uniqueExplicitButtonOnly() {
        assertNotNull(find(button()));
        assertNull(find(button(), button()));
        AccessibilityNodeInfo n = button();
        n.setText("跳过");
        assertNull(find(n));
        n = button();
        n.setClassName("android.widget.EditText");
        assertNull(find(n));
        n = button();
        n.setBoundsInScreen(new Rect(0, 0, 540, 960));
        assertNull(find(n));
    }
    @Test public void lowerSplashUsesExactAccessibleButtonAndAvoidsBusyOrRiskyPages() {
        AccessibilityNodeInfo n = button();
        n.setBoundsInScreen(new Rect(22,830,166,906));
        assertNotNull(find(n));
        for (String label : new String[]{"确认支付","立即购买","我要举报","1s 后可跳过","广告密集","安装","确认订单"}) {
            AccessibilityNodeInfo risk = button();
            risk.setBoundsInScreen(new Rect(300,610,460,690));
            risk.setText(label);
            assertNull(label,find(n,risk));
        }
        AccessibilityNodeInfo cover = button();
        cover.setBoundsInScreen(new Rect(45,827,165,916));
        cover.setText("查看");
        assertNull(find(n,cover));
        assertNull(find(cover,n));
    }
    @Test public void inactiveTargetsAreRejected() {
        AccessibilityNodeInfo n = button();
        n.setVisibleToUser(false);
        assertNull(find(n));
        n = button();
        n.setEnabled(false);
        assertNull(find(n));
        n = button();
        n.setClickable(false);
        assertNull(find(n));
        n = button();
        n.removeAction(AccessibilityAction.ACTION_CLICK);
        assertNull(find(n));
        n = button();
        n.setPackageName("another");
        assertNull(find(n));
    }

    @Test public void packageReinstallRevokesConsent() {
        android.content.SharedPreferences p = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences("policy", 0);
        p.edit().clear().putStringSet("packages", java.util.Collections.singleton("sample")).apply();
        assertFalse(SkipService.bound(p, "sample", 100));
        p.edit().putLong("installed.sample", 100).apply();
        assertTrue(SkipService.bound(p, "sample", 100));
        assertFalse(SkipService.bound(p, "sample", 101));
        assertFalse(SkipService.bound(p, "sample", 0));
        assertFalse(SkipService.bound(p, "other", 100));
    }

    @Test public void staleButtonCannotBeClicked() {
        AccessibilityNodeInfo root = AccessibilityNodeInfo.obtain();
        root.setBoundsInScreen(new Rect(0, 0, 540, 960));
        Rect first = new Rect(420, 32, 520, 80);
        AccessibilityNodeInfo n = button();
        int id = n.getWindowId();
        shadowOf(n).setRefreshReturnValue(true);
        assertTrue(Targets.fresh(n, root, "sample", id, first));
        shadowOf(n).setRefreshReturnValue(false);
        assertFalse(Targets.fresh(n, root, "sample", id, first));
        shadowOf(n).setRefreshReturnValue(true);
        n.setText("Confirm");
        assertFalse(Targets.fresh(n, root, "sample", id, first));
        n.setText("Skip ad");
        assertFalse(Targets.fresh(n, root, "other", id, first));
        assertFalse(Targets.fresh(n, root, "sample", id+1, first));
        assertFalse(Targets.fresh(n, root, "sample", id, new Rect(410,32,510,80)));
        n.setClickable(false);
        assertFalse(Targets.fresh(n, root, "sample", id, first));
    }
}
