package org.chromium.chrome.browser.expressive;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import androidx.preference.Preference;
import com.google.android.material.materialswitch.MaterialSwitch;

/** Preview locally. Only the explicit Done action changes browser preferences. */
public final class StylePanel {
    public static void bind(Preference pref) {
        if (pref == null) return;
        pref.setTitle("Dromite Canvas");
        pref.setOnPreferenceClickListener(p -> {
            new StylePanel(p.getContext()).show();
            return true;
        });
    }

    private final Context c;
    private final Dialog dialog;
    private final Theme base;
    private final LinearLayout body, preview;
    private final TextView sample, done;
    private final ImageView emblem;
    private final TextView[][] rows = {new TextView[5], new TextView[3], new TextView[3]};
    private final MaterialSwitch[] switches = new MaterialSwitch[5];
    private final int[] flags = {StyleOptions.CLOCK, StyleOptions.DIAL, StyleOptions.SEARCH, StyleOptions.BOOKMARKS, StyleOptions.DOWNLOADS};
    private StyleOptions draft = Theme.current();
    private boolean syncing;
    private final MaterialSwitch wallpaper;
    private int lastPalette = 1;

    private String tr(String ru, String en) { return base.ru ? ru : en; }
    private int px(float n) { return base.px(n); }
    private LinearLayout line() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private TextView text(String label, int size) {
        TextView v = new TextView(c);
        v.setText(label);
        v.setGravity(Gravity.CENTER);
        v.setTextColor(base.ink);
        v.setTypeface(Typeface.create("sans-serif-medium", 0));
        v.setTextSize(size);
        v.setPadding(px(4), px(6), px(4), px(6));
        return v;
    }
    private void add(View child, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(gap);
        body.addView(child, lp);
    }
    private void heading(String label) {
        TextView title = text(label, 15);
        title.setGravity(Gravity.START);
        title.setTextColor(base.primary);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        add(title, 12);
    }
    private void weighted(LinearLayout line, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        if (line.getChildCount() != 0) lp.setMarginStart(px(5));
        line.addView(v, lp);
    }

    private StylePanel(Context context) {
        c = context;
        dialog = new Dialog(c);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body = line();
        body.setOrientation(LinearLayout.VERTICAL);
        base = new Theme(body);
        body.setPadding(px(18), px(14), px(18), px(22));
        body.setBackground(base.shape(base.surface, 32, 32, 0, 0));
        LinearLayout top = line();
        TextView title = text("Dromite Canvas", 22);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        weighted(top, title);
        ImageView close = new ImageView(c);
        close.setContentDescription(c.getString(android.R.string.cancel));
        close.setScaleType(ImageView.ScaleType.CENTER);
        close.setImageDrawable(Marks.icon(close, Marks.CLOSE, 23, base.ink, 0));
        close.setBackground(base.ripple(base.pill(base.card, 24)));
        close.setOnClickListener(v -> dialog.dismiss());
        top.addView(close, px(48), px(48));
        add(top, 0);

        preview = line();
        preview.setPadding(px(10), px(10), px(10), px(10));
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        emblem = new ImageView(c);
        emblem.setScaleType(ImageView.ScaleType.CENTER);
        preview.addView(emblem, px(52), px(52));
        sample = text("Dromite", 18);
        sample.setMinHeight(px(52));
        weighted(preview, sample);
        add(preview, 14);

        heading(tr("Готовые стили", "Presets"));
        String[] names = base.ru ? new String[]{"Лотос", "Лес", "Фокус"} : new String[]{"Lotus", "Forest", "Focus"};
        int[] styles = {1 | (2 << 3), 2 | (1 << 5), 4 | (1 << 3) | (1 << 5)
                | StyleOptions.CLOCK | StyleOptions.DOWNLOADS};
        LinearLayout presets = line();
        for (int i = 0; i < styles.length; i++) {
            StyleOptions option = new StyleOptions(styles[i]);
            Theme colors = new Theme(body, option);
            TextView tile = text(names[i], 15);
            tile.setMinHeight(px(54));
            tile.setTextColor(colors.onPrimary);
            tile.setBackground(colors.ripple(colors.pill(colors.primary, 20)));
            tile.setOnClickListener(v -> {
                draft = option;
                refresh(true);
            });
            weighted(presets, tile);
        }
        add(presets, 5);
        heading(tr("Цвета Material", "Material colors"));
        MaterialSwitch dynamic = new MaterialSwitch(c);
        dynamic.setText(android.os.Build.VERSION.SDK_INT >= 31
                ? tr("Цвета телефона и обоев", "Phone and wallpaper colors")
                : tr("Стандартные цвета", "Default colors"));
        dynamic.setTextColor(base.ink);
        dynamic.setTextSize(16);
        dynamic.setMinHeight(px(58));
        dynamic.setPaddingRelative(px(16), 0, px(14), 0);
        dynamic.setBackground(base.ripple(base.pill(base.secondary, 24)));
        dynamic.setOnCheckedChangeListener((v, on) -> {
            if (syncing) return;
            draft = new StyleOptions((draft.encode() & ~7) | (on ? 0 : lastPalette));
            refresh(true);
        });
        wallpaper = dynamic;
        add(dynamic, 6);
        heading(tr("Свой цвет", "Custom color"));
        group(0, base.ru ? new String[]{"Системная","Сирень","Мята","Закат","Океан"}
                         : new String[]{"System","Lilac","Mint","Sunset","Ocean"});
        heading(tr("Углы", "Corners"));
        group(1, base.ru ? new String[]{"Разные","Мягкие","Круглые"}
                         : new String[]{"Mixed","Subtle","Round"});
        heading(tr("Анимации интерфейса", "Interface motion"));
        group(2, base.ru ? new String[]{"Яркие","Плавные","Выкл."}
                         : new String[]{"Full","Gentle","Off"});
        heading(tr("Новая вкладка", "New tab"));
        String[] labels = base.ru ? new String[]{"Карточка даты","Циферблат","Строка поиска","Закладки","Загрузки"}
                                  : new String[]{"Date card","Clock face","Search bar","Bookmarks","Downloads"};
        for (int i = 0; i < flags.length; ++i) {
            MaterialSwitch toggle = switches[i] = new MaterialSwitch(c);
            toggle.setText(labels[i]);
            toggle.setTextColor(base.ink);
            toggle.setTextSize(16);
            toggle.setPaddingRelative(px(16), px(4), px(14), px(4));
            toggle.setMinHeight(px(54));
            toggle.setBackground(base.ripple(base.shape(base.card, i == 0 ? 23 : 6,
                    i == 0 ? 23 : 6, i == flags.length - 1 ? 23 : 6, i == flags.length - 1 ? 23 : 6)));
            int flag = flags[i];
            toggle.setOnCheckedChangeListener((button, on) -> {
                if (syncing) return;
                draft = new StyleOptions(on ? draft.encode() & ~flag : draft.encode() | flag);
                refresh(false);
            });
            add(toggle, 3);
        }
        LinearLayout footer = line();
        TextView reset = text(tr("Сбросить", "Reset"), 16);
        reset.setMinHeight(px(54));
        reset.setBackground(base.ripple(base.pill(base.secondary, 28)));
        reset.setOnClickListener(v -> {
            draft = new StyleOptions(0);
            refresh(true);
        });
        weighted(footer, reset);
        done = text(tr("Готово", "Done"), 16);
        done.setMinHeight(px(54));
        done.setOnClickListener(v -> {
            dialog.dismiss();
            Theme.apply(draft);
        });
        weighted(footer, done);
        add(footer, 18);
        refresh(false);
    }

