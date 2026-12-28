package io.github.lyh11123.quietskip;

/** Keep a completed ad latched until normal content, even across overlays. */
final class FeedSession {
    private String pkg;
    private int window = -1;
    private long last = -1, menu = -1, cleanSince = -1, deadline;

    void focus(String target, int id, long now) {
        if (!target.equals(pkg)) {
            last = menu = -1;
            leave();
            pkg = target;
        }
        if (window != id) dirty();
        if (!pending(now)) finish();
        window = id;
    }

    void leave() {
        window = -1;
        finish();
        dirty();
    }

    boolean matches(String target, int id) {
        return id >= 0 && id == window && target.equals(pkg);
    }

    void clean(long now) {
        if (last >= 0 && cleanSince < 0 && !pending(now)) cleanSince = now;
    }

    void dirty() { cleanSince = -1; }
    boolean allowed(String target, int id, long now) {
        return matches(target,id) && (last < 0 || (now - last >= 4000
                && cleanSince >= 0 && now - cleanSince >= 1000));
    }

    boolean menuReady(long now) { return menu < 0 || now - menu >= 60000; }
    boolean pending(long now) { return window >= 0 && now < deadline && now >= menu; }
    void finish() { deadline = 0; }

    void claim(boolean options, long now) {
        dirty();
        last = now;
        if (options) {
            menu = now;
            deadline = now + 2400;
        } else finish();
    }
}
