package io.github.lyh11123.skipfixture;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Standalone offline target. Its counter only changes on an actual button click. */
public class ProbeActivity extends Activity {
    private int clicks;
    private TextView counter;
    private FrameLayout root;

    @Override public void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        root = new FrameLayout(this);
        counter = new TextView(this);
        counter.setTextSize(22);
        counter.setText("Clicks 0");
        root.addView(counter, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        setContentView(root);
        String mode = getIntent().getStringExtra("mode");
        if ("late".equals(mode)) {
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

    private void button(String text, int align, boolean large) {
        float density = getResources().getDisplayMetrics().density;
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(v -> counter.setText("Clicks " + (++clicks)));
        root.addView(b, new FrameLayout.LayoutParams(large ? -1 : Math.round(108*density),
                large ? -1 : Math.round(48*density), align));
        counter.bringToFront();
    }
}
