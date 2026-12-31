package org.chromium.chrome.browser.expressive;

import android.animation.*;
import android.content.Context;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.util.AttributeSet;
import android.view.*;
import android.view.animation.*;
import android.widget.*;

import org.chromium.chrome.R;

/** Replaces only the existing horizontal LinearLayout inside ToolbarPhone. */
public final class ToolRail extends LinearLayout {
    private static final int HOME = R.id.home_button,
            TABS = R.id.tab_switcher_button,
            MENU = R.id.menu_button,
            MENU_WRAPPER = R.id.menu_button_wrapper,
            ADDRESS = R.id.location_bar,
            URL = R.id.url_bar;
    private float dp;
    private int accent;
    private Theme style;
    private final Runnable refresh = this::refreshStyle;

    public ToolRail(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        style = new Theme(this);
        accent = style.primary;
    }

    private GradientDrawable shape(int alpha, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(style.options.radius(radius) * dp);
        g.setColor(Color.argb(alpha, Color.red(accent), Color.green(accent), Color.blue(accent)));
        return g;
    }

    private void button(View v, int alpha, int radius) {
        if (v == null) return;
        style.press(v);
        int h = Math.round(4 * dp), y = Math.round(7 * dp);
        Drawable chip = new InsetDrawable(shape(alpha, radius), h, y, h, y);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x337f7f7f), chip, null));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Theme.watch(refresh);
        refreshStyle();
        View parent = (View) getParent();
        View url = parent.findViewById(URL);
        if (url instanceof EditText) {
            EditText edit = (EditText) url;
            edit.setHint(style.ru ? "Поиск или адрес" : "Search or URL");
            edit.setTextSize(16);
            edit.setLetterSpacing(0f);
            edit.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
    }

    @Override protected void onDetachedFromWindow() {
        Theme.forget(refresh);
        super.onDetachedFromWindow();
    }

    private void refreshStyle() {
        if (!(getParent() instanceof View)) return;
        style = new Theme(this);
        accent = style.primary;
        View parent = (View) getParent();
        button(parent.findViewById(HOME), 0, 20);
        button(findViewById(TABS), 36, 14);
        button(findViewById(MENU_WRAPPER), 23, 21);
        ImageView menu = findViewById(MENU);
        if (menu != null) {
            MenuIcon icon = new MenuIcon();
            int size = icon.getIntrinsicWidth();
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            icon.setBounds(0, 0, size, size);
            icon.draw(new Canvas(bitmap));
            // Chromium clones this icon using Drawable.ConstantState during layout.
            menu.setImageDrawable(new BitmapDrawable(getResources(), bitmap));
        }
        View address = parent.findViewById(ADDRESS);
        if (address != null) {
            View siteIcon = address.findViewById(R.id.location_bar_status_icon);
            if (siteIcon != null) style.clip(siteIcon, 12);
        }
    }

    private final class MenuIcon extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        MenuIcon() {
            p.setColor(accent);
        }

        public void draw(Canvas c) {
            Rect b = getBounds();
            float unit = Math.min(b.width(), b.height()) / 24f;
            float x = b.exactCenterX(), y = b.exactCenterY();
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(2.6f * unit);
            c.drawLine(x - 7*unit, y - 6*unit, x + 3*unit, y - 6*unit, p);
            c.drawCircle(x + 7*unit, y - 6*unit, 1.4f*unit, p);
            c.drawLine(x - 7*unit, y, x + 7*unit, y, p);
            c.drawLine(x - 7*unit, y + 6*unit, x + 2*unit, y + 6*unit, p);
        }

        public int getIntrinsicWidth() {
            return Math.round(24 * dp);
        }

        public int getIntrinsicHeight() {
            return getIntrinsicWidth();
        }

        public void setAlpha(int a) {
            p.setAlpha(a);
            invalidateSelf();
        }

        public void setColorFilter(ColorFilter f) {
            p.setColorFilter(f);
            invalidateSelf();
        }

        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
