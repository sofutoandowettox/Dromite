"""Keep Android's notification template and Chromium's swipe and action handlers."""

TRAY = 'M3,16 V17 Q3,21 7,21 H17 Q21,21 21,17 V16 '
ICONS = {
    'active': TRAY + 'M12,3 V15 M7,10 L12,15 L17,10',
    'queued': TRAY + 'M5,10 h0.4 M12,10 h0.4 M19,10 h0.4',
    'paused': TRAY + 'M9,4 V13 M15,4 V13',
    'done': TRAY + 'M5,9 L10,14 L19,4',
    'failed': TRAY + 'M12,3 V9 M12,14 v0.2',
}
STOCK = {
    'active': 'android.R.drawable.stat_sys_download;',
    'queued': 'R.drawable.ic_download_pending',
    'paused': 'R.drawable.ic_download_pause',
    'done': 'R.drawable.offline_pin',
    'failed': 'android.R.drawable.stat_sys_download_done;',
}


def install(src, put):
    def edit(path, old, new):
        code = path.read_text()
        if code.count(new) == 1:
            return
        if code.count(old) != 1:
            raise ValueError(f'Check {path}: {old}')
        put(path, code.replace(old, new))

    base = src/'chrome/android'
    factory = base/'java/src/org/chromium/chrome/browser/download/DownloadNotificationFactory.java'
    entries = []
    for state, data in ICONS.items():
        name = 'dromite_download_' + state
        path = 'java/res/drawable/' + name + '.xml'
        entries.append(f'  "{path}",')
        put(base/path, f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="24" android:viewportHeight="24">
    <path android:strokeColor="#FFFFFFFF" android:strokeWidth="2.55"
        android:strokeLineCap="round" android:strokeLineJoin="round"
        android:pathData="{data}" />
</vector>
''')
        old = STOCK[state]
        edit(factory, old, 'R.drawable.' + name + (';' if old.endswith(';') else ''))
    marker = '  "java/res/drawable/acute_24dp.xml",'
    edit(base/'chrome_java_resources.gni', marker, marker + '\n' + '\n'.join(sorted(entries)))

    snack = src/'chrome/browser/ui/messages/android/java/src/org/chromium/chrome/browser/ui/messages/snackbar/SnackbarView.java'
    edit(snack, '        mDismissButtonView.setOnClickListener(dismissListener);',
         '''        mDismissButtonView.setOnClickListener(dismissListener);
        mMessageView.setLetterSpacing(0f);
        styleSnackbarAction(mActionButtonView);
        styleSnackbarAction(mDismissButtonView);''')
    marker = '    private boolean updateInternal(Snackbar snackbar, boolean animate) {'
    edit(snack, marker, '''    private static void styleSnackbarAction(TextView button) {
        button.setAllCaps(false);
        button.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        button.setLetterSpacing(0f);
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        android.animation.StateListAnimator motion = new android.animation.StateListAnimator();
        for (boolean pressed : new boolean[] {true, false}) {
            float scale = pressed ? .928f : 1f;
            ObjectAnimator tap = ObjectAnimator.ofPropertyValuesHolder(
                    button, android.animation.PropertyValuesHolder.ofFloat("scaleX", scale),
                    android.animation.PropertyValuesHolder.ofFloat("scaleY", scale));
            tap.setDuration(pressed ? 75 : 215);
            if (!pressed) tap.setInterpolator(new android.view.animation.OvershootInterpolator(.9f));
            motion.addState(pressed ? new int[] {android.R.attr.state_pressed} : new int[0], tap);
        }
        button.setStateListAnimator(motion);
    }

''' + marker)
    edit(snack, '        backgroundDrawable.setColor(mBackgroundColor);',
         '''        backgroundDrawable.setColor(mBackgroundColor);
        backgroundDrawable.setCornerRadius(24f * mSnackbarView.getResources().getDisplayMetrics().density);''')
    edit(snack, '''                        animator.setInterpolator(Interpolators.STANDARD_INTERPOLATOR);
                        animator.setDuration(mAnimationDuration);''',
         '''                        animator.setInterpolator(new android.view.animation.PathInterpolator(
                                .17f, .86f, .21f, 1f));
                        animator.setDuration(Math.min(285, mAnimationDuration));''')
    edit(snack, '''        moveAnimator.setDuration(mAnimationDuration);
        moveAnimator.addListener(''', '''        moveAnimator.setDuration(Math.min(185, mAnimationDuration));
        moveAnimator.addListener(''')
