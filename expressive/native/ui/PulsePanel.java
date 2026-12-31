package org.chromium.chrome.browser.expressive;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import androidx.preference.Preference;
import com.google.android.material.materialswitch.MaterialSwitch;
import org.chromium.chrome.browser.tab.Tab;
import org.chromium.chrome.browser.tabmodel.TabModel;
import org.chromium.content_public.browser.WebContents;

/** The panel only reads normal tabs from the most recently resumed phone window. */
public final class PulsePanel {
    private final Context c;
    private final Theme t;
    private final LinearLayout body;
    private final Dialog sheet;
    private final TextView[] profiles = new TextView[3];
    private final MaterialSwitch release;
    private final Preference pref;
    private final String[] names;

    private String tr(String ru, String en) { return t.ru ? ru : en; }
    private int dp(int n) { return t.px(n); }
    private static String[] labels(boolean ru) {
        return ru ? new String[]{"Баланс", "Экономия", "Производительность"}
                  : new String[]{"Balanced", "Battery saver", "Performance"};
    }

    public static void bind(Preference p) {
        if (p == null) return;
        boolean ru = p.getContext().getResources().getConfiguration().getLocales()
                .get(0).getLanguage().equals("ru");
        p.setSummary(labels(ru)[Pulse.mode()]);
        p.setOnPreferenceClickListener(pref -> {
            new PulsePanel(pref);
            return true;
        });
    }

    private TextView text(String title, int size, int color) {
        TextView v = new TextView(c);
        v.setText(title);
        v.setTextSize(size);
        v.setTextColor(color);
        if (size >= 16) v.setTypeface(Typeface.create("sans-serif-medium", 0));
        v.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        return v;
    }

    private void add(View child, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(gap);
        body.addView(child, lp);
    }

    private PulsePanel(Preference preference) {
        pref = preference;
        c = pref.getContext();
        sheet = new Dialog(c);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body = new LinearLayout(c);
        t = new Theme(body);
        names = labels(t.ru);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(14), dp(18), dp(24));
        body.setBackground(t.shape(t.surface, 32, 32, 0, 0));

        LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Dromite Pulse", 23, t.ink);
        title.setCompoundDrawablePadding(dp(10));
        title.setCompoundDrawablesRelativeWithIntrinsicBounds(
                Marks.icon(title, Marks.PULSE, 36, t.onPrimary, t.primary), null, null, null);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView close = new ImageView(c);
        close.setContentDescription(c.getString(android.R.string.ok));
        close.setImageDrawable(Marks.icon(close, Marks.CHECK, 22, t.primary, 0));
        close.setScaleType(ImageView.ScaleType.CENTER);
        close.setBackground(t.ripple(t.pill(t.secondary, 24)));
        close.setOnClickListener(v -> sheet.dismiss());
        header.addView(close, dp(48), dp(48));
        add(header, 0);

        boolean saver = Pulse.batterySaver(c);
        String[] detail = {
            saver ? tr("5 мин при экономии заряда Android", "5 min while Android Battery Saver is on")
                  : tr("Через 15 мин в фоне", "After 15 min in the background"),
            tr("Через 5 мин в фоне", "After 5 min in the background"),
            tr("Без заморозки Pulse", "No Pulse freezing")
        };
        add(text(tr("Заморозка вкладок", "Tab freezing"), 15, t.primary), 16);
        for (int i = 0; i < profiles.length; i++) {
            int id = i;
            TextView row = profiles[i] = text(names[i], 16, t.ink);
            android.text.SpannableString label = new android.text.SpannableString(names[i] + "\n" + detail[i]);
            label.setSpan(new android.text.style.RelativeSizeSpan(.84f), names[i].length() + 1,
                    label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            row.setText(label);
            row.setMinHeight(dp(66));
            row.setPaddingRelative(dp(17), dp(10), dp(15), dp(10));
            row.setCompoundDrawablePadding(dp(12));
            row.setOnClickListener(v -> {
                if (Pulse.mode() != id) {
                    Pulse.configure(id, Pulse.releaseEnabled());
                    paint();
                }
            });
            t.pressRow(row);
            add(row, i == 0 ? 9 : 3);
        }

        release = new MaterialSwitch(c);
        release.setText(tr("Выгружать тяжёлые вкладки", "Unload heavy tabs"));
        release.setPaddingRelative(dp(14), dp(8), dp(12), dp(8));
        release.setTextColor(t.ink);
        release.setTextSize(15);
        release.setSwitchPadding(dp(8));
        release.setMinHeight(dp(56));
        release.setBackground(t.ripple(t.pill(t.card, 21)));
        release.setChecked(Pulse.releaseEnabled());
        release.setOnCheckedChangeListener((v, on) -> Pulse.configure(Pulse.mode(), on));
        add(release, 14);
        add(text(tr("При нехватке памяти после 30 мин в фоне, от 96 МиБ. Страница загрузится заново, несохранённые данные могут пропасть.",
                    "Under memory pressure after 30 min in the background, from 96 MiB. Pages reload and unsaved content may be lost."), 13, t.muted), 8);
        paint();
        add(text(tr("Память вкладок", "Tab memory"), 15, t.primary), 18);
        Pulse pulse = Pulse.latest();
        TabModel tabs = pulse == null ? null : pulse.model();
        if (tabs == null || tabs.getCount() == 0) {
            add(text(tr("Нет доступных обычных вкладок", "No regular tabs available"), 14, t.muted), 10);
        } else {
            add(text(tr("Нажмите на вкладку для оценки памяти", "Tap a tab to estimate memory"), 13, t.muted), 4);
            LinearLayout rows = new LinearLayout(c);
            rows.setOrientation(LinearLayout.VERTICAL);
            add(rows, 5);
            // Keep construction bounded even with thousands of restored tabs.
            int start = Math.max(0, tabs.index());
            TextView more = text(tr("Показать ещё", "Show more"), 15, t.primary);
            more.setGravity(Gravity.CENTER);
            more.setMinHeight(dp(48));
            int[] next = {0};
            int total = tabs.getCount();
            Runnable append = () -> {
                if (pulse.model() != tabs || tabs.getCount() != total) {
                    more.setVisibility(View.GONE);
                    return;
                }
                int end = Math.min(total, next[0] + 8);
                while (next[0] < end) {
                    Tab tab = tabs.getTabAt((start + next[0]++) % total);
                    if (tab == null || tab.isDestroyed() || tab.isOffTheRecord()) continue;
                    addTab(rows, pulse, tabs, tab);
                }
                if (next[0] == total) more.setVisibility(View.GONE);
            };
            more.setOnClickListener(v -> append.run());
            add(more, 4);
            append.run();
        }
        ScrollView scroll = new ScrollView(c);
        scroll.addView(body, -1, -2);
        sheet.setContentView(scroll);
        sheet.setCanceledOnTouchOutside(true);
        Window window = sheet.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setLayout(Math.min(dp(540), c.getResources().getDisplayMetrics().widthPixels), -2);
        sheet.show();
        t.rise(scroll, 0);
    }

