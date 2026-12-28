package io.github.lyh11123.quietskip;

public final class PolicyTest {
    private static int count;
    private static void check(boolean value, String label) {
        if (!value) throw new AssertionError(label);
        ++count;
    }

    public static void main(String[] args) {
        check(Policy.label("跳过广告", null), "explicit Chinese skip");
        check(Policy.label(null, "Skip ad"), "explicit English content description");
        check(Policy.label("SKIP AD", "Skip Ad"), "same meaning");
        for (String label : new String[] {null, "", "跳过", "跳过介绍", "广告", "跳过广告并购买",
                "继续跳过广告", "Skip", "Skip ads", "Skip ad 3", "Skip ad\nOK", "跳过广告\u200B"}) {
            check(!Policy.label(label, null), "ordinary label rejected");
        }
        check(!Policy.label("确认支付", "跳过广告"), "conflicting visible label");
        check(!Policy.label("跳过广告", "删除"), "conflicting description");
        check(Policy.corner(540,960,420,32,520,80), "small top-right");
        check(Policy.corner(540,960,15,32,150,90), "small top-left");
        for (int[] wh : new int[][]{{540,960},{960,540},{2760,1256},{1256,2760}}) {
            int w = wh[0], h = wh[1], x = w/12, y = h/16, bw = w/5, bh = h/10;
            check(Policy.corner(w,h,x,h-y-bh,x+bw,h-y), "bottom-left after rotation");
            check(Policy.corner(w,h,w-x-bw,h-y-bh,w-x,h-y), "bottom-right after rotation");
            check(!Policy.corner(w,h,w/2-bw/2,h-y-bh,w/2+bw/2,h-y), "bottom-center banner");
            check(!Policy.corner(w,h,w-x-bw,h*7/10,w-x,h*8/10), "not a corner");
        }
        for (int[] b : new int[][]{{0,0,540,960},{0,0,540,48},{10,20,10,21},
                {400,25,539,480},{220,15,320,63},{420,600,520,648},
                {-1,0,50,30},{420,0,600,48},{420,-1,520,6},{30,10,29,49}}) {
            check(!Policy.corner(540,960,b[0],b[1],b[2],b[3]), "unsafe bounds");
        }
        Policy p = new Policy();
        p.window("app", 5, true, null, 100, 100);
        check(!p.scan("app", 5, 101, 101), "never arm on service start");
        p.window("home", 2, false, null, 120, 120);
        p.window("app", 5, false, null, 130, 130);
        check(!p.scan("app", 5, 131, 131), "non-launcher or unselected");
        p.window("app", 6, true, null, 151, 151);
        check(!p.scan("app", 6, 155, 155), "internal transition");
        launch(p);
        check(p.scan("app", 5, 200, 200), "valid launch");
        check(p.scan("app", 5, 500, 540), "delayed content");
        check(p.claim("app", 5, 541), "single claim");
        check(!p.claim("app", 5, 542), "never twice");
        p.window("app", 5, true, null, 550, 550);
        check(!p.scan("app", 5, 555, 555), "duplicate cannot rearm");
        p.window("overlay", 7, false, null, 560, 560);
        p.window("app", 5, true, null, 570, 570);
        check(!p.scan("app", 5, 580, 580), "returning from overlay must not repeat");
        p.window("overlay", 7, false, null, 590, 590);
        p.window("app", 6, true, null, 600, 600);
        check(p.scan("app", 6, 610, 610) && p.claim("app", 6, 620), "fresh window may act");
        p = new Policy();
        launch(p);
        check(!p.scan("app", 5, 3700, 3700), "expired scan");
        launch(p);
        check(!p.claim("app", 5, 3700), "elapsed during search");
        launch(p);
        check(!p.scan("app", 5, 199, 201), "queued old content");
        launch(p);
        check(!p.scan("app", 5, 240, 1550), "stale content");
        launch(p);
        check(!p.scan("app", 7, 250, 250), "different window");
        check(!p.claim("app", 5, 251), "return after mismatch");
        launch(p);
        check(!p.scan("other", 5, 260, 260), "different package");
        launch(p);
        p.window("other", 7, false, null, 290, 290);
        check(!p.claim("app", 5, 320), "change before action");
        launch(p);
        p.reset();
        check(!p.claim("app", 5, 320), "paused");
        launch(p);
        for (int i = 0; i < 6; i++) check(p.scan("app", 5, 200+i, 200+i), "scan budget");
        check(!p.scan("app", 5, 900, 900), "budget exhausted");
        p.reset();
        p.window("home", 1, false, null, 100, 100);
        p.window("app", 5, true, null, 200, 1700);
        check(!p.scan("app", 5, 1710, 1710), "stale launch");
        Policy cold = new Policy();
        cold.window("home", 17, false, null, 100, 100);
        // Android 9 sends a placeholder FrameLayout before the launcher activity.
        cold.window("app", 28, false, "android.widget.FrameLayout", 200, 201);
        check(!cold.active(), "the starting window cannot itself request inspection");
        cold.window("app", 29, true, null, 615, 616);
        check(cold.scan("app", 29, 620, 620), "cold launch following Android starting window");
        check(cold.deadline() == 3700 && !cold.scan("app", 29, 3700, 3700), "placeholder cannot extend the deadline");
        for (int index = 0; index < 4; ++index) {
            cold.reset();
            cold.window("home", 17, false, null, 100, 100);
            cold.window("app", 28, false, index == 0 ? "android.app.Dialog" : "android.widget.FrameLayout", 200, 201);
            if (index == 1) cold.window("app", 31, false, null, 250, 250);
            long now = index == 2 ? 1800 : 700;
            cold.window("app", index == 3 ? 28 : 29, true, null, now, now);
            check(!cold.active(), "invalid placeholder transition " + index);
        }
        System.out.println("PASS " + count + " policy checks");
    }

    private static void launch(Policy p) {
        p.reset();
        p.window("home", 1, false, null, 100, 100);
        p.window("app", 5, true, null, 200, 200);
    }
}
