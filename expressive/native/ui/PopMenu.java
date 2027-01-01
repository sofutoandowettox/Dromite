package org.chromium.chrome.browser.expressive;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.util.AttributeSet;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;

import org.chromium.chrome.R;

import java.util.WeakHashMap;

/** Keep Chromium's popup geometry, command handlers and recycled list. */
public final class PopMenu extends FrameLayout {
    private Theme t;
    private ListView list;
    private final WeakHashMap<View, Integer> styled = new WeakHashMap<>();
    private final ViewTreeObserver.OnGlobalLayoutListener layout = this::decorate;
    private final ViewTreeObserver.OnScrollChangedListener scroll = this::decorate;

    public PopMenu(Context c, AttributeSet a) {
        super(c, a);
        t = new Theme(this);
    }

    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        t = new Theme(this);
        list = findViewById(R.id.app_menu_list);
        View content = findViewById(R.id.app_menu_content_container);
        if (list == null || content == null) return;
        content.setBackground(t.pill(t.surface, 32));
        t.clip(content, 32);
        list.setVerticalFadingEdgeEnabled(false);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setDrawSelectorOnTop(false);
        getViewTreeObserver().addOnGlobalLayoutListener(layout);
        getViewTreeObserver().addOnScrollChangedListener(scroll);
        if (t.motion()) {
            content.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(View view, int l, int top, int r, int b,
                        int oldL, int oldT, int oldR, int oldB) {
                    if (r <= l || b <= top) return;
                    view.removeOnLayoutChangeListener(this);
                    int[] xy = new int[2];
                    view.getLocationOnScreen(xy);
                    boolean low = xy[1] + (b - top) / 2f
                            > getResources().getDisplayMetrics().heightPixels / 2f;
                    view.setPivotY(low ? b - top : 0f);
                    view.setPivotX(view.getLayoutDirection() == LAYOUT_DIRECTION_RTL ? 0f : r - l);
                }
            });
            content.setAlpha(1 - .4f * t.options.amplitude());
            content.setScaleX(1 - .04f * t.options.amplitude());
            content.setScaleY(1 - .09f * t.options.amplitude());
            content.setTranslationY(0);
            content.animate()
                    .alpha(1)
                    .translationY(0)
                    .scaleX(1)
                    .scaleY(1)
                    .setDuration(235)
                    .setInterpolator(new PathInterpolator(.2f, 0f, 0f, 1f))
                    .start();
        }
    }

    private boolean separator(View row) {
        if (row == null) return false;
        int id = row.getId();
        return id == R.id.divider_line_id || id == R.id.quick_delete_divider_line_id
                || id == R.id.page_info_divider_line_id || id == R.id.managed_by_divider_line_id
                || id == R.id.menu_item_content_filter_divider_line_id;
    }

    private void decorate() {
        if (list == null) return;
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            if (separator(row)) {
                if (row instanceof ViewGroup && ((ViewGroup) row).getChildCount() == 1) {
                    ((ViewGroup) row).getChildAt(0).setAlpha(0f);
                }
                continue;
            }
            if (row.getHeight() < t.px(28)) continue;
            int id = row.getId();
            boolean actionBar =
                    list.getFirstVisiblePosition() + i == 0
                            && row.findViewById(R.id.menu_item_text) == null;
            int position = list.getFirstVisiblePosition() + i;
            boolean first = position == 0 || separator(list.getChildAt(i - 1))
                    || (position == 1 && list.getChildAt(i - 1) != null
                            && list.getChildAt(i - 1).findViewById(R.id.menu_item_text) == null);
            boolean last = position == list.getCount() - 1 || separator(list.getChildAt(i + 1));
            int key = (actionBar ? Integer.MIN_VALUE : id) ^ (first ? 0x10000000 : 0)
                    ^ (last ? 0x20000000 : 0);
            Integer old = styled.get(row);
            if (old != null && old == key) continue;
            styled.put(row, key);
            boolean create = id == R.id.new_tab_menu_id;
            boolean privateTab = id == R.id.new_incognito_tab_menu_id;
            boolean settings = id == R.id.preferences_id;
            boolean highlight = actionBar || settings;
            int upper = highlight || create || first ? 26 : 5;
            int lower = highlight || privateTab || last ? 26 : 5;
            int tone = create ? t.primary : privateTab ? t.secondary
                    : settings ? t.tertiary : actionBar ? t.secondary : t.card;
            if (!actionBar) Marks.menu(row, t);
            // Maintain all paddings, secondary icons, checks and keyboard focus.
            int l = row.getPaddingLeft(),
                    r = row.getPaddingRight(),
                    top = row.getPaddingTop(),
                    bottom = row.getPaddingBottom();
            StateListDrawable fill = new StateListDrawable();
            fill.addState(new int[] {android.R.attr.state_focused}, t.shape(t.tertiary, upper, upper, lower, lower));
            fill.addState(new int[] {android.R.attr.state_pressed}, t.shape(Theme.mix(tone, t.primary, .22f), 13, 13, 13, 13));
            fill.addState(
                    new int[0],
                    t.shape(tone, upper, upper, lower, lower));
            row.setBackground(
                    new InsetDrawable(
                            fill,
                            t.px(8),
                            t.px(highlight ? 3 : 1),
                            t.px(8),
                            t.px(highlight ? 3 : 1)));
            row.setPadding(l, top, r, bottom);
            if (old == null && !actionBar) t.pressRow(row);
            View label = row.findViewById(R.id.menu_item_text);
            if (label instanceof TextView) {
                TextView text = (TextView) label;
                text.setTextSize(create || settings ? 16 : 15);
                text.setTypeface(android.graphics.Typeface.create(
                        create || id == R.id.preferences_id ? "sans-serif-medium" : "sans-serif", 0));
                text.setLetterSpacing(0f);
                text.setTextColor(
                        new ColorStateList(
                                new int[][] {{-android.R.attr.state_enabled}, {}},
                                new int[] {t.muted, create ? t.onPrimary : settings ? t.active : t.ink}));
            }
        }
    }

    protected void onDetachedFromWindow() {
        ViewTreeObserver observer = getViewTreeObserver();
        if (observer.isAlive()) {
            observer.removeOnGlobalLayoutListener(layout);
            observer.removeOnScrollChangedListener(scroll);
        }
        View content = findViewById(R.id.app_menu_content_container);
        if (content != null) {
            content.animate().cancel();
            content.setScaleX(1f);
            content.setScaleY(1f);
            content.setAlpha(1f);
        }
        styled.clear();
        list = null;
        super.onDetachedFromWindow();
    }
}
