"""Material panel overlay on the stock Chromium phone views."""

def install(src, put):
    browser = src/'chrome/android/java/src/org/chromium/chrome/browser'
    bookmarks = src/'chrome/browser/bookmarks/android/java/src/org/chromium/chrome/browser/bookmarks'
    info = src/'components/page_info/android/java/src/org/chromium/components/page_info'

    def after(path, marker, extra):
        code = path.read_text()
        if extra in code:
            return
        if code.count(marker)!=1:
            raise ValueError(f'Check {path}: {marker}')
        put(path,code.replace(marker,marker+'\n'+extra))

    find = browser/'findinpage/FindToolbarPhone.java'
    after(find,'        mFindQuery.setHintTextColor(getContext().getColor(queryHintTextColorId));',
          '''        org.chromium.chrome.browser.expressive.Screens.styleFind(this, isIncognito);''')
    after(find,'        super.handleActivate();','''        animate().cancel();
        setAlpha(1f);
        setTranslationY(0);
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            setAlpha(.68f);
            setTranslationY(-10f * getResources().getDisplayMetrics().density);
            animate().alpha(1f).translationY(0f).setDuration(210)
                    .setInterpolator(new android.view.animation.PathInterpolator(.16f, .8f, .2f, 1f))
                    .start();
        }''')
    after(find,'        setVisibility(View.GONE);','''        animate().cancel();
        setAlpha(1f);
        setTranslationY(0f);''')

    row = bookmarks/'ImprovedBookmarkRow.java'
    after(row,'        mDescriptionView = findViewById(R.id.description);','''        mTitleView.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        mTitleView.setTextSize(16);
        mDescriptionView.setTextSize(14);
        mDescriptionView.setLetterSpacing(0f);''')
    after(row,'    private boolean mIsSelected;','''    private final android.graphics.drawable.GradientDrawable mDromiteTone =
            new android.graphics.drawable.GradientDrawable();
    private int mDromiteRowState = -1;''')
    code=row.read_text()
    old='''        mContainer.setBackgroundResource(
                mIsSelected
                        ? R.drawable.rounded_rectangle_surface_container_low
                        : R.drawable.improved_bookmark_row_visual_background);'''
    new='''        // Preserve the native selector and focus highlight below the tonal layer.
        int state = mIsSelected ? 1 : 0;
        if (mDromiteRowState != state) {
            mDromiteRowState = state;
            int resource = mIsSelected ? R.drawable.rounded_rectangle_surface_container_low
                    : R.drawable.improved_bookmark_row_visual_background;
            float dp = getResources().getDisplayMetrics().density;
            int ink = mTitleView.getCurrentTextColor();
            mDromiteTone.setColor((ink & 0x00ffffff) | (mIsSelected ? 0x20000000 : 0x0c000000));
            mDromiteTone.setCornerRadius(dp * (mIsSelected ? 14f : 23f));
            mContainer.setBackground(new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[] {
                            getContext().getDrawable(resource), mDromiteTone}));
        }'''
    if new not in code:
        assert old in code
        put(row,code.replace(old,new))
    after(row,'    void setIsSelected(boolean selected) {','''        boolean changed = mIsSelected != selected;
        if (changed) {
            mCheckImageView.animate().cancel();
            mCheckImageView.setScaleX(1f);
            mCheckImageView.setScaleY(1f);
            mCheckImageView.setRotation(0f);
            if (selected && mSelectionEnabled && isShown() && isLaidOut()
                    && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                mCheckImageView.setScaleX(.72f);
                mCheckImageView.setScaleY(.72f);
                mCheckImageView.setRotation(-16f);
                mCheckImageView.animate().scaleX(1f).scaleY(1f).rotation(0f)
                        .setDuration(245)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.05f))
                        .start();
            }
        }''')
    save = bookmarks/'ImprovedBookmarkSaveFlowView.java'
    after(save,'        mBookmarkSubtitleView.setTextAppearance(R.style.TextAppearance_TextMedium_Secondary);',
          '''        mBookmarkTitleView.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        mBookmarkTitleView.setTextSize(17);
        mBookmarkSubtitleView.setTextSize(14);
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            android.animation.StateListAnimator press = new android.animation.StateListAnimator();
            for (boolean down : new boolean[] {true, false}) {
                float scale = down ? .982f : 1f;
                android.animation.ObjectAnimator icon = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                        mBookmarkContainer, android.animation.PropertyValuesHolder.ofFloat("scaleX", scale),
                        android.animation.PropertyValuesHolder.ofFloat("scaleY", scale));
                icon.setDuration(down ? 85 : 230);
                press.addState(down ? new int[] {android.R.attr.state_pressed} : new int[0], icon);
            }
            mBookmarkContainer.setStateListAnimator(press);
        }''')

    page = info/'PageInfoRowView.java'
    after(page,'        mSubtitle = findViewById(R.id.page_info_row_subtitle);','''        mTitle.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        mTitle.setTextSize(16);
        mSubtitle.setTextSize(14);
        // Keep the entire row width and text alignment, including large fonts.
        int unit = Math.round(getResources().getDisplayMetrics().density * 6f);
        android.view.ViewGroup.MarginLayoutParams iconParams =
                (android.view.ViewGroup.MarginLayoutParams) mIcon.getLayoutParams();
        iconParams.width += 2 * unit;
        iconParams.height += 2 * unit;
        iconParams.setMarginStart(Math.max(0, iconParams.getMarginStart() - unit));
        iconParams.setMarginEnd(Math.max(0, iconParams.getMarginEnd() - unit));
        mIcon.setLayoutParams(iconParams);
        mIcon.setDuplicateParentStateEnabled(true);
        getChildAt(0).setDuplicateParentStateEnabled(true);''')
    after(page,'        mIcon.setImageResource(params.iconResId);','''        int inset = ViewUtils.dpToPx(displayMetrics, 6);
        mIcon.setPadding(inset, inset, inset, inset);
        // Never replace the icon or the colors of warnings and security messages.
        boolean neutral = params.rowTint == 0 && params.titleTint == 0 && params.iconTint == 0;
        if (neutral && params.tintIcon && params.iconResId != 0) {
            android.graphics.drawable.GradientDrawable badge = new android.graphics.drawable.GradientDrawable();
            int ink = context.getColorStateList(R.color.default_icon_color_tint_list).getDefaultColor();
            badge.setColor((ink & 0x00ffffff) | 0x18000000);
            badge.setCornerRadius(ViewUtils.dpToPx(displayMetrics, 13));
            mIcon.setBackground(badge);
        } else {
            mIcon.setBackground(null);
        }''')
    code=page.read_text()
    put(page,code.replace('int p = ViewUtils.dpToPx(displayMetrics, 2);',
                           'int p = inset + ViewUtils.dpToPx(displayMetrics, 2);'))

    after(page,'        getChildAt(0).setDuplicateParentStateEnabled(true);','''        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            android.animation.StateListAnimator motion = new android.animation.StateListAnimator();
            for (boolean down : new boolean[] {true, false}) {
                float scale = down ? .984f : 1f;
                android.animation.ObjectAnimator tap = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                        this, android.animation.PropertyValuesHolder.ofFloat("scaleX", scale),
                        android.animation.PropertyValuesHolder.ofFloat("scaleY", scale));
                tap.setDuration(down ? 80 : 215);
                motion.addState(down ? new int[] {android.R.attr.state_pressed} : new int[0], tap);
            }
            setStateListAnimator(motion);
        }''')
