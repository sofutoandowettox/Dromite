package org.chromium.chrome.browser.expressive;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.util.AttributeSet;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import org.chromium.chrome.R;

import java.util.Calendar;

public final class HomeDeck extends LinearLayout {
    private Theme t;
    private View dial, first, last;
    private TextView search;
    private LinearLayout hero, actions;
    private TextClock day, date;
    private final Runnable refresh = this::refreshStyle;

    public HomeDeck(Context c, AttributeSet attrs) {
        super(c, attrs);
        t = new Theme(this);
    }

    private TextClock clock(String format, int size, int color) {
        TextClock text = new TextClock(getContext());
        text.setFormat12Hour(format);
        text.setFormat24Hour(format);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setTypeface(Typeface.create("sans-serif-medium", 0));
        text.setSingleLine();
        text.setIncludeFontPadding(false);
        return text;
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        Context c = getContext();
        first = getChildAt(0);
        last = getChildAt(1);
        removeAllViews();
        setPadding(t.px(16), t.px(18), t.px(16), t.px(4));
        setOrientation(VERTICAL);
        hero = new LinearLayout(c);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPaddingRelative(t.px(22), t.px(16), t.px(14), t.px(16));
        LinearLayout column = new LinearLayout(c);
        column.setOrientation(VERTICAL);
        day = clock("EEEE", 28, t.ink);
        day.setAutoSizeTextTypeUniformWithConfiguration(16, 30, 1, 2);
        column.addView(day, new LayoutParams(-1, t.px(43)));
        date = clock(t.ru ? "d MMMM" : "MMMM d", 18, t.primary);
        column.addView(date);
        hero.addView(column, new LayoutParams(0, -2, 1));
        dial = new Dial(c);
        int size = t.px(getResources().getConfiguration().screenWidthDp < 360 ? 86 : 112);
        hero.addView(dial, new LayoutParams(size, size));
        addView(hero, new LayoutParams(-1, -2));

        TextView field = new TextView(c);
        field.setText(t.ru ? "Поиск или адрес сайта" : "Search or type a URL");
        field.setTextSize(16);
        field.setTextColor(t.ink);
        field.setTypeface(Typeface.create("sans-serif-medium", 0));
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setCompoundDrawablePadding(t.px(15));
        field.setMinHeight(t.px(64));
        field.setPaddingRelative(t.px(23), t.px(12), t.px(16), t.px(12));
        field.setOnClickListener(
                v -> {
                    View url = getRootView().findViewById(R.id.url_bar);
                    if (url != null && url.requestFocus()) {
                        url.performClick();
                        url.post(
                                () ->
                                        c.getSystemService(InputMethodManager.class)
                                                .showSoftInput(url, 0));
                    }
                });
        LayoutParams lp = new LayoutParams(-1, -2);
        lp.topMargin = t.px(5);
        addView(field, lp);
        search = field;
        LinearLayout row = new LinearLayout(c);
        for (View button : new View[] {first, last}) {
            button.setMinimumHeight(t.px(60));
            LayoutParams params = new LayoutParams(0, -2, 1);
            row.addView(button, params);
        }
        lp = new LayoutParams(-1, -2);
        lp.topMargin = t.px(18);
        addView(row, lp);
        actions = row;
        applyStyle();
    }

    private void refreshStyle() {
        t = new Theme(this);
        applyStyle();
        if (isAttachedToWindow()) tiles();
    }

