"""Dromite phone menus, prompts, downloads and tab groups."""

def install(src, put):
    context = src/'chrome/android/java/src/org/chromium/chrome/browser/contextmenu'
    prompts = src/'components/permissions/android'
    holders = src/'chrome/browser/download/internal/android/java/src/org/chromium/chrome/browser/download/home/list/holder'
    tabs = src/'chrome/android/features/tab_ui/java/src/org/chromium/chrome/browser/tasks/tab_management'

    def replace(path, old, new):
        code = path.read_text()
        if code.count(new) == 1:
            return
        if code.count(old) != 1:
            raise ValueError(f'Check {path}: {old}')
        put(path, code.replace(old, new))

    def after(path, old, extra):
        replace(path, old, old+'\n'+extra)

    after(context/'ContextMenuHeaderTextView.java',
          '        mTertiaryUrl = findViewById(R.id.menu_header_tertiary_url);',
          '''        org.chromium.chrome.browser.expressive.Screens.styleLinkHeader(this);''')
    after(context/'ContextMenuListView.java',
          '        mLateralMargin = getResources().getDimensionPixelSize(R.dimen.menu_horizontal_margin);',
          '''        setVerticalFadingEdgeEnabled(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animate().cancel();
        setAlpha(1f);
        setTranslationY(0f);
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            setTranslationY(8f * getResources().getDisplayMetrics().density);
            setAlpha(.78f);
            animate().alpha(1f).translationY(0f).setDuration(210)
                    .setInterpolator(new android.view.animation.PathInterpolator(.16f, .8f, .2f, 1f))
                    .start();
        }''')

    # Preserve the origin spans and all native permission actions.
    replace(prompts/'java/src/org/chromium/components/permissions/PermissionDialogCoordinator.java',
          '                                : PermissionDialogCustomViewBinder::bind);\n        return customView;',
          '''                                : PermissionDialogCustomViewBinder::bind);
        stylePermissionHeader(customView);
        return customView;
    }

    private static void stylePermissionHeader(View header) {
        android.widget.TextView message = header.findViewById(R.id.text);
        if (message != null) {
            message.setLetterSpacing(0f);
            message.setLineSpacing(0f, 1.09f);
            message.setTextSize(17);
            message.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
        }
        View badge = header.findViewById(R.id.icon_container);
        if (badge != null && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            android.animation.ObjectAnimator pop = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                    badge, android.animation.PropertyValuesHolder.ofFloat("scaleX", .82f, 1f),
                    android.animation.PropertyValuesHolder.ofFloat("scaleY", .82f, 1f),
                    android.animation.PropertyValuesHolder.ofFloat("rotation", -9f, 0f));
            pop.setDuration(270);
            pop.setInterpolator(new android.view.animation.OvershootInterpolator(.85f));
            badge.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {
                    view.removeOnAttachStateChangeListener(this);
                    pop.start();
                }
                @Override public void onViewDetachedFromWindow(View view) {}
            });
        }''')
    replace(prompts/'res/drawable/permission_icon_background.xml',
            '<corners android:radius="20dp"/>',
            '''<corners android:radius="14dp"
        android:topRightRadius="20dp" android:bottomLeftRadius="20dp"/>''')

    for name in ('Generic', 'InProgressGeneric'):
        ref = 'itemView' if name == 'Generic' else 'view'
        after(holders/(name+'ViewHolder.java'),
              f'        mTitle = {ref}.findViewById(R.id.title);',
              '''        mTitle.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        mTitle.setLetterSpacing(0f);''')
    after(holders/'SectionTitleViewHolder.java',
          '        mTitle = (TextView) view.findViewById(R.id.date);',
          '''        mTitle.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        mTitle.setAllCaps(false);
        mTitle.setLetterSpacing(0f);
        mTitle.setTextSize(15);''')
    after(holders/'InProgressViewHolder.java',
          '        mCancelButton = view.findViewById(R.id.cancel_button);',
          '''        mCaption.setFontFeatureSettings("tnum");
        styleDownloadAction(mActionButton);
        styleDownloadAction(mCancelButton);
    }

    private static void styleDownloadAction(View button) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        android.animation.StateListAnimator motion = new android.animation.StateListAnimator();
        for (boolean down : new boolean[] {true, false}) {
            float scale = down ? .9f : 1f;
            android.animation.ObjectAnimator tap = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                    button, android.animation.PropertyValuesHolder.ofFloat("scaleX", scale),
                    android.animation.PropertyValuesHolder.ofFloat("scaleY", scale));
            tap.setDuration(down ? 80 : 225);
            if (!down) tap.setInterpolator(new android.view.animation.OvershootInterpolator(1f));
            motion.addState(down ? new int[] {android.R.attr.state_pressed} : new int[0], tap);
        }
        button.setStateListAnimator(motion);''')

    dialog = tabs/'TabGridDialogView.java'
    for key, old, new in [('DIALOG_ANIMATION_DURATION',400,340),
                          ('DIALOG_UNGROUP_ALPHA_ANIMATION_DURATION',200,155),
                          ('SCRIM_FADE_DURATION_MS',350,295)]:
        replace(dialog, f'int {key} = {old};', f'int {key} = {new};')
    after(tabs/'TabGridDialogToolbarView.java',
          '        mTitleTextView = (EditText) findViewById(R.id.title);',
          '''        mTitleTextView.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        mTitleTextView.setLetterSpacing(0f);''')
    after(dialog,'        mUngroupBarStatus = status;',
          '''        animateUngroupTarget(status);
    }

    private void animateUngroupTarget(@UngroupBarStatus int status) {
        boolean hovered = status == UngroupBarStatus.HOVERED;
        float scale = hovered ? 1f : .945f;
        mUngroupBarTextView.animate().cancel();
        if (status == UngroupBarStatus.HIDE || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            mUngroupBarTextView.setScaleX(scale);
            mUngroupBarTextView.setScaleY(scale);
            return;
        }
        mUngroupBarTextView.animate().scaleX(scale).scaleY(scale)
                .setDuration(hovered ? 195 : 145)
                .setInterpolator(new android.view.animation.PathInterpolator(.18f, .85f, .25f, 1f))
                .start();''')
    after(dialog,'        GradientDrawable background = (GradientDrawable) mUngroupBarTextView.getBackground();',
          '''        background.mutate();
        background.setCornerRadius((isHovered ? 15f : 32f) * getResources().getDisplayMetrics().density);''')
