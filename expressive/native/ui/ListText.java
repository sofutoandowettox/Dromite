package org.chromium.chrome.browser.expressive;

import java.io.*;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** Pure parsing and bounds checks, also exercised by the desktop JVM tests. */
final class ListText {
    static final int LIMIT = 1024 * 1024;
    private static final Pattern PATH = Pattern.compile("[a-zA-Z0-9._+~-]+");
    private static final Pattern HOST = Pattern.compile("(?i)[a-z0-9][-a-z0-9.]*\\.[a-z0-9-]+");
    private static final Pattern OPTIONS =
            Pattern.compile(
                    "(?i)~?(?:3p|1p|third-party|first-party|script|image|stylesheet|font|object|media|xhr|xmlhttprequest|other|important|match-case|css|js|mp4|document|subdocument|frame|websocket)|(?:domain|from|to|method)=[a-zA-Z0-9._~|*-]+");

    static String raw(String text) {
        URI u = URI.create(text.trim());
        boolean page = "github.com".equalsIgnoreCase(u.getRawAuthority());
        if (!"https".equalsIgnoreCase(u.getScheme())
                || (!page && !"raw.githubusercontent.com".equalsIgnoreCase(u.getRawAuthority()))
                || u.getRawQuery() != null
                || u.getRawFragment() != null) throw new IllegalArgumentException();
        String[] parts = u.getRawPath().substring(1).split("/", -1);
        if (parts.length < (page ? 5 : 4)
                || (page && !parts[2].equals("blob") && !parts[2].equals("raw")))
            throw new IllegalArgumentException();
        StringBuilder out = new StringBuilder("https://raw.githubusercontent.com");
        for (int i = 0; i < parts.length; i++) {
            if (page && i == 2) continue;
            String item = parts[i];
            if (!PATH.matcher(item).matches() || item.equals(".") || item.equals(".."))
                throw new IllegalArgumentException();
            out.append('/').append(item);
        }
        return out.toString();
    }

    private int budget = 4 * LIMIT;
    private int bytes;
    final LinkedHashSet<String> rules = new LinkedHashSet<>();
    int skipped;

    void read(InputStream input) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] chunk = new byte[16384];
        for (int n; (n = input.read(chunk)) != -1; ) {
            budget -= n;
            if (budget < 0) throw new IOException("size");
            data.write(chunk, 0, n);
        }
        String text =
                StandardCharsets.UTF_8
                        .newDecoder()
                        .decode(ByteBuffer.wrap(data.toByteArray()))
                        .toString();
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        if (text.indexOf(0) >= 0 || text.trim().startsWith("<")) throw new IOException("format");
        int depth = 0, accepted = 0;
        BufferedReader reader = new BufferedReader(new StringReader(text));
        for (String s; (s = reader.readLine()) != null; ) {
            s = s.trim();
            if (s.startsWith("!#if ")) depth++;
            if (s.startsWith("!#endif")) depth--;
            if (depth < 0) throw new IOException("if");
            if (s.isEmpty() || s.startsWith("!") || s.startsWith("#") || s.startsWith("["))
                continue;
            if (s.startsWith("127.0.0.1") || s.startsWith("0.0.0.0")) {
                String[] fields = s.split("\\s+", 3);
                if (fields.length < 2 || !(fields[0].equals("127.0.0.1") || fields[0].equals("0.0.0.0")) || !HOST.matcher(fields[1]).matches()
                        || fields[1].matches("[0-9.]+") || (fields.length == 3 && !fields[2].startsWith("#"))) {
                    skipped++;
                    continue;
                }
                s = fields[1];
            }
            if (depth != 0
                    || s.length() > 2048
                    || s.contains("#")
                    || s.indexOf(' ') >= 0
                    || s.indexOf('\t') >= 0) {
                skipped++;
                continue;
            }
            if (HOST.matcher(s).matches()) s = "||" + s + "^";
            String base = s.startsWith("@@") ? s.substring(2) : s;
            int pos = base.indexOf('$');
            String pattern = pos < 0 ? base : base.substring(0, pos);
            if (pattern.length() < 3
                    || (pattern.startsWith("/") && pattern.endsWith("/"))
                    || !(pattern.startsWith("||")
                            || pattern.startsWith("|http")
                            || pattern.startsWith("/")
                            || pattern.indexOf('.') >= 0)) {
                skipped++;
                continue;
            }
            if (pos >= 0) {
                boolean ok = true;
                for (String option : base.substring(pos + 1).split(",", -1))
                    if (!OPTIONS.matcher(option).matches()) {
                        ok = false;
                        break;
                    }
                if (!ok) {
                    skipped++;
                    continue;
                }
            }
            accepted++;
            if (rules.add(s)) bytes += s.getBytes(StandardCharsets.UTF_8).length + 1;
            if (bytes > LIMIT || rules.size() > 30000) throw new IOException("size");
        }
        if (depth != 0 || accepted == 0) throw new IOException("empty");
    }

    byte[] encode() {
        return (String.join("\n", rules) + "\n").getBytes(StandardCharsets.UTF_8);
    }
}
