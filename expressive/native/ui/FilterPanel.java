package org.chromium.chrome.browser.expressive;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;

import androidx.preference.Preference;

import com.google.android.material.materialswitch.MaterialSwitch;

import org.chromium.base.CommandLine;
import org.chromium.base.ContextUtils;
import org.chromium.chrome.browser.lifetime.ApplicationLifetime;

/** Two network lists, shared by normal and private renderers for the current browser run. */
public final class FilterPanel {
    private static final String KEY = "dromite.network_lists.v1";
    private static final int ADS = 1, PRIVACY = 2, BOTH = ADS | PRIVACY;
    private static int active = BOTH;
    static String activeRevision = "";
    private static final int USER = 4;

    public static boolean cleanLinks() {
        return prefs().getBoolean("dromite.clearurls", false);
    }

    private static int available() {
        return ListImport.revision().isEmpty() ? BOTH : 7;
    }

    static void updateCustom(SharedPreferences.Editor editor, boolean enable) {
        int next = enable ? selected() | USER : selected() & BOTH;
        editor.putInt(KEY, next).putInt(LAST, next == 0 ? BOTH : next);
    }

    private static boolean pending() {
        return selected() != active
                || ((active & USER) != 0 && !activeRevision.equals(ListImport.revision()));
    }

    private static SharedPreferences prefs() {
        return ContextUtils.getAppSharedPreferences();
    }

    private static int selected() {
        return prefs().getInt(KEY, BOTH) & available();
    }

    public static void initialize() {
        active = selected();
        if ((active & USER) != 0) {
            activeRevision = ListImport.revision();
            CommandLine.getInstance()
                    .appendSwitchWithValue("dromite-list-revision", activeRevision);
        }
        ListImport.cleanup();
        CommandLine.getInstance()
                .appendSwitchWithValue("dromite-filter-mask", Integer.toString(active));
    }

    static boolean ru(Context c) {
        return c.getResources().getConfiguration().getLocales().get(0).getLanguage().equals("ru");
    }

    static String title(Context c) {
        return ru(c) ? "Реклама и трекеры" : "Ads and trackers";
    }

    static void summary(Preference pref) {
        boolean ru = ru(pref.getContext());
        pref.setSummary(pending() ? (ru ? "Нужен перезапуск" : "Restart required")
                : active == 0 ? (ru ? "Выключено" : "Off") : null);
    }

    public static void bind(Preference pref, ListImport importer) {
        if (pref == null) return;
        pref.setTitle(title(pref.getContext()));
        summary(pref);
        pref.setOnPreferenceClickListener(
                p -> {
                    new FilterPanel(p, importer);
                    return true;
                });
    }

    private final Context c;
    private final Preference pref;
    private final Dialog sheet;
    private final Theme t;
    private final LinearLayout body;
    private final TextView restart, status;
    private final MaterialSwitch master, ads, privacy, user;
    private int choice = selected();
    private static final String LAST = KEY + ".previous";
    private int previous = choice == 0 ? prefs().getInt(LAST, BOTH) : choice;
    private boolean refreshing;

    private String tr(String russian, String english) {
        return t.ru ? russian : english;
    }

    private TextView text(String str, int size, int color) {
        TextView v = new TextView(c);
        v.setText(str);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }

    private void add(View child, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = t.px(gap);
        body.addView(child, lp);
    }

    private final class Badge {
        final ImageView view = new ImageView(c);
        final android.graphics.drawable.GradientDrawable tile = t.pill(t.card, 22);
        final android.animation.ValueAnimator anim = new android.animation.ValueAnimator();
        final int off, on, size;
        final boolean main;
        float fraction;
        boolean initialized;

        Badge(int icon, boolean main) {
            size = main ? 48 : 40;
            off = Theme.mix(t.surface, t.ink, .09f);
            on = main ? t.primary : t.tertiary;
            view.setScaleType(ImageView.ScaleType.CENTER);
            view.setBackground(tile);
            view.setImageDrawable(Marks.icon(view, icon, main ? 29 : 24, t.ink, 0));
            anim.setDuration(270);
            anim.setInterpolator(new android.view.animation.PathInterpolator(.2f, 0, 0, 1));
            anim.addUpdateListener(a -> paint((float) a.getAnimatedValue()));
            this.main = main;
        }

