package org.chromium.chrome.browser.expressive;

import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

import org.chromium.chrome.R;

import java.util.*;

public final class Screens implements Application.ActivityLifecycleCallbacks {
    private static boolean installed;

    public static void styleLinkHeader(View header) {
        Theme t = new Theme(header);
        TextView title = header.findViewById(R.id.menu_header_page_title);
        TextView alt = header.findViewById(R.id.menu_header_alt_text);
        if (title != null) title.setTypeface(Typeface.create("sans-serif-medium", 0));
        if (alt != null) alt.setTypeface(Typeface.create("sans-serif-medium", 0));
        int ink = alt == null ? t.ink : alt.getCurrentTextColor();
        int fill = (ink & 0x00ffffff) | 0x11000000;
        int x = header.getPaddingStart(), y = header.getPaddingTop();
        int end = header.getPaddingEnd(), bottom = header.getPaddingBottom();
        header.setBackground(t.ripple(new InsetDrawable(t.pill(fill, 22),
                0, t.px(3), 0, t.px(3))));
        header.setPaddingRelative(x, y, end, bottom);
        t.pressRow(header);
    }

    /** Keep Chromium's query, result announcements and navigation handlers. */
    public static void styleFind(View bar, boolean incognito) {
        Theme t = new Theme(bar);
        EditText query = bar.findViewById(R.id.find_query);
        TextView count = bar.findViewById(R.id.find_status);
        int surface = incognito ? 0xff363143 : t.card;
        int selected = incognito ? 0xff514660 : t.secondary;
        int ink = incognito ? 0xfff3edff : t.ink;
        int accent = incognito ? 0xffddbeff : t.primary;
        boolean rtl = bar.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        query.setTextSize(16);
        query.setLetterSpacing(0f);
        query.setBackground(new InsetDrawable(t.pill(surface, 22), 0, t.px(6), 0, t.px(6)));
        query.setPaddingRelative(t.px(12), 0, t.px(10), 0);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) query.getLayoutParams();
        params.setMarginStart(t.px(9));
        params.setMarginEnd(t.px(5));
        query.setLayoutParams(params);
        count.setTextSize(14);
        count.setTypeface(Typeface.create("sans-serif-medium", 0));
        count.setFontFeatureSettings("tnum");
        count.setPaddingRelative(t.px(3), 0, t.px(3), 0);
        ViewGroup.MarginLayoutParams status = (ViewGroup.MarginLayoutParams) count.getLayoutParams();
        status.setMarginEnd(t.px(4));
        count.setLayoutParams(status);
        View divider = bar.findViewById(R.id.find_separator);
        divider.setVisibility(View.GONE);
        int[] ids = {R.id.find_prev_button, R.id.find_next_button, R.id.close_find_button};
        int[] icons = {Marks.PREVIOUS, Marks.NEXT, Marks.CLOSE};
        for (int i = 0; i < ids.length; ++i) {
            ImageButton button = bar.findViewById(ids[i]);
            int color = i == 2 ? ink : accent;
            button.setImageDrawable(Marks.icon(button, icons[i], 23, color, 0));
            button.setImageTintList(new android.content.res.ColorStateList(
                    new int[][] {{-android.R.attr.state_enabled}, {}},
                    new int[] {(color & 0x00ffffff) | 0x61000000, color}));
            boolean left = (i == 0) != rtl;
            GradientDrawable shape = i == 2 ? t.pill(surface, 22)
                    : left ? t.shape(selected, 22, 6, 6, 22)
                           : t.shape(selected, 6, 22, 22, 6);
            int pad = i == 2 ? 5 : 1;
            int l = button.getPaddingLeft(), r = button.getPaddingRight();
            int top = button.getPaddingTop(), bottom = button.getPaddingBottom();
            button.setBackground(new InsetDrawable(t.ripple(shape),
                    t.px(pad), t.px(7), t.px(pad), t.px(7)));
            button.setPadding(l, top, r, bottom);
            t.press(button);
        }
    }

    public static void install(Context context) {
        Context app = context.getApplicationContext();
        if (installed || !(app instanceof Application)) return;
        ((Application) app).registerActivityLifecycleCallbacks(new Screens());
        installed = true;
    }

    public void onActivityCreated(Activity a, Bundle b) {
        String name = a.getClass().getName();
        int page;
        if (name.endsWith(".settings.SettingsActivity")) page = 1;
        else if (name.endsWith(".history.HistoryActivity")) page = 2;
        else if (name.endsWith(".home.DownloadActivity")) page = 3;
        else return;
        View root = a.getWindow().getDecorView();
        Layout style = new Layout(root, page);
        root.getViewTreeObserver().addOnGlobalLayoutListener(style);
    }

    public void onActivityStarted(Activity a) {}

    public void onActivityResumed(Activity a) {}

    public void onActivityPaused(Activity a) {}

    public void onActivityStopped(Activity a) {}

    public void onActivitySaveInstanceState(Activity a, Bundle b) {}

    public void onActivityDestroyed(Activity a) {}

    private static final class Layout implements ViewTreeObserver.OnGlobalLayoutListener {
        final View root;
        Theme t;
        final Runnable refresh = this::refreshStyle;
        final int page;
        final WeakHashMap<View, Integer> seen = new WeakHashMap<>();
        final Map<String, Integer> labels = new HashMap<>();

        Layout(View root, int page) {
            this.root = root;
            this.page = page;
            t = new Theme(root);
            Theme.watch(refresh);
            labels.put("Dromite Canvas", Marks.PALETTE);
            labels.put("Dromite Pulse", Marks.PULSE);
            if (page != 1) return;
            label(
                    Marks.SEARCH,
                    R.string.search_engine_settings,
                    R.string.site_search_search_engines_header);
            label(Marks.SHIELD, R.string.prefs_privacy_security, R.string.prefs_safety_check);
            label(Marks.WORLD, R.string.default_browser_title);
            label(Marks.LANGUAGE, R.string.language_settings);
            label(Marks.SITE, R.string.prefs_site_settings);
            label(Marks.CODE, R.string.prefs_userscripts_settings);
            label(Marks.ACCESS, R.string.prefs_accessibility);
            label(Marks.CODE, R.string.referers_policy_title);
            label(
                    Marks.WORLD,
                    R.string.allow_custom_tab_intents_title,
                    R.string.uses_separate_storagepartition_for_cct_summary,
                    R.string.third_party_cookies_page_title);
            label(
                    Marks.MASK,
                    R.string.open_external_links_incognito_title,
                    R.string.settings_incognito_tab_lock_title);
            label(Marks.CARD, R.string.can_make_payment_title);
            label(Marks.SHIELD, R.string.do_not_track_title, R.string.gpc_title);
            label(
                    Marks.CLOCK,
                    R.string.history_expire_days_threshold_title,
                    R.string.clear_browsing_data_at_start_title);
            label(
                    Marks.CLOSE,
                    R.string.quick_delete_dialog_title,
                    R.string.open_clear_browsing_data_dialog_button);
            label(Marks.TABS, R.string.tabs_settings_title);
            label(Marks.ADDRESS, R.string.address_bar_settings);
            label(
                    Marks.THEME,
                    R.string.tab_switcher_list_mode_title,
                    R.string.tabgrid_use_icons_title);
            label(Marks.DEVICE, R.string.allow_external_intent_requests_title);
            label(
                    Marks.KEY,
                    R.string.password_manager_settings_title,
                    R.string.password_list_title);
            label(Marks.CARD, R.string.autofill_payment_methods, R.string.menu_payment_methods);
            label(
                    Marks.PIN,
                    R.string.autofill_addresses_settings_title,
                    R.string.menu_addresses_and_more);
            label(Marks.HOME, R.string.options_homepage_title);
            label(Marks.DEVICE, R.string.prefs_useragent_settings);
            label(
                    Marks.PALETTE,
                    R.string.appearance_settings,
                    R.string.ntp_customization_theme_title,
                    R.string.account_section_themes_toggle,
                    R.string.theme_settings);
            label(Marks.INFO, R.string.prefs_about_chrome);
            label(Marks.SAVE, R.string.menu_downloads);
            label(Marks.BELL, R.string.prefs_notifications);
        }

        private void refreshStyle() {
            t = new Theme(root);
            seen.clear();
            root.requestLayout();
        }

        void label(int glyph, int... ids) {
            for (int id : ids) labels.put(root.getResources().getString(id), glyph);
        }

        boolean fresh(View v) {
            return v != null && v.isShown() && seen.put(v, 0) == null;
        }

        void background(View v, Drawable d) {
            int l = v.getPaddingLeft(),
                    r = v.getPaddingRight(),
                    a = v.getPaddingTop(),
                    b = v.getPaddingBottom();
            v.setBackground(d);
            v.setPadding(l, a, r, b);
        }

        void toolbar() {
            ViewGroup bar = root.findViewById(page == 3 ? R.id.download_toolbar : R.id.action_bar);
            if (bar == null) return;
            for (int i = 0; i < bar.getChildCount(); i++) {
                View child = bar.getChildAt(i);
                if (!(child instanceof TextView) || !fresh(child)) continue;
                TextView text = (TextView) child;
                text.setTextSize(24);
                text.setTypeface(Typeface.create("sans-serif-medium", 0));
                text.setTextColor(t.ink);
                text.setCompoundDrawablePadding(t.px(10));
                text.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        Marks.icon(
                                text,
                                page == 2 ? Marks.CLOCK : page == 3 ? Marks.SAVE : Marks.SLIDERS,
                                34,
                                t.onPrimary,
                                t.primary),
                        null,
                        null,
                        null);
                // Render headings at full opacity, including recycled titles.
            }
            for (int id : new int[] {R.id.close_menu_id, R.id.settings_menu_id}) {
                View v = bar.findViewById(id);
                if (!fresh(v)) continue;
                background(v, t.ripple(new InsetDrawable(t.pill(t.secondary, 18), t.px(5))));
                t.press(v);
            }
        }

        void empty() {
            ImageView image = root.findViewById(R.id.empty_state_icon);
            if (!fresh(image)) return;
            image.setImageTintList(null);
            image.setImageDrawable(
                    Marks.icon(
                            image,
                            page == 2 ? Marks.CLOCK : Marks.SAVE,
                            126,
                            t.onPrimary,
                            page == 2 ? t.primary : t.active));
            Marks.pop(image, 45);
            TextView title = root.findViewById(R.id.empty_state_text_title);
            TextView detail = root.findViewById(R.id.empty_state_text_description);
            if (title != null) {
                title.setTextColor(t.ink);
                title.setTextSize(21);
                title.setTypeface(Typeface.create("sans-serif-medium", 0));
                title.setGravity(Gravity.CENTER);
                t.rise(title, 95);
            }
            if (detail != null) {
                detail.setTextColor(t.muted);
                t.rise(detail, 145);
            }
            View holder = (View) image.getParent();
            int gap = page == 2 ? t.px(16) : 0;
            background(holder, new InsetDrawable(t.shape(t.card, 42, 42, 24, 24), gap, 0, gap, 0));
            holder.setPadding(t.px(14) + gap, t.px(21), t.px(14) + gap, t.px(22));
        }

        void preferences(View row, boolean first, boolean last) {
            if (row instanceof TextView) {
                if (fresh(row)) {
                    TextView heading = (TextView) row;
                    heading.setTextColor(t.primary);
                    heading.setTypeface(Typeface.create("sans-serif-medium", 0));
                    heading.setTextSize(17);
                    heading.setPaddingRelative(t.px(22), t.px(18), t.px(16), t.px(8));
                    heading.setLetterSpacing(.012f);
                }
                return;
            }
            TextView title = row.findViewById(android.R.id.title);
            if (title == null) title = row.findViewById(R.id.title);
            if (title == null || title.getText() == null) return;
            String label = title.getText().toString();
            int kind = labels.getOrDefault(label, Marks.SLIDERS);
            String link = t.ru ? "Открывать ссылки в приложениях" : "Open links in other apps";
            boolean external =
                    label.equals(
                                    root.getResources()
                                            .getString(
                                                    R.string.allow_external_intent_requests_title))
                            || label.equals(link);
            if (external) kind = Marks.HANDOFF;
            if (label.equals(FilterPanel.title(root.getContext()))) kind = Marks.BLOCK;
            boolean feature = kind == Marks.PULSE || kind == Marks.BLOCK || label.equals("Dromite Canvas");
            View icon = row.findViewById(android.R.id.icon);
            boolean badge = kind != Marks.SLIDERS && (icon == null || !icon.isShown());
            int key = kind | (first ? 256 : 0) | (last ? 512 : 0) | (feature ? 1024 : 0)
                    | (badge ? 2048 : 0) | (row.isClickable() ? 4096 : 0);
            Integer old = seen.get(row);
            if (old != null && old == key && (!external || label.equals(link))) return;
            seen.put(row, key);
            title.setTextColor(t.ink);
            title.setTypeface(Typeface.create("sans-serif-medium", 0));
            title.setTextSize(feature ? 18 : 16);
            TextView subtitle = row.findViewById(android.R.id.summary);
            if (subtitle != null) {
                subtitle.setTextColor(t.muted);
                subtitle.setTextSize(14);
                subtitle.setLineSpacing(t.px(2), 1f);
            }
            if (external) {
                title.setText(t.ru ? "Открывать ссылки в приложениях" : "Open links in other apps");
                if (subtitle != null)
                    subtitle.setText(
                            t.ru
                                    ? "Разрешает всем сайтам предлагать переход, например в"
                                          + " приложение банка. Приложение может связать переход с"
                                          + " вашей активностью."
                                    : "Let sites request a handoff, for example to a banking app."
                                            + " Apps can link these requests to your browsing.");
            }
            boolean warm =
                    kind == Marks.SHIELD
                            || kind == Marks.KEY
                            || kind == Marks.CARD
                            || kind == Marks.DEVICE
                            || kind == Marks.HANDOFF
                            || kind == Marks.BLOCK
                            || kind == Marks.ACCESS
                            || kind == Marks.PALETTE;
            boolean control = row.findViewById(android.R.id.checkbox) != null
                    || row.findViewById(android.R.id.switch_widget) != null;
            if (row.isClickable() || control) {
                int top = first ? 26 : 5, bottom = last ? 26 : 5;
                int color = feature ? (kind == Marks.PULSE ? t.tertiary : t.secondary) : t.card;
                background(row, t.ripple(new InsetDrawable(t.shape(color, top, top, bottom, bottom),
                        t.px(10), t.px(1), t.px(10), t.px(1))));
                row.setMinimumHeight(t.px(feature ? 76 : 64));
            }
            if (badge) row.setForeground(t.badge(row, kind, warm));
            else if (old != null && (old & 2048) != 0) row.setForeground(null);
            row.setPaddingRelative(t.px(badge ? 64 : 26), row.getPaddingTop(), t.px(22), row.getPaddingBottom());
            if (old == null) t.pressRow(row);
        }

        void settingsLists(View v) {
            if (!(v instanceof ViewGroup) || !v.isShown()) return;
            ViewGroup group = (ViewGroup) v;
            if (group.getId() != R.id.recycler_view) {
                for (int i = group.getChildCount() - 1; i >= 0; i--)
                    settingsLists(group.getChildAt(i));
                return;
            }
            for (int i = 0; i < group.getChildCount(); i++) {
                View row = group.getChildAt(i);
                boolean first = i == 0 || !isSetting(group.getChildAt(i - 1));
                boolean last = i + 1 == group.getChildCount() || !isSetting(group.getChildAt(i + 1));
                if (group instanceof RecyclerView) {
                    RecyclerView list = (RecyclerView) group;
                    int pos = list.getChildAdapterPosition(row);
                    if (pos == RecyclerView.NO_POSITION) continue;
                    if (list.getAdapter() instanceof PreferenceGroupAdapter) {
                        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) list.getAdapter();
                        first = pos == 0 || adapter.getItem(pos - 1) instanceof PreferenceCategory;
                        last = pos + 1 >= adapter.getItemCount()
                                || adapter.getItem(pos + 1) instanceof PreferenceCategory;
                    }
                }
                preferences(row, first, last);
            }
        }

        boolean isSetting(View row) {
            return !(row instanceof TextView) && (row.isClickable()
                    || row.findViewById(android.R.id.switch_widget) != null
                    || row.findViewById(android.R.id.checkbox) != null);
        }

        public void onGlobalLayout() {
            toolbar();
            if (page == 1) {
                View search = root.findViewById(R.id.search_box);
                if (fresh(search)) {
                    background(search, t.ripple(t.pill(t.secondary, 30)));
                    t.pressRow(search);
                }
            } else {
                empty();
                if (page == 3) {
                    View usage = root.findViewById(R.id.download_storage_summary);
                    if (fresh(usage)) {
                        background(
                                usage,
                                new InsetDrawable(
                                        t.shape(t.tertiary, 26, 26, 14, 14),
                                        t.px(14),
                                        t.px(3),
                                        t.px(14),
                                        t.px(3)));
                        ((TextView) usage).setTextColor(t.ink);
                        usage.setPaddingRelative(t.px(26), t.px(10), t.px(22), t.px(10));
                        if (usage.isClickable()) t.pressRow(usage);
                    }
                }
            }
            if (page == 1) {
                View content = root.findViewById(R.id.settings_content);
                if (content != null) settingsLists(content);
                return;
            }
            ViewGroup list =
                    root.findViewById(
                            page == 2
                                    ? R.id.history_page_recycler_view
                                    : R.id.download_home_recycler_view);
            if (list == null || !list.isShown()) return;
            for (int i = 0; i < list.getChildCount(); i++) {
                View row = list.getChildAt(i);
                if (row.isClickable() && row.getHeight() >= t.px(48) && fresh(row)) {
                    background(
                            row,
                            t.ripple(
                                    new InsetDrawable(
                                            t.pill(t.card, 20),
                                            t.px(6),
                                            t.px(2),
                                            t.px(6),
                                            t.px(2))));
                    t.pressRow(row);
                }
            }
        }
    }
}
