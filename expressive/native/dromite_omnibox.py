"""Dromite phone omnibox. Keep Chromium input, navigation and suggestion models."""
from pathlib import Path

ICONS = {
    'search': 'M16.5,10.25 A6.75,6.75 0,1 1,3,10.25 A6.75,6.75 0,1 1,16.5,10.25 M14.8,15.2 L20.5,21 M19,2.5 V6.5 M17,4.5 H21',
    'web': 'M21.5,12 A9.5,9.5 0,1 1,2.5,12 A9.5,9.5 0,1 1,21.5,12 M12,2.5 C6,7 6,17 12,21.5 C18,17 18,7 12,2.5 M3,12 H21',
    'history': 'M3,4 V10 H9 M3.2,9.6 A9,9 0,1 1,4,16 M12,7 V12 L16,14.5',
    'bookmark': 'M5,20 V6 Q5,3 8,3 H16 Q19,3 19,6 V20 Q19,21.5 17.5,20.6 L12,17 L6.5,20.6 Q5,21.5 5,20 Z M9,8 H15',
    'refine': 'M6,14 V6 H14 M6.5,6.5 L17.5,17.5',
    'back': 'M10,5 L3,12 L10,19 M4,12 H16 Q21,12 21,17',
    'trend': 'M2.5,17.5 L9,11 L13,15 L21,6.5 M14.5,6.5 H21 V13',
    'tab': 'M4,14 V7 Q4,3 8,3 H17 M8,11 Q8,7 12,7 H17 Q21,7 21,11 V17 Q21,21 17,21 H12 Q8,21 8,17 Z',
}

