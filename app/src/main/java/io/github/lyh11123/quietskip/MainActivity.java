package io.github.lyh11123.quietskip;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Launcher choices are loaded only when the user opens the picker. */
@SuppressWarnings("deprecation")
public final class MainActivity extends Activity {
    private static final int INK = 0xff182d2a, TEAL = 0xff066355, GRAY = 0xff465b59;
    private SharedPreferences prefs;
    private Button run, choose, access;
    private TextView state, counts;
    private Switch mode;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable panel(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(16));
        return d;
    }
    private TextView text(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(5), 0, dp(5));
        t.setLineSpacing(dp(2), 1);
        parent.addView(t);
        return t;
    }
    private Button action(LinearLayout parent, String title, View.OnClickListener callback) {
        Button b = new Button(this);
        b.setText(title);
        b.setMinHeight(dp(52));
        b.setTextSize(16);
        b.setTextColor(TEAL);
        b.setBackground(panel(0xffffffff));
        b.setOnClickListener(callback);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(10);
        parent.addView(b, params);
        return b;
    }
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("policy", MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xfff1f6f5);
        scroll.setFitsSystemWindows(true);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(36));
        scroll.addView(box);
        text(box, "轻跳  QuietSkip", 28, INK, true);
        text(box, "只识别启动页角落的「跳过广告」和「Skip ad」。", 15, GRAY, false);
        state = text(box, "", 18, TEAL, true);
        counts = text(box, "", 14, GRAY, false);
        run = action(box, "", v -> toggle());
        run.setTag("run");
        choose = action(box, "", v -> picker());
        access = action(box, "", v -> explain());
        mode = new Switch(this);
        mode.setTag("observe");
        mode.setText("仅观察");
        mode.setTextSize(17);
        mode.setTextColor(INK);
        mode.setGravity(Gravity.CENTER_VERTICAL);
        mode.setMinHeight(dp(64));
        mode.setChecked(prefs.getBoolean("observe", true));
        mode.setOnCheckedChangeListener((v, observe) -> {
            prefs.edit().putBoolean("observe", observe).putBoolean("enabled", false).apply();
            update();
        });
        box.addView(mode, new LinearLayout.LayoutParams(-1, -2));
        text(box, "建议先开启仅观察，在目标应用试一次，再回来查看识别次数。关闭仅观察后，需手动开始自动跳过。", 15, GRAY, false);
        text(box, "作用范围", 16, INK, true);
        text(box, "只在选中应用的启动页检查最多 3.5 秒。控件不明确时放弃。某些应用不会暴露按钮，可能无法识别。请勿选择支付、银行等敏感应用。", 14, GRAY, false);
        text(box, "不联网，不保存屏幕内容。计数仅在本次进程中有效，发送点击不代表广告已关闭。", 14, GRAY, false);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        update();
    }
    private Set<String> selected() {
        Set<String> current = new HashSet<>();
        for (String pkg : prefs.getStringSet("packages", Collections.<String>emptySet())) {
            if (SkipService.bound(prefs, pkg, SkipService.installedAt(getPackageManager(), pkg)))
                current.add(pkg);
        }
        return current;
    }
    private void update() {
        boolean active = prefs.getBoolean("enabled", false);
        boolean observe = prefs.getBoolean("observe", true);
        int n = selected().size();
        boolean ready = SkipService.connected && n != 0;
        String status = n == 0 ? "请先选择应用" : !SkipService.connected ? "等待无障碍服务"
                : !active ? "已暂停" : observe ? "观察中 · 不点击" : "自动跳过已开启";
        state.setText(status);
        counts.setText("本次运行    观察命中 " + SkipService.observed + "    已发送 " + SkipService.sent);
        choose.setText("选择应用    ·    已选 " + n + " 个");
        access.setText("无障碍设置    ·    " + (SkipService.connected ? "已连接" : "未连接"));
        run.setText(active ? "暂停轻跳" : observe ? "开始观察" : "开始自动跳过");
        run.setEnabled(active || ready);
        run.setTextColor(0xffffffff);
        run.setBackground(panel(active ? 0xff994527 : ready ? TEAL : 0xff667c78));
    }
    private void toggle() {
        boolean active = prefs.getBoolean("enabled", false);
        if (!active && (!SkipService.connected || selected().isEmpty())) { update(); return; }
        prefs.edit().putBoolean("enabled", !active).apply();
        update();
    }
    private void explain() {
        new AlertDialog.Builder(this).setTitle("开启前请确认")
                .setMessage("工作时会接收窗口切换信息。仅在你选择的应用启动时，短暂检查界面控件并查找明确的跳过广告按钮。自动模式会代你点击一次。\n\n在系统设置中找到「轻跳 QuietSkip」，打开服务后返回此处开始。可以随时关闭。")
                .setNegativeButton("取消", null)
                .setPositiveButton("前往无障碍设置", (d, which) -> {
                    try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                    catch (RuntimeException unavailable) {
                        Toast.makeText(this, "请在系统设置中搜索无障碍", Toast.LENGTH_LONG).show();
                    }
                }).show();
    }
    private void picker() {
        Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        ArrayList<String> names = new ArrayList<>(), ids = new ArrayList<>();
        java.util.Map<String, Long> installation = new java.util.HashMap<>();
        HashSet<String> draft = new HashSet<>(selected());
        for (ResolveInfo r : getPackageManager().queryIntentActivities(launch, 0)) {
            if (!SkipService.selectable(r.activityInfo, getPackageName())) continue;
            String pkg = r.activityInfo.packageName;
            if (ids.contains(pkg)) continue;
            long installed = SkipService.installedAt(getPackageManager(), pkg);
            if (installed <= 0) continue;
            installation.put(pkg, installed);
            ids.add(pkg);
            String label = r.loadLabel(getPackageManager()).toString().replaceAll("[\\p{Cntrl}\\p{Cf}]", " ");
            names.add(label.substring(0, Math.min(40, label.length())) + "\n" + pkg);
        }
        draft.retainAll(ids);
        boolean[] checked = new boolean[ids.size()];
        for (int i=0; i<ids.size(); ++i) checked[i] = draft.contains(ids.get(i));
        AlertDialog.Builder p = new AlertDialog.Builder(this).setTitle("选择应用");
        if (ids.isEmpty()) p.setMessage("未找到可选的非系统应用。");
        else p.setMultiChoiceItems(names.toArray(new String[0]), checked, (d, i, yes) -> {
            if (yes) draft.add(ids.get(i)); else draft.remove(ids.get(i));
        });
        p.setNegativeButton("取消", null).setPositiveButton("保存并暂停", (d, which) -> {
            SharedPreferences.Editor edit = prefs.edit();
            for (String old : prefs.getStringSet("packages", Collections.<String>emptySet()))
                edit.remove("installed." + old);
            for (String pkg : draft) edit.putLong("installed." + pkg, installation.get(pkg));
            edit.putStringSet("packages", draft).putBoolean("enabled", false).apply();
            update();
        }).show();
    }
}
