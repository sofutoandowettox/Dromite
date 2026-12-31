"""Host contract checks for the installed Chromium overlay, without a device."""
from pathlib import Path
import tempfile, subprocess, sys
import xml.etree.ElementTree as ET

sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from dromite_omnibox import ICONS

src=Path('/work/chromium/src')
root=src/'chrome/browser/ui/android/omnibox'
java=root/'java/src/org/chromium/chrome/browser/omnibox'
sug=java/'suggestions'
res=root/'java/res'
attr='{http://schemas.android.com/apk/res/android}'
gn=(root/'BUILD.gn').read_text()
processors='\n'.join(p.read_text() for p in (sug/'basic/BasicSuggestionProcessor.java',
    sug/'base/BaseSuggestionViewProcessor.java',java/'status/StatusMediator.java'))
for name,path in ICONS.items():
    filename=f'drawable/dromite_{name}.xml'
    assert gn.count(f'"java/res/{filename}"') == 1
    icon=ET.parse(res/filename).getroot()
    assert icon.find('path').get(attr+'pathData') == path
    assert (icon.get(attr+'autoMirrored') == 'true') == (name in ('back','refine'))
    if name == 'back':
        assert ET.parse(res/'layout/omnibox_back_button.xml').getroot().get(attr+'src')=='@drawable/dromite_back'
    else:
        assert 'R.drawable.dromite_'+name in processors
binder=(sug/'base/BaseSuggestionViewBinder.java').read_text()
assert 'setDromiteDecoration(sds != null && !sds.isLarge && sds.allowTint)' in binder

def extract(file, start, end):
    text=(sug/file).read_text()
    i=text.index(start)
    return text[i:text.index(end,i)].replace('@Override','')

program="""
class RowTest {
    static class View {
        float alpha=1,x=1,y=1,dy;
        int filter;
        void setColorFilter(int c){filter=c;}
        void clearColorFilter(){filter=0;}
        void setScaleX(float scale){x=scale;}
        void setScaleY(float scale){y=scale;}
        void setAlpha(float a){alpha=a;}
        void setTranslationY(float t){dy=t;}
    }
    boolean mTintDecoration;
    int mAccent=0xffcbbaff;
    float mChildAlpha=1,mChildVerticalTranslation;
    View decorationIcon=new View();
    View current=new View();
    int getChildCount(){return 1;}
    View getChildAt(int i){return current;}
    void invalidate(){}
    void invalidateItemDecorations(){}
""" + extract('OmniboxSuggestionsDropdown.java','    public void setChildAlpha(', '    /** Resests') + extract(
    'base/BaseSuggestionView.java','    void setDromiteDecoration(', '    @Override') + """
    void check(){
        for(int i=0;i<=100;i++){
            float a=i/100f;
            mChildVerticalTranslation=(i%2==0?1:-1)*10*(1-a);
            setChildAlpha(a);
            View extra=new View();
            onChildAttachedToWindow(extra);
            assert extra.alpha==a && current.alpha==a;
            assert extra.x==current.x && extra.x==extra.y && extra.x>=.965f && extra.x<=1;
            assert extra.dy==mChildVerticalTranslation;
            onChildDetachedFromWindow(extra);
            assert extra.alpha==1 && extra.x==1 && extra.y==1 && extra.dy==0;
        }
        assert current.alpha==1 && current.x==1 && current.y==1;
        setDromiteDecoration(true);
        assert decorationIcon.filter==mAccent;
        setDromiteDecoration(false);
        assert decorationIcon.filter==0;
        System.out.println("101 animation positions, detach/reattach and icon tint reset OK");
    }
    public static void main(String[] args){new RowTest().check();}
}
"""
with tempfile.TemporaryDirectory() as work:
    test=Path(work)/'RowTest.java'
    test.write_text(program)
    java_bin=src/'third_party/jdk/current/bin'
    subprocess.run([java_bin/'javac',test],check=True)
    subprocess.run([java_bin/'java','-ea','-cp',work,'RowTest'],check=True)
print(len(ICONS),'vector references and RTL flags OK')