    private void group(int index, String[] names) {
        boolean stack = index != 0 && (c.getResources().getConfiguration().fontScale > 1.25f
                || c.getResources().getConfiguration().screenWidthDp < 350);
        LinearLayout row = line();
        for (int i = 0; i < names.length; ++i) {
            if (i == 0 || stack) {
                row = line();
                add(row, 4);
            }
            int option = i;
            TextView v = rows[index][i] = text(index == 0 ? "" : names[i], 14);
            v.setMinHeight(px(50));
            v.setContentDescription(names[i]);
            v.setOnClickListener(view -> {
                int shift = index == 0 ? 0 : index == 1 ? 3 : 5;
                int mask = index == 0 ? 7 : 3;
                draft = new StyleOptions((draft.encode() & ~(mask << shift)) | (option << shift));
                refresh(true);
            });
            if (index != 0 || i != 0) weighted(row, v);
        }
    }

    private android.graphics.drawable.Drawable centeredCheck(View v, Theme t) {
        android.graphics.drawable.BitmapDrawable check = Marks.icon(v, Marks.CHECK, 22, t.onPrimary, 0);
        check.setGravity(Gravity.CENTER);
        return check;
    }

    private void refresh(boolean play) {
        Theme t = new Theme(body, draft);
        int[] selections = {draft.palette, draft.corners, draft.motion};
        for (int g = 0; g < rows.length; ++g) {
            for (int i = 0; i < rows[g].length; ++i) {
                TextView v = rows[g][i];
                boolean selected = i == selections[g];
                v.setSelected(selected);
                int fill = selected ? t.primary : t.card;
                if (g == 0) {
                    Theme swatch = new Theme(body, new StyleOptions(i));
                    fill = swatch.primary;
                    v.setForeground(selected ? centeredCheck(v, t) : null);
                }
                v.setTextColor(selected ? t.onPrimary : t.ink);
                GradientDrawable shape = t.pill(fill, g == 0 ? (selected ? 15 : 30) : 18);
                v.setBackground(t.ripple(shape));
            }
        }
        syncing = true;
        if (draft.palette != 0) lastPalette = draft.palette;
        wallpaper.setChecked(draft.palette == 0);
        for (int i = 0; i < flags.length; ++i) switches[i].setChecked(draft.visible(flags[i]));
        switches[1].setEnabled(draft.visible(StyleOptions.CLOCK));
        syncing = false;
        preview.setBackground(t.pill(t.card, 32));
        emblem.setImageDrawable(Marks.icon(emblem, Marks.PALETTE, 27, t.onPrimary, 0));
        emblem.setBackground(t.shape(t.primary, 24, 12, 24, 12));
        sample.setBackground(t.shape(t.tertiary, 9, 26, 26, 9));
        sample.setTextColor(t.active);
        done.setBackground(t.ripple(t.pill(t.primary, 28)));
        done.setTextColor(t.onPrimary);
        emblem.animate().cancel();
        emblem.setScaleX(1f);
        emblem.setScaleY(1f);
        emblem.setRotation(0f);
        if (play && t.motion()) {
            float amount = draft.amplitude();
            emblem.setRotation(-22 * amount);
            emblem.setScaleX(1 - .28f * amount);
            emblem.setScaleY(1 - .28f * amount);
            emblem.animate().rotation(0).scaleX(1).scaleY(1).setDuration(320)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(amount)).start();
        }
    }

    private void show() {
        ScrollView scroll = new ScrollView(c);
        scroll.addView(body, -1, -2);
        dialog.setContentView(scroll);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setLayout(Math.min(px(540), c.getResources().getDisplayMetrics().widthPixels), -2);
        dialog.show();
        base.rise(scroll, 0);
    }
}
