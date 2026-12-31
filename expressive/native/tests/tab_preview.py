"""Illustration of the card motion, not an Android capture. Run under CrLabsAndroid."""
from pathlib import Path
import tempfile, os, subprocess
from concurrent.futures import ThreadPoolExecutor

out=Path(__file__).resolve().parents[3]/'.local'/'tab-motion'
out.mkdir(parents=True,exist_ok=True)
def ease(x, a,b,c,d):
    if x<=0 or x>=1: return max(0,min(1,x))
    def curve(a,b,t): return 3*(1-t)**2*t*a+3*(1-t)*t*t*b+t**3
    lo,hi=0,1
    for _ in range(20):
        mid=(lo+hi)/2
        if curve(a,c,mid)<x: lo=mid
        else: hi=mid
    return curve(b,d,mid)

def card(i,x,y,dx=0,scale=1):
    label,base,sky,hills,sun=[
        ('Атлас','#42374e','#baa3fc','#625088','#fff0bf'),
        ('Путеводитель','#302b37','#9edfd4','#2e716d','#fad494'),
        ('Погода','#302b37','#f5ac99','#aa5263','#fff1ac'),
        ('Галерея','#302b37','#b0ceff','#4e679e','#ffd5bf')][i]
    p=min(1,abs(dx)/108)
    opacity=1-.8*p*p*(3-2*p)
    turn=(1 if dx>0 else -1)*3.5*p*p
    return f'''<g transform="translate({x+dx} {y}) rotate({turn}) scale({scale}) translate(-84 -105)" opacity="{opacity}">
      <rect width="168" height="210" rx="24" fill="{base}"/>
      <circle cx="19" cy="21" r="7" fill="{sky}"/>
      <text x="32" y="26" font-size="13" font-weight="500">{label}</text>
      <circle cx="148" cy="21" r="13" fill="#221f29"/>
      <path d="M144 17l8 8m-8 0l8 -8" stroke="#f4eef6" stroke-width="2" stroke-linecap="round"/>
      <g clip-path="url(#page)">
        <rect x="7" y="42" width="154" height="161" fill="#fff9f1"/>
        <rect x="7" y="42" width="154" height="98" fill="{sky}"/>
        <circle cx="{43+25*i}" cy="{82-i*4}" r="22" fill="{sun}"/>
        <path d="M0 123Q41 {50+15*i} 90 104T175 83V150H0Z" fill="{hills}" opacity=".65"/>
        <path d="M0 129Q50 148 113 99T175 130V150H0Z" fill="{hills}"/>
        <path d="M22 164h70 M22 178h119 M22 188h93" fill="none" stroke="{hills}" stroke-width="5" stroke-linecap="round"/>
      </g></g>'''

def scene(i):
    t=i/30
    drag=-65*(ease((t-.3)/.45,.3,.1,.4,1)-ease((t-.85)/.32,.2,.82,.23,1))
    drag+=260*ease((t-1.6)/.55,.45,.04,.68,.5)
    move=ease((t-2.15)/.25,.2,.82,.23,1)
    bits=['''<svg xmlns="http://www.w3.org/2000/svg" width="384" height="520" viewBox="0 0 384 520">
      <defs><clipPath id="page"><rect x="7" y="42" width="154" height="161" rx="19"/></clipPath></defs>
      <rect width="384" height="520" rx="28" fill="#19161c"/>
      <g font-family="Roboto" fill="#faf5fa">
      <rect x="18" y="15" width="36" height="36" rx="12" fill="#d2baff"/>
      <path d="M29 36V30Q29 26 33 26H39M32 33Q32 29 36 29H41Q45 29 45 33V38Q45 42 41 42H36Q32 42 32 38Z M36 34H41" fill="none" stroke="#261b28" stroke-width="2" stroke-linecap="round"/>
      <text x="65" y="41" font-weight="500" font-size="24">Вкладки</text>''',card(0,100,174)]
    # Travel around the first column while reflowing to the previous row.
    bits.append(card(2,100+184*move,398-224*move))
    bits.append(card(3,284-184*move,398))
    if t<2.15: bits.append(card(1,284,174,drag))
    return ''.join(bits)+'</g></svg>'

with tempfile.TemporaryDirectory() as work:
    conf=Path(work)/'fonts.conf'
    conf.write_text(f'<fontconfig><dir>/work/chromium/src/components/test/data/paint_preview</dir><cachedir>{work}</cachedir><include>/etc/fonts/fonts.conf</include></fontconfig>')
    def frame(i):
        path=Path(work)/f'{i:03}.svg'
        path.write_text(scene(i))
        subprocess.run(['gdk-pixbuf-thumbnailer','-s','520',path,out/f'{i:03}.png'],env=dict(os.environ,FONTCONFIG_FILE=str(conf)),check=True)
    frame(0)
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(frame,range(1,97)))
