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
    private TextView state, counts, recent, summary, modeHelp, feedbackHelp;
    private Switch mode, feedback, bootOption, reconnectOption;
    private TextView instructions, battery, resumeHelp;
    private Button deviceHelp;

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
    private LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private LinearLayout card(LinearLayout parent, int color) {
        LinearLayout block = column();
        block.setBackground(panel(color));
        block.setPadding(dp(16),dp(10),dp(16),dp(13));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1,-2);
        params.bottomMargin = dp(12);
        parent.addView(block,params);
        return block;
    }

    private void paint(Button b, int color, int foreground) {
        b.setTextColor(foreground);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x3028a998),panel(color),null));
    }

    private Button action(LinearLayout parent, String tag, String title, View.OnClickListener callback) {
        Button b = new Button(this);
        b.setTag(tag);
        b.setText(title);
        b.setAllCaps(false);
        b.setMinimumHeight(dp(50));
        b.setMinHeight(dp(50));
        b.setPadding(dp(11),dp(9),dp(11),dp(9));
        b.setTextSize(16);
        b.setStateListAnimator(null);
        paint(b,0xffe6f2ef,TEAL);
        b.setOnClickListener(callback);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1,-2);
        params.topMargin = dp(6);
        parent.addView(b,params);
        return b;
    }

    private Switch toggleRow(LinearLayout parent, String tag, String title) {
        Switch s = new Switch(this);
        s.setTag(tag);
        s.setText(title);
        s.setTextSize(16);
        s.setTextColor(INK);
        s.setTypeface(Typeface.DEFAULT_BOLD);
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setMinHeight(dp(50));
        s.setMinimumHeight(dp(50));
        s.setSwitchPadding(dp(12));
        s.setSaveEnabled(false);
        parent.addView(s,new LinearLayout.LayoutParams(-1,-2));
        return s;
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("policy",MODE_PRIVATE);
        android.content.res.Configuration config = getResources().getConfiguration();
        boolean wide = config.screenWidthDp >= 700 && config.fontScale <= 1.4f;
        LinearLayout shell = column();
        shell.setBackgroundColor(0xfff1f6f5);
        shell.setFitsSystemWindows(true);
        getWindow().setStatusBarColor(0xfff1f6f5);
        getWindow().setNavigationBarColor(0xffffffff);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll = new ScrollView(this);
        scroll.setId(1221);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout content = column();
        int margin = Math.max(dp(16),(getResources().getDisplayMetrics().widthPixels - dp(wide ? 980 : 540))/2);
        content.setPadding(margin,dp(12),margin,dp(6));
        scroll.addView(content);
        text(content,"轻跳   QuietSkip",24,INK,true);
        LinearLayout row = column();
        content.addView(row,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout left = column(), right = left;
        if (wide) {
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(left,new LinearLayout.LayoutParams(0,-2,1));
            right = column();
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0,-2,1);
            rp.leftMargin = dp(14);
            row.addView(right,rp);
        } else row.addView(left,new LinearLayout.LayoutParams(-1,-2));

        LinearLayout report = card(left,0xff103e37);
        state = text(report,"",20,0xffffffff,true);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        counts = text(report,"",14,0xffc5e9db,false);
        recent = text(report,"",14,0xfff1ffff,false);
        recent.setTag("recent");
        LinearLayout setup = card(left,0xffffffff);
        text(setup,"开屏跳过",18,INK,true);
        text(setup,"只检查你选中的应用。请避开支付、银行和聊天应用。",14,GRAY,false);
        choose = action(setup,"choose","",v -> picker());
        access = action(setup,"access","",v -> explain());
        mode = toggleRow(setup,"observe","仅观察");
        mode.setChecked(prefs.getBoolean("observe",true));
        mode.setOnCheckedChangeListener((v,observe) -> {
            if (observe == prefs.getBoolean("observe",true)) return;
            prefs.edit().putBoolean("observe",observe).putBoolean("enabled",false).apply();
            update();
        });
        modeHelp = text(setup,"",14,GRAY,false);

        LinearLayout drama = card(right,0xffffffff);
        text(drama,"刷剧广告",18,INK,true);
        text(drama,"横屏、竖屏分别查找当前的关闭控件。切换方向后重新识别，倒计时期间不上滑。",14,GRAY,false).setTag("feedHelp");
        feed = action(drama,"feed","",v -> feedPicker());
        feedback = toggleRow(drama,"feedback","自动反馈「广告密集」");
        feedbackHelp = text(drama,"",14,GRAY,false);
        action(drama,"help","遇到广告会怎么处理？",v -> rules());
        LinearLayout background = card(wide ? left : right,0xffffffff);
        text(background,"启动与后台",18,INK,true);
        bootOption=resumeOption(background,"onBoot","开机后恢复运行");
        reconnectOption=resumeOption(background,"onReconnect","服务重连后恢复运行");
        resumeHelp=text(background,"",14,GRAY,false);
        resumeHelp.setTag("resumeHelp");
        LinearLayout device = card(right,0xffffffff);
        text(device,"手机管家设置",18,INK,true);
        deviceHelp=action(device,"deviceHelp","",v -> systemPicker());
        instructions=text(device,"",14,GRAY,false);
        instructions.setTag("instructions");
        action(device,"appSettings","轻跳应用信息",v -> openSettings(
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.fromParts("package",getPackageName(),null))));
        action(device,"powerSettings","查看系统电池优化",v -> openSettings(
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        battery=text(device,"",13,GRAY,false);
        text(right,"仅在本机处理，不联网、不截图。计数随进程重置，已发送只表示系统接受了请求。",13,GRAY,false);

        LinearLayout controls = column();
        controls.setBackgroundColor(0xffffffff);
        controls.setPadding(margin,dp(4),margin,dp(12));
        summary = text(controls,"",14,INK,true);
        summary.setGravity(Gravity.CENTER);
        summary.setTag("summary");
        run = action(controls,"run","",v -> toggle());
        shell.addView(controls,new LinearLayout.LayoutParams(-1,-2));
        setContentView(shell);
    }

    private Switch resumeOption(LinearLayout parent, String key, String label) {
        Switch toggle=toggleRow(parent,key,label);
        toggle.setChecked(prefs.getBoolean(key,false));
        toggle.setOnCheckedChangeListener((button,request) -> {
            if (request == prefs.getBoolean(key,false)) return;
            if (!request) {
                prefs.edit().putBoolean(key,false).apply();
                update();
                return;
            }
            toggle.setChecked(false);
            String event=key.equals("onBoot") ? "重启手机并解锁后" : "同一次开机内，服务断开再连接时";
            new AlertDialog.Builder(this).setTitle(label+"？")
                    .setMessage(event+"，若之前正在运行，系统重新连接无障碍服务后会沿用原模式，包括你单独授权的广告反馈。手动暂停后不会恢复。\n\n此开关不代替系统自启动权限，无法保证后台常驻。")
                    .setNegativeButton("取消",null)
                    .setPositiveButton("允许恢复",(dialog,which) -> {
                        discardExpiredRun();
                        prefs.edit().putBoolean(key,true).apply();
                        toggle.setChecked(true);
                        update();
                    }).show();
        });
        return toggle;
    }

    private void systemPicker() {
        String[] items=java.util.Arrays.copyOf(Startup.SYSTEMS,Startup.SYSTEMS.length+1);
        items[items.length-1]="恢复自动识别";
        new AlertDialog.Builder(this).setTitle("选择手机系统").setItems(items,(d,i)->{
            if(i==Startup.SYSTEMS.length)prefs.edit().remove("deviceHelp").apply();
            else prefs.edit().putInt("deviceHelp",i).apply();
            update();
        }).setNegativeButton("取消",null).show();
    }
    private void openSettings(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException unavailable) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch (RuntimeException missing) {
                Toast.makeText(this,"请在手机设置中搜索自启动或应用耗电管理",Toast.LENGTH_LONG).show();
            }
        }
    }

    private void rules() {
        new AlertDialog.Builder(this).setTitle("刷剧识别说明")
                .setMessage("倒计时还在\n等待文字变成明确的上滑提示。没有读到控件时不猜位置。\n\n广告正在播放\n优先按「跳过广告」。显示广告标记和上滑提示时，只在全屏且路径安全时上滑一次。\n\n已经打开广告菜单\n旋转屏幕后重新核对按钮。确认是「我不想看」面板后，优先选「关闭此条广告」。不会按普通的 ×、举报或购买。\n\n自动反馈\n需单独确认。只有轻跳刚打开的广告菜单中没有直接关闭选项时，才可能选择「广告密集」。\n\n画面没有反应\n先打开仅观察，看最近结果。部分版本不提供文字控件，或手势路径有按钮，需要手动处理。")
                .setPositiveButton("知道了",null).show();
    }

    private final Runnable refresh = this::update;

    @Override protected void onResume() {
        super.onResume();
        SkipService.connectionChanged = refresh;
        update();
    }
    @Override protected void onPause() {
        if (SkipService.connectionChanged == refresh) SkipService.connectionChanged = null;
        super.onPause();
    }
    private Set<String> selected() {
        Set<String> current = new HashSet<>();
        for (String pkg : prefs.getStringSet("packages", Collections.<String>emptySet())) {
            if (SkipService.bound(prefs, pkg, SkipService.installedAt(getPackageManager(), pkg)))
                current.add(pkg);
        }
        return current;
    }
    private void discardExpiredRun() {
        // Do not let a change to a recovery option revive an expired run.
        if (!SkipService.connected && prefs.getBoolean("enabled",false)
                && !Startup.mayRestore(prefs,Startup.boot(this)))
            prefs.edit().putBoolean("enabled",false).remove("runningBoot").apply();
    }

    private void update() {
        discardExpiredRun();
        mode.setChecked(prefs.getBoolean("observe",true));
        bootOption.setChecked(prefs.getBoolean("onBoot",false));
        reconnectOption.setChecked(prefs.getBoolean("onReconnect",false));
        int choice=prefs.getInt("deviceHelp",-1);
        boolean auto=choice<0 || choice>=Startup.SYSTEMS.length;
        if (auto) choice=Startup.index(android.os.Build.BRAND,android.os.Build.MANUFACTURER);
        deviceHelp.setText((auto?"自动识别":"已选择")+" · "+Startup.SYSTEMS[choice]+"　切换");
        instructions.setText(auto ? Startup.guide(android.os.Build.BRAND,android.os.Build.MANUFACTURER) : Startup.instructions(choice));
        battery.setText(Startup.battery(this)+"。它与厂商自启动分开管理，放宽限制可能增加耗电。");
        resumeHelp.setText(Startup.boot(this)<0 ? "系统未提供开机计数，下次请手动开始。"
                : "仅恢复之前运行中的模式。手动暂停始终有效。系统需保持无障碍授权并重新连接服务。");
        Set<String> allowed = selected();
        String pkg = prefs.getString("feedPackage", "");
        if ((!pkg.isEmpty() && !allowed.contains(pkg)) || (pkg.isEmpty() && prefs.getBoolean("feedback", false))) {
            prefs.edit().remove("feedPackage").remove("feedback").putBoolean("enabled", false).apply();
            pkg = "";
        }
        feed.setEnabled(!allowed.isEmpty());
        paint(feed,allowed.isEmpty() ? 0xffeef0f1 : 0xffe6f2ef,allowed.isEmpty() ? GRAY : TEAL);
        feed.setText(allowed.isEmpty() ? "请先选择应用" : pkg.isEmpty() ? "选择刷剧应用" : appTitle(pkg));
        feedback.setEnabled(!pkg.isEmpty());
        feedback.setTextColor(pkg.isEmpty() ? GRAY : INK);
        feedback.setOnCheckedChangeListener(null);
        boolean submit = prefs.getBoolean("feedback",false);
        feedback.setChecked(submit);
        feedback.setOnCheckedChangeListener((v,checked) -> changeFeedback());
        boolean active = prefs.getBoolean("enabled",false);
        boolean observe = prefs.getBoolean("observe",true);
        int n = allowed.size();
        boolean connected = SkipService.connected;
        state.setText(n == 0 ? "先选一个应用" : !connected ? "等待无障碍服务"
                : !active ? "已暂停" : observe ? "观察中" : "自动跳过中");
        counts.setText("观察命中  " + SkipService.observed + "       已发送  " + SkipService.sent);
        recent.setText("最近结果   " + SkipService.result);
        choose.setText("选择应用   ·   已选 " + n + " 个");
        access.setText("无障碍设置   ·   " + (connected ? "已连接" : "未连接"));
        modeHelp.setText(observe ? "只记录识别结果，不会点击、上滑或反馈。" : "开始后可自动操作。切换模式会暂停任务。");
        feedbackHelp.setText(pkg.isEmpty() ? "选择刷剧应用后可单独授权。默认不提交反馈。"
                : submit ? "已授权。自动模式可能向此应用提交反馈，影响推荐。" : "默认关闭。直接跳过、上滑和关闭此条广告均无需反馈。");
        String context = pkg.isEmpty() ? "只检查开屏" : "开屏和刷剧";
        summary.setText(observe ? "仅观察   ·   " + context
                : "自动操作   ·   " + context + (submit ? "   ·   会反馈" : "   ·   不反馈"));
        run.setText(active ? "暂停轻跳" : n == 0 ? "选择应用" : !connected ? "设置无障碍服务"
                : observe ? "开始观察" : "开始自动跳过");
        paint(run,active ? 0xff973b23 : TEAL,0xffffffff);
    }
    private void toggle() {
        boolean active = prefs.getBoolean("enabled",false);
        if (!active && selected().isEmpty()) { picker(); return; }
        if (!active && !SkipService.connected) { explain(); return; }
        SharedPreferences.Editor edit=prefs.edit().putBoolean("enabled",!active);
        if(active)edit.remove("runningBoot");
        else edit.putInt("runningBoot",Startup.boot(this));
        edit.apply();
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
        feedback.setOnCheckedChangeListener(null);
        feedback.setChecked(false);
        feedback.setOnCheckedChangeListener((v,checked) -> changeFeedback());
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
                .setMessage("工作时会接收窗口切换信息并短暂检查已选应用的开屏控件。刷剧应用在前台时，还会随界面变化检查广告并核对窗口遮挡。自动模式优先点明确的跳过按钮，菜单里可选「关闭此条广告」，也可按提示上滑，最后才可能提交你另行允许的广告反馈。仅观察时不执行操作。\n\n在系统设置中找到「轻跳 QuietSkip」，打开服务后返回此处开始。可以随时关闭。")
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
