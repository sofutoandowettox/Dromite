package org.chromium.chrome.browser.expressive;

public final class ClearUrlsTest {
    public static void main(String[] args) {
        String base = "https://example.org/a";
        assert ClearUrls.clean(base + "?utm_source=x&x=1&FBCLID=A&x=a%20b#top").equals(base + "?x=1&x=a%20b#top");
        assert ClearUrls.clean(base + "?yclid=1#here").equals(base + "#here");
        for (String s : new String[]{base + "#?utm_id=x", "bank://pay?gclid=x",
                base + "?utm_id=x&X-Amz-Signature=y", base + "?code=x&gclid=y",
                base + "?q=utm_source=x", base + "?gclid=1&%73ig=2"}) {
            assert ClearUrls.clean(s).equals(s);
        }
    }
}
