package org.chromium.chrome.browser.expressive;

import android.app.ActivityManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.content.Context;
import android.content.SharedPreferences;

import org.chromium.base.ContextUtils;
import org.chromium.chrome.browser.ChromeTabbedActivity;
import org.chromium.chrome.browser.about_settings.AboutSettingsBridge;
import org.chromium.chrome.browser.tab.MediaState;
import org.chromium.chrome.browser.tab.Tab;
import org.chromium.chrome.browser.tabmodel.TabModel;
import org.chromium.chrome.browser.tabmodel.TabModelSelector;
import org.chromium.content_public.browser.WebContents;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** One coordinator per tabbed activity. All access, including JNI, is on the UI thread. */
public final class Pulse {
    private static final String MODE = "dromite.pulse.profile";
    private static final String RELEASE = "dromite.pulse.release";
    private static final int INSPECT = 0, FREEZE = 1, THAW = 2, CHECK_RELEASE = 3;
    static final int FROZEN = 2, DISCARDED = 4;
    private static final WeakHashMap<Pulse, Boolean> windows = new WeakHashMap<>();
    private static WeakReference<Pulse> latest = new WeakReference<>(null);

    private final WeakHashMap<Tab, WeakReference<WebContents>> sleeping = new WeakHashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::scan;
    private ChromeTabbedActivity activity;
    private boolean running;
    private int cursor, generation;
    private Tab candidate;
    private int minutesThisRound;
    private boolean checkPressure;
    private int previousProbe = -1;

    private static SharedPreferences prefs() { return ContextUtils.getAppSharedPreferences(); }
    static int mode() { return PulsePolicy.profile(prefs().getInt(MODE, 0)); }
    static boolean releaseEnabled() { return prefs().getBoolean(RELEASE, false); }
    static Pulse latest() { return latest.get(); }
    static boolean batterySaver(Context c) {
        PowerManager power = c.getSystemService(PowerManager.class);
        return power != null && power.isPowerSaveMode();
    }

    static void configure(int mode, boolean release) {
        prefs().edit().putInt(MODE, PulsePolicy.profile(mode)).putBoolean(RELEASE, release).apply();
        for (Pulse p : new ArrayList<>(windows.keySet())) {
            if (p == null) continue;
            p.reset();
            p.wakeAll();
            if (p.running) p.schedule(1000);
        }
    }

    public void resume(ChromeTabbedActivity host) {
        activity = host;
        windows.put(this, true);
        latest = new WeakReference<>(this);
        running = true;
        reset();
        schedule(12000);
    }

    public void pause() {
        running = false;
        reset();
    }

    public void destroy() {
        pause();
        wakeAll();
        windows.remove(this);
        if (latest.get() == this) latest.clear();
        activity = null;
    }

    private void reset() {
        handler.removeCallbacks(tick);
        generation++;
        cursor = 0;
        candidate = null;
    }

    private void schedule(long delay) {
        if (running && mode() != PulsePolicy.PERFORMANCE) handler.postDelayed(tick, delay);
    }

