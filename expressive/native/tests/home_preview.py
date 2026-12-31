"""Illustrate the Android home controls and notification glyphs, without a phone."""
import math, os, subprocess, sys, tempfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from dromite_feedback import ICONS
out=Path(__file__).resolve().parents[3]/'.local'
def rect(x,y,w,h,r,fill):
    a,b,c,d=r
    return f'<path fill="{fill}" d="M{x+a} {y} H{x+w-b} q{b} 0 {b} {b} V{y+h-c} q0 {c} -{c} {c} H{x+d} q-{d} 0 -{d} -{d} V{y+a} q0 -{a} {a} -{a}Z"/>'
bits=['<svg xmlns="http://www.w3.org/2000/svg" width="784" height="844" viewBox="0 0 392 422"><rect width="392" height="422" rx="26" fill="#18171c"/><g font-family="Roboto" fill="#faf5fa">',
      rect(16,18,360,144,(38,38,10,10),'#29262f'),
      '<text x="38" y="87" font-size="29" font-weight="500">четверг</text><text x="38" y="117" fill="#cbbaff" font-size="18">31 декабря</text>',
      '<g transform="translate(306 90) scale(1.12)" fill="#261b28">']
points=[]
for i in range(360):
    a=math.radians(i)
    r=47+2.7*math.cos(12*a)
    points.append(f'{r*math.cos(a):.2f},{r*math.sin(a):.2f}')
bits.append('<polygon fill="#cbbaff" points="'+' '.join(points)+'"/>')
for i in range(12):
    tick='<circle cy="-38" r="1.3"/>' if i%3 else '<rect x="-1.85" y="-42" width="3.7" height="8" rx="1.85"/>'
    bits.append(f'<g transform="rotate({30*i})">{tick}</g>')
bits.extend(['''<g stroke="#261b28" stroke-linecap="round"><path transform="rotate(354)" d="M0 0V-20" stroke-width="7"/><path transform="rotate(288)" d="M0 4V-29" stroke-width="4"/></g>
<circle r="5"/><circle r="1.7" fill="#cbbaff"/></g>''',
    rect(16,167,360,64,(10,10,34,34),'#433e52'),
    rect(16,249,177,60,(30,10,10,30),'#433e52'),
    rect(199,249,177,60,(10,30,30,10),'#3e4d4d'),
    '''<g stroke="#cbbaff" stroke-width="2.4" fill="none" stroke-linecap="round" stroke-linejoin="round"><circle cx="50" cy="197" r="7.6"/><path d="M56 203l6 6M66 268l3 7 8 1-6 5 2 8-7-4-7 4 2-8-6-5 8-1Z"/>
    <path stroke="#a4ded1" d="M249 269v13m-5-5 5 5 5-5m-14 6q0 6 6 6h6q6 0 6-6"/></g>
    <g font-weight="500"><text x="80" y="205" font-size="16">Поиск или адрес сайта</text>
    <text x="85" y="284" font-size="14">Закладки</text><text x="268" y="284" font-size="14">Загрузки</text></g>
    <path d="M23 334H369" stroke="#403b4c"/>'''])
for i,(data,label) in enumerate(zip(ICONS.values(),('Загрузка','В очереди','Пауза','Готово','Ошибка'))):
    bits.append(f'<g transform="translate({52+i*72} 365)"><path transform="translate(-12 -12)" d="{data}" fill="none" stroke="white" stroke-width="2.55" stroke-linejoin="round" stroke-linecap="round"/><text text-anchor="middle" fill="#d0c8dc" font-size="11" y="31">{label}</text></g>')
bits.append('</g></svg>')
with tempfile.TemporaryDirectory() as work:
    conf=Path(work)/'fonts.conf'
    conf.write_text(f'<fontconfig><dir>/work/chromium/src/components/test/data/paint_preview</dir><cachedir>{work}</cachedir><include>/etc/fonts/fonts.conf</include></fontconfig>')
    path=Path(work)/'home.svg'
    path.write_text(''.join(bits))
    subprocess.run(['gdk-pixbuf-thumbnailer','-s','844',path,out/'Dromite-015-preview.png'],env=dict(os.environ,FONTCONFIG_FILE=str(conf)),check=True)
