package io.github.lyh11123.quietskip;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.view.View;
import android.widget.ListView;
import android.widget.Switch;
import java.util.Arrays;
import java.util.HashSet;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
@SuppressWarnings("deprecation")
public class SettingsTest {
    private static final String DRAMA = "com.phoenix.read";
    private static final String OTHER = "example.other";
    private SharedPreferences p;
    private ActivityController<MainActivity> screen;

    @Before public void prepare() {
        android.app.Application app = RuntimeEnvironment.getApplication();
        p = app.getSharedPreferences("policy", 0);
        p.edit().clear().putStringSet("packages", new HashSet<>(Arrays.asList(OTHER, DRAMA)))
                .putLong("installed." + DRAMA, 51L).putLong("installed." + OTHER, 51L).apply();
        for (String id : new String[]{OTHER, DRAMA}) {
            PackageInfo info = new PackageInfo();
            info.packageName = id;
            info.firstInstallTime = 51;
            shadowOf(app.getPackageManager()).installPackage(info);
        }
    }

    @After public void finish() {
        if (screen != null) screen.close();
    }

    private void launch() {
        screen = Robolectric.buildActivity(MainActivity.class).setup();
    }

    private void answer(int button) {
        ShadowAlertDialog.getLatestAlertDialog().getButton(button).performClick();
        shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    private <T extends View> T control(String tag) {
        T view = screen.get().getWindow().getDecorView().findViewWithTag(tag);
        assertNotNull("Missing user control " + tag, view);
        return view;
    }

    private void chooseFeed(int index) {
        control("feed").performClick();
        AlertDialog picker = ShadowAlertDialog.getLatestAlertDialog();
        ListView items = picker.getListView();
        assertEquals(3, items.getCount());
        assertTrue(items.getItemAtPosition(1).toString().contains(DRAMA));
        items.performItemClick(null, index, items.getItemIdAtPosition(index));
        answer(AlertDialog.BUTTON_POSITIVE);
    }

    @Test public void feedIsOptInAndSwitchingDoesNotTransferConsent() {
        p.edit().putBoolean("enabled", true).apply();
        launch();
        Switch permission = control("feedback");
        assertFalse(permission.isEnabled());
        assertFalse(permission.isChecked());
        chooseFeed(1);
        assertEquals(DRAMA, p.getString("feedPackage", ""));
        assertFalse(p.getBoolean("enabled", true));
        assertTrue(permission.isEnabled());
        p.edit().putBoolean("feedback", true).putBoolean("enabled", true).apply();
        chooseFeed(2);
        assertEquals(OTHER, p.getString("feedPackage", ""));
        assertFalse(p.getBoolean("feedback", false));
        assertFalse(p.getBoolean("enabled", true));
        chooseFeed(0);
        assertEquals("", p.getString("feedPackage", ""));
        assertFalse(permission.isEnabled());
    }

    @Test public void feedbackRequiresConfirmationAndDisablingPauses() {
        p.edit().putString("feedPackage", DRAMA).putBoolean("enabled", true).apply();
        launch();
        Switch permission = control("feedback");
        permission.performClick();
        assertFalse(p.getBoolean("feedback", false));
        answer(AlertDialog.BUTTON_NEGATIVE);
        assertFalse(permission.isChecked());
        permission.performClick();
        answer(AlertDialog.BUTTON_POSITIVE);
        assertTrue(p.getBoolean("feedback", false));
        assertTrue(permission.isChecked());
        assertFalse(p.getBoolean("enabled", true));
        p.edit().putBoolean("enabled", true).apply();
        permission.performClick();
        assertFalse(p.getBoolean("feedback", true));
        assertFalse(p.getBoolean("enabled", true));
    }

    @Test public void reinstalledTargetLosesConsentBeforeReselection() {
        p.edit().putString("feedPackage", DRAMA).putBoolean("feedback", true)
                .putBoolean("enabled", true).putLong("installed." + DRAMA, 49L).apply();
        launch();
        assertFalse(p.getBoolean("feedback", false));
        assertEquals("", p.getString("feedPackage", ""));
        assertFalse(p.getBoolean("enabled", true));
    }

    @Test public void switchingOffWithoutAClickStillRevokesPermission() {
        p.edit().putString("feedPackage", DRAMA).putBoolean("feedback", true)
                .putBoolean("enabled", true).apply();
        launch();
        Switch permission = control("feedback");
        assertTrue(permission.isChecked());
        permission.setChecked(false);
        assertFalse(p.getBoolean("feedback", true));
        assertFalse(p.getBoolean("enabled", true));
    }

    @Test public void savingMainSelectionRevokesFeedback() {
        p.edit().putString("feedPackage", DRAMA).putBoolean("feedback", true).apply();
        launch();
        control("choose").performClick();
        answer(AlertDialog.BUTTON_POSITIVE);
        assertFalse(p.getBoolean("feedback", false));
    }

    private String shown(String tag) {
        return ((android.widget.TextView) control(tag)).getText().toString();
    }

    @Test public void mainActionGuidesSetupAndAlwaysAllowsPause() {
        p.edit().clear().apply();
        launch();
        assertTrue(shown("run").contains("选择应用"));
        assertTrue(control("run").isEnabled());
        control("run").performClick();
        assertTrue(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        assertFalse(p.getBoolean("enabled",false));
        answer(AlertDialog.BUTTON_NEGATIVE);
    }

    @Test public void connectionAndResultChangeWithoutAutoStartOrSavingScreenText() {
        SkipService.connected = false;
        try {
            launch();
            assertTrue(shown("run").contains("无障碍"));
            SkipService.connected = true;
            screen.pause().resume();
            assertTrue(shown("run").contains("开始观察"));
            assertFalse(p.getBoolean("enabled",false));
            control("run").performClick();
            assertTrue(p.getBoolean("enabled",false));
            assertTrue(shown("run").contains("暂停"));
            control("observe").performClick();
            assertFalse(p.getBoolean("enabled",true));
            assertTrue(shown("run").contains("开始自动"));
            assertTrue(shown("recent").contains("暂无记录"));
            assertFalse(p.contains("recent"));
        } finally { SkipService.connected = false; }
    }

    @Test @Config(qualifiers="w860dp-h440dp-land")
    public void landscapeHasModeSummaryAndLegibleControls() {
        p.edit().putString("feedPackage",DRAMA).apply();
        launch();
        assertTrue(shown("summary").contains("仅观察"));
        assertTrue(shown("feed").contains(DRAMA));
        assertTrue(shown("feedHelp").contains("横屏"));
        for (String id : new String[]{"run","access","feed","choose","observe","feedback","help"})
            assertTrue(id,control(id).getMinimumHeight() >= 48 * screen.get().getResources().getDisplayMetrics().density);
        control("help").performClick();
        String text = shadowOf(ShadowAlertDialog.getLatestAlertDialog()).getMessage().toString();
        assertTrue(text.contains("关闭此条广告"));
        assertTrue(text.contains("倒计时"));
        assertTrue(text.contains("上滑"));
    }

    @Test public void automaticRestoresAreSeparateChoicesAndNeitherStartsWork() {
        launch();
        Switch onBoot=control("onBoot"), onReconnect=control("onReconnect");
        assertFalse(onBoot.isChecked());
        assertFalse(onReconnect.isChecked());
        onBoot.performClick();
        assertFalse(p.getBoolean("onBoot",false));
        answer(AlertDialog.BUTTON_NEGATIVE);
        assertFalse(onBoot.isChecked());
        onBoot.performClick();
        answer(AlertDialog.BUTTON_POSITIVE);
        assertTrue(onBoot.isChecked());
        assertTrue(p.getBoolean("onBoot",false));
        assertFalse(p.getBoolean("enabled",false));
        assertFalse(p.getBoolean("feedback",false));
        assertTrue(p.getBoolean("observe",true));
        onReconnect.performClick();
        answer(AlertDialog.BUTTON_POSITIVE);
        assertTrue(p.getBoolean("onReconnect",false));
        onBoot.performClick();
        assertFalse(p.getBoolean("onBoot",true));
        assertFalse(p.getBoolean("enabled",false));
        screen.recreate();
        assertTrue(this.<Switch>control("onReconnect").isChecked());
        assertFalse(this.<Switch>control("onBoot").isChecked());
    }

    @Test public void restorationRequiresPreviousRunWithKnownBootAndCorrectConsent() {
        for(int flags=0;flags<4;flags++) for(int boot:new int[]{-1,6,7,8}) {
            p.edit().putBoolean("onBoot",(flags&1)!=0).putBoolean("onReconnect",(flags&2)!=0)
                    .putBoolean("enabled",true).putInt("runningBoot",7).apply();
            Startup.onConnect(p,boot);
            boolean allowed=(boot==8 && (flags&1)!=0) || (boot==7 && (flags&2)!=0);
            assertEquals(allowed,p.getBoolean("enabled",false));
            if(allowed)assertEquals(boot,p.getInt("runningBoot",-1));
            p.edit().putBoolean("enabled",false).apply();
            Startup.onConnect(p,boot+1);
            assertFalse(p.getBoolean("enabled",false));
        }
        p.edit().remove("runningBoot").putBoolean("enabled",true).apply();
        Startup.onConnect(p,7);
        assertFalse("older releases have no consent",p.getBoolean("enabled",false));
    }

    @Test public void manualStartStampsBootAndPauseWinsOnNextBoot() {
        android.provider.Settings.Global.putInt(RuntimeEnvironment.getApplication().getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT, 12);
        SkipService.connected=true;
        try{
            p.edit().putBoolean("onBoot",true).apply();
            launch();
            control("run").performClick();
            assertEquals(12,p.getInt("runningBoot",-1));
            Startup.onConnect(p,13);
            assertTrue(p.getBoolean("enabled",false));
            assertTrue(p.getBoolean("observe",true));
            control("run").performClick();
            Startup.onConnect(p,14);
            assertFalse(p.getBoolean("enabled",true));
        } finally { SkipService.connected=false; }
    }

    @Test public void brandGuideAndSystemShortcutsRemainUserControlled() {
        assertTrue(Startup.guide("OPPO","").contains("ColorOS"));
        assertTrue(Startup.guide("realme","").contains("realme"));
        assertTrue(Startup.guide("OnePlus","").contains("一加"));
        assertTrue(Startup.guide("Redmi","").contains("小米"));
        assertTrue(Startup.guide("iQOO","").contains("vivo"));
        assertTrue(Startup.guide("", "HONOR").contains("荣耀"));
        assertTrue(Startup.guide("SAMSUNG","").contains("三星"));
        assertTrue(Startup.guide("","").contains("通用"));
        launch();
        control("deviceHelp").performClick();
        AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(d.getListView().getCount()>=6);
        d.getListView().performItemClick(null,0,0);
        assertTrue(shown("instructions").contains("ColorOS"));
        control("appSettings").performClick();
        android.content.Intent opened=shadowOf(screen.get()).getNextStartedActivity();
        assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,opened.getAction());
        assertEquals("package:"+screen.get().getPackageName(),opened.getDataString());
        control("powerSettings").performClick();
        assertEquals(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                shadowOf(screen.get()).getNextStartedActivity().getAction());
        assertFalse(p.getBoolean("enabled",false));
    }

    @Test public void swipingRecoverySwitchRequiresConsentAndCanRevokeIt() {
        launch();
        Switch reconnect=control("onReconnect");
        reconnect.setChecked(true);
        assertFalse("dragging must wait for confirmation", reconnect.isChecked());
        answer(AlertDialog.BUTTON_POSITIVE);
        assertTrue(p.getBoolean("onReconnect",false));
        reconnect.setChecked(false);
        assertFalse(p.getBoolean("onReconnect",false));
        assertFalse(p.getBoolean("enabled",false));
    }

    @Test public void rotationInvalidatesOpeningSnapshotEvenAtSameButtonPosition() {
        android.view.accessibility.AccessibilityNodeInfo node=android.view.accessibility.AccessibilityNodeInfo.obtain();
        node.setPackageName(DRAMA);
        int window=node.getWindowId();
        android.graphics.Rect portrait=new android.graphics.Rect(0,0,900,1900);
        node.setBoundsInScreen(portrait);
        assertTrue(SkipService.sameScreen(node,DRAMA,window,portrait));
        assertFalse(SkipService.sameScreen(node,OTHER,window,portrait));
        assertFalse(SkipService.sameScreen(node,DRAMA,window+1,portrait));
        node.setBoundsInScreen(new android.graphics.Rect(0,0,1900,900));
        assertFalse(SkipService.sameScreen(node,DRAMA,window,portrait));
        node.recycle();
    }

    @Test public void disconnectedActivityCannotReviveAnExpiredRunByChangingRecovery() {
        android.provider.Settings.Global.putInt(RuntimeEnvironment.getApplication().getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT,18);
        SkipService.connected=true;
        try {
            launch();
            control("run").performClick();
            assertTrue(p.getBoolean("enabled",false));
            screen.pause();
            SkipService.connected=false;
            screen.resume();
            assertFalse("no reconnect consent at time of disconnect",p.getBoolean("enabled",false));
            assertFalse(p.contains("runningBoot"));
            control("onReconnect").performClick();
            answer(AlertDialog.BUTTON_POSITIVE);
            Startup.onConnect(p,18);
            assertFalse(p.getBoolean("enabled",false));
        } finally { SkipService.connected=false; }
    }

    @Test public void returningToOldSettingsMirrorsLatestModeWithoutPausing() {
        SkipService.connected=true;
        try {
            launch();
            screen.pause();
            p.edit().putBoolean("observe",false).putBoolean("enabled",true)
                    .putBoolean("onBoot",true).putBoolean("onReconnect",true).apply();
            screen.resume();
            assertFalse(this.<Switch>control("observe").isChecked());
            assertTrue(this.<Switch>control("onBoot").isChecked());
            assertTrue(this.<Switch>control("onReconnect").isChecked());
            assertTrue(p.getBoolean("enabled",false));
            assertTrue(shown("summary").contains("自动操作"));
        } finally { SkipService.connected=false; }
    }

}
