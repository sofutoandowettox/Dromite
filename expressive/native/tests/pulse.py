"""Host JVM test of the actual Pulse scheduler with fake time, memory and Android bindings."""
from pathlib import Path
import re, subprocess, tempfile
here = Path(__file__).resolve().parents[1]
src = Path('/work/chromium/src')
browser = src/'chrome/android/java/src/org/chromium/chrome/browser'
for name in ['Pulse.java', 'PulsePolicy.java', 'PulsePanel.java']:
    assert (here/'ui'/name).read_text() == (browser/'expressive'/name).read_text()
native = (src/'chrome/browser/android/preferences/about_settings_bridge.cc').read_text()
assert (here/'pulse.cc.in').read_text().strip() in native
for guard in ('HadUserEdits()', 'HadFormInteraction()', 'UsesWebRTC()', 'IsBeingCaptured()',
              'GetCurrentlyPlayingVideoCount()', 'HasPictureInPictureVideo()', 'GetHasPostData()',
              'CanDiscardWithCustomRecentVisibilityWindow(', 'NeedToFireBeforeUnloadOrUnloadEvents()'):
    assert guard in (here/'pulse.cc.in').read_text()
xml = (src/'chrome/android/java/res/xml/main_preferences.xml').read_text()
assert xml.count('android:key="dromite_pulse"') == 1

