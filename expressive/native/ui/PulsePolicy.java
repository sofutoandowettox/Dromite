package org.chromium.chrome.browser.expressive;

/** No Android dependencies. Timing in minutes, memory in bytes. */
final class PulsePolicy {
    static final int BALANCED = 0, SAVER = 1, PERFORMANCE = 2;
    static final long MIB = 1024L * 1024L;
    static final int BATCH = 12;

    static int profile(int value) {
        return value == SAVER || value == PERFORMANCE ? value : BALANCED;
    }

    static int idleMinutes(int profile, boolean batterySaver) {
        if (profile == PERFORMANCE) return 0;
        return profile == SAVER || batterySaver ? 5 : 15;
    }

    static boolean pressure(boolean low, long available, long threshold) {
        return low || (threshold > 0 && available > 0 && available <= threshold + threshold / 4);
    }

    static boolean probeBefore(int next, int best, int previous) {
        if ((next > previous) != (best > previous)) return next > previous;
        return next < best;
    }

    static boolean canRelease(boolean enabled, int profile, boolean pressure,
            boolean owned, boolean samePage, long bytes) {
        return enabled && profile != PERFORMANCE && pressure && owned && samePage
                && bytes >= 96 * MIB;
    }
}
