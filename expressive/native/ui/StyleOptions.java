package org.chromium.chrome.browser.expressive;

/** Immutable user choices. Zero preserves the original Dromite defaults. */
final class StyleOptions {
    static final int CLOCK = 128, BOOKMARKS = 256, DOWNLOADS = 512, SEARCH = 1024, DIAL = 2048;
    // Light primary, dark primary, light alternate, dark alternate.
    static final int[][] COLORS = {
        {}, {0xff6742a2,0xffd5baff,0xff904062,0xffffb1cc},
        {0xff006b51,0xff70deba,0xff235e8e,0xffa4ceff},
        {0xff98422e,0xffffb49f,0xff795700,0xffffd477},
        {0xff2255a7,0xffadc8ff,0xff006676,0xff8adbe9}
    };
    final int palette, corners, motion, hidden;
    StyleOptions(int value) {
        palette = (value & 7) < COLORS.length ? value & 7 : 0;
        corners = ((value >> 3) & 3) % 3;
        motion = ((value >> 5) & 3) % 3;
        hidden = value & (CLOCK | BOOKMARKS | DOWNLOADS | SEARCH | DIAL);
    }
    int encode() { return palette | (corners << 3) | (motion << 5) | hidden; }
    boolean visible(int flag) { return (hidden & flag) == 0; }
    float radius(float dp) {
        if (dp == 0) return 0;
        return corners == 1 ? Math.min(dp, 9f) : corners == 2 ? dp * 1.65f : dp;
    }
    float amplitude() { return motion == 0 ? 1f : motion == 1 ? .35f : 0f; }
}