stubs = """
import java.util.*;
import java.util.function.Consumer;
import java.lang.ref.WeakReference;
class Looper {static Looper getMainLooper(){return null;}}
class Handler {
    static Runnable pending;
    Handler(Looper l){}
    void postDelayed(Runnable task,long ms){assert pending==null; pending=task;}
    void removeCallbacks(Runnable t){pending=null;}
    static void run(){Runnable r=pending; pending=null; r.run();}
}
class PowerManager {
    static boolean low;
    boolean isPowerSaveMode(){return low;}
}
class ActivityManager {
    static boolean low;
    static class MemoryInfo { boolean lowMemory; long availMem,threshold; }
    void getMemoryInfo(MemoryInfo info){info.lowMemory=low;}
}
class Context {
    <T> T getSystemService(Class<T> c){
        return c.cast(c==PowerManager.class ? new PowerManager() : new ActivityManager());
    }
}
class SharedPreferences {
    int mode;
    boolean release;
    int getInt(String k, int v){return mode;}
    boolean getBoolean(String k, boolean v){return release;}
    SharedPreferences edit(){return this;}
    SharedPreferences putInt(String k,int v){mode=v;return this;}
    SharedPreferences putBoolean(String k,boolean v){release=v;return this;}
    void apply(){}
}
class ContextUtils {
    static final SharedPreferences p=new SharedPreferences();
    static SharedPreferences getAppSharedPreferences(){return p;}
}
class ChromeTabbedActivity extends Context {
    final TabModelSelector selector=new TabModelSelector();
    boolean isFinishing(){return false;}
    boolean isDestroyed(){return false;}
    boolean areTabModelsInitialized(){return true;}
    TabModelSelector getTabModelSelector(){return selector;}
}
class TabModelSelector {
    TabModel model=new TabModel();
    boolean privateMode;
    boolean isTabStateInitialized(){return true;}
    boolean isIncognitoSelected(){return privateMode;}
    TabModel getModel(boolean incognito){assert !incognito;return model;}
}
class TabModel {
    ArrayList<Tab> tabs=new ArrayList<>();
    TabModel getCurrentTabSupplier(){return this;}
    Tab get(){return tabs.get(0);}
    Tab getTabById(int i){return tabs.get(i);}
    Tab getTabAt(int i){return tabs.get(i);}
    int getCount(){return tabs.size();}
}
class MediaState {static final int NONE=0;}
class Tab {
    int id,media,discarded;
    boolean pinned,hidden=true;
    Consumer<Long> response;
    WebContents wc=new WebContents();
    Tab(int n){id=n;}
    boolean isInitialized(){return true;}
    boolean isDestroyed(){return false;}
    boolean isClosing(){return false;}
    boolean isOffTheRecord(){return false;}
    boolean isIncognito(){return false;}
    boolean isNativePage(){return false;}
    boolean isDetachedFromActivity(){return false;}
    boolean isCustomTab(){return false;}
    boolean isTabInPWA(){return false;}
    boolean isHidden(){return hidden;}
    boolean isUserInteractable(){return false;}
    boolean getIsPinned(){return pinned;}
    boolean isLoading(){return false;}
    boolean isBeingRestored(){return false;}
    boolean isShowingCustomView(){return false;}
    boolean isShowingErrorPage(){return false;}
    boolean isDragging(){return false;}
    Integer getAlertState(){return null;}
    int getMediaState(){return media;}
    WebContents getWebContents(){return wc;}
    long getTimestampMillis(){return id;}
    int getId(){return id;}
    void getMemoryUsageBytes(Consumer<Long> request){response=request;}
    void discard(){discarded++;}
}
class WebContents {
    int age=40;
    boolean frozen,blocked,captured;
    boolean isDestroyed(){return false;}
    boolean isBeingCaptured(){return captured;}
}
class AboutSettingsBridge {
    static int pulsePage(WebContents w,int action,int minutes){
        if(action==2){w.frozen=false; return 0;}
        if(w.blocked || w.age<minutes)return 0;
        if(action==3)return w.frozen?3:0;
        if(w.frozen)return 2;
        if(action==1)w.frozen=true;
        return 1;
    }
}
"""
tests = """
class PulseTest {
    public static void main(String[] args) {
        assert PulsePolicy.idleMinutes(0,false)==15;
        assert PulsePolicy.idleMinutes(0,true)==5;
        assert PulsePolicy.idleMinutes(1,false)==5;
        assert PulsePolicy.idleMinutes(2,true)==0;
        assert PulsePolicy.probeBefore(8,3,5);
        assert PulsePolicy.probeBefore(2,7,9);
        assert !PulsePolicy.probeBefore(2,7,5);
        assert PulsePolicy.pressure(false,125,100);
        assert !PulsePolicy.pressure(false,126,100);
        assert !PulsePolicy.pressure(false,0,0);
        long heavy=96L*1024*1024;
        for(int i=0;i<32;i++)
            assert PulsePolicy.canRelease((i&1)>0,0,(i&2)>0,(i&4)>0,(i&8)>0,
                    (i&16)>0?heavy:heavy-1)==(i==31);
        ChromeTabbedActivity host=new ChromeTabbedActivity();
        ArrayList<Tab> tabs=host.selector.model.tabs;
        for(int i=0;i<8;i++)tabs.add(new Tab(i));
        Tab heavyTab=tabs.get(1);
        tabs.get(2).media=1;
        tabs.get(3).wc.blocked=true;
        tabs.get(4).wc.captured=true;
        tabs.get(5).pinned=true;
        tabs.get(6).wc.age=6;
        tabs.get(7).wc.frozen=true;
        Pulse p=new Pulse();
        p.resume(host);
        Handler.run();
        for(int i=0;i<7;i++)assert tabs.get(i).wc.frozen==(i==1);
        ActivityManager.low=true;
        Handler.run();
        assert heavyTab.response==null;
        Pulse.configure(2,false);
        assert !heavyTab.wc.frozen && Handler.pending==null && tabs.get(7).wc.frozen;
        PowerManager.low=true;
        Pulse.configure(0,true);
        Handler.run();
        assert tabs.get(6).wc.frozen;
        tabs.get(6).pinned=true;
        Handler.run();
        assert heavyTab.response!=null;
        heavyTab.hidden=false;
        heavyTab.response.accept(heavy);
        assert heavyTab.discarded==0;
        heavyTab.hidden=true;
        Handler.run();
        p.pause();
        heavyTab.response.accept(heavy);
        assert heavyTab.discarded==0 && Handler.pending==null;
        p.resume(host);
        Handler.run();
        heavyTab.wc.blocked=true;
        heavyTab.response.accept(heavy);
        assert heavyTab.discarded==0;
        heavyTab.wc.blocked=false;
        Handler.run();
        heavyTab.response.accept(heavy);
        assert heavyTab.discarded==1;
        assert tabs.get(7).discarded==0;
        host.selector.privateMode=true;
        Handler.run();
        assert p.model()==null;
        p.destroy();
        assert Handler.pending==null && Pulse.latest()==null;
        System.out.println("Profiles, pressure, protected tabs, ownership, async cancellation, discard and lifecycle OK");
    }
}
"""
def source(name):
    return re.sub(r'^(?:package|import) .*?;$', '', (here/'ui'/name).read_text(),flags=re.M)
with tempfile.TemporaryDirectory() as work:
    path=Path(work)/'Pulse.java'
    path.write_text(stubs+source('PulsePolicy.java')+source('Pulse.java')+tests)
    jdk=src/'third_party/jdk/current/bin'
    subprocess.run([jdk/'javac',path], check=True)
    subprocess.run([jdk/'java','-ea','-cp',work,'PulseTest'], check=True)
