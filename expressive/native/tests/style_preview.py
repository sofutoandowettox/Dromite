"""Illustration of the Russian selector in dark mode. No phone capture."""
from pathlib import Path
import tempfile, os, re, subprocess

here=Path(__file__).resolve().parents[1]
src=(here/'ui/StyleOptions.java').read_text()
colors=re.findall(r'0xff([0-9a-f]{6})',src)
palette=['cbbaff']+colors[1::4]
assert len(palette)==5
base='18171c'
card='29262f'
ink='faf5fa'
a=palette[2]
items=['<svg xmlns="http://www.w3.org/2000/svg" width="784" height="1480" viewBox="0 0 392 740"><g font-family="Roboto" font-weight="500">']
def rect(x,y,w,h,r,fill):
    items.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="#{fill}"/>')
def text(x,y,label,size=15,color=ink,align='middle'):
    items.append(f'<text x="{x}" y="{y}" font-size="{size}" fill="#{color}" text-anchor="{align}">{label}</text>')
def line(path,color):
    items.append(f'<path d="{path}" fill="none" stroke="#{color}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>')
rect(0,0,392,740,32,base)
text(22,46,'Персонализация',22,ink,'start')
rect(326,14,48,48,24,card)
line('M344 32l12 12m0-12-12 12',ink)
rect(18,76,356,72,32,'243331')
rect(28,86,52,52,18,a)
line('M54 100a12 12 0 1 0 0 24q4 0 2-4t4-5q9 0 5-9q-3-6-11-6Z','261b28')
for x,y in [(47,111),(51,106),(58,106)]:
    rect(x,y,3,3,1.5,'261b28')
rect(85,86,279,52,25,'3c4958')
text(224,118,'Dromite',18,colors[7])
text(22,180,'Палитра',15,palette[0],'start')
for i,col in enumerate(palette):
    rect(18+72*i,191,67,50,15 if i==2 else 25,col)
line('M187 215l6 6 11-11','261b28')
for y,title,options in [(274,'Углы',['Разные','Мягкие','Круглые']),(368,'Анимации интерфейса',['Яркие','Плавные','Выкл.'])]:
    text(22,y,title,15,palette[0],'start')
    for i,label in enumerate(options):
        x=18+120*i
        rect(x,y+11,116,50,18,a if i==0 else '243331')
        text(x+58,y+41,label,14,'261b28' if i==0 else ink)
text(22,462,'Новая вкладка',15,palette[0],'start')
for i,label in enumerate(['Дата и часы','Закладки','Загрузки']):
    y=473+57*i
    rect(18,y,356,54,10,card)
    text(34,y+33,label,16,ink,'start')
    rect(308,y+11,52,32,16,palette[0])
    rect(332,y+15,24,24,12,'382a58')
rect(18,659,175,54,27,'433e52')
rect(198,659,176,54,27,a)
text(106,692,'Сбросить',16)
text(286,692,'Готово',16,'261b28')
items.append('</g></svg>')
with tempfile.TemporaryDirectory() as work:
    conf=Path(work)/'fonts.conf'
    conf.write_text(f'<fontconfig><dir>/work/chromium/src/components/test/data/paint_preview</dir><cachedir>{work}</cachedir><include>/etc/fonts/fonts.conf</include></fontconfig>')
    path=Path(work)/'style.svg'
    path.write_text(''.join(items))
    subprocess.run(['gdk-pixbuf-thumbnailer','-s','1100',path,here.parents[1]/'.local'/'Dromite-016-preview.png'],env=dict(os.environ,FONTCONFIG_FILE=str(conf)),check=True)
