package org.chromium.chrome.browser.expressive;

import java.util.Locale;
import java.util.regex.Pattern;

/** Conservative subset of https://github.com/ClearURLs/Rules globalRules.
 * Preserve raw query bytes, repeated keys and fragments. */
public final class ClearUrls {
    private static final Pattern TRACKER = Pattern.compile(
            "(utm|mtm)(_[a-z_]+)?|yclid|_openstat|fbclid|gclid|dclid|srsltid|_ga|_gl|mkt_tok|fb_source|fb_ref");
    private static final Pattern PROTECTED = Pattern.compile(
            "x-amz-.*|x-goog-.*|sig|signature|token|access_token|code|state|oauth_.*|payment_id|hash|hmac");

    public static String clean(String url) {
        int q = url.indexOf('?');
        if (q < 0 || url.length() > 16384
                || !(url.startsWith("https://") || url.startsWith("http://"))) return url;
        int end = url.indexOf('#');
        if (end < 0) end = url.length();
        if (end < q) return url;
        String[] parts = url.substring(q + 1, end).split("&", -1);
        StringBuilder kept = new StringBuilder();
        boolean changed = false;
        int count = 0;
        for (String part : parts) {
            int eq = part.indexOf('=');
            String key = (eq < 0 ? part : part.substring(0, eq)).toLowerCase(Locale.ROOT);
            if (key.contains("%") || PROTECTED.matcher(key).matches()) return url;
            if (TRACKER.matcher(key).matches()) {
                changed = true;
                continue;
            }
            kept.append(count++ == 0 ? '?' : '&').append(part);
        }
        return changed ? url.substring(0, q) + kept + url.substring(end) : url;
    }
}
