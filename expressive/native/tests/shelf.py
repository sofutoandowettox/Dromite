"""Host-JVM regression for empty, hidden and late-populated shortcut rows."""
from pathlib import Path
import tempfile, subprocess

src=Path('/work/chromium/src')
base=src/'chrome/android/java'
code=(base/'src/org/chromium/chrome/browser/expressive/TileShelf.java').read_text()
method=code[code.index('    @Override'):]
harness="""
class View {
    int visibility, height;
    int getVisibility(){return visibility;}
    int getMeasuredHeight(){return height;}
}
class ViewGroup extends View {
    View child;
    int getChildCount(){return child==null?0:1;}
    View getChildAt(int i){return child;}
}
class Parent extends ViewGroup {
    static final int VISIBLE=0;
    int getMeasuredWidthAndState(){return 360;}
    void setMeasuredDimension(int w,int h){assert w==360; height=h;}
    protected void onMeasure(int w,int h){height=38+(child==null?0:child.height);}
}
class Shelf extends Parent {
    void test(int expected){onMeasure(360,0); assert height==expected;}
    public static void main(String[] args){
        Shelf s=new Shelf();
        s.test(0);
        ViewGroup grid=new ViewGroup();
        s.child=grid;
        s.test(0);
        grid.child=new View();
        grid.height=grid.child.height=64;
        s.test(102);
        grid.child.visibility=8;
        s.test(0);
        grid.child.visibility=0;
        s.test(102);
        grid.child=null;
        s.test(0);
    }
""" + method
with tempfile.TemporaryDirectory() as work:
    file=Path(work)/'Shelf.java'
    file.write_text(harness)
    jdk=src/'third_party/jdk/current/bin'
    subprocess.run([jdk/'javac',file],check=True)
    subprocess.run([jdk/'java','-ea','-cp',work,'Shelf'],check=True)
xml=(base/'res/xml/main_preferences.xml').read_text()
assert 'AdBlockPreferences' not in xml and 'android:key="adblock"' not in xml
assert xml.count('android:key="dromite_filters"')==1
print('Shelf collapse and restore, legacy removal and filter entry OK')