        void paint(float f) {
            fraction = f;
            tile.setColor(Theme.mix(off, on, f));
            tile.setCornerRadius(t.px(size * (.5f - .19f * f)));
            float pulse = 4 * f * (1 - f);
            view.setScaleX(1 - .12f * pulse);
            view.setScaleY(1 - .12f * pulse);
            view.setRotation(-9 * pulse);
        }

        void set(boolean enabled) {
            float target = enabled ? 1f : 0f;
            view.setColorFilter(enabled ? (main ? t.onPrimary : t.active) : t.muted);
            anim.cancel();
            if (initialized && fraction != target && t.motion()) {
                anim.setFloatValues(fraction, target);
                anim.start();
            } else paint(target);
            initialized = true;
        }
    }

    private MaterialSwitch toggle(int bit, int icon, String name) {
        boolean main = bit == 0;
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(t.px(14), t.px(main ? 14 : 8), t.px(12), t.px(main ? 14 : 8));
        row.setBackground(t.ripple(main ? t.pill(t.secondary, 30)
                : bit == ADS ? t.shape(t.card, 25, 25, 5, 5)
                : bit == PRIVACY ? t.shape(t.card, 5, 5, 25, 25)
                : t.pill(t.card, 24)));
        Badge badge = new Badge(icon, main);
        row.addView(badge.view, t.px(badge.size), t.px(badge.size));
        TextView label = text(name, main ? 19 : 17, t.ink);
        label.setPaddingRelative(t.px(12), 0, t.px(6), 0);
        label.setTypeface(Typeface.create("sans-serif-medium", 0));
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        String detail = main ? tr("Обычные и приватные вкладки", "Regular and private tabs")
                : bit == ADS ? tr("Запросы к рекламным сетям", "Ad network requests")
                : bit == PRIVACY ? tr("Аналитика и отслеживание", "Analytics and tracking")
                : tr("Импортировано правил: ", "Imported rules: ") + ListImport.count();
        LinearLayout captions = new LinearLayout(c);
        captions.setOrientation(LinearLayout.VERTICAL);
        captions.addView(label);
        TextView hint = text(detail, 14, t.muted);
        hint.setPaddingRelative(t.px(12), t.px(3), t.px(6), 0);
        hint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        captions.addView(hint);
        row.addView(captions, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialSwitch sw = new MaterialSwitch(c);
        sw.setContentDescription(name + ", " + detail);
        badge.set(main ? choice != 0 : (choice & bit) != 0);
        sw.setChecked(main ? choice != 0 : (choice & bit) != 0);
        sw.setMinHeight(t.px(48));
        sw.setSwitchMinWidth(t.px(48));
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setTrackTintList(
                new ColorStateList(
                        states, new int[] {t.primary, Theme.mix(t.surface, t.ink, .27f)}));
        sw.setThumbTintList(new ColorStateList(states, new int[] {t.onPrimary, t.muted}));
        row.addView(sw);
        sw.setOnCheckedChangeListener(
                (button, checked) -> {
                    badge.set(checked);
                    if (refreshing) return;
                    if (main) choice = checked ? previous : 0;
                    else choice = checked ? choice | bit : choice & ~bit;
                    if (choice != 0) previous = choice;
                    prefs().edit().putInt(KEY, choice).putInt(LAST, previous).apply();
                    refresh();
                });
        row.setOnClickListener(v -> sw.performClick());
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(row, main ? 16 : bit == PRIVACY ? 3 : 8);
        return sw;
    }

    private FrameLayout button(String title, int icon, String description, Runnable task) {
        TextView v = text(title, 16, t.ink);
        v.setAllCaps(false);
        v.setTypeface(android.os.Build.VERSION.SDK_INT >= 28
                ? Typeface.create(Typeface.SANS_SERIF, 600, false)
                : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setIncludeFontPadding(false);
        v.setLetterSpacing(icon == Marks.DOCUMENT ? .025f : 0f);
        FrameLayout action = new FrameLayout(c) {
            @Override
            public CharSequence getAccessibilityClassName() {
                return Button.class.getName();
            }
        };
        action.setContentDescription(description);
        action.setFocusable(true);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        action.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        v.setMinHeight(t.px(58));
        v.setPadding(t.px(10), t.px(10), t.px(10), t.px(10));
        v.setGravity(Gravity.CENTER);
        if (icon != 0) {
            v.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    Marks.icon(v, icon, 23, t.primary, 0), null, null, null);
            v.setCompoundDrawablePadding(t.px(9));
        }
        action.setOnClickListener(clicked -> {
            sheet.dismiss();
            task.run();
        });
        t.press(action);
        return action;
    }

    private void sources(ListImport importer) {
        FrameLayout github = button(tr("Каталог", "Catalog"), Marks.BRANCH, ListImport.urls().isEmpty()
                ? tr("Каталог и GitHub", "Catalog and GitHub")
                : tr("Каталог и ссылки GitHub", "Catalog and GitHub links"), importer::links);
        FrameLayout file = button(tr("Из TXT", "Import TXT"), Marks.DOCUMENT,
                tr("Импортировать TXT", "Import TXT"), importer::files);
        LinearLayout group = new LinearLayout(c);
        boolean rtl = c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int outside = t.px(40) + t.px(4);
        int width = Math.min(t.px(560), c.getResources().getDisplayMetrics().widthPixels) - outside;
        int need = Math.round(((TextView) github.getChildAt(0)).getPaint().measureText(tr("Каталог", "Import TXT"))) + t.px(65);
        boolean stack = width < 2 * need || c.getResources().getConfiguration().fontScale > 1.15f;
        group.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        group.setBaselineAligned(false);
        for (FrameLayout v : new FrameLayout[] {github, file}) {
            boolean first = v == github;
            boolean left = first != rtl;
            v.setBackground(t.ripple(stack
                    ? first ? t.shape(t.secondary, 26, 26, 6, 6) : t.shape(t.secondary, 6, 6, 26, 26)
                    : left ? t.shape(t.secondary, 29, 7, 7, 29) : t.shape(t.secondary, 7, 29, 29, 7)));
            LinearLayout.LayoutParams lp = stack ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1);
            if (!first) {
                if (stack) lp.topMargin = t.px(4);
                else lp.setMarginStart(t.px(4));
            }
            group.addView(v, lp);
        }
        add(group, 8);
    }