    TabModel model() {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || !activity.areTabModelsInitialized()) return null;
        TabModelSelector selector = activity.getTabModelSelector();
        if (!selector.isTabStateInitialized() || selector.isIncognitoSelected()) return null;
        return selector.getModel(false);
    }

    static boolean normal(Tab tab) {
        return tab != null && tab.isInitialized() && !tab.isDestroyed() && !tab.isClosing()
                && !tab.isOffTheRecord() && !tab.isIncognito() && !tab.isNativePage()
                && !tab.isDetachedFromActivity() && !tab.isCustomTab() && !tab.isTabInPWA();
    }

    static int state(Tab tab) {
        if (!normal(tab)) return 0;
        WebContents wc = tab.getWebContents();
        if (wc == null || wc.isDestroyed()) return DISCARDED;
        return AboutSettingsBridge.pulsePage(wc, INSPECT, 0);
    }

    private boolean idle(TabModel model, Tab tab, WebContents wc) {
        return normal(tab) && tab.isHidden() && !tab.isUserInteractable()
                && tab != model.getCurrentTabSupplier().get() && !tab.getIsPinned()
                && !tab.isLoading() && !tab.isBeingRestored() && !tab.isShowingCustomView()
                && !tab.isShowingErrorPage() && !tab.isDragging() && tab.getAlertState() == null
                && tab.getMediaState() == MediaState.NONE && wc != null && !wc.isDestroyed()
                && !wc.isBeingCaptured();
    }

    private boolean owns(Tab tab, WebContents wc) {
        WeakReference<WebContents> ref = sleeping.get(tab);
        return ref != null && wc != null && ref.get() == wc;
    }

    private void wake(Tab tab) {
        WeakReference<WebContents> ref = sleeping.remove(tab);
        WebContents wc = ref == null ? null : ref.get();
        if (wc != null && !wc.isDestroyed() && !tab.isDestroyed() && tab.getWebContents() == wc) {
            AboutSettingsBridge.pulsePage(wc, THAW, 0);
        }
    }

    private void wakeAll() {
        for (Tab tab : new ArrayList<>(sleeping.keySet())) if (tab != null) wake(tab);
        sleeping.clear();
    }

    private boolean pressure() {
        ActivityManager am = activity.getSystemService(ActivityManager.class);
        if (am == null) return false;
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        return PulsePolicy.pressure(info.lowMemory, info.availMem, info.threshold);
    }

    private void scan() {
        if (!running || mode() == PulsePolicy.PERFORMANCE) return;
        TabModel tabs = model();
        if (tabs == null || tabs.getCount() < 2) {
            cursor = 0;
            candidate = null;
            schedule(60000);
            return;
        }
        if (cursor == 0) {
            candidate = null;
            minutesThisRound = PulsePolicy.idleMinutes(mode(), batterySaver(activity));
            checkPressure = releaseEnabled() && pressure();
        }
        int end = Math.min(tabs.getCount(), cursor + PulsePolicy.BATCH);
        while (cursor < end) {
            Tab tab = tabs.getTabAt(cursor++);
            if (tab == null || tab.isDestroyed()) continue;
            WebContents wc = tab.getWebContents();
            if (!idle(tabs, tab, wc)) {
                if (sleeping.containsKey(tab)) wake(tab);
                continue;
            }
            int result = AboutSettingsBridge.pulsePage(wc, FREEZE, minutesThisRound);
            if (result == 1) {
                sleeping.put(tab, new WeakReference<>(wc));
            } else if (result == FROZEN && owns(tab, wc) && checkPressure) {
                // Rotate probes so a small or protected old tab cannot starve the rest.
                if (candidate == null || PulsePolicy.probeBefore(
                        tab.getId(), candidate.getId(), previousProbe)) candidate = tab;
            } else if (result == 0 && sleeping.containsKey(tab)) {
                wake(tab);
            } else if (result == DISCARDED) sleeping.remove(tab);
        }
        if (cursor < tabs.getCount()) {
            schedule(120);
            return;
        }
        cursor = 0;
        if (candidate != null && releaseEnabled() && pressure()) {
            previousProbe = candidate.getId();
            checkMemory(candidate);
        }
        candidate = null;
        schedule(60000);
    }

    private void checkMemory(Tab tab) {
        TabModel tabs = model();
        if (tabs == null || !normal(tab) || tabs.getTabById(tab.getId()) != tab) return;
        WebContents wc = tab.getWebContents();
        if (!owns(tab, wc) || !idle(tabs, tab, wc)
                || AboutSettingsBridge.pulsePage(wc, CHECK_RELEASE, 30) != CHECK_RELEASE) return;
        int ticket = ++generation;
        tab.getMemoryUsageBytes(bytes -> {
            if (!running || generation != ticket || tabs != model() || !normal(tab)
                    || tabs.getTabById(tab.getId()) != tab || !idle(tabs, tab, wc)) return;
            if (!PulsePolicy.canRelease(releaseEnabled(), mode(), pressure(),
                    owns(tab, wc), tab.getWebContents() == wc, bytes)) return;
            if (AboutSettingsBridge.pulsePage(wc, CHECK_RELEASE, 30) != CHECK_RELEASE) return;
            sleeping.remove(tab);
            tab.discard();
        });
    }
}
