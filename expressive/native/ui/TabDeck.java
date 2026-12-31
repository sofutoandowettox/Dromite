package org.chromium.chrome.browser.expressive;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.*;
import android.widget.*;

import org.chromium.chrome.R;

import java.util.WeakHashMap;

public final class TabDeck extends FrameLayout {
    private Theme t;
    private TextView heading;
    private final Runnable refresh = this::refreshStyle;

    private void refreshStyle() {
        t = new Theme(this);
        seen.clear();
        if (heading != null) {
            heading.setTextColor(t.ink);
            heading.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    Marks.icon(heading, Marks.TABS, 36, t.onPrimary, t.primary), null, null, null);
        }
        requestLayout();
    }
    private final WeakHashMap<View, Boolean> seen = new WeakHashMap<>();
    private final ViewTreeObserver.OnGlobalLayoutListener layout = this::cards;

    public TabDeck(Context c, AttributeSet a) {
        super(c, a);
        t = new Theme(this);
    }

    protected void onFinishInflate() {
        super.onFinishInflate();
        View container = findViewById(R.id.tab_list_container);
        if (container == null || container == this) return;
        if (getResources().getConfiguration().screenHeightDp > 490) {
            LayoutParams params = (LayoutParams) container.getLayoutParams();
            params.topMargin += t.px(58);
            container.setLayoutParams(params);
            TextView title = new TextView(getContext());
            heading = title;
            title.setText(t.ru ? "Вкладки" : "Tabs");
            title.setTextSize(25);
            title.setTypeface(Typeface.create("sans-serif-medium", 0));
            title.setTextColor(t.ink);
            title.setGravity(Gravity.CENTER_VERTICAL);
            title.setCompoundDrawablePadding(t.px(11));
            title.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    Marks.icon(title, Marks.TABS, 36, t.onPrimary, t.primary), null, null, null);
            title.setPaddingRelative(t.px(20), 0, t.px(12), 0);
            title.setMaxLines(1);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            addView(title, new LayoutParams(-1, t.px(58)));
        }
    }

    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (findViewById(R.id.tab_list_container) == this) return;
        Theme.watch(refresh);
        if (Theme.current().encode() != t.options.encode()) refreshStyle();
        // The native Hub controls scale and corner interpolation for the whole grid.
        getViewTreeObserver().addOnGlobalLayoutListener(layout);
    }

    private void cards() {
        ViewGroup list = findViewById(R.id.tab_list_recycler_view);
        if (list == null) return;
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            View image = row.findViewById(R.id.tab_thumbnail);
            TextView title = row.findViewById(R.id.tab_title);
            if (title == null || seen.containsKey(row)) continue;
            seen.put(row, true);
            title.setTypeface(Typeface.create("sans-serif-medium", 0));
            title.setTextSize(15);
            if (image != null) {
                t.clip(image, 19);
                // Recycled thumbnails must be visible immediately while scrolling.
            }
            View close = row.findViewById(R.id.action_button);
            if (close != null) {
                t.press(close);
                int l = close.getPaddingLeft(), r = close.getPaddingRight();
                int top = close.getPaddingTop(), bottom = close.getPaddingBottom();
                close.setBackground(
                        t.ripple(
                                new android.graphics.drawable.InsetDrawable(
                                        t.pill(0x28151515, 13), t.px(6))));
                close.setPadding(l, top, r, bottom);
            }
            t.clip(row, 24);
        }
    }

    protected void onDetachedFromWindow() {
        Theme.forget(refresh);
        getViewTreeObserver().removeOnGlobalLayoutListener(layout);
        seen.clear();
        super.onDetachedFromWindow();
    }
}
