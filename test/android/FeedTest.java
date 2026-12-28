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
public class FeedTest {
    private AccessibilityNodeInfo node(String label, int x, int y, boolean button) {
        AccessibilityNodeInfo n = AccessibilityNodeInfo.obtain();
        n.setPackageName("sample");
        n.setClassName(button ? "android.widget.Button" : "android.widget.TextView");
        n.setBoundsInScreen(new Rect(x, y, x + 125, y + 52));
        n.setText(label);
        n.setVisibleToUser(true);
        n.setEnabled(true);
        if (button) {
            n.setClickable(true);
            n.addAction(AccessibilityAction.ACTION_CLICK);
        }
        return n;
    }
    private AccessibilityNodeInfo root(AccessibilityNodeInfo... children) {
        AccessibilityNodeInfo n = node(null,0,0,false);
        n.setBoundsInScreen(new Rect(0,0,540,960));
        n.setClassName("android.widget.FrameLayout");
        for (AccessibilityNodeInfo c : children) shadowOf(n).addChild(c);
        return n;
    }
    private AccessibilityNodeInfo badge() { return node("广告",10,25,false); }
    private AccessibilityNodeInfo hint() { return node("上滑继续看短剧",200,800,false); }
    private AccessibilityNodeInfo skip() { return node("跳过广告",390,815,true); }
    private AccessibilityNodeInfo menu() { return node("广告选项",390,40,true); }

    private String action(boolean feedback, boolean pending, AccessibilityNodeInfo... children) {
        AccessibilityNodeInfo n = root(children);
        FeedTargets found = FeedTargets.read(n,"sample",n.getWindowId(),feedback,pending);
        try { return found.action.name(); } finally { found.release(); }
    }

    @Test public void markedFeedAcceptsSmallExplicitSkipAtDifferentPositions() {
        for (int x : new int[]{10,200,390}) for (int y : new int[]{130,440,815})
            assertEquals("SKIP",action(false,false,badge(),node("跳过广告",x,y,true)));
        assertEquals("SKIP",action(true,false,badge(),skip(),hint(),menu()));
        assertEquals("NONE",action(true,false,skip()));
        assertEquals("NONE",action(true,false,badge(),node("跳过片头",390,815,true)));
    }
    @Test public void swipeNeedsAdAndExplicitLowerPrompt() {
        assertEquals("SWIPE",action(false,false,badge(),hint()));
        assertEquals("SWIPE",action(true,false,badge(),node("上滑继续观看短剧",120,830,false),menu()));
        assertEquals("NONE",action(true,false,hint()));
        assertEquals("NONE",action(true,false,badge(),node("上滑继续看短剧",120,90,false)));
        assertEquals("NONE",action(true,false,badge(),node("上滑观看下一集",120,790,false)));
        assertEquals("NONE",action(true,false,badge(),hint(),hint()));
    }
    @Test public void feedbackRequiresSeparateConsentAndContext() {
        assertEquals("NONE",action(false,false,badge(),menu()));
        assertEquals("MENU",action(true,false,badge(),menu()));
        assertEquals("NONE",action(true,false,badge(),node("更多",390,30,true)));
        assertEquals("MENU",action(true,false,badge(),node("更多",145,25,true)));
        assertEquals("NONE",action(true,false,menu()));
        AccessibilityNodeInfo title = node("广告反馈",220,440,false);
        AccessibilityNodeInfo reason = node("广告密集",200,550,true);
        assertEquals("NONE",action(true,false,title,reason));
        assertEquals("NONE",action(true,true,reason));
        assertEquals("NONE",action(false,true,title,reason));
        assertEquals("REASON",action(true,true,title,reason));
        assertEquals("NONE",action(true,true,title,reason,reason));
        assertEquals("NONE",action(true,true,title,node("不感兴趣",200,550,true)));
        assertEquals("NONE",action(true,true,title,skip()));
    }
    @Test public void rejectAmbiguousOrDangerousFeed() {
        for (String text : new String[]{"倒计时 5 秒","5秒后可继续上滑观看短剧","支付","立即购买","领取奖励","开通会员"}) {
            assertEquals("NONE",action(true,false,badge(),skip(),hint(),menu(),node(text,20,270,false)));
        }
        assertEquals("NONE",action(true,false,badge(),skip(),skip(),hint()));
        assertEquals("NONE",action(true,false,badge(),badge(),skip()));
        AccessibilityNodeInfo n = skip();
        n.setContentDescription("下载");
        assertEquals("NONE",action(true,false,badge(),n,hint()));
        n = skip();
        n.setBoundsInScreen(new Rect(0,0,540,960));
        assertEquals("NONE",action(true,false,badge(),n,hint()));
        n = badge();
        n.setPackageName("other");
        assertEquals("NONE",action(true,false,n,hint()));
        n = skip();
        n.setEnabled(false);
        assertEquals("NONE",action(true,false,badge(),n,hint()));
    }

    @Test public void earlyStandaloneSkipIsConfinedToSplashAndNeverOverridesRisk() {
        AccessibilityNodeInfo top = node("跳过广告",390,28,true);
        AccessibilityNodeInfo n = root(top);
        assertEquals("NONE",action(false,false,top));
        FeedTargets f = FeedTargets.read(n,"sample",n.getWindowId(),false,false,true);
        assertEquals(FeedTargets.Action.SKIP, f.action);
        f.release();
        n = root(top, node("倒计时",100,650,false));
        f = FeedTargets.read(n,"sample",n.getWindowId(),false,false,true);
        assertEquals(FeedTargets.Action.NONE, f.action);
        f.release();
    }

    @Test public void rejectAChangedOrCompetingMenuAndUnclearSkip() {
        AccessibilityNodeInfo n = root(badge(),skip());
        FeedTargets before = FeedTargets.read(n,"sample",n.getWindowId(),true,false);
        n = root(badge(),node("跳过广告",300,300,true));
        FeedTargets after = FeedTargets.read(n,"sample",n.getWindowId(),true,false);
        assertFalse(before.same(after));
        before.release();
        after.release();
        assertEquals("NONE",action(true,false,badge(),menu(),menu()));
        assertEquals("NONE",action(true,false,badge(),hint(),node("跳过广告 3秒",350,45,true)));
        assertEquals("NONE",action(true,false,badge(),hint(),node("5s后可跳过",350,45,true)));
    }
}
