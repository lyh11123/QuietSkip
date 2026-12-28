package io.github.lyh11123.quietskip;
final class Policy {
    private static boolean explicit(CharSequence text) {
        if (text == null || text.length() > 7) return false;
        return "跳过广告".contentEquals(text) || "Skip ad".equalsIgnoreCase(text.toString());
    }

    static boolean label(CharSequence text, CharSequence description) {
        boolean hasText = text != null && text.length() > 0;
        boolean hasDescription = description != null && description.length() > 0;
        return (hasText || hasDescription) && (!hasText || explicit(text))
                && (!hasDescription || explicit(description));
    }

    static boolean corner(int width, int height, int x, int y, int right, int bottom) {
        return width > 0 && height > 0 && x >= 0 && y >= 0 && right > x && bottom > y
                && right <= width && bottom <= height && right - x <= width * .38
                && bottom - y <= height * .16 && (bottom <= height * .25 || y >= height * .75)
                && (right <= width * .45 || x >= width * .55);
    }

    static final long DURATION = 3500;
    private String previous;
    private int placeholder = -1;
    private long placeholderTime;
    private int windowId = -1;
    private long start;
    private int scans;
    // A system overlay can temporarily take focus and then restore the same
    // window. Keep one high-water mark per selected app for this service.
    private final java.util.Map<String, Integer> handled = new java.util.HashMap<>();

    void window(String pkg, int id, boolean selectedEntry, CharSequence className, long when, long now) {
        if (pkg == null || pkg.isEmpty() || id < 0 || when > now || now - when > 1000) {
            reset();
            return;
        }
        boolean entered = previous != null && !previous.equals(pkg);
        // A cold launch can show a framework window first. Never inspect it.
        // Only the immediately following distinct launcher may qualify.
        boolean followsPlaceholder = pkg.equals(previous) && placeholder >= 0
                && id > placeholder && when >= placeholderTime && when - placeholderTime <= 1500;
        previous = pkg;
        cancel();
        if (entered && !selectedEntry && "android.widget.FrameLayout".equals(className)) {
            placeholder = id;
            placeholderTime = when;
        } else if ((entered || followsPlaceholder) && selectedEntry && id > handled.getOrDefault(pkg, -1)) {
            windowId = id;
            start = followsPlaceholder ? placeholderTime : when;
        }
    }

    boolean active() { return windowId >= 0; }
    long deadline() { return start + DURATION; }

    private boolean matches(String pkg, int id, long now) {
        return active() && id == windowId && previous.equals(pkg)
                && now >= start && now - start < DURATION;
    }

    boolean scan(String pkg, int id, long when, long now) {
        if (!matches(pkg, id, now) || when < start || when > now || now - when > 1000 || scans >= 6) {
            cancel();
            return false;
        }
        ++scans;
        return true;
    }

    boolean claim(String pkg, int id, long now) {
        boolean valid = scans > 0 && matches(pkg, id, now);
        if (valid) handled.put(pkg, id);
        cancel();
        return valid;
    }

    void cancel() { windowId = -1; placeholder = -1; scans = 0; }
    void reset() { previous = null; cancel(); }
}
