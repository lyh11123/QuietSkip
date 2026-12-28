package io.github.lyh11123.quietskip;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.Locale;

/** Runs only when Android connects the user-enabled accessibility service. */
final class Startup {
    private Startup() {}

    static int boot(Context context) {
        try {
            return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        } catch (RuntimeException unavailable) { return -1; }
    }

    static boolean mayRestore(SharedPreferences p, int current) {
        int previous = p.getInt("runningBoot",-1);
        if (previous < 0 || current < previous || !p.getBoolean("enabled",false)) return false;
        return p.getBoolean(current == previous ? "onReconnect" : "onBoot", false);
    }

    static void onConnect(SharedPreferences p, int current) {
        if (!p.getBoolean("enabled",false)) return;
        if (mayRestore(p,current)) {
            p.edit().putInt("runningBoot",current).apply();
        } else {
            p.edit().putBoolean("enabled",false).remove("runningBoot").apply();
        }
    }

    static final String[] SYSTEMS = {
        "OPPO / 一加 / realme · ColorOS", "小米 / Redmi / POCO · 澎湃 OS",
        "vivo / iQOO · OriginOS", "华为 / 荣耀 · Android 兼容系统",
        "三星 · One UI", "其他 Android · 通用"
    };
    private static final String[] HELP = {
        "在设置里搜索「应用耗电管理」，选轻跳并允许后台活动。ColorOS 14、15 可从「电池 → 更多设置或省电设置」查找。另有「自启动管理」时也检查轻跳。",
        "在设置中搜索「后台自启动」或「自启动管理」，允许轻跳。仍易中断时，在轻跳应用信息中查看「省电策略」，按需选择无限制。",
        "在「应用与权限 → 权限管理」查找自启动。若仍中断，在「电池 → 后台耗电管理」中只为轻跳放宽限制。",
        "在设置中搜索「应用启动管理」，找到轻跳。可切换为手动管理，再允许自启动和后台活动。仅支持能安装 Android APK 的系统。",
        "在「电池 → 后台使用限制」检查轻跳是否在休眠或深度休眠列表。需要时将它移出，或添加到从不自动休眠的应用。",
        "长按轻跳图标，点应用信息。在电池或后台用量里允许后台活动。若系统提供自启动管理，按需允许轻跳。"
    };
    static int index(String brand, String maker) {
        String s = (brand+" "+maker).toLowerCase(Locale.ROOT);
        if (s.contains("oppo") || s.contains("oneplus") || s.contains("realme")) return 0;
        if (s.contains("xiaomi") || s.contains("redmi") || s.contains("poco")) return 1;
        if (s.contains("vivo") || s.contains("iqoo")) return 2;
        if (s.contains("huawei") || s.contains("honor")) return 3;
        if (s.contains("samsung")) return 4;
        return 5;
    }
    static String guide(String brand,String maker) {
        return instructions(index(brand,maker));
    }
    static String instructions(int i) {
        return SYSTEMS[i]+"\n"+HELP[i]+"\n\n若最近任务卡片提供「锁定」，可手动锁定轻跳，减少一键清理的影响。菜单因系统版本而异。";
    }
    static String battery(Context context) {
        try {
            PowerManager power = context.getSystemService(PowerManager.class);
            return power.isIgnoringBatteryOptimizations(context.getPackageName())
                    ? "系统电池优化已豁免" : "系统电池优化未豁免";
        } catch (RuntimeException e) { return "无法读取电池优化状态"; }
    }
}
