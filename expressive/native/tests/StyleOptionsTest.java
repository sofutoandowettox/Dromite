package org.chromium.chrome.browser.expressive;

import java.util.HashSet;

public final class StyleOptionsTest {
    private static double channel(int value) {
        double n = (value & 255) / 255.0;
        return n <= .04045 ? n / 12.92 : Math.pow((n + .055) / 1.055, 2.4);
    }
    private static double luminance(int color) {
        return .2126 * channel(color >> 16) + .7152 * channel(color >> 8)
                + .0722 * channel(color);
    }
    private static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x,y) + .05) / (Math.min(x,y) + .05);
    }
    public static void main(String[] args) {
        HashSet<Integer> states = new HashSet<>();
        for (int p = 0; p < 5; p++) {
            for (int shape = 0; shape < 3; shape++) {
                for (int motion = 0; motion < 3; motion++) {
                    for (int hidden = 0; hidden < 32; hidden++) {
                        int key = p | (shape << 3) | (motion << 5) | (hidden << 7);
                        StyleOptions o = new StyleOptions(key);
                        assert o.encode() == key && states.add(key);
                        assert o.palette == p && o.corners == shape && o.motion == motion;
                        assert o.visible(StyleOptions.CLOCK) == ((hidden & 1) == 0);
                        assert o.visible(StyleOptions.BOOKMARKS) == ((hidden & 2) == 0);
                        assert o.visible(StyleOptions.DOWNLOADS) == ((hidden & 4) == 0);
                        assert o.visible(StyleOptions.SEARCH) == ((hidden & 8) == 0);
                        assert o.visible(StyleOptions.DIAL) == ((hidden & 16) == 0);
                        assert o.radius(0) == 0;
                        assert o.radius(20) == (shape == 0 ? 20 : shape == 1 ? 9 : 33);
                        assert o.amplitude() == (motion == 0 ? 1f : motion == 1 ? .35f : 0f);
                    }
                }
            }
        }
        assert states.size() == 1440;
        assert new StyleOptions(127).encode() == 0;
        double minimum = 21;
        for (int p = 1; p < 5; p++) {
            int[] palette = StyleOptions.COLORS[p];
            minimum = Math.min(minimum, contrast(palette[0], 0xffffffff));
            minimum = Math.min(minimum, contrast(palette[1], 0xff261b28));
        }
        assert minimum >= 4.5;
        System.out.printf("1440 styles round-trip, defaults and palette contrast OK (min %.2f)%n", minimum);
    }
}