    private void refresh() {
        refreshing = true;
        master.setChecked(choice != 0);
        ads.setChecked((choice & ADS) != 0);
        privacy.setChecked((choice & PRIVACY) != 0);
        if (user != null) user.setChecked((choice & USER) != 0);
        refreshing = false;
        status.setText((pending() ? tr("После перезапуска: ", "After restart: ")
                : tr("Активные группы: ", "Active groups: ")) + Integer.bitCount(choice)
                + " / " + Integer.bitCount(available()));
        boolean show = pending();
        boolean entering = show && restart.getVisibility() == View.GONE;
        restart.setVisibility(show ? View.VISIBLE : View.GONE);
        if (entering && sheet.isShowing()) t.rise(restart, 0);
        summary(pref);
    }

    FilterPanel(Preference preference, ListImport importer) {
        pref = preference;
        c = pref.getContext();
        sheet = new Dialog(c);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        t = new Theme(body);
        body.setPadding(t.px(20), t.px(12), t.px(20), t.px(26));
        ScrollView scroll = new ScrollView(c);
        scroll.setBackground(t.shape(t.surface, 36, 36, 0, 0));
        scroll.setClipToOutline(true);
        scroll.addView(body);
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text(title(c), 25, t.ink);
        heading.setTypeface(Typeface.create("sans-serif-medium", 0));
        top.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView close = new ImageView(c);
        close.setContentDescription(tr("Закрыть", "Close"));
        close.setImageDrawable(Marks.icon(body, Marks.CLOSE, 26, t.ink, 0));
        close.setScaleType(ImageView.ScaleType.CENTER);
        close.setBackground(t.ripple(t.pill(t.card, 24)));
        close.setOnClickListener(v -> sheet.dismiss());
        top.addView(close, t.px(48), t.px(48));
        add(top, 6);
        t.press(close);
        master = toggle(0, Marks.SHIELD, tr("Защита", "Protection"));
        status = text("", 15, t.primary);
        add(status, 16);
        ads = toggle(ADS, Marks.BLOCK, tr("uBlock — реклама", "uBlock Ads"));
        privacy = toggle(PRIVACY, Marks.TRACKER, tr("uBlock — трекеры", "uBlock Privacy"));
        LinearLayout tools = new LinearLayout(c);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.addView(text(tr("Свои списки", "Custom lists"), 15, t.primary),
                new LinearLayout.LayoutParams(0, -2, 1));
        boolean custom = ListImport.count() > 0;
        if (custom) {
            ImageView remove = new ImageView(c);
            remove.setScaleType(ImageView.ScaleType.CENTER);
            remove.setImageDrawable(Marks.icon(remove, Marks.TRASH, 22, t.muted, 0));
            remove.setContentDescription(tr("Удалить свои списки", "Remove custom lists"));
            remove.setBackground(t.ripple(t.pill(t.card, 24)));
            t.press(remove);
            remove.setOnClickListener(v -> {
                sheet.dismiss();
                importer.clear();
            });
            tools.addView(remove, t.px(48), t.px(48));
        }
        add(tools, custom ? 12 : 18);
        user = custom ? toggle(USER, Marks.SLIDERS, tr("Мои фильтры", "My filters")) : null;
        if (custom) {
            if (ListImport.hasFiles()) add(text(ListImport.fileNames().isEmpty()
                    ? tr("Файлы TXT", "TXT files") : ListImport.fileNames(), 14, t.muted), 8);
            for (String url : ListImport.urls().split("\n")) {
                if (!url.isEmpty()) add(text(importer.label(url), 14, t.muted), 6);
            }
        }
        sources(importer);
        MaterialSwitch clean = new MaterialSwitch(c);
        clean.setText(tr("ClearURLs\nУбирать метки из ссылок", "ClearURLs\nStrip tracking parameters"));
        clean.setTextColor(t.ink);
        clean.setTextSize(16);
        clean.setChecked(cleanLinks());
        clean.setPaddingRelative(t.px(16), t.px(12), t.px(14), t.px(12));
        clean.setBackground(t.ripple(t.pill(t.card, 24)));
        clean.setOnCheckedChangeListener((v, on) ->
                prefs().edit().putBoolean("dromite.clearurls", on).apply());
        clean.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        clean.setMinWidth(0);
        add(clean, 16);
        restart = text(tr("Перезапустить и применить", "Restart to apply"), 16, t.onPrimary);
        restart.setTypeface(Typeface.create("sans-serif-medium", 0));
        restart.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        t.press(restart);
        restart.setBackground(t.ripple(t.pill(t.primary, 30)));
        restart.setGravity(Gravity.CENTER);
        restart.setMinHeight(t.px(56));
        restart.setOnClickListener(
                v ->
                        new AlertDialog.Builder(c)
                                .setTitle(tr("Применить изменения?", "Apply changes?"))
                                .setMessage(
                                        tr(
                                                "Dromite перезапустится. Несохранённые данные в"
                                                        + " формах могут потеряться.",
                                                "Dromite will restart. Unsaved form entries may be"
                                                        + " lost."))
                                .setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(
                                        tr("Перезапустить", "Restart"),
                                        (d, w) -> {
                                            sheet.dismiss();
                                            ApplicationLifetime.terminate(true);
                                        })
                                .show());
        add(restart, 16);
        refresh();
        sheet.setContentView(scroll);
        sheet.setCanceledOnTouchOutside(true);
        Window window = sheet.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setLayout(Math.min(t.px(560), c.getResources().getDisplayMetrics().widthPixels), -2);
        sheet.show();
        if (t.motion()) {
            scroll.setTranslationY(t.px(36));
            scroll.setScaleX(.965f);
            scroll.setAlpha(.55f);
            scroll.animate().translationY(0).scaleX(1).alpha(1)
                    .setDuration(310)
                    .setInterpolator(new android.view.animation.PathInterpolator(.16f, .92f, .22f, 1))
                    .start();
        }
    }
}
