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
    private Button run, choose, access, feed;
    private TextView state, counts;
    private Switch mode, feedback;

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
        text(box, "默认只检查已选应用的开屏广告。刷剧时可另选一个应用。", 15, GRAY, false);
        state = text(box, "", 18, TEAL, true);
        counts = text(box, "", 14, GRAY, false);
        run = action(box, "", v -> toggle());
        run.setTag("run");
        choose = action(box, "", v -> picker());
        choose.setTag("choose");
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
        text(box, "刷剧广告 · 可选", 17, INK, true);
        text(box, "只选短剧应用。它在前台时，轻跳会随界面变化检查广告。优先点明确的跳过按钮，其次按提示上滑。", 14, GRAY, false);
        feed = action(box, "", v -> feedPicker());
        feed.setTag("feed");
        feed.setAllCaps(false);
        feedback = new Switch(this);
        feedback.setTag("feedback");
        feedback.setText("自动反馈广告密集");
        feedback.setTextSize(17);
        feedback.setTextColor(INK);
        feedback.setMinHeight(dp(56));
        box.addView(feedback, new LinearLayout.LayoutParams(-1, -2));
        text(box, "开启后，无法直接跳过或上滑时，自动模式可代你向该应用提交广告反馈。仅观察时不执行操作。修改设置后需重新开始。", 14, GRAY, false);
        text(box, "使用提醒", 16, INK, true);
        text(box, "开屏检查最多 3.5 秒。无法识别控件时放弃。请勿选择支付、银行等敏感应用。", 14, GRAY, false);
        text(box, "轻跳不联网，不保存屏幕内容。计数仅在本次进程中有效，已发送不代表操作成功。", 14, GRAY, false);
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
        Set<String> allowed = selected();
        String pkg = prefs.getString("feedPackage", "");
        if ((!pkg.isEmpty() && !allowed.contains(pkg)) || (pkg.isEmpty() && prefs.getBoolean("feedback", false))) {
            prefs.edit().remove("feedPackage").remove("feedback").putBoolean("enabled", false).apply();
            pkg = "";
        }
        feed.setEnabled(!allowed.isEmpty());
        feed.setText(allowed.isEmpty() ? "请先在上方选择应用" : pkg.isEmpty() ? "刷剧广告    ·    已关闭" : "刷剧广告    ·    " + appTitle(pkg));
        feedback.setEnabled(!pkg.isEmpty());
        feedback.setOnCheckedChangeListener(null);
        feedback.setChecked(prefs.getBoolean("feedback", false));
        feedback.setOnCheckedChangeListener((v, checked) -> changeFeedback());
        boolean active = prefs.getBoolean("enabled", false);
        boolean observe = prefs.getBoolean("observe", true);
        int n = allowed.size();
        boolean ready = SkipService.connected && n != 0;
        String status = n == 0 ? "请先选择应用" : !SkipService.connected ? "等待无障碍服务"
                : !active ? "已暂停" : observe ? "观察中 · 不执行操作" : "自动跳过已开启";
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
    private String appTitle(String pkg) {
        try {
            String label = getPackageManager().getApplicationInfo(pkg, 0)
                    .loadLabel(getPackageManager()).toString().replaceAll("[\\p{Cntrl}\\p{Cf}]", " ");
            if (!label.equals(pkg)) return label.substring(0, Math.min(32, label.length())) + "\n" + pkg;
        } catch (android.content.pm.PackageManager.NameNotFoundException | SecurityException ignored) {}
        return pkg;
    }

    private void feedPicker() {
        ArrayList<String> ids = new ArrayList<>(selected());
        Collections.sort(ids);
        if (ids.remove("com.phoenix.read")) ids.add(0, "com.phoenix.read");
        ids.add(0, "");
        String[] labels = new String[ids.size()];
        labels[0] = "关闭刷剧广告处理";
        for (int i = 1; i < ids.size(); i++) labels[i] = appTitle(ids.get(i));
        int current = Math.max(0, ids.indexOf(prefs.getString("feedPackage", "")));
        new AlertDialog.Builder(this).setTitle("仅选一个短剧应用")
                .setSingleChoiceItems(labels, current, null)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存并暂停", (d, which) -> {
                    int row = ((AlertDialog) d).getListView().getCheckedItemPosition();
                    if (row < 0) return;
                    String pkg = ids.get(row);
                    prefs.edit().putString("feedPackage", selected().contains(pkg) ? pkg : "")
                            .putBoolean("feedback", false).putBoolean("enabled", false).apply();
                    update();
                }).show();
    }

    private void changeFeedback() {
        String pkg = prefs.getString("feedPackage", "");
        if (!feedback.isChecked()) {
            prefs.edit().putBoolean("feedback", false).putBoolean("enabled", false).apply();
            update();
            return;
        }
        feedback.setChecked(false);
        if (!selected().contains(pkg)) { update(); return; }
        new AlertDialog.Builder(this).setTitle("允许提交广告反馈？")
                .setMessage(appTitle(pkg) + "\n\n开启后，自动模式可代你在广告菜单选择「广告密集」，向该应用提交反馈。这可能影响账号的广告推荐。仅观察时不会提交。")
                .setNegativeButton("取消", null)
                .setPositiveButton("允许并暂停", (d, which) -> {
                    boolean valid = pkg.equals(prefs.getString("feedPackage", "")) && selected().contains(pkg);
                    prefs.edit().putBoolean("feedback", valid).putBoolean("enabled", false).apply();
                    update();
                }).show();
    }

    private void explain() {
        new AlertDialog.Builder(this).setTitle("开启前请确认")
                .setMessage("工作时会接收窗口切换信息并短暂检查已选应用的开屏控件。刷剧应用在前台时，还会随界面变化检查广告。自动模式优先点明确的跳过按钮，其次按提示上滑，最后才可能提交你另行允许的广告反馈。仅观察时不执行操作。\n\n在系统设置中找到「轻跳 QuietSkip」，打开服务后返回此处开始。可以随时关闭。")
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
            String feedId = prefs.getString("feedPackage", "");
            if (!draft.contains(feedId) || !selected().contains(feedId)) edit.remove("feedPackage");
            edit.putStringSet("packages", draft).putBoolean("feedback", false).putBoolean("enabled", false).apply();
            update();
        }).show();
    }
}
