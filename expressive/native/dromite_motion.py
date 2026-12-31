"""Install Dromite motion on Chromium's existing gesture and animation paths."""
from pathlib import Path


def install(src, put):
    browser = src / 'chrome/android/java/src/org/chromium/chrome/browser'
    grid = src / 'chrome/android/features/tab_ui/java/src/org/chromium/chrome/browser/tasks/tab_management'
    hub = src / 'chrome/browser/hub/internal/android/java/src/org/chromium/chrome/browser/hub'

    def patch(path, before, after):
        code = path.read_text()
        if after in code:
            return
        if code.count(before) != 1:
            raise ValueError(f'Check {path}: {before[:80]}')
        put(path, code.replace(before, after))

    def region(path, start, end, body):
        code = path.read_text()
        pos = code.index(start)
        put(path, code[:pos] + body + code[code.index(end,pos):])

    swipe = browser / 'compositor/layouts/ToolbarSwipeLayout.java'
    patch(swipe,'ANIMATION_SPEED_SCREEN_MS = 500.0f;', 'ANIMATION_SPEED_SCREEN_MS = 325.0f;')
    patch(swipe,'SWITCH_TO_TAB_DURATION_MS = 350;', 'SWITCH_TO_TAB_DURATION_MS = 295;')
    patch(swipe,'        float start = mOffsetTarget;', '''        // Fling prediction chooses the destination but must not jump the first frame.
        float start = mOffset;''')
    patch(swipe,'        long duration = (long) (ANIMATION_SPEED_SCREEN_MS * Math.abs(start - end) / getWidth());',
          '''        long duration = dromiteSettleDuration(start, end, getWidth());''')
    patch(swipe,'        offsetAnimation.addUpdateListener(','''        offsetAnimation.setInterpolator(
                new android.view.animation.PathInterpolator(.22f, .78f, .2f, 1f));
        offsetAnimation.addUpdateListener(''')
    patch(swipe,'        if (duration <= 0) return;', '''        if (duration <= 0) {
            mOffset = mOffsetTarget = end;
            requestUpdate();
            return;
        }
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) duration = 1;''')
    patch(swipe,'        mOffset = smoothInput(mOffset, mOffsetTarget);','''        if (getWidth() <= 0) return;
        mOffset = smoothInput(mOffset, mOffsetTarget, dt);''')
    patch(swipe,'            rightX = MathUtils.interpolate(0.0f, getWidth() + mSpaceBetweenTabs, progress);',
          '''            float gap = mSpaceBetweenTabs + 12f * (4f * progress * (1f - progress));
            rightX = MathUtils.interpolate(0.0f, getWidth() + gap, progress);''')
    patch(swipe,'                            - mSpaceBetweenTabs\n','                            - gap\n')
    start='    /**\n     * Smoothes input signal.'
    if start in swipe.read_text():
        region(swipe, start, '    private void init() {','''    // dt is in milliseconds. One 16 ms interval and two 8 ms intervals
    // should remove the same fraction of the remaining tracking error.
    private static float smoothInput(float current, float input, long dt) {
        float error = Math.max(-30f, Math.min(30f, current - input));
        if (Math.abs(error) < .1f || dt > 48) return input;
        return input + error * (float) Math.exp(-Math.max(1L, dt) / 9.0);
    }

    private static long dromiteSettleDuration(float start, float end, float width) {
        if (width <= 0) return 1;
        float distance = Math.min(1f, Math.abs(end - start) / width);
        if (distance < .001f) return 1;
        float max = end == 0 ? 240f : ANIMATION_SPEED_SCREEN_MS;
        return Math.round(78f + (max - 78f) * (float) Math.sqrt(distance));
    }

''')

    # Use the same interpolation for the thumbnail, its corners and the fake controls.
    zoom = hub/'ShrinkExpandHubLayoutAnimatorProvider.java'
    patch(zoom,'''        if (animationType == HubLayoutAnimationType.EXPAND_NEW_TAB) {
            return Interpolators.STANDARD_INTERPOLATOR;
        }
        return Interpolators.EMPHASIZED;''','''        if (animationType == HubLayoutAnimationType.SHRINK_TAB) {
            return new android.view.animation.PathInterpolator(.24f, .08f, .12f, 1f);
        }
        return new android.view.animation.PathInterpolator(.16f, .72f, .15f, 1f);''')
    tablist = hub/'TabListHubLayoutAnimatorProvider.java'
    patch(tablist,'VIEW_ANIMATION_DELAY_MS = 33;', 'VIEW_ANIMATION_DELAY_MS = 18;')
    patch(tablist,'return index * VIEW_ANIMATION_DELAY_MS;',
          'return Math.max(0, Math.min(4, index)) * VIEW_ANIMATION_DELAY_MS;')
    patch(tablist,'(views.size() - 1) * VIEW_ANIMATION_DELAY_MS + mDurationMs;',
          'getAnimationDelayForIndex(views.size() - 1) + mDurationMs;')
    patch(tablist,'scaleAnimator.setInterpolator(Interpolators.STANDARD_INTERPOLATOR);',
          '''scaleAnimator.setInterpolator(
                new android.view.animation.PathInterpolator(.2f, .84f, .18f, 1f));''')

    touch = grid/'TabGridItemTouchHelperCallback.java'
    patch(touch,'        super.clearView(recyclerView, viewHolder);','''        super.clearView(recyclerView, viewHolder);
        viewHolder.itemView.setRotation(0f);''')
    patch(touch,'            float alpha = Math.max(0.2f, 1f - 0.8f * Math.abs(dX) / mSwipeToDismissThreshold);',
          '''            float amount = Math.min(1f, Math.abs(dX) / Math.max(1f, mSwipeToDismissThreshold));
            float alpha = 1f - .8f * amount * amount * (3f - 2f * amount);''')
    patch(touch,'            cardModel.set(TabListModel.CardProperties.CARD_ALPHA, alpha);',
          '''            if (TabProperties.isTabOrTabGroup(viewHolderModel)) {
                viewHolder.itemView.setRotation(android.animation.ValueAnimator.areAnimatorsEnabled()
                        ? Math.copySign(3.5f * amount * amount, dX) : 0f);
            }
            cardModel.set(TabListModel.CardProperties.CARD_ALPHA, alpha);''')
    animator = grid/'TabListItemAnimator.java'
    patch(animator,'            setMoveDuration(DEFAULT_MOVE_DURATION);','''            setMoveDuration(DEFAULT_MOVE_DURATION);
            setAddDuration(205);''')
    patch(animator,'        return Interpolators.STANDARD_INTERPOLATOR;',
          '        return new android.view.animation.PathInterpolator(.2f, .82f, .23f, 1f);')
    patch(animator,'    private static final float REMOVE_PART_1_FINAL_SCALE = 0.6f;\n    private static final float REMOVE_PART_2_FINAL_SCALE = 0f;\n',
          '    private static final float EXIT_SCALE = .78f;\n')
    region(animator,'    private Animator buildTabRemoveAnimator(ViewHolder holder) {',
            '    @VisibleForTesting\n    void dispatchFinishedWhenAllAnimationsDone()', '''    private Animator buildTabRemoveAnimator(ViewHolder holder) {
        View view = holder.itemView;
        AnimatorSet exit = new AnimatorSet();
        exit.playTogether(
                ObjectAnimator.ofFloat(view, View.SCALE_X, EXIT_SCALE),
                ObjectAnimator.ofFloat(view, View.SCALE_Y, EXIT_SCALE),
                ObjectAnimator.ofFloat(view, View.ALPHA, 0f));
        exit.setDuration(getRemoveDuration());
        exit.setInterpolator(new android.view.animation.PathInterpolator(.36f, 0f, .52f, 1f));
        exit.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animator) {
                dispatchRemoveStarting(holder);
                mIsAnimatorRunningSupplier.set(true);
            }

            @Override
            public void onAnimationEnd(Animator animator) {
                view.setScaleX(ORIGINAL_SCALE);
                view.setScaleY(ORIGINAL_SCALE);
                view.setAlpha(1f);
                view.setRotation(0f);
                dispatchRemoveFinished(holder);
                mRemovals.remove(holder);
                dispatchFinishedWhenAllAnimationsDone();
            }
        });
        return exit;
    }

''')
    patch(animator,'        alphaAnimator.setDuration(duration);','''        if (holderMap == mAdds && !TabUiFeatureUtilities.shouldUseListMode()) {
            AnimatorSet enter = new AnimatorSet();
            enter.playTogether(alphaAnimator,
                    ObjectAnimator.ofFloat(view, View.SCALE_X, .91f, 1f),
                    ObjectAnimator.ofFloat(view, View.SCALE_Y, .91f, 1f));
            enter.setInterpolator(new android.view.animation.PathInterpolator(.16f, .8f, .2f, 1f));
            enter.setDuration(duration);
            enter.addListener(buildAnimatorListener(holder, view, onStarting, () -> {
                view.setScaleX(1f);
                view.setScaleY(1f);
                onFinished.run();
            }, holderMap));
            return enter;
        }
        alphaAnimator.setDuration(duration);''')

    # The in-page history gesture is distinct from Android's system back animation.
    bubble = browser/'gesturenav/NavigationBubble.java'
    edge = browser/'gesturenav/SideSlideLayout.java'
    anchor='    /** Sets the correct tinting on the arrow icon. */'
    patch(bubble,anchor,'''    void setDromitePull(float fraction, boolean forward) {
        float p = Math.min(1f, Math.max(0f, fraction));
        if (!ValueAnimator.areAnimatorsEnabled()) p = 1f;
        float eased = p * (2f - p);
        float stretch = 4f * p * (1f - p);
        setScaleX(.83f + .17f * eased + .09f * stretch);
        setScaleY(.83f + .17f * eased);
        mIcon.setRotation((forward ? 1f : -1f) * 15f * (1f - eased));
        mIcon.setScaleX(.87f + .13f * eased);
        mIcon.setScaleY(.87f + .13f * eased);
    }

'''+anchor)
    patch(edge,'        mArrowView.setFaded(false, false);\n        return true;', '''        mArrowView.setFaded(false, false);
        mArrowView.setDromitePull(0f, false);
        return true;''')
    patch(edge,'        if (lastForward != mIsForward) {','''        mArrowView.setDromitePull(
                navigating ? 1f : originalDragPercent / THRESHOLD_MULTIPLIER, mIsForward);
        if (lastForward != mIsForward) {''')
    patch(edge,'    public void reset() {\n        mIsBeingDragged = false;', '''    public void reset() {
        mArrowView.setDromitePull(1f, false);
        mIsBeingDragged = false;''')
    patch(edge,'SCALE_DOWN_DURATION_MS = 600;', 'SCALE_DOWN_DURATION_MS = 235;')
    patch(edge,'ANIMATE_TO_START_DURATION_MS = 500;', 'ANIMATE_TO_START_DURATION_MS = 255;')
    patch(edge,'scalingDown.setInterpolator(Interpolators.LINEAR_INTERPOLATOR);',
          'scalingDown.setInterpolator(Interpolators.FAST_OUT_SLOW_IN_INTERPOLATOR);')

    sheet = src/'components/browser_ui/bottomsheet/android/internal/java/src/org/chromium/components/browser_ui/bottomsheet/BottomSheet.java'
    patch(sheet,'        mSettleAnimator.setDuration(duration);','''        // A short drag near a detent should finish sooner than a full-screen reveal.
        float distance = Math.abs(getCurrentOffsetPx() - getSheetHeightForState(targetState));
        float travel = Math.min(1f, distance / Math.max(1f, getMaxSheetHeight()));
        duration = Math.round(120 + (duration - 120) * Math.sqrt(travel));
        mSettleAnimator.setDuration(duration);''')
    patch(sheet,'        mSettleAnimator.setInterpolator(Interpolators.EMPHASIZED);',
          '''        mSettleAnimator.setInterpolator(isExpand
                ? new android.view.animation.PathInterpolator(.16f, .74f, .18f, 1f)
                : Interpolators.EMPHASIZED);''')
    patch(sheet,'        setTranslationY(translationY);','''        setTranslationY(translationY);
        if (mHandlebar != null && mHandlebar.getVisibility() == android.view.View.VISIBLE) {
            float p = Math.min(1f, Math.max(0f, offset / Math.max(1f, getMaxSheetHeight())));
            float stretch = ValueAnimator.areAnimatorsEnabled() ? 4f * p * (1f - p) : 0f;
            mHandlebar.setScaleX(1f + .16f * stretch);
        }''')

    # Shorten the existing shared-axis transitions for settings and supporting
    # activities. Keep the platform backdrop, alpha hand-off and original timing.
    styles = src/'components/browser_ui/styles/android/java/res'
    for folder in ('anim', 'anim-v33', 'animator'):
        for path in (styles/folder).glob('shared_x_axis_*.xml'):
            code = path.read_text()
            front = path.stem in ('shared_x_axis_open_enter', 'shared_x_axis_close_exit')
            code = code.replace('25%"', '14%"' if front else '7%"')
            code = code.replace('30dp"', '28dp"' if front else '14dp"')
            put(path, code)
