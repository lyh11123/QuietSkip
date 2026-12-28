package io.github.lyh11123.skipfixture;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Offline target. Counts real button callbacks and delivered upward gestures separately. */
public class ProbeActivity extends Activity {
    private int clicks, swipes, menus, offers, reports, closed, reasons, others, early;
    private boolean locked;
    private TextView audit;
    private float downX, downY;
    private TextView counter, swipeCounter;
    private FrameLayout root, page;

    @Override public void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        root = new FrameLayout(this);
        counter = new TextView(this);
        counter.setTextSize(22);
        counter.setText("Clicks 0");
        root.addView(counter, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        setContentView(root);
        String mode = getIntent().getStringExtra("mode");
        if (isFeed(mode)) {
            page = new FrameLayout(this);
            root.addView(page, new FrameLayout.LayoutParams(-1, -1));
            counter.bringToFront();
            swipeCounter = new TextView(this);
            swipeCounter.setTextSize(18);
            swipeCounter.setText("Swipes 0");
            root.addView(swipeCounter, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            root.setOnTouchListener((view, event) -> trackSwipe(event));
            label("普通内容", Gravity.CENTER, 0);
            root.postDelayed(() -> showAd(mode), 4500);
        } else if ("late".equals(mode)) {
            root.postDelayed(() -> button("跳过广告", Gravity.TOP | Gravity.RIGHT, false), 5000);
        } else if ("ambiguous".equals(mode)) {
            button("Skip ad", Gravity.TOP | Gravity.RIGHT, false);
            button("跳过广告", Gravity.TOP | Gravity.LEFT, false);
        } else {
            String text = "generic".equals(mode) ? "跳过" : "english".equals(mode) ? "Skip ad" : "跳过广告";
            int align = "middle".equals(mode) ? Gravity.CENTER
                    : "bottom".equals(mode) ? Gravity.BOTTOM | Gravity.LEFT : Gravity.TOP | Gravity.RIGHT;
            button(text, align, "large".equals(mode));
        }
    }

    private static boolean isFeed(String mode) {
        return (mode != null && mode.startsWith("test")) || "feed".equals(mode) || "feedMiddle".equals(mode) || "swipe".equals(mode)
                || "noAd".equals(mode) || "waiting".equals(mode) || "menu".equals(mode)
                || "wrongMenu".equals(mode) || "repeated".equals(mode)
                || "nearMore".equals(mode) || "farMore".equals(mode);
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private void label(String text, int align, int bottomMargin) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(16);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2, align);
        p.bottomMargin = dp(bottomMargin);
        page.addView(label, p);
    }

