package io.github.lyh11123.quietskip;

public class FeedSessionTest {
    private static int count;
    private static void check(boolean flag, String why) {
        if (!flag) throw new AssertionError(why);
        count++;
    }

    public static void main(String[] args) {
        FeedSession session = new FeedSession();
        session.focus("drama", 5, 100);
        check(session.allowed("drama", 5, 8100), "in-feed ad after splash deadline");
        check(!session.allowed("other", 5, 8100), "foreign app");
        check(!session.allowed("drama", 6, 8100), "foreign window");
        session.claim(false, 8200);
        check(!session.allowed("drama", 5, 20000), "same ad never repeats after cooldown alone");
        session.clean(20010);
        check(!session.allowed("drama", 5, 20110), "transient empty screen");
        session.dirty();
        check(!session.allowed("drama", 5, 25000), "short gap did not rearm");
        session.clean(26000);
        check(session.allowed("drama", 5, 28000), "new ad after normal content");
        session.claim(true, 28000);
        check(session.pending(29000), "brief feedback window");
        check(!session.allowed("drama", 5, 29000), "no second action during feedback");
        session.focus("drama", 7, 29200);
        check(session.pending(29300), "same app can present dialog");
        check(!session.pending(31000), "expired feedback refused");
        check(!session.menuReady(32000), "feedback rate limited");
        check(session.menuReady(90000), "feedback limit ends");
        session.leave();
        check(!session.allowed("drama", 7, 95000), "no action after leaving");
        session.focus("drama", 8, 96000);
        session.clean(96100);
        check(session.allowed("drama", 8, 98000), "new content");
        session.claim(true, 98050);
        session.leave();
        session.focus("drama", 8, 98100);
        check(!session.pending(98110), "switch away cancels feedback");
        check(!session.allowed("drama", 8, 98110), "quick return cannot repeat");
        session.focus("different", 8, 98200);
        check(session.allowed("different", 8, 98200), "new selected app");
        session.claim(true, 98210);
        session.finish();
        check(!session.pending(98220), "one feedback only");
        check(!session.allowed("different", 8, 98220), "no fall through after feedback");
        session.leave();
        check(!session.pending(98240), "pause clears menu");
        System.out.println("PASS " + count + " feed session checks");
    }
}