    private void paint() {
        int mode = Pulse.mode();
        pref.setSummary(names[mode]);
        release.setEnabled(mode != PulsePolicy.PERFORMANCE);
        release.setAlpha(release.isEnabled() ? 1f : .5f);
        for (int i = 0; i < profiles.length; i++) {
            TextView row = profiles[i];
            boolean selected = i == mode;
            int color = selected ? t.onPrimary : t.ink;
            int top = i == 0 || selected ? 23 : 7;
            int bottom = i == 2 || selected ? 23 : 7;
            row.setSelected(selected);
            row.setTextColor(color);
            row.setBackground(t.ripple(t.shape(selected ? t.primary : t.card, top, top, bottom, bottom)));
            int kind = i == 0 ? Marks.SLIDERS : i == 1 ? Marks.CLOCK : Marks.PULSE;
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(Marks.icon(row, kind, 23, color, 0),
                    null, selected ? Marks.icon(row, Marks.CHECK, 22, color, 0) : null, null);
        }
    }

    private void addTab(LinearLayout rows, Pulse pulse, TabModel tabs, Tab tab) {
        WebContents wc = tab.getWebContents();
        int state = Pulse.state(tab);
        boolean measurable = Pulse.normal(tab) && wc != null && !wc.isDestroyed() && state != Pulse.DISCARDED;
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(13), dp(8), dp(13), dp(8));
        row.setMinimumHeight(dp(52));
        row.setBackground(t.ripple(t.pill(t.card, 17)));
        TextView title = text(tab.getTitle(), 14, t.ink);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView size = text(measurable ? tr("Замер", "Measure") : "—", 13, t.primary);
        size.setPaddingRelative(dp(9), 0, 0, 0);
        size.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        row.addView(size);
        if (state == Pulse.FROZEN) {
            title.setCompoundDrawablePadding(dp(7));
            title.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    Marks.icon(title, Marks.CLOCK, 17, t.active, 0), null, null, null);
            title.setContentDescription(tr("Заморожено: ", "Frozen: ") + tab.getTitle());
        }
        if (measurable) row.setOnClickListener(v -> {
            if (pulse.model() != tabs || !Pulse.normal(tab) || tab.getWebContents() != wc
                    || wc.isDestroyed()) { size.setText("—"); return; }
            row.setEnabled(false);
            size.setText("…");
            tab.getMemoryUsageBytes(bytes -> {
                if (!sheet.isShowing()) return;
                row.setEnabled(true);
                boolean valid = bytes > 0 && pulse.model() == tabs && Pulse.normal(tab)
                        && tab.getWebContents() == wc && !wc.isDestroyed();
                size.setText(valid ? String.format(java.util.Locale.getDefault(), "%.1f %s",
                        (double) bytes / PulsePolicy.MIB, tr("МиБ", "MiB")) : "—");
            });
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(3);
        rows.addView(row, lp);
    }
}
