"""Run in CrLabsAndroid after apply-ui.py. Exercise installed Java methods with a host JVM."""
from pathlib import Path
import tempfile, subprocess
import xml.etree.ElementTree as ET

src = Path('/work/chromium/src')
chrome = src/'chrome/android/java/src/org/chromium/chrome/browser'
hub = src/'chrome/browser/hub/internal/android/java/src/org/chromium/chrome/browser/hub'
tab = src/'chrome/android/features/tab_ui/java/src/org/chromium/chrome/browser/tasks/tab_management'
sheet = src/'components/browser_ui/bottomsheet/android/internal/java/src/org/chromium/components/browser_ui/bottomsheet/BottomSheet.java'
swipe = (chrome/'compositor/layouts/ToolbarSwipeLayout.java').read_text()
edge = (chrome/'gesturenav/NavigationBubble.java').read_text()
cards = (tab/'TabGridItemTouchHelperCallback.java').read_text()
stagger = (hub/'TabListHubLayoutAnimatorProvider.java').read_text()

def section(s, start, end):
    pos = s.index(start)
    return s[pos:s.index(end, pos)]

def constant(s, name):
    return next(line for line in s.splitlines() if name+' =' in line and 'static final' in line)

code = """
class Motion {
    static class ValueAnimator {
        static boolean enabled=true;
        static boolean areAnimatorsEnabled(){return enabled;}
    }
    static class Icon {
        float angle,x,y;
        void setRotation(float a){angle=a;}
        void setScaleX(float scale){x=scale;}
        void setScaleY(float scale){y=scale;}
    }
    Icon mIcon=new Icon();
    float sx,sy;
    void setScaleX(float x){sx=x;}
    void setScaleY(float y){sy=y;}
""" + constant(swipe,'ANIMATION_SPEED_SCREEN_MS') + constant(stagger,'VIEW_ANIMATION_DELAY_MS') + """
""" + section(swipe,'    private static float smoothInput','    private void init()') + section(
    edge,'    void setDromitePull','    /** Sets the correct tinting') + section(
    stagger,'    private long getAnimationDelayForIndex','\n}') + """
    static float alpha(float dX,float mSwipeToDismissThreshold) {
""" + section(cards,'            float amount = Math.min(1f, Math.abs(dX)', '            assert viewHolder') + """
        return alpha;
    }
    static long settle(float distance, float height, boolean isExpand){
        long duration=isExpand?350:250;
        float offset=0;
""" + section(sheet.read_text(),'        float travel = Math.min(1f, distance /','        mSettleAnimator.setDuration(duration);').replace('getMaxSheetHeight()', 'height') + """
        return duration;
    }
    void test(){
        for(int i=-1000;i<=1000;i++){
            float input=i;
            float one=smoothInput(0,input,16);
            float two=smoothInput(smoothInput(0,input,8),input,8);
            assert Math.abs(one-two)<.001f;
            assert Math.abs(one)<=Math.abs(input);
            assert smoothInput(one,input,50)==input;
            assert smoothInput(one,-input,16)==-smoothInput(-one,input,16);
            assert alpha(input,120)==alpha(-input,120);
            assert alpha(input,120)>.199f && alpha(input,120)<=1;
        }
        assert alpha(0,120)==1;
        for(int i=0;i<=400;i++){
            long d=dromiteSettleDuration(i,400,400);
            assert d==dromiteSettleDuration(-i,-400,400);
            assert d>=1 && d<=325;
            if(i>0) assert d<=dromiteSettleDuration(i-1,400,400);
            assert dromiteSettleDuration(i,0,400)<=240;
            assert getAnimationDelayForIndex(i)<=72;
            assert settle(i,400,true)>=120 && settle(i,400,true)<=350;
            assert settle(i,400,false)>=120 && settle(i,400,false)<=250;
            setDromitePull(i/400f,true);
            float angle=mIcon.angle;
            setDromitePull(i/400f,false);
            assert angle==-mIcon.angle;
            assert sx>=.83f && sx<=1.1f && sy>=.83f && sy<=1;
        }
        assert sx==1 && sy==1 && mIcon.angle==0;
        ValueAnimator.enabled=false;
        setDromitePull(0,false);
        assert sx==1 && sy==1 && mIcon.angle==0 && mIcon.x==1 && mIcon.y==1;
        System.out.println("Tracking, reversals, settle bounds, fade, sheet timing and arrow reset OK");
    }
    public static void main(String[] args){ new Motion().test(); }
}
"""
with tempfile.TemporaryDirectory() as work:
    path=Path(work)/'Motion.java'
    path.write_text(code)
    jdk=src/'third_party/jdk/current/bin'
    subprocess.run([jdk/'javac',path], check=True)
    subprocess.run([jdk/'java','-ea','-cp',work,'Motion'], check=True)

assert 'viewHolder.itemView.setRotation(0f);' in cards
assert 'mFromTab' in swipe and 'mLeftToolbarOverlay.setAnonymize(mLeftTab != mFromTab)' in swipe
styles=src/'components/browser_ui/styles/android/java/res'
for folder in ('anim','anim-v33','animator'):
    files=list((styles/folder).glob('shared_x_axis_*.xml'))
    assert len(files)==4
    for path in files:
        ET.parse(path)
        assert '25%' not in path.read_text() and '30dp' not in path.read_text()
print("12 shared-axis resources checked")
