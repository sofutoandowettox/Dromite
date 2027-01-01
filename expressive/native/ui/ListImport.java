package org.chromium.chrome.browser.expressive;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.widget.*;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;

import org.chromium.base.*;
import org.chromium.base.task.*;

import java.io.*;
import java.net.URL;
import java.util.*;

import javax.net.ssl.HttpsURLConnection;

/** One immutable snapshot per edit. Existing renderer mappings remain valid. */
public final class ListImport {
    private static final String REV = "dromite.user.rev",
            URLS = "dromite.user.urls",
            COUNT = "dromite.user.count",
            LOCAL = "dromite.user.local";

    private static final SharedPreferences prefs() {
        return ContextUtils.getAppSharedPreferences();
    }

    static String revision() {
        return prefs().getString(REV, "");
    }

    static void cleanup() {
        String old = prefs().getString("dromite.old", "");
        if (!old.isEmpty() && !old.equals(revision())) {
            PostTask.postTask(TaskTraits.USER_VISIBLE_MAY_BLOCK, () -> discard(old));
            prefs().edit().remove("dromite.old").apply();
        }
    }

    static int count() {
        return prefs().getInt(COUNT, 0);
    }

    static String urls() {
        return prefs().getString(URLS, "");
    }

    private final Fragment owner;
    private final ActivityResultLauncher<String[]> picker;
    private Preference preference;
    private boolean busy;

    public ListImport(Fragment fragment) {
        owner = fragment;
        picker =
                fragment.registerForActivityResult(
                        new ActivityResultContracts.OpenMultipleDocuments(),
                        uris -> {
                            if (!uris.isEmpty()) load(uris, null);
                            else reopen();
                        });
    }

    public void bind(Preference p) {
        preference = p;
        FilterPanel.bind(p, this);
    }

    private Context context() {
        return owner.requireContext();
    }

    private boolean ready() {
        return owner.isResumed() && preference != null;
    }

    private String tr(String ru, String en) {
        return FilterPanel.ru(context()) ? ru : en;
    }

    private void reopen() {
        if (owner.isAdded() && preference != null) new FilterPanel(preference, this);
    }

    private void notice(String msg) {
        Toast.makeText(context(), msg, Toast.LENGTH_LONG).show();
    }

    void files() {
        try {
            picker.launch(new String[] {"text/*", "application/octet-stream"});
        } catch (ActivityNotFoundException ex) {
            notice(tr("Выбор файлов недоступен", "File picker unavailable"));
        }
    }

    static String fileNames() {
        return prefs().getString("dromite.user.names", "");
    }

