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

    private AccessibilityNodeInfo box(String label, boolean button, int l, int t, int r, int b) {
        AccessibilityNodeInfo n = node(label,l,t,button);
        n.setBoundsInScreen(new Rect(l,t,r,b));
        return n;
    }

    private String wide(boolean feedback, boolean pending, AccessibilityNodeInfo... children) {
        AccessibilityNodeInfo n = root(children);
        n.setBoundsInScreen(new Rect(0,0,1400,640));
        FeedTargets f = FeedTargets.read(n,"sample",n.getWindowId(),feedback,pending);
        try { return f.action.name(); } finally { f.release(); }
    }

    private AccessibilityNodeInfo topBadge() { return node("广告",1160,44,true); }
    private AccessibilityNodeInfo topHint() { return box("上滑继续观看剧集",false,866,44,1136,98); }
    private AccessibilityNodeInfo buy() { return node("立即购买",1100,552,true); }
    private AccessibilityNodeInfo heading() { return node("💔 我不想看",140,127,false); }
    private AccessibilityNodeInfo other() { return node("重复出现",165,265,true); }
    private AccessibilityNodeInfo dense() { return node("广告密集",915,265,true); }
    private AccessibilityNodeInfo closeAd() { return box("关闭此条广告",true,112,546,1340,628); }

    @Test public void readyTopPairBesideBottomCommerceWorksInBothOrientations() {
        for (boolean feedback : new boolean[]{false,true}) {
            assertEquals("SWIPE",wide(feedback,false,topBadge(),topHint(),buy()));
            assertEquals("SWIPE",action(feedback,false,node("广告",395,55,false),
                    box("上滑继续观看剧集",false,80,55,370,107),node("立即购买",380,830,true)));
            assertEquals("SWIPE",action(feedback,false,badge(),node("上滑继续观看剧集",200,800,false)));
            assertEquals("SWIPE",wide(feedback,false,badge(),node("上滑继续观看短剧",620,508,false)));
        }
    }

    @Test public void countdownOrUnknownCopyNeverFallsThroughToClickOrFeedback() {
        for (String s : new String[]{"1s 后可继续上滑观看","1 S后可继续上滑观看","２ 秒 后可跳过",
                "3s后","5 秒后可上滑","上滑观看下一集","上滑领金币","上滑打开商品","上滑继续观看剧集 3 s"}) {
            assertEquals(s,"NONE",action(true,false,badge(),menu(),node(s,190,135,false)));
            assertEquals(s,"NONE",action(true,false,badge(),hint(),skip(),node(s,190,135,false)));
        }
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),buy(),node("1s 后可继续上滑观看",35,22,false)));
    }

    @Test public void shoppingActionsOrObstaclesCanNeverBecomeASwipeTarget() {
        assertEquals("NONE",wide(true,false,topHint(),buy()));
        assertEquals("NONE",wide(true,false,badge(),topHint(),menu()));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("立即购买",590,365,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("立即支付",1120,549,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("领取",650,257,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),box("",true,400,400,1300,630)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),box("立即购买",true,35,370,1380,635)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),buy(),node("购买会员",270,570,false)));
        AccessibilityNodeInfo banner = box(null,true,230,385,1300,630);
        shadowOf(banner).addChild(buy());
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),banner));
    }

    @Test public void closeOnlyTheSpecificAdInAStronglyIdentifiedSheet() {
        for (boolean feedback : new boolean[]{false,true}) {
            assertEquals("CLOSE",wide(feedback,false,topBadge(),topHint(),buy(),heading(),other(),dense(),
                    node("我要举报",185,460,true),node("×",1210,120,true),closeAd()));
            assertEquals("CLOSE",action(feedback,false,badge(),hint(),node("我不想看",30,390,false),
                    node("重复出现",24,550,true),node("广告密集",331,550,true),
                    box("关闭此条广告",true,10,857,526,944)));
        }
        assertEquals("CLOSE",wide(true,true,heading(),other(),dense(),closeAd()));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),heading(),other(),dense()));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),closeAd()));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),heading(),dense(),closeAd(),closeAd()));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),node("关闭此条广告",555,541,false)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("我要举报",160,470,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("不感兴趣",160,470,true)));
    }

    @Test public void visibleMenuBlocksBackgroundGesturesAndRequiresOwnRequestForFeedback() {
        assertEquals("NONE",wide(false,true,heading(),other(),dense()));
        assertEquals("NONE",wide(true,false,heading(),other(),dense()));
        assertEquals("REASON",wide(true,true,heading(),other(),dense()));
        assertEquals("NONE",wide(true,true,heading(),dense()));
        assertEquals("NONE",wide(true,true,heading(),other(),node("我要举报",915,265,true)));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),node("确认支付",40,420,true)));
        assertEquals("NONE",wide(true,false,topBadge(),buy()));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("广告反馈",560,155,false)));
    }

    @Test public void unknownOrEmptyFrameCannotRearmAnOldAd() {
        AccessibilityNodeInfo n = root();
        FeedTargets f = FeedTargets.read(n,"sample",n.getWindowId(),false,false);
        try { assertFalse(f.clean); } finally { f.release(); }
        n = root(node("第八集",100,110,false));
        f = FeedTargets.read(n,"sample",n.getWindowId(),false,false);
        try { assertTrue(f.clean); } finally { f.release(); }
    }
    @Test public void gestureRequiresTheSameNearFullscreenDisplayAndNeverUsesBlackBarsAsCoordinates() {
        for (int[] wh : new int[][]{{1080,2400},{2400,1080},{1536,2048},{2208,1840},{720,1280},{960,540}}) {
            int x = wh[0], y = wh[1];
            AccessibilityNodeInfo n = root();
            Rect frame = new Rect(0,y/24,x,y-y/20);
            n.setBoundsInScreen(frame);
            FeedTargets p = FeedTargets.read(n,"sample",n.getWindowId(),false,false);
            try {
                assertTrue(p.onDisplay(frame,x,y));
                assertTrue(p.swipeStart() > frame.centerY() && p.swipeStart() < y * .75);
                assertTrue(p.swipeEnd() < frame.centerY() && p.swipeEnd() > y * .23);
                assertFalse(p.onDisplay(new Rect(0,0,x/2,y),x,y));
                assertFalse(p.onDisplay(frame,y,x));
                assertFalse(p.onDisplay(frame,x*2,y));
                assertFalse(p.onDisplay(frame,x,y*2));
            } finally { p.release(); }
        }
    }
    @Test public void noFallbackWhenOnlyTheBadgeOrAnUnusableSheetIsVisible() {
        assertEquals("NONE",wide(true,false,topBadge()));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),node("关闭此条广告",190,81,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),heading(),other(),dense(),node("关闭",818,572,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),heading(),other(),dense(),node("取消",818,572,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("确认订单",77,120,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("长按了解详情",672,382,true)));
    }
    @Test public void additionalFalsePositivesInPublicAdReportsAreBlocked() {
        for (String s : new String[]{"摇一摇","扭动手机","摇动手机打开","立即领取","解锁下一集","摇一摇跳转","滑动查看详情","点击下载"}) {
            assertEquals(s,"NONE",wide(true,false,topBadge(),topHint(),node(s,47,502,false)));
        }
    }

    @Test public void independentAdSheetRequiresSpecificEvidenceNotAnArbitraryDismissButton() {
        for (String s : new String[]{"关闭","×","取消","扭一扭","摇一摇领福利","安装"}) {
            assertEquals(s,"NONE",wide(true,false,topBadge(),topHint(),buy(),node(s,1210,120,true)));
        }
        assertEquals("NONE",wide(true,false,heading(),dense(),closeAd()));
        assertEquals("NONE",wide(true,false,heading(),dense(),node("恶意举报",170,420,true),closeAd()));
        assertEquals("CLOSE",wide(false,false,heading(),dense(),node("我要举报",170,420,true),closeAd()));
        assertEquals("CLOSE",wide(false,false,heading(),other(),dense(),node("我要举报",170,420,true),closeAd()));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),node("取消",145,450,true)));
        assertEquals("NONE",wide(true,false,topBadge(),heading(),dense(),node("我要举报",160,552,true),closeAd()));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),box("广告密集",true,340,115,740,170)));
    }

    @Test public void compactLandscapeCloseButtonIsAcceptedOnlyInFullSheet() {
        AccessibilityNodeInfo n = root(box("我不想看",false,30,46,208,80),
                box("广告密集",true,320,89,605,129),box("我要举报",true,47,168,279,212),
                box("关闭此条广告",true,10,236,623,292));
        n.setBoundsInScreen(new Rect(0,0,640,300));
        FeedTargets f = FeedTargets.read(n,"sample",n.getWindowId(),false,false);
        try { assertEquals("CLOSE",f.action.name()); } finally { f.release(); }
    }

    @Test public void waitingForARealReadySignalAcrossAppCopyAndIconVariations() {
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("2 秒 后可继续观看",170,60,false)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("摇一摇打开",145,415,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("订单确认",145,415,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("滑动跳转",145,415,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("向上滑动进入",145,415,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("上滑查看更多",145,415,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("关闭此条广告并下载",145,415,true)));
        assertEquals("NONE",wide(true,false,topBadge(),topHint(),node("我不想看 · 请选择",128,125,false)));
    }
    @Test public void unknownDismissAndOfferLabelsCannotBeInterpretedAsOrdinaryContent() {
        for (String label : new String[]{"关闭广告","跳过片头","领金币","广告密集","广告","1s 后继续上滑观看","免广告看全集"}) {
            AccessibilityNodeInfo n = root(node(label,101,280,false));
            FeedTargets p = FeedTargets.read(n,"sample",n.getWindowId(),true,false);
            try { assertFalse(label,p.clean); } finally { p.release(); }
        }
    }
    @Test public void badgeWithDownChevronIsOnlyEvidenceNotAnAction() {
        for (String label : new String[]{"广告 ⌄","广告 ▼","广告下拉"}) {
            assertEquals(label,"SWIPE",wide(true,false,node(label,1160,44,true),topHint(),buy()));
            assertEquals(label,"NONE",wide(true,false,node(label,1160,44,true)));
        }
        assertEquals("NONE",wide(true,false,node("广告推荐",1160,44,true),topHint(),buy()));
    }
    @Test public void competingReasonAndReportClicksAreNeverResolvedByPosition() {
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),node("我要举报",915,265,true)));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),node("内容质量差",915,265,true)));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),node("我要举报",210,409,true),node("确定",815,468,true)));
    }

    private FeedTargets panel(AccessibilityNodeInfo... children) {
        AccessibilityNodeInfo n=root(children);
        return FeedTargets.read(n,"sample",n.getWindowId(),true,true);
    }

    @Test public void topPromptsFollowEitherEdgeOrStackOutsideTheGesturePath() {
        // Landscape video with black side bars. The badge is on the left.
        assertEquals("SWIPE",wide(false,false,box("广告",true,192,60,286,116),
                box("上滑继续观看剧集",false,296,60,596,116),buy()));
        for (int offset : new int[]{28,382}) {
            assertEquals("SWIPE",action(false,false,
                    box("广告",true,offset,58,offset+126,112),
                    box("上滑继续观看剧集",false,28,124,508,181),
                    node("立即购买",338,820,true)));
        }
        assertEquals("SWIPE",wide(false,false,box("广告",true,1110,104,1210,144),
                box("上滑继续观看剧集",false,871,40,1210,98),buy()));
        assertEquals("NONE",wide(true,false,box("广告",true,192,60,286,116),
                box("上滑继续观看剧集",false,296,60,596,116),node("1s 后可继续上滑观看",912,54,false)));
        assertEquals("NONE",action(false,false,box("广告",true,40,30,165,80),
                box("上滑继续观看剧集",false,240,95,512,150)));
        assertEquals("NONE",action(false,false,box("广告",true,41,30,165,80),
                box("上滑继续观看剧集",false,38,196,430,244)));
        assertEquals("NONE",wide(false,false,box("广告",true,578,90,680,147),
                box("上滑继续观看剧集",false,692,90,922,147),buy()));
    }

    @Test public void closeFollowsTheActualSheetInBothOrientations() {
        // A centered portrait sheet uses full-width stacked reasons and a short close row.
        AccessibilityNodeInfo direct = box("关闭此条广告",true,24,557,516,627);
        AccessibilityNodeInfo frame = root(
                box("我不想看",false,24,84,200,149),
                box("重复出现",true,24,188,516,264),box("广告密集",true,24,286,516,353),
                box("我要举报",true,24,377,516,454),direct);
        FeedTargets portrait = FeedTargets.read(frame,"sample",frame.getWindowId(),false,false);
        try {
            assertEquals(FeedTargets.Action.CLOSE, portrait.action);
            assertEquals(new Rect(24,557,516,627),portrait.button);
            assertEquals(direct,portrait.target());
        } finally { portrait.release(); }
        // A narrow side panel on either side of a landscape video.
        for (int left : new int[]{48,862}) {
            assertEquals("CLOSE",wide(false,false,
                    box("我不想看",false,left,50,left+246,105),
                    box("不感兴趣",true,left,115,left+195,166),
                    box("广告密集",true,left+204,115,left+409,166),
                    box("我要举报",true,left,185,left+409,246),
                    box("关闭此条广告",true,left,305,left+409,374)));
        }
        // Wide options cannot become automatic feedback when the close is missing.
        assertEquals("NONE",action(true,true,node("我不想看",47,91,false),
                node("重复出现",50,191,true),box("广告密集",true,24,289,516,353),
                node("我要举报",39,412,true)));
    }

    @Test public void conflictingControlsNearAdTargetsFailClosedInAnyLayout() {
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),closeAd(),
                node("不相关",442,577,true)));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),closeAd(),
                node("举报此内容",104,521,true)));
        assertEquals("NONE",wide(true,true,heading(),other(),dense(),closeAd(),
                node("查看",380,516,true)));
        assertEquals("NONE",action(false,false,badge(),skip(),node("了解详情",395,829,true)));
        assertEquals("NONE",action(true,true,node("我不想看",35,57,false),
                node("重复出现",24,160,true),node("广告密集",312,160,true),node("查看",312,160,true)));
        assertEquals("NONE",wide(false,false,node("我不想看",85,60,false),
                node("广告密集",240,148,true),node("我要举报",98,222,true),
                box("关闭此条广告",true,966,384,1270,462)));
        assertEquals("NONE",action(true,false,box("广告",true,395,30,515,74),
                node("跳过广告",365,38,true)));
        assertEquals("NONE",action(true,false,badge(),menu(),node("跳过广告",370,50,true)));
    }
    @Test public void sameWindowSheetCannotChangeItsIdentityOrDowngradeFromClose() {
        AccessibilityNodeInfo h=node("我不想看",32,160,false);
        AccessibilityNodeInfo r=node("广告密集",280,410,true);
        AccessibilityNodeInfo s=node("重复出现",35,410,true);
        AccessibilityNodeInfo close=node("关闭此条广告",194,780,true);
        FeedTargets a=panel(h,s,r), same=panel(h,s,r), upgrade=panel(h,s,r,close);
        FeedTargets changed=panel(node("广告反馈",32,160,false),r);
        FeedTargets swapped=panel(h,s,node("广告密集",280,410,true));
        FeedTargets titled=panel(node("我不想看",32,160,false),s,r);
        try {
            assertEquals("REASON",a.action.name());
            assertEquals("CLOSE",upgrade.action.name());
            assertTrue(a.continuesPanel(same));
            assertTrue(a.continuesPanel(upgrade));
            assertFalse("never downgrade a close",upgrade.continuesPanel(a));
            assertFalse("changed title text/layout",a.continuesPanel(changed));
            assertFalse("new button at old coordinates",a.continuesPanel(swapped));
            assertFalse("new heading at old coordinates",a.continuesPanel(titled));
        } finally {for (FeedTargets p:new FeedTargets[]{a,same,upgrade,changed,swapped,titled}) p.release();}
    }
}
