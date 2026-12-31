"""Run the actual wave drawing method against a desktop Canvas shim.
This checks geometry and scheduling only, not Android visibility/layout."""
from pathlib import Path
import tempfile, subprocess

here = Path(__file__).resolve().parents[1]
src = (here / 'wave.java.in').read_text()
src = src.replace('android.graphics.', '').replace('android.os.SystemClock.uptimeMillis()', 'clock')
src = src.replace('@Override', '').replace('super.onDraw(canvas);','assert false;')
driver = """
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
class Wave {
    static boolean rtl, enabled=true, scheduled;
    static long clock;
    static float p;
    static int primary;
    static final int VISIBLE=0;
    final float density=2;
    Wave getResources(){return this;}
    Wave getDisplayMetrics(){return this;}
    float getAlpha(){return 1;}
    int getWindowVisibility(){return VISIBLE;}
    boolean isShown(){return true;}
    int getForegroundColor(){return primary;}
    int getWidth(){return 720;}
    int getHeight(){return 18;}
    int getLayoutDirection(){return rtl?1:0;}
    float getProgress(){return p;}
    boolean shouldAnimateCompositedLayer(){return false;}
    void postInvalidateDelayed(int delay){scheduled=true;}
    static class View {static final int LAYOUT_DIRECTION_RTL=1;}
    static class ValueAnimator {static boolean areAnimatorsEnabled(){return enabled;}}
    static class Paint {
        static final int ANTI_ALIAS_FLAG=1;
        enum Cap{ROUND} enum Join{ROUND} enum Style{FILL,STROKE}
        Paint(int flag){}
        int color,alpha;
        float width;
        void setStrokeCap(Cap cap){}
        void setStrokeJoin(Join join){}
        void setStyle(Style style){}
        void setColor(int rgb){color=rgb;alpha=255;}
        void setStrokeWidth(float w){width=w;}
        void setAlpha(int a){alpha=a;}
    }
    static class Path extends Path2D.Float {
        boolean isEmpty(){return getCurrentPoint()==null;}
        void rewind(){reset();}
    }
    static class Canvas {
        Graphics2D g;
        Canvas(Graphics2D g){this.g=g;}
        int save(){return 0;}
        void restoreToCount(int count){}
        void scale(float x,float y,float a,float b){g.translate(a,b);g.scale(x,y);g.translate(-a,-b);}
        void setup(Paint ink) {
            g.setColor(new Color(ink.color | ink.alpha<<24,true));
            g.setStroke(new BasicStroke(ink.width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        }
        void drawLine(float a,float b,float c,float d,Paint ink){
            setup(ink);g.draw(new Line2D.Float(a,b,c,d));
        }
        void drawCircle(float x,float y,float r,Paint ink){
            setup(ink);g.fill(new Ellipse2D.Float(x-r,y-r,2*r,2*r));
        }
        void drawPath(Path path,Paint ink){
            setup(ink);
            Point2D tip=path.getCurrentPoint();
            if(Math.abs(tip.getX()-(3.2+713.6*p))>.001)throw new AssertionError(tip);
            g.draw(path);
        }
    }
    public static void main(String[] args) throws Exception {
        Wave v=new Wave();
        for(int frame=0;frame<122;frame++) {
            BufferedImage img=new BufferedImage(800,192,BufferedImage.TYPE_INT_RGB);
            clock=frame*40L;
            enabled=frame<120;
            p=enabled ? Math.min(1f,frame/112f) : .6f;
            for(int j=0;j<2;j++) {
                Graphics2D g=img.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(new Color(j==0?0x1d1924:0xf9f4ff));
                g.fillRect(0,j*96,800,96);
                primary=j==0?0xd4baff:0x6844a5;
                g.translate(40,39+96*j);
                rtl=frame==121;
                scheduled=false;
                v.onDraw(new Canvas(g));
                if(scheduled!=(enabled && p>0 && p<1))throw new AssertionError();
                g.dispose();
            }
            if(enabled)ImageIO.write(img,"png",new File(String.format("%03d.png",frame)));
        }
    }
"""
with tempfile.TemporaryDirectory() as work:
    Path(work, 'Wave.java').write_text(driver + src + '}\n')
    subprocess.run(['java','Wave.java'],cwd=work,check=True)
    subprocess.run(['ffmpeg','-loglevel','error','-y','-framerate','25','-i','%03d.png',
        '-filter_complex','split[a][b];[a]palettegen[p];[b][p]paletteuse=dither=none',
        str(here.parents[1]/'.local'/'Dromite-wave.gif')],cwd=work,check=True)
