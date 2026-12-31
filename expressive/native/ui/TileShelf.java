package org.chromium.chrome.browser.expressive;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;

/** Keep measuring late-arriving tiles even when the previous row was empty. */
public final class TileShelf extends HorizontalScrollView {
    public TileShelf(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onMeasure(int width, int height) {
        super.onMeasure(width, height);
        ViewGroup grid = (ViewGroup) getChildAt(0);
        if (grid != null && grid.getVisibility() == VISIBLE && grid.getMeasuredHeight() > 0) {
            for (int i = 0; i < grid.getChildCount(); ++i) {
                View tile = grid.getChildAt(i);
                if (tile.getVisibility() == VISIBLE && tile.getMeasuredHeight() > 0) return;
            }
        }
        setMeasuredDimension(getMeasuredWidthAndState(), 0);
    }
}