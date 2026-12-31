"""Reference layout, using the vector path data from the Android overlay.
Run in CrLabsAndroid under WSL. This is not a screenshot or a device test."""
from pathlib import Path
import tempfile, os, sys, subprocess
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from dromite_omnibox import ICONS

def ease(x):
    # Unsynced suggestions use cubic-bezier(.18, .85, .22, 1).
    if x <= 0 or x >= 1: return max(0, min(1, x))
    def curve(a,b,t):
        return 3*(1-t)*(1-t)*t*a + 3*(1-t)*t*t*b + t**3
    lo,hi=0,1
    for _ in range(20):
        mid=(lo+hi)/2
        if curve(.18,.22,mid)<x: lo=mid
        else: hi=mid
    return curve(.85,1,mid)

def scene(dark,progress=1):
    bg,card,accent,ink,muted,badge,bar = (
        ('#19161c','#27222e','#d2baff','#f8f3fa','#c8c0d0','#443b50','#332b3e') if dark else
        ('#fbf8ff','#f0eefa','#6844a5','#221e29','#615b6d','#dfd8f2','#eee7fb'))
    parts=[f'<svg xmlns="http://www.w3.org/2000/svg" width="810" height="786" viewBox="0 0 405 393"><rect width="405" height="393" fill="{bg}"/><g font-family="Roboto">']
    def icon(name,x,y,color,size=22):
        parts.append(f'<path d="{ICONS[name]}" transform="translate({x-size/2} {y-size/2}) scale({size/24})" stroke="{color}" stroke-width="2" fill="none" stroke-linecap="round" stroke-linejoin="round"/>')
    def text(x,y,label,size=16,color=ink,weight=500):
        parts.append(f'<text x="{x}" y="{y}" font-size="{size}" fill="{color}" font-weight="{weight}">{label}</text>')
    parts.append(f'<rect x="10" y="12" width="385" height="48" rx="{24-8*progress}" fill="{bar}" stroke="{accent}" stroke-opacity="{progress}" stroke-width="1.6"/>')
    icon("back",36,36,ink)
    text(63,42,"музеи",weight=400)
    parts.append(f'<path d="M111 25V47" stroke="{accent}" stroke-width="2"/><path d="M364 30l12 12m0 -12l-12 12" stroke="{ink}" stroke-width="2" stroke-linecap="round"/>')
    for i,(name,title,detail) in enumerate([
        ('search','музеи',''),('history','музеи москвы',''),
        ('trend','музеи рядом со мной',''),('bookmark','Музеи Московского Кремля','kreml.ru'),
        ('web','Музеи России','museum.ru')]):
        y=72+i*63
        scale=1-.035*(1-progress)**2
        cy=y+30
        parts.append(f'<g opacity="{progress}" transform="translate(202.5 {cy+12*(1-progress)}) scale({scale}) translate(-202.5 {-cy})">')
        t,b=24 if i==0 else 9,24 if i==4 else 9
        parts.append(f'<path d="M{7+t} {y}H{398-t}q{t} 0 {t} {t}V{y+60-b}q0 {b} -{b} {b}H{7+b}q-{b} 0 -{b} -{b}V{y+t}q0 -{t} {t} -{t}Z" fill="{card}"/><rect x="18" y="{y+12}" width="36" height="36" rx="12" fill="{badge}"/>')
        icon(name,36,y+30,accent)
        text(66,y+(26 if detail else 36),title)
        if detail: text(66,y+45,detail,14,muted,400)
        if i: icon("refine",370,y+30,ink)
        parts.append('</g>')
    return ''.join(parts)+'</g></svg>'

out=Path(__file__).resolve().parents[3]/'.local'
with tempfile.TemporaryDirectory() as work:
    config=Path(work)/'fonts.conf'
    config.write_text(f'<fontconfig><dir>/work/chromium/src/components/test/data/paint_preview</dir><cachedir>{work}</cachedir><include>/etc/fonts/fonts.conf</include></fontconfig>')
    for dark in (True,False):
        svg=Path(work)/'bar.svg'
        svg.write_text(scene(dark))
        png=out/('Dromite-omnibox-'+('dark' if dark else 'light')+'.png')
        subprocess.run(['gdk-pixbuf-thumbnailer','-s','610',svg,png],env=dict(os.environ,FONTCONFIG_FILE=str(config)),check=True)

    if '--frames' in sys.argv:
        frames=out/'omnibox-frames'
        frames.mkdir(exist_ok=True)
        for i in range(14):
            svg.write_text(scene(True,ease(i*20/225)))
            subprocess.run(['gdk-pixbuf-thumbnailer','-s','610',svg,frames/f'{i:02}.png'],
                           env=dict(os.environ,FONTCONFIG_FILE=str(config)),check=True)