    private static String displayName(Context context, Uri uri) {
        String column = android.provider.OpenableColumns.DISPLAY_NAME;
        try (android.database.Cursor cursor = context.getContentResolver().query(
                uri, new String[]{column}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.isEmpty() && name.length() <= 128)
                    return name.replaceAll("[\\p{Cc}\\p{Cf}]", "");
            }
        } catch (RuntimeException ignored) {
            // Some document providers only support opening streams.
        }
        return "TXT";
    }

    static boolean hasFiles() { return prefs().getInt(LOCAL, 0) > 1; }

    private static final String ADAWAY = "https://raw.githubusercontent.com/AdAway/adaway.github.io/master/hosts.txt";
    private static final String EASYPRIVACY = "https://raw.githubusercontent.com/easylist/easylist/master/easyprivacy/easyprivacy_trackingservers_thirdparty.txt";

    String label(String url) {
        if (url.equals(ADAWAY)) return tr("AdAway — мобильная реклама", "AdAway — mobile ads");
        if (url.equals(EASYPRIVACY)) return tr("EasyPrivacy — сторонние серверы", "EasyPrivacy — third-party servers");
        return url.replace("https://raw.githubusercontent.com/", "");
    }

    void links() {
        EditText input = new EditText(context());
        input.setMinLines(2);
        input.setMaxLines(7);
        input.setHint("https://github.com/…/blob/main/filters.txt");
        LinearLayout form = new LinearLayout(context());
        form.setOrientation(LinearLayout.VERTICAL);
        Theme t = new Theme(form);
        int pad = t.px(20);
        form.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(context());
        title.setText(tr("Каталог фильтров", "Filter catalog"));
        title.setTextSize(24);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        title.setTextColor(t.ink);
        title.setPadding(0, 0, 0, pad);
        form.addView(title);
        Set<String> selected = new LinkedHashSet<>(Arrays.asList(urls().split("\n")));
        Set<String> catalog = new LinkedHashSet<>(Arrays.asList(ADAWAY, EASYPRIVACY));
        catalog.addAll(selected);
        catalog.remove("");
        Map<String, CheckBox> boxes = new LinkedHashMap<>();
        for (String url : catalog) {
            CheckBox box = new CheckBox(context());
            box.setText(label(url));
            box.setChecked(selected.contains(url));
            boxes.put(url, box);
            box.setTextSize(16);
            box.setTextColor(t.ink);
            box.setMinHeight(t.px(62));
            box.setPaddingRelative(t.px(12), t.px(10), t.px(12), t.px(10));
            box.setButtonTintList(android.content.res.ColorStateList.valueOf(t.primary));
            box.setOnCheckedChangeListener((v, checked) ->
                    v.setBackground(t.ripple(t.pill(checked ? t.secondary : t.card, checked ? 24 : 12))));
            box.setBackground(t.ripple(t.pill(box.isChecked() ? t.secondary : t.card, box.isChecked() ? 24 : 12)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = t.px(4);
            form.addView(box, lp);
        }
        TextView caption = new TextView(context());
        caption.setText(tr("GitHub, до 6 источников, по одному в строке",
                "GitHub, up to 6 sources, one per line"));
        caption.setTextColor(t.primary);
        caption.setTextSize(14);
        caption.setPadding(0, pad, 0, t.px(8));
        form.addView(caption);
        input.setBackground(t.pill(t.card, 20));
        input.setTextColor(t.ink);
        input.setHintTextColor(t.muted);
        input.setPadding(pad, pad, pad, pad);
        form.addView(input);
        ScrollView scroll = new ScrollView(context());
        scroll.addView(form);
        input.setTextSize(15);
        input.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT
                        | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        android.app.Dialog d = new android.app.Dialog(context());
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout actions = new LinearLayout(context());
        TextView back = new TextView(context()), loadButton = new TextView(context());
        back.setText(android.R.string.cancel);
        loadButton.setText(tr("Загрузить", "Load"));
        for (TextView button : new TextView[]{back, loadButton}) {
            button.setTextSize(16);
            button.setGravity(android.view.Gravity.CENTER);
            button.setMinHeight(t.px(54));
            button.setTextColor(button == back ? t.primary : t.onPrimary);
            button.setBackground(t.ripple(t.pill(button == back ? t.card : t.primary, 27)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (button == loadButton) lp.setMarginStart(t.px(8));
            actions.addView(button, lp);
            t.press(button);
        }
        actions.setPadding(0, pad, 0, 0);
        form.addView(actions);
        scroll.setBackground(t.shape(t.surface, 34, 34, 0, 0));
        scroll.setClipToOutline(true);
        d.setContentView(scroll);
        android.view.Window window = d.getWindow();
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        window.setGravity(android.view.Gravity.BOTTOM);
        window.setLayout(Math.min(t.px(560), context().getResources().getDisplayMetrics().widthPixels), -2);
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        d.setOnCancelListener(v -> reopen());
        back.setOnClickListener(v -> d.cancel());
        d.show();
        t.rise(scroll, 0);
        loadButton
                .setOnClickListener(
                        v -> {
                            Set<String> normalized = new LinkedHashSet<>();
                            for (Map.Entry<String, CheckBox> item : boxes.entrySet())
                                if (item.getValue().isChecked()) normalized.add(item.getKey());
                            try {
                                for (String s : input.getText().toString().split("\n"))
                                    if (!s.trim().isEmpty()) normalized.add(ListText.raw(s));
                                if ((normalized.isEmpty() && urls().isEmpty()) || normalized.size() > 6)
                                    throw new IllegalArgumentException();
                            } catch (RuntimeException e) {
                                input.setError(
                                        tr(
                                                "Проверьте ссылки на файлы GitHub",
                                                "Check GitHub file links"));
                                return;
                            }
                            d.dismiss();
                            load(Collections.emptyList(), String.join("\n", normalized));
                        });
    }

    private static File cache(String rev) {
        return new File(PathUtils.getDataDirectory(), "dromite-" + UUID.fromString(rev) + ".v1.dat");
    }

    // ChromeTabbedActivity may be recreated. Schedule migration once per process,
    // after native startup, and never wait for it on the first navigation.
    private static boolean migrationScheduled;
    public static void prepareLegacyCache() {
        String rev = FilterPanel.activeRevision;
        if (migrationScheduled || rev.isEmpty()) return;
        migrationScheduled = true;
        PostTask.postTask(TaskTraits.USER_VISIBLE_MAY_BLOCK, () -> {
            if (cache(rev).isFile()) return;
            try (RandomAccessFile in = new RandomAccessFile(file(rev), "r")) {
                long size = in.length();
                if (size <= 0 || size > ListText.LIMIT) return;
                byte[] data = new byte[(int) size];
                in.readFully(data);
                compile(rev, data);
            } catch (IOException ignored) {
                // Older revisions still work without a compiled cache.
            }
        });
    }

    private static void discard(String rev) {
        file(rev).delete();
        cache(rev).delete();
    }

    private static void compile(String rev, byte[] data) {
        File tmp = new File(cache(rev).getPath() + ".tmp");
        try {
            try (android.os.ParcelFileDescriptor out = android.os.ParcelFileDescriptor.open(tmp,
                    android.os.ParcelFileDescriptor.MODE_CREATE
                    | android.os.ParcelFileDescriptor.MODE_WRITE_ONLY
                    | android.os.ParcelFileDescriptor.MODE_TRUNCATE)) {
                if (!org.chromium.chrome.browser.about_settings.AboutSettingsBridge
                        .compileDromiteLists(new String(data, java.nio.charset.StandardCharsets.UTF_8),
                                out.getFd())) return;
            }
            if (!tmp.renameTo(cache(rev))) return;
        } catch (IOException ignored) {
            // Renderer can still parse the original file.
        } finally {
            tmp.delete();
        }
    }

    private static File file(String rev) {
        return new File(PathUtils.getDataDirectory(), "dromite-" + UUID.fromString(rev) + ".txt");
    }

    private static void download(String link, ListText list) throws IOException {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(ListText.raw(link)).openConnection();
        try {
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("Accept", "text/plain");
            if (conn.getResponseCode() != 200) throw new IOException("http");
            try (InputStream in = conn.getInputStream()) {
                list.read(in);
            }
        } finally {
            conn.disconnect();
        }
    }

    private static void keepPart(ListText list, String rev, boolean local) throws IOException {
        if (rev.isEmpty()) return;
        int split = prefs().getInt(LOCAL, 0);
        if (split == 1) split = 0;
        File f = file(rev);
        int size = (int) f.length();
        if (split < 0 || split > size || size <= 0 || size > ListText.LIMIT)
            throw new IOException();
        int n = local ? split : size - split;
        if (n == 0) return;
        byte[] buffer = new byte[n];
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            r.seek(local ? 0 : split);
            r.readFully(buffer);
        }
        list.read(new ByteArrayInputStream(buffer));
    }

    private void load(List<Uri> uris, String links) {
        if (busy || preference == null) return;
        if (uris.size() > 6) {
            notice(tr("Не более 6 файлов", "Up to 6 files"));
            return;
        }
        busy = true;
        preference.setEnabled(false);
        preference.setSummary(tr("Чтение списков…", "Reading lists…"));
        Context app = context().getApplicationContext();
        String old = revision();
        String sources = links == null ? urls() : links;
        PostTask.postTask(
                TaskTraits.USER_VISIBLE_MAY_BLOCK,
                () -> {
                    try {
                        ListText list = new ListText();
                        List<String> names = new ArrayList<>();
                        if (links != null) keepPart(list, old, true);
                        else
                            for (Uri uri : uris) {
                                if (!"content".equals(uri.getScheme())) throw new IOException();
                                names.add(displayName(app, uri));
                                try (InputStream in =
                                        app.getContentResolver().openInputStream(uri)) {
                                    if (in == null) throw new IOException();
                                    list.read(in);
                                }
                            }
                        int split = list.rules.isEmpty() ? 0 : list.encode().length;
                        if (links == null) keepPart(list, old, false);
                        else if (!links.isEmpty()) for (String link : links.split("\n")) download(link, list);
                        byte[] data = list.rules.isEmpty() ? new byte[0] : list.encode();
                        int count = list.rules.size(), skipped = list.skipped;
                        PostTask.postTask(
                                TaskTraits.UI_DEFAULT,
                                () -> {
                                    finish();
                                    if (!ready() || !old.equals(revision())) return;
                                    boolean replacing = links == null
                                            ? prefs().getInt(LOCAL, 0) > 1 : !urls().isEmpty();
                                    String source = "".equals(links)
                                            ? tr("Удалить списки GitHub?", "Remove GitHub lists?")
                                            : links == null
                                            ? replacing ? tr("Заменить файлы TXT?", "Replace TXT files?")
                                                    : tr("Добавить файлы TXT?", "Add TXT files?")
                                            : replacing ? tr("Заменить списки GitHub?", "Replace GitHub lists?")
                                                    : tr("Добавить списки GitHub?", "Add GitHub lists?");
                                    new AlertDialog.Builder(context())
                                            .setTitle(source)
                                            .setMessage(tr("Всего строк: ", "Total lines: ") + count
                                                    + (skipped == 0 ? "" : tr("\nПропущено: ", "\nSkipped: ") + skipped)
                                                    + tr("\nТолько сетевые правила и исключения.",
                                                            "\nNetwork rules and exceptions only."))
                                            .setNegativeButton(android.R.string.cancel, null)
                                            .setPositiveButton(
                                                    tr("Применить", "Apply"),
                                                    (d, w) ->
                                                            save(old, data, split, count, sources,
                                                                    links == null ? String.join("\n", names) : fileNames()))
                                            .show();
                                });
                    } catch (IOException | RuntimeException ex) {
                        failure();
                    }
                });
    }

    private void finish() {
        busy = false;
        if (preference != null) {
            preference.setEnabled(true);
            FilterPanel.summary(preference);
        }
    }

    private void failure() {
        PostTask.postTask(
                TaskTraits.UI_DEFAULT,
                () -> {
                    finish();
                    if (owner.isAdded())
                        notice(
                                tr(
                                        "Не удалось прочитать список. Проверьте сеть, формат UTF-8"
                                            + " и лимит 1 МиБ или 30 000 строк.",
                                        "Could not read list. Check network, UTF-8 text and the 1"
                                            + " MiB or 30,000 line limit."));
                });
    }

    private void save(String old, byte[] data, int split, int count, String sources, String names) {
        if (busy || !old.equals(revision())) return;
        busy = true;
        preference.setEnabled(false);
        PostTask.postTask(
                TaskTraits.USER_VISIBLE_MAY_BLOCK,
                () -> {
                    String id = count == 0 ? "" : UUID.randomUUID().toString();
                    try {
                        if (count != 0)
                            try (FileOutputStream out = new FileOutputStream(file(id))) {
                                out.write(data);
                                out.getFD().sync();
                            }
                        if (count != 0) compile(id, data);
                        if (!old.equals(revision())) {
                            if (count != 0) discard(id);
                            throw new IOException();
                        }
                        SharedPreferences.Editor e =
                                prefs().edit()
                                        .putString(REV, id)
                                        .putString(URLS, sources)
                                        .putString("dromite.user.names", names)
                                        .putInt(COUNT, count)
                                        .putInt(LOCAL, split);
                        if (!old.isEmpty() && old.equals(FilterPanel.activeRevision))
                            e.putString("dromite.old", old);
                        FilterPanel.updateCustom(e, count != 0);
                        if (!e.commit()) throw new IOException();
                        if (!old.isEmpty() && !old.equals(FilterPanel.activeRevision))
                            discard(old);
                        PostTask.postTask(
                                TaskTraits.UI_DEFAULT,
                                () -> {
                                    finish();
                                    if (ready()) reopen();
                                });
                    } catch (IOException | RuntimeException ex) {
                        failure();
                    }
                });
    }

    void clear() {
        new AlertDialog.Builder(context())
                .setTitle(tr("Удалить свои списки?", "Remove custom lists?"))
                .setMessage(tr("Встроенные списки останутся.", "Built-in lists will be kept."))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(
                        tr("Удалить", "Remove"), (d, w) -> save(revision(), new byte[0], 0, 0, "", ""))
                .show();
    }
}