    private void showAd(String mode) {
        page.removeAllViews();
        if (mode.startsWith("test")) { synthetic(mode); return; }
        if (!"noAd".equals(mode)) label("广告", Gravity.TOP | Gravity.LEFT, 0);
        boolean adjacent = "nearMore".equals(mode);
        boolean more = adjacent || "farMore".equals(mode);
        if ("menu".equals(mode) || "wrongMenu".equals(mode) || more) {
            Button options = button(more ? "更多" : "广告选项",
                    Gravity.TOP | (adjacent ? Gravity.LEFT : Gravity.RIGHT), false);
            if (more) {
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) options.getLayoutParams();
                p.width = dp(68);
                p.leftMargin = adjacent ? dp(40) : 0;
                options.setLayoutParams(p);
            }
            options.setOnClickListener(v -> {
                recordClick();
                page.removeAllViews();
                label("广告反馈", Gravity.CENTER, 0);
                button("wrongMenu".equals(mode) ? "不感兴趣" : "广告密集", Gravity.BOTTOM | Gravity.RIGHT, false);
            });
        } else if ("swipe".equals(mode) || "noAd".equals(mode) || "waiting".equals(mode)) {
            label("上滑继续看短剧", Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 64);
            if ("waiting".equals(mode)) {
                label("倒计时 5 秒", Gravity.CENTER, 0);
                button("跳过广告", Gravity.TOP | Gravity.RIGHT, false);
            }
        } else {
            int align = "feedMiddle".equals(mode) ? Gravity.CENTER : Gravity.BOTTOM | Gravity.RIGHT;
            Button skip = button("跳过广告", align, false);
            if ("repeated".equals(mode) && clicks == 0) {
                skip.setOnClickListener(v -> {
                    recordClick();
                    page.removeAllViews();
                    label("普通内容", Gravity.CENTER, 0);
                    root.postDelayed(() -> showAd(mode), 5000);
                });
            }
        }
    }

    // Relative components, no third-party images or layout dumps.
    private TextView place(String text, float left, float top, float right, float bottom, Runnable click) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(13);
        label.setTextColor(0xff172f30);
        label.setGravity(Gravity.CENTER);
        label.setBackgroundColor(click == null ? 0xffd7e7e4 : 0xfff8daaf);
        int w = page.getWidth(), h = page.getHeight();
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.round((right-left)*w),
                Math.round((bottom-top)*h),Gravity.TOP | Gravity.LEFT);
        p.leftMargin = Math.round(left*w);
        p.topMargin = Math.round(top*h);
        if (click != null) label.setOnClickListener(v -> { recordClick(); click.run(); updateAudit(); });
        page.addView(label,p);
        return label;
    }

    private void updateAudit() {
        if (audit != null) audit.setText("Menu " + menus + "  Buy " + offers + "  Report " + reports + "  Close " + closed
                + "  Reason " + reasons + "  Other " + others + "  Early " + early);
    }

    private void synthetic(String mode) {
        boolean wide = page.getWidth() > page.getHeight();
        boolean sheet = mode.equals("testSheet") || mode.equals("testNoClose");
        boolean wrong = mode.equals("testBlock");
        locked = mode.equals("testWait") || mode.equals("testDelay");
        int line = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        audit = new TextView(this);
        audit.setTextSize(12);
        audit.setTextColor(0xff142633);
        FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(-2,-2,line);
        ap.topMargin = Math.round(page.getHeight() * .47f);
        root.addView(audit,ap);
        updateAudit();
        if (mode.equals("testReflowSwipe")) {
            if (wide) {
                place("广告",.12f,.05f,.24f,.15f,() -> ++others);
                place("上滑继续观看剧集",.25f,.05f,.58f,.15f,null);
            } else {
                place("广告",.68f,.04f,.90f,.105f,() -> ++others);
                place("上滑继续观看剧集",.10f,.12f,.90f,.20f,null);
            }
            place("立即购买",.62f,.82f,.93f,.93f,() -> ++offers);
            return;
        }
        if (mode.equals("testReflowClose") || mode.equals("testReflowOverlap")) {
            float x = wide ? .62f : .04f, right = .96f;
            place("我不想看",x,.07f,right,.15f,null);
            place("重复出现",x,.17f,right,.25f,() -> ++others);
            place("广告密集",x,.27f,right,.35f,() -> ++reasons);
            place("我要举报",x,.37f,right,.45f,() -> ++reports);
            place("关闭此条广告",x,.55f,right,.66f,() -> ++closed);
            if (mode.equals("testReflowOverlap"))
                place("查看详情",x,.575f,right,.685f,() -> ++others);
            return;
        }
        if (mode.startsWith("testOwn")) {
            place("广告",.03f,.06f,.20f,.16f,null);
            place("广告选项",.70f,.06f,.95f,.16f,() -> {
                ++menus;
                page.removeAllViews();
                place("我不想看",.08f,.18f,.36f,.27f,null);
                place("重复出现",.08f,.32f,.47f,.42f,() -> ++others);
                place("广告密集",.54f,.32f,.94f,.42f,() -> ++reasons);
                place("我要举报",.09f,.56f,.85f,.67f,() -> ++reports);
                if (mode.equals("testOwnSwap") || mode.equals("testOwnReplace")) {
                    if (mode.equals("testOwnSwap"))
                        place("关闭此条广告",.06f,.79f,.94f,.935f,() -> ++closed);
                    root.postDelayed(() -> {
                        page.removeAllViews();
                        if (mode.equals("testOwnSwap")) {
                            place("广告反馈",.08f,.18f,.36f,.27f,null);
                        } else {
                            place("我不想看",.08f,.18f,.36f,.27f,null);
                            place("重复出现",.08f,.32f,.47f,.42f,() -> ++others);
                            place("我要举报",.09f,.56f,.85f,.67f,() -> ++reports);
                        }
                        place("广告密集",.54f,.32f,.94f,.42f,() -> ++reasons);
                    },530);
                }
                if (mode.equals("testOwnDelayedClose"))
                    root.postDelayed(() -> place("关闭此条广告",.06f,.79f,.94f,.935f,() -> ++closed),650);
            });
            return;
        }
        if (mode.equals("testMissing")) return;
        TextView prompt = place(locked ? "1s 后可继续上滑观看" : "上滑继续观看剧集",
                wide ? .57f : .13f,.065f,.81f,.16f,null);
        place("广告",.83f,.065f,.95f,.16f,() -> ++others);
        place("立即购买",wrong ? .36f : .75f,wrong ? .54f : .84f,.94f,wrong ? .67f : .945f,() -> ++offers);
        if (mode.equals("testOrder")) place("确认订单",.15f,.18f,.40f,.27f,() -> ++others);
        if (mode.equals("testDelay")) root.postDelayed(() -> {
            locked = false;
            prompt.setText("上滑继续观看剧集");
        }, 1800);
        if (sheet) {
            place("我不想看",.08f,.18f,.36f,.27f,null);
            place("×",.85f,.18f,.96f,.27f,() -> ++others);
            place("重复出现",.08f,.32f,.47f,.42f,() -> ++others);
            place("广告密集",.54f,.32f,.94f,.42f,() -> ++reasons);
            place("我要举报",.09f,.56f,.85f,.67f,() -> ++reports);
            place(mode.equals("testSheet") ? "关闭此条广告" : "关闭",.06f,.79f,.94f,.935f,
                    () -> { if (mode.equals("testSheet")) ++closed; else ++others; });
        }
    }

    // A plain FrameLayout has no scroll actions. Only a delivered stroke changes this count.
    private boolean trackSwipe(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                break;
            case MotionEvent.ACTION_UP:
                float distance = downY - event.getY();
                if (distance >= dp(32) && distance > Math.abs(event.getX() - downX)) {
                    if (locked) ++early;
                    swipeCounter.setText("Swipes " + (++swipes));
                    updateAudit();
                }
                break;
            default:
                break;
        }
        return true;
    }

    private void recordClick() { counter.setText("Clicks " + (++clicks)); }

    private Button button(String text, int align, boolean large) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(v -> recordClick());
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(large ? -1 : dp(108),
                large ? -1 : dp(48), align);
        if (page != null && (align & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM)
            p.bottomMargin = dp(36);
        (page == null ? root : page).addView(b, p);
        counter.bringToFront();
        return b;
    }
}