    private void applyStyle() {
        boolean clock = t.options.visible(StyleOptions.CLOCK);
        boolean bookmarks = t.options.visible(StyleOptions.BOOKMARKS);
        boolean downloads = t.options.visible(StyleOptions.DOWNLOADS);
        search.setVisibility(t.options.visible(StyleOptions.SEARCH) ? VISIBLE : GONE);
        dial.setVisibility(t.options.visible(StyleOptions.DIAL) ? VISIBLE : GONE);
        hero.setVisibility(clock ? VISIBLE : GONE);
        hero.setBackground(t.shape(t.card, 38, 38, 10, 10));
        day.setTextColor(t.ink);
        date.setTextColor(t.primary);
        dial.invalidate();
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(magnifier(), null, null, null);
        int top = clock ? 10 : 34;
        search.setBackground(t.ripple(t.shape(t.secondary, top, top, 34, 34)));
        t.pressRow(search);
        first.setVisibility(bookmarks ? VISIBLE : GONE);
        last.setVisibility(downloads ? VISIBLE : GONE);
        actions.setVisibility(bookmarks || downloads ? VISIBLE : GONE);
        LayoutParams params = (LayoutParams) first.getLayoutParams();
        params.setMarginEnd(downloads ? t.px(6) : 0);
        first.setLayoutParams(params);
        for (View button : new View[] {first, last}) {
            boolean primary = button == first;
            boolean left = primary != (getResources().getConfiguration().getLayoutDirection()
                    == View.LAYOUT_DIRECTION_RTL);
            int tone = primary ? t.secondary : t.tertiary;
            button.setBackground(
                    t.ripple(
                            !(bookmarks && downloads) ? t.pill(tone, 30) : left
                                    ? t.shape(tone, 30, 10, 10, 30)
                                    : t.shape(tone, 10, 30, 30, 10)));
            View label = ((ViewGroup) button).getChildAt(0);
            if (label instanceof TextView) {
                TextView text = (TextView) label;
                text.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        Marks.icon(
                                text,
                                primary ? Marks.STAR : Marks.SAVE,
                                22,
                                primary ? t.primary : t.active,
                                0),
                        null,
                        null,
                        null);
                text.setTextColor(t.ink);
                text.setTypeface(Typeface.create("sans-serif-medium", 0));
            }
            t.press(button);
        }
    }

    private Drawable magnifier() {
        Bitmap b = Bitmap.createBitmap(t.px(26), t.px(26), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(t.density, t.density);
        Paint p = new Paint(1);
        p.setColor(t.primary);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawCircle(11, 11, 7.6f, p);
        c.drawLine(17, 17, 23, 23, p);
        return new BitmapDrawable(getResources(), b);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Theme.watch(refresh);
        if (Theme.current().encode() != t.options.encode()) refreshStyle();
        t.rise(search, 0);
        t.rise(actions, 35);
        dial.animate().cancel();
        dial.setRotation(0f);
        dial.setScaleX(1f);
        dial.setScaleY(1f);
        if (t.motion() && hero.getVisibility() == VISIBLE) {
            dial.setRotation(-12f * t.options.amplitude());
            dial.setScaleX(1f - .12f * t.options.amplitude());
            dial.setScaleY(1f - .12f * t.options.amplitude());
            dial.animate().rotation(0).scaleX(1f).scaleY(1f).setDuration(410)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(.9f))
                    .start();
        }
        removeCallbacks(styleTiles);
        post(styleTiles);
    }

    private final Runnable styleTiles = this::tiles;

    @Override
    protected void onDetachedFromWindow() {
        Theme.forget(refresh);
        removeCallbacks(styleTiles);
        dial.animate().cancel();
        super.onDetachedFromWindow();
    }

    private void tiles() {
        if (!isAttachedToWindow()) return;
        View scope = (View) getParent();
        View panel = scope.findViewById(R.id.mv_tiles_container);
        ViewGroup grid = scope.findViewById(R.id.mv_tiles_layout);
        if (panel != null) {
            panel.setBackground(t.pill(t.card, 32));
            t.rise(panel, 65);
        }
        if (grid != null)
            for (int i = 0; i < grid.getChildCount(); i++) {
                View tile = grid.getChildAt(i);
                View icon = tile.findViewById(R.id.tile_view_icon_background);
                if (icon == null) continue;
                icon.setBackground(
                        i % 2 == 0 ? t.shape(t.secondary, 18, 18, 7, 18) : t.pill(t.tertiary, 14));
                t.press(tile);
            }
    }

    private final class Dial extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final Runnable update =
                () -> {
                    invalidate();
                    schedule();
                };

        Dial(Context c) {
            super(c);
            for (int i = 0; i <= 360; i++) {
                double a = Math.toRadians(i);
                double r = 47 + 2.7 * Math.cos(a * 12);
                float x = (float) (r * Math.cos(a)), y = (float) (r * Math.sin(a));
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
        }

        void schedule() {
            removeCallbacks(update);
            postDelayed(update, 60000 - System.currentTimeMillis() % 60000);
        }

        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            invalidate();
            if (isShown()) schedule();
        }

        @Override public void onVisibilityAggregated(boolean visible) {
            super.onVisibilityAggregated(visible);
            removeCallbacks(update);
            if (visible) {
                invalidate();
                schedule();
            }
        }

        protected void onDetachedFromWindow() {
            removeCallbacks(update);
            super.onDetachedFromWindow();
        }

        protected void onDraw(Canvas c) {
            c.translate(getWidth() / 2f, getHeight() / 2f);
            c.scale(getWidth() / 100f, getHeight() / 100f);
            p.setColor(t.primary);
            c.drawPath(path, p);
            p.setColor(t.onPrimary);
            for (int i = 0; i < 12; i++) {
                if (i % 3 == 0) c.drawRoundRect(-1.85f, -42f, 1.85f, -34f, 2f, 2f, p);
                else c.drawCircle(0, -38, 1.3f, p);
                c.rotate(30);
            }
            p.setStrokeCap(Paint.Cap.ROUND);
            Calendar now = Calendar.getInstance();
            int minutes = now.get(Calendar.MINUTE);
            c.save();
            c.rotate(now.get(Calendar.HOUR) * 30 + minutes / 2f);
            p.setStrokeWidth(7);
            c.drawLine(0, 0, 0, -20, p);
            c.restore();
            c.rotate(minutes * 6);
            p.setStrokeWidth(4);
            c.drawLine(0, 4, 0, -29, p);
            c.drawCircle(0, 0, 5f, p);
            p.setColor(t.primary);
            c.drawCircle(0, 0, 1.7f, p);
        }
    }
}
