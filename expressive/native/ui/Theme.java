package org.chromium.chrome.browser.expressive;

import android.animation.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.animation.*;

final class Theme {
    final int surface, card, ink, primary, secondary, tertiary, onPrimary, active, muted;
    final float density;
    final boolean ru;

    private static final String KEY = "dromite.style.v1";
    private static final java.util.WeakHashMap<Runnable, Boolean> observers =
            new java.util.WeakHashMap<>();
    static void watch(Runnable callback) { observers.put(callback, true); }
    static void forget(Runnable callback) { observers.remove(callback); }
    static StyleOptions current() {
        return new StyleOptions(org.chromium.base.ContextUtils.getAppSharedPreferences().getInt(KEY, 0));
    }
    static void apply(StyleOptions choice) {
        if (choice.encode() == current().encode()) return;
        org.chromium.base.ContextUtils.getAppSharedPreferences().edit()
                .putInt(KEY, choice.encode()).apply();
        for (Runnable refresh : new java.util.ArrayList<>(observers.keySet())) {
            if (refresh != null) refresh.run();
        }
    }

    final StyleOptions options;
    boolean motion() { return options.motion != 2 && ValueAnimator.areAnimatorsEnabled(); }

    Theme(View view) { this(view, current()); }

    Theme(View view, StyleOptions choice) {
        options = choice;
        Resources r = view.getResources();
        density = r.getDisplayMetrics().density;
        Configuration config = r.getConfiguration();
        ru = config.getLocales().get(0).getLanguage().equals("ru");
        boolean dark = (config.uiMode & 48) == 32;
        boolean dynamic = android.os.Build.VERSION.SDK_INT >= 31;
        int a =
                dynamic
                        ? view.getContext()
                                .getColor(
                                        dark
                                                ? android.R.color.system_accent1_200
                                                : android.R.color.system_accent1_700)
                        : dark ? 0xffcbbaff : 0xff5d4891;
        int b =
                dynamic
                        ? view.getContext()
                                .getColor(
                                        dark
                                                ? android.R.color.system_accent3_200
                                                : android.R.color.system_accent3_700)
                        : dark ? 0xffa4ded1 : 0xff226658;
        if (choice.palette != 0) {
            int[] pair = StyleOptions.COLORS[choice.palette];
            a = pair[dark ? 1 : 0];
            b = pair[dark ? 3 : 2];
        }
        ink = dark ? 0xfffaf5fa : 0xff211d23;
        onPrimary = dark ? 0xff261b28 : Color.WHITE;
        surface = mix(dark ? 0xff100f11 : 0xfffffcff, a, .044f);
        card = mix(surface, a, .094f);
        primary = a;
        secondary = mix(surface, a, dark ? .24f : .17f);
        tertiary = mix(surface, b, dark ? .27f : .18f);
        active = b;
        muted = mix(surface, ink, .74f);
    }

    int px(float n) {
        return Math.round(n * density);
    }

    static int mix(int x, int y, float t) {
        return Color.rgb(
                (int) (Color.red(x) * (1 - t) + Color.red(y) * t),
                (int) (Color.green(x) * (1 - t) + Color.green(y) * t),
                (int) (Color.blue(x) * (1 - t) + Color.blue(y) * t));
    }