def install(src, put):
    root=src/'chrome/browser/ui/android/omnibox'
    res=root/'java/res'
    omni=root/'java/src/org/chromium/chrome/browser/omnibox'
    sug=omni/'suggestions'
    def patch(path,old,new):
        text=path.read_text()
        if new in text: return
        if text.count(old)!=1: raise ValueError(f'Check {path}: {old[:80]}')
        put(path,text.replace(old,new))

    for name, path in ICONS.items():
        mirror=str(name in ('back','refine')).lower()
        put(res/f'drawable/dromite_{name}.xml', f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"
    android:autoMirrored="{mirror}">
    <path android:strokeColor="#FF000000" android:strokeWidth="2"
        android:strokeLineCap="round" android:strokeLineJoin="round"
        android:pathData="{path}" />
</vector>
''')
    anchor='    "java/res/drawable/notes_spark.xml",'
    patch(root/'BUILD.gn',anchor,anchor+''.join(f'\n    "java/res/drawable/dromite_{n}.xml",' for n in ICONS))
    names={'ic_suggestion_magnifier':'search','ic_globe_24dp':'web','ic_history_24dp':'history',
           'ic_star_24dp':'bookmark','btn_suggestion_refine_up':'refine',
           'trending_up_black_24dp':'trend','switch_to_tab':'tab'}
    for path in [sug/'basic/BasicSuggestionProcessor.java',sug/'base/BaseSuggestionViewProcessor.java',
                 omni/'status/StatusMediator.java']:
        text=path.read_text()
        for old,new in names.items():
            text=text.replace('R.drawable.'+old+';', 'R.drawable.dromite_'+new+';')
            text=text.replace('R.drawable.'+old+'\n', 'R.drawable.dromite_'+new+'\n')
            text=text.replace('R.drawable.'+old+',', 'R.drawable.dromite_'+new+',')
        put(path,text)
    patch(res/'layout/omnibox_back_button.xml','@drawable/btn_back','@drawable/dromite_back')
    layout=res/'layout/omnibox_basic_suggestion.xml'
    patch(layout,'android:id="@+id/line_1"','''android:id="@+id/line_1"
        android:fontFamily="sans-serif-medium"
        android:textSize="16sp"
        android:letterSpacing="0"''')
    patch(layout,'android:id="@+id/line_2"','''android:id="@+id/line_2"
        android:textSize="14sp"
        android:letterSpacing="0"''')
    # Accent is drawn inside the same effective bounds as the URL surface.
    # Preserve the specialized hairline, security icon and search engine logo.
    bg=omni/'LocationBarBackgroundDrawable.java'
    put(bg, bg.read_text().replace("mDromiteFocusInk.setStyle(Style.STROKE);", "mDromiteFocusInk.setStyle(Style.FILL);")
        .replace("        mDromiteFocusInk.setStrokeWidth(1.6f * density);\n", "")
        .replace("215 * Math.min", "48 * Math.min"))
    anchor='    private float mCornerRadiusPx;'

    patch(bg,anchor,anchor+'''
    private final Paint mDromiteFocusInk = new Paint(Paint.ANTI_ALIAS_FLAG);

    public void setDromiteFocus(int accent, float fraction, float density) {
        mDromiteFocusInk.setStyle(Style.FILL);
        mDromiteFocusInk.setColor(accent);
        mDromiteFocusInk.setAlpha(Math.round(48 * Math.min(1f, Math.max(0f, fraction))));
    }''')
    patch(bg,'        mBackgroundGradient.mutate();','''        mBackgroundGradient.mutate();
        mDromiteFocusInk.setAlpha(0);''')
    patch(bg,'        mBackgroundGradient.draw(canvas);','''        mBackgroundGradient.draw(canvas);
        if (mDromiteFocusInk.getAlpha() > 0 && mHairlineBehavior != HairlineBehavior.RAINBOW) {
            canvas.drawPath(mHairlinePath, mDromiteFocusInk);
        }''')
    toolbar=root.parent/'toolbar/java/src/org/chromium/chrome/browser/toolbar/top/ToolbarPhone.java'
    put(toolbar, toolbar.read_text().replace("int focusedRadius = Math.round(16f * density);", "int focusedRadius = Math.round(30f * density);"))
    patch(toolbar,'''        int focusedRadius =
                getResources()
                        .getDimensionPixelSize(R.dimen.omnibox_suggestion_bg_round_corner_radius);''','''        float density = getResources().getDisplayMetrics().density;
        int focusedRadius = Math.round(30f * density);
        if (!isLocationBarShownInNtp()) nonFocusedRadius = Math.round(24f * density);
        boolean darkSurface = isIncognito() || (getResources().getConfiguration().uiMode & 48) == 32;
        int accent = darkSurface ? 0xffcbbaff : 0xff5d4891;
        if (!isIncognito() && android.os.Build.VERSION.SDK_INT >= 31) {
            accent = getContext().getColor(darkSurface
                    ? android.R.color.system_accent1_200 : android.R.color.system_accent1_700);
        }
        mLocationBarBackground.setDromiteFocus(accent, mUrlFocusChangeFraction, density);''')
    base=sug/'base/BaseSuggestionView.java'
    section=Path(__file__).with_name('suggestion.java.in').read_text()
    text=base.read_text()
    start=text.find('    // Dromite suggestion surface')
    end=text.index('    public final ImageView decorationIcon;')
    put(base,text[:start if start>=0 else end]+section+'\n'+text[end:])
    binder=sug/'base/BaseSuggestionViewBinder.java'
    anchor='        applySelectableBackground(model, view, getResourceProvider(model));'
    patch(binder,anchor,anchor+'\n        view.setDromitePalette(isIncognito(model));')
    anchor='        updateIcon(rciv, sds, ChromeColors.getSecondaryIconTintRes(isIncognito(model)));'
    patch(binder,anchor,anchor+'''
        baseView.setDromiteDecoration(sds != null && !sds.isLarge && sds.allowTint);''')
    motion=sug/'UnsyncedSuggestionsListAnimation.java'
    patch(motion,'private static final long DURATION = 150;', 'private static final long DURATION = 225;')
    patch(motion,'mAnimator.setInterpolator(Interpolators.LINEAR_OUT_SLOW_IN_INTERPOLATOR);',
          'mAnimator.setInterpolator(new android.view.animation.PathInterpolator(.18f, .85f, .22f, 1f));')
    text=motion.read_text()
    if text.count('Interpolators.')==0:
        put(motion,text.replace('import org.chromium.ui.interpolators.Interpolators;\n',''))
    # Share the existing IME progress. No per-bind timers on recycled rows.
    dropdown=sug/'OmniboxSuggestionsDropdown.java'
    patch(dropdown,'            getChildAt(i).setAlpha(alpha);', '''            applyDromiteReveal(getChildAt(i), alpha);''')
    patch(dropdown,'        child.setAlpha(mChildAlpha);','        applyDromiteReveal(child, mChildAlpha);')
    anchor='    @Override\n    public void onChildAttachedToWindow(View child) {'
    patch(dropdown,anchor,'''    private static void applyDromiteReveal(View child, float alpha) {
        child.setAlpha(alpha);
        float remaining = 1f - Math.min(1f, Math.max(0f, alpha));
        float scale = 1f - .035f * remaining * remaining;
        child.setScaleX(scale);
        child.setScaleY(scale);
    }

'''+anchor)
    patch(dropdown,'        child.setAlpha(1.0f);','        applyDromiteReveal(child, 1.0f);')
