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
    private int clicks, swipes;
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
            int align = "middle".equals(mode) ? Gravity.CENTER : Gravity.TOP | Gravity.RIGHT;
            button(text, align, "large".equals(mode));
        }
    }

    private static boolean isFeed(String mode) {
        return "feed".equals(mode) || "feedMiddle".equals(mode) || "swipe".equals(mode)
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

    // A plain FrameLayout has no scroll actions. Only a delivered stroke changes this count.
    private boolean trackSwipe(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                break;
            case MotionEvent.ACTION_UP:
                float distance = downY - event.getY();
                if (distance >= dp(32) && distance > Math.abs(event.getX() - downX))
                    swipeCounter.setText("Swipes " + (++swipes));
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
