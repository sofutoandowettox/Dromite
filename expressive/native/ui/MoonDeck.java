package org.chromium.chrome.browser.expressive;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.*;
import android.widget.*;

import org.chromium.chrome.R;

public final class MoonDeck extends LinearLayout {
    public MoonDeck(Context c, AttributeSet a) {
        super(c, a);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Theme.watch(applyStyle);
        post(applyStyle);
    }

    private final Runnable applyStyle = this::style;

    @Override
    protected void onDetachedFromWindow() {
        Theme.forget(applyStyle);
        removeCallbacks(applyStyle);
        super.onDetachedFromWindow();
    }

    private void style() {
        if (!isAttachedToWindow()) return;
        View scope = (View) getParent();
        Theme t = new Theme(this);
        int lavender = 0xffd5c3ff;
        TextView subtitle = scope.findViewById(R.id.new_tab_incognito_subtitle);
        if (subtitle != null) {
            subtitle.setTextColor(0xffcec5de);
            subtitle.setLetterSpacing(0f);
        }
        scope.setBackgroundColor(0xff191621);
        ImageView mark = scope.findViewById(R.id.new_tab_incognito_icon);
        if (mark != null) {
            mark.setImageTintList(null);
            mark.setImageDrawable(Marks.icon(mark, Marks.MASK, 92, 0xff302449, lavender));
            Marks.pop(mark, 20);
        }
        TextView title = scope.findViewById(R.id.new_tab_incognito_title);
        if (title != null) {
            title.setTextColor(lavender);
            title.setTextSize(25);
            title.setTypeface(Typeface.create("sans-serif-medium", 0));
            // Keep the title steady while the panel opens.
        }
        LinearLayout notes = scope.findViewById(R.id.new_tab_incognito_bulletpoints_container);
        if (notes != null) t.rise(notes, 0);
        int[] ids = {
            R.id.new_tab_incognito_features,
            R.id.new_tab_incognito_warning,
            R.id.tracking_protection_card,
            R.id.learn_more
        };
        for (int i = 0; i < ids.length; i++) {
            View v = scope.findViewById(ids[i]);
            if (v == null) continue;
            if (i < 2) {
                boolean horizontal = notes != null && notes.getOrientation() == HORIZONTAL;
                boolean left = (i == 0) != (getLayoutDirection() == LAYOUT_DIRECTION_RTL);
                int tone = i == 0 ? 0xff302a42 : 0xff392c39;
                if (horizontal) {
                    v.setBackground(left ? t.shape(tone, 30, 8, 8, 30)
                                         : t.shape(tone, 8, 30, 30, 8));
                } else {
                    v.setBackground(i == 0 ? t.shape(tone, 30, 30, 8, 8)
                                           : t.shape(tone, 8, 8, 30, 30));
                }
                v.setPaddingRelative(t.px(18), t.px(13), t.px(18), t.px(13));
                ((TextView) v).setTextColor(0xfff0e9fa);
            } else if (i == 2) {
                v.setBackground(t.pill(0xff282334, 26));
                t.rise(v, 40);
            } else {
                v.setBackground(t.ripple(t.pill(0xff403459, 26)));
                if (v instanceof TextView) ((TextView) v).setTextColor(lavender);
                t.press(v);
            }
            if (i == 2) t.pressRow(v);
        }
    }
}
