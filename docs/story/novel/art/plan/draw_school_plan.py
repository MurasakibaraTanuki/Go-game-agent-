"""Plan of the school that the backgrounds must follow. Usage: NOVEL_FONT_DIR=... python3 draw_school_plan.py"""
import os
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
S=2;W,H=1180,900
F=Path(os.environ.get('NOVEL_FONT_DIR','/usr/share/fonts/truetype/dejavu'))
def font(n):
    for f in sorted(F.rglob('*.ttf')):
        if 'Inter' in f.name or 'DejaVuSans.ttf'==f.name: return ImageFont.truetype(str(f),n*S)
    return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',n*S)
im=Image.new('RGB',(W*S,H*S),'#fbf7ee');d=ImageDraw.Draw(im)
INK='#2b2a26';WIN='#3f8fd0';DOOR='#fbf7ee';CAM='#c2452d'
def R(x0,y0,x1,y1,fill=None,o=None,w=1): d.rectangle([x0*S,y0*S,x1*S,y1*S],fill=fill,outline=o,width=w*S)
def L(x0,y0,x1,y1,c=INK,w=6): d.line([x0*S,y0*S,x1*S,y1*S],fill=c,width=w*S)
def T(x,y,t,n=13,c=INK,a='mm'): d.multiline_text((x*S,y*S),t,font=font(n),fill=c,anchor=a,align='center',spacing=3*S)
def door(x0,y0,x1,y1): L(x0,y0,x1,y1,DOOR,9);L(x0,y0,x1,y1,'#b98a4a',3)
R(460,70,930,390,'#fff',INK,5)      # classroom
R(110,300,460,560,'#fff',INK,5)     # tournament hall
R(460,390,710,660,'#fff',INK,5)     # corridor
R(710,390,1080,660,'#fff',INK,5)    # cafe
for a in [(480,70,910,70),(460,90,460,285),(110,320,110,540),(460,575,460,645),(730,660,1060,660)]: L(*a,WIN,7)
door(460,305,460,370);door(460,430,460,500);door(500,390,565,390);door(710,520,710,590);door(545,660,635,660)
def board(x,y,t,hot=False,w=64,h=40): R(x-w/2,y-h/2,x+w/2,y+h/2,'#f3c766' if hot else '#ead7ac',INK,1);T(x,y,t,13)
board(515,118,'7',True)
for i,x in enumerate((530,680,830)): board(x,215,str(4+i));board(x,315,str(1+i))
T(625,118,'седьмая, своя лампа',12);T(578,250,'место Юки у окна',11,'#6b675d')
R(640,376,740,387,'#e6b64a',INK,1);T(690,364,'настенная доска',11,'#6b675d')
R(800,378,870,387,'#c99a63',INK,1);T(835,364,'стенд',11,'#6b675d')
R(900,90,927,215,'#c99a63',INK,1);R(900,235,927,330,'#c99a63',INK,1)
T(886,152,'шкаф',11,'#6b675d','rm');T(886,264,'ключи,\nтумба',11,'#6b675d','rm')
T(735,160,'УЧЕБНЫЙ ЗАЛ',17)
board(215,440,'А',w=90,h=56);board(355,440,'Б',w=90,h=56)
for i in range(6): R(165+i*42,350,187+i*42,366,'#dcd6c6',INK,1)
R(230,303,340,312,'#c99a63',INK,1);T(285,327,'стенд',11,'#6b675d');T(285,390,'стулья зрителей',11,'#6b675d');T(205,515,'ТУРНИРНЫЙ ЗАЛ',17)
R(466,512,486,566,'#c99a63',INK,1);T(492,540,'вешалка',11,'#6b675d','lm');R(600,396,680,405,'#c99a63',INK,1);T(640,418,'стенд',11,'#6b675d');T(588,470,'КОРИДОР',17);T(520,682,'вход, козырёк',12,INK,'rm')
R(800,396,1000,424,'#c99a63',INK,1);T(900,410,'стойка и витрина',12);T(900,440,'над витриной часы',11,'#6b675d')
board(800,615,'8');board(915,615,'9');R(1000,595,1050,635,'#dfe7d2',INK,1);T(1025,615,'Юки\nи герой',10)
R(1000,470,1050,505,'#dfe7d2',INK,1);R(1000,530,1050,565,'#dfe7d2',INK,1);T(880,530,'КАФЕ',17)
def cam(x,y,dx,dy,n):
    import math
    a=math.atan2(dy,dx);p=[(x*S,y*S)]
    for t in (-.42,.42): p.append(((x+58*math.cos(a+t))*S,(y+58*math.sin(a+t))*S))
    d.polygon(p,outline=CAM,width=2*S);d.ellipse([(x-13)*S,(y-13)*S,(x+13)*S,(y+13)*S],fill=CAM);T(x,y,n,13,'#fff')
cam(605,372,0,-1,'1');cam(760,92,0,1,'2')
cam(330,542,0,-1,'3');cam(590,642,0,-1,'4');cam(1064,517,-1,0,'5');cam(590,735,0,-1,'6')
T(695,45,'окна: сад и огни города',12,WIN);T(895,682,'окна на улицу',12,WIN);T(100,430,'окна',12,WIN,'rm');T(30,30,'План школы «Кая»',20,INK,'lm')
y=770
for a,b in [('1','учебный зал на окна: school_*'),('2','учебный зал на доску: school_review*, school_yuki* (зеркально)'),('3','турнирный зал: hall_* с пробковым стендом')]:
    T(40,y,a,13,CAM,'lm');T(60,y,b,13,INK,'lm');y+=26
y=770
for a,b in [('4','коридор от входа: corridor (с длинной вешалкой)'),('5','кафе: cafe_*'),('6','улица перед входом: entry_winter')]:
    T(620,y,a,13,CAM,'lm');T(640,y,b,13,INK,'lm');y+=26
L(40,862,70,862,WIN,7);T(80,862,'окно',12,INK,'lm');L(140,862,170,862,'#b98a4a',4);T(180,862,'дверь',12,INK,'lm');T(250,862,'1–7 доски школы, 8 и 9 доски в кафе, А и Б турнирные столы на четверых',12,INK,'lm')
im.save(Path(__file__).with_name('school-plan.png'))
