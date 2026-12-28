package io.github.lyh11123.quietskip;

/** Keep a completed ad latched until normal content, even across overlays. */
final class FeedSession {
    private String pkg;
    private int window = -1;
    private long last = -1, menu = -1, cleanSince = -1, deadline;

    private boolean confirmed, changedWindow;

    void focus(String target, int id, long now) {
        if (!target.equals(pkg)) {
            last = -1; // Keep a single process-wide feedback cooldown across app changes.
            confirmed = false;
            leave();
            pkg = target;
        }
        if (window != id) {
            dirty();
            if (pending(now)) {
                if (changedWindow) finish();
                changedWindow = true;
            }
        }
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

    // Ask for one delayed follow-up, never poll a static page indefinitely.
    boolean clean(long now) {
        if (last < 0 || confirmed || pending(now)) return false;
        if (cleanSince < 0) {
            cleanSince = now;
            return true;
        }
        if (now - cleanSince >= 1000) confirmed = true;
        return false;
    }

    void dirty() { cleanSince = -1; }
    boolean allowed(String target, int id, long now) {
        return matches(target,id) && (last < 0 || (now - last >= 4000
                && confirmed));
    }

    boolean menuReady(long now) { return menu < 0 || now - menu >= 60000; }
    boolean pending(long now) { return window >= 0 && now < deadline && now >= menu; }
    // Once we see a panel, even the first additional same-package window is foreign.
    void panelSeen() { changedWindow = true; }
    boolean settled(long now) { return pending(now) && now - menu >= 900; }
    void finish() { deadline = 0; }

    void claim(boolean options, long now) {
        dirty();
        last = now;
        confirmed = changedWindow = false;
        if (options) {
            menu = now;
            deadline = now + 2400;
        } else finish();
    }
}