    GradientDrawable shape(int color, float tl, float tr, float br, float bl) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        tl = options.radius(tl);
        tr = options.radius(tr);
        br = options.radius(br);
        bl = options.radius(bl);
        g.setCornerRadii(
                new float[] {px(tl), px(tl), px(tr), px(tr), px(br), px(br), px(bl), px(bl)});
        return g;
    }

    GradientDrawable pill(int color, int r) {
        return shape(color, r, r, r, r);
    }

    Drawable ripple(Drawable base) {
        return new RippleDrawable(
                ColorStateList.valueOf((primary & 0xffffff) | 0x33000000), base, null);
    }

    private static final java.util.WeakHashMap<View, Boolean> pressTargets =
            new java.util.WeakHashMap<>();

    void press(View v) {
        press(v, .935f);
    }

    void pressRow(View v) {
        press(v, .984f);
    }

    private void press(View v, float pressedScale) {
        if (!motion()) {
            if (pressTargets.remove(v) != null) {
                v.setStateListAnimator(null);
                v.setScaleX(1f);
                v.setScaleY(1f);
            }
            return;
        }
        pressedScale = 1f - (1f - pressedScale) * options.amplitude();
        StateListAnimator s = new StateListAnimator();
        for (boolean down : new boolean[] {true, false}) {
            float scale = down ? pressedScale : 1f;
            ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(
                    v, PropertyValuesHolder.ofFloat("scaleX", scale),
                    PropertyValuesHolder.ofFloat("scaleY", scale));
            a.setDuration(down ? 85 : 260);
            a.setInterpolator(down ? new PathInterpolator(.25f, 0, .35f, 1)
                    : new OvershootInterpolator(1.05f * options.amplitude()));
            s.addState(down ? new int[] {android.R.attr.state_pressed} : new int[0], a);
        }
        v.setStateListAnimator(s);
        pressTargets.put(v, true);
    }

    /** Draw at the leading edge without competing with Chromium's row background. */
    Drawable badge(View row, int kind, boolean warm) {
        return new PreferenceBadge(row, kind, warm);
    }

    private final class PreferenceBadge extends Drawable {
        private final BitmapDrawable glyph;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int tile;
        private final boolean rtl;
        private final float idleRadius;
        private final ValueAnimator pulse = new ValueAnimator();
        private boolean pressed;
        private float fraction;
        private int opacity = 255;

        PreferenceBadge(View row, int kind, boolean warm) {
            glyph = Marks.icon(row, kind, 23, warm ? active : primary, 0);
            tile = warm ? tertiary : secondary;
            rtl = row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            idleRadius = px(options.radius(kind % 3 == 0 ? 18 : kind % 3 == 1 ? 12 : 15));
            pulse.addUpdateListener(a -> {
                fraction = (float) a.getAnimatedValue();
                invalidateSelf();
            });
        }

        @Override public boolean isStateful() { return true; }

        @Override protected boolean onStateChange(int[] states) {
            boolean next = false;
            for (int state : states) if (state == android.R.attr.state_pressed) next = true;
            if (next == pressed) return false;
            pressed = next;
            pulse.cancel();
            float end = pressed ? 1f : 0f;
            if (!motion() || !isVisible()) {
                fraction = end;
                invalidateSelf();
            } else {
                pulse.setFloatValues(fraction, end);
                pulse.setDuration(pressed ? 100 : 265);
                pulse.setInterpolator(pressed ? new DecelerateInterpolator()
                        : new OvershootInterpolator(1.15f));
                pulse.start();
            }
            return true;
        }

        @Override public void jumpToCurrentState() {
            pulse.cancel();
            fraction = pressed ? 1f : 0f;
            invalidateSelf();
        }

        @Override public void draw(Canvas c) {
            Rect bounds = getBounds();
            float x = rtl ? bounds.right - px(31) : bounds.left + px(31);
            float y = bounds.exactCenterY();
            float half = Math.min(px(18), bounds.height() / 2f);
            float r = idleRadius + (px(8) - idleRadius) * fraction;
            fill.setColor(mix(tile, primary, Math.max(0, fraction) * .15f));
            fill.setAlpha(opacity);
            int save = c.save();
            c.translate(x, y);
            c.rotate((rtl ? 1 : -1) * 7f * options.amplitude() * fraction);
            c.drawRoundRect(-half, -half, half, half, r, r, fill);
            int edge = px(11.5f);
            glyph.setBounds(-edge,-edge,edge,edge);
            glyph.draw(c);
            c.restoreToCount(save);
        }
        @Override public void setAlpha(int a) { opacity = a; glyph.setAlpha(a); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { glyph.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    void rise(View v, int delay) {
        v.animate().cancel();
        if (!motion()) {
            v.setTranslationY(0);
            v.setAlpha(1f);
            return;
        }
        v.setTranslationY(px(12 * options.amplitude()));
        v.setAlpha(1f - options.amplitude());
        v.animate()
                .translationY(0)
                .alpha(1)
                .setStartDelay(delay)
                .setDuration(295)
                .setInterpolator(new PathInterpolator(.18f, .85f, .25f, 1))
                .start();
    }

    void clip(View v, int radius) {
        v.setOutlineProvider(
                new ViewOutlineProvider() {
                    public void getOutline(View view, Outline out) {
                        out.setRoundRect(0, 0, view.getWidth(), view.getHeight(), px(options.radius(radius)));
                    }
                });
        v.setClipToOutline(true);
    }
}
