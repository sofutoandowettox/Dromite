"""Source and host-JVM checks, not Android rendering tests."""
from pathlib import Path
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import dromite_actions

src = Path('/work/chromium/src')
def unchanged(path, code):
    assert path.read_text() == code, path

dromite_actions.install(src, unchanged)
def require_ids(path, *ids):
    names = {node.get('{http://schemas.android.com/apk/res/android}id', '').split('/')[-1]
             for node in ET.parse(path).iter()}
    assert set(ids) <= names, (path, set(ids) - names)

require_ids(src/'chrome/android/java/res/layout/context_menu_header_text.xml',
            'menu_header_page_title', 'menu_header_alt_text','menu_header_url')
res = src/'components/permissions/android/res'
require_ids(res/'layout/permission_dialog.xml','text')
for layout in ['layout','layout-sw600dp']:
    require_ids(res/layout/'permission_dialog_vertical_buttons_permission_header.xml',
                'icon_container','text','icon')
files = list((src/'chrome/browser/download/internal/android/java/res/layout').glob(
    'download_manager_in_progress*item.xml'))
assert len(files) >= 3
for path in files:
    require_ids(path, 'action_button','cancel_button','caption')

tabs = src/'chrome/android/features/tab_ui/java/src/org/chromium/chrome/browser/tasks/tab_management'
s = (tabs/'TabGridDialogView.java').read_text()
method = s[s.index('    private void animateUngroupTarget'):s.index('    private void updateUngroupBarTextView')]
method = method.replace('@UngroupBarStatus ', '').replace(
    'android.animation.ValueAnimator.areAnimatorsEnabled()', 'enabled').replace(
    'android.view.animation.PathInterpolator', 'PathInterpolator')
java = """
class DropTest {
    static class UngroupBarStatus { static final int SHOW=0, HIDE=1, HOVERED=2; }
    static class PathInterpolator { PathInterpolator(float... args) {} }
    boolean enabled;
    float x,y;
    int cancels, starts;
    DropTest mUngroupBarTextView=this;
    DropTest animate(){return this;}
    void cancel(){cancels++;}
    void setScaleX(float v){x=v;}
    void setScaleY(float v){y=v;}
    DropTest scaleX(float v){x=v;return this;}
    DropTest scaleY(float v){y=v;return this;}
    DropTest setDuration(long v){assert v>0 && v<=250;return this;}
    DropTest setInterpolator(PathInterpolator p){return this;}
    void start(){starts++;}
""" + method + """
    public static void main(String[] args) {
        for (boolean enabled : new boolean[]{true,false}) {
            DropTest t=new DropTest();
            t.enabled=enabled;
            for (int state : new int[]{0,2,0,2,1}) {
                t.animateUngroupTarget(state);
                assert t.x==t.y && t.x==(state==2 ? 1f : .945f);
            }
            assert t.cancels==5 && t.starts==(enabled ? 4 : 0);
        }
    }
}"""
with tempfile.TemporaryDirectory() as work:
    path = Path(work)/'DropTest.java'
    path.write_text(java)
    jdk = src/'third_party/jdk/current/bin'
    subprocess.run([jdk/'javac',path], check=True)
    subprocess.run([jdk/'java','-ea','-cp',work,'DropTest'], check=True)
print('Overlay, prompt and menu layouts, download controls and group hover/reset OK')
