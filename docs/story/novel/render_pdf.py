"""A5-ish print manuscript with clickable scene links. Run build.py first."""
import json, os, re
from pathlib import Path
from xml.sax.saxutils import escape
from reportlab.pdfgen import canvas
from reportlab.lib.colors import HexColor, Color
from reportlab.lib.styles import ParagraphStyle
from reportlab.platypus import Paragraph
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont

ROOT=Path(__file__).parent
def marked(t,v):return '\n\n'.join(v[str(i)][1]+': '+p if v and str(i) in v else p for i,p in enumerate(re.split(r'\n\n+',t)))
def told(s):
    """The text with the decisions of the scene in their places."""
    out=[];ps=marked(s['text'],s.get('voices')).split('\n\n') if s['text'] else []
    def put(b):
        when=f" (только если {conditions(b['when'])})" if b.get('when') else ''
        if b['kind']=='if': out.append(f"[Только если {conditions(b['when'])}]");out.extend(marked(b['text'],b.get('voices')).split('\n\n'));out.append('[Дальше для всех]');return
        out.append(f"ПАРТИЯ: {b['opponent']}, {b['rank']}, доска {b['size']} × {b['size']}"+when if b['kind']=='game' else 'РЕШЕНИЕ: '+b['ask']+when)
        for o in b['options']:
            out.append('• '+o['label']+(f" (только если {conditions(o['when'])})" if o.get('when') else ''))
            if o['text']: out.append(marked(o['text'],o.get('voices')))
        out.append('* * *')
    for i in range(len(ps)+1):
        for b in s.get('beats',[]):
            if b['at']==i: put(b)
        if i<len(ps): out.append(ps[i])
    return '\n\n'.join(out)
def conditions(c):
    import beats
    return beats.words_of(c)
def plain(t):return re.sub(r'\[\[(.*?)\|(.*?)\]\]',r'\1',t).replace('{name}','(имя)').replace('{rank}','(сила)').replace('{four}','(итоговый состав)')
OUT=ROOT/'dist'
data=json.loads((OUT/'Seventh_Board_Novel.json').read_text())
fontroot=Path(os.environ.get('NOVEL_FONT_DIR','/usr/share/fonts/truetype/artifacts'))
for name,path in [('Lora','lora/Lora_400Regular.ttf'),('LoraBold','lora/Lora_700Bold.ttf'),('Inter','inter/Inter_400Regular.ttf')]:
    pdfmetrics.registerFont(TTFont(name,str(fontroot/path)))
W,H=540,760
PAPER=HexColor('#fbf7ec'); INK=HexColor('#292822'); GREEN=HexColor('#28594a'); MUTED=HexColor('#77705f'); LINE=HexColor('#d7cbb2')
c=canvas.Canvas(str(OUT/'Seventh_Board_Novel.pdf'),pagesize=(W,H),pageCompression=1)
c.setTitle('Пока не убраны камни. Интерактивная новелла');c.setAuthor('Go Masters')
page=0
style=ParagraphStyle('body',fontName='Lora',fontSize=11.7,leading=15.8,textColor=INK,spaceAfter=0)
choice=ParagraphStyle('choice',fontName='Inter',fontSize=10,leading=14,textColor=GREEN)
title=ParagraphStyle('title',fontName='LoraBold',fontSize=22,leading=27,textColor=GREEN)
small=ParagraphStyle('small',fontName='Inter',fontSize=9.2,leading=13,textColor=MUTED)
def paragraph(t,st,x,y,width):
    p=Paragraph(escape(t).replace('\n','<br/>'),st);a,h=p.wrap(width,1000);p.drawOn(c,x,y-h);return y-h
def page_start(label):
    global page
    page+=1;c.setFillColor(PAPER);c.rect(0,0,W,H,fill=1,stroke=0)
    c.setFillColor(GREEN);c.setFont('Inter',8);c.drawString(42,H-28,'ПОКА НЕ УБРАНЫ КАМНИ  •  '+label)
    c.setStrokeColor(LINE);c.line(42,H-36,W-42,H-36);c.line(42,39,W-42,39)
    c.setFillColor(MUTED);c.setFont('Inter',9);c.drawRightString(W-42,24,str(page))
    return H-56
page_start('ИНТЕРАКТИВНАЯ НОВЕЛЛА')
# geometric stones and lines, no borrowed artwork
c.setStrokeColor(LINE);c.setLineWidth(0.6)
for i in range(14):
    c.line(42+i*30,200,42+i*30,590);c.line(42,200+i*30,432,200+i*30)
for x,y,col in [(222,500,INK),(252,470,INK),(282,500,HexColor('#fffffc')),(252,530,HexColor('#fffffc')),(312,440,INK)]:
    c.setFillColor(col);c.setStrokeColor(MUTED);c.circle(x,y,13,fill=1,stroke=1)
c.setFillColor(PAPER);c.rect(34,210,410,152,fill=1,stroke=0)
c.setFont('LoraBold',33);c.setFillColor(GREEN);c.drawString(42,304,'Пока не убраны камни')
c.setFont('Lora',15);c.setFillColor(INK);c.drawString(44,266,'Двенадцать четвергов в школе го')
c.setFont('Inter',10);c.setFillColor(MUTED);c.drawString(44,238,'GO MASTERS  /  РЕДАКЦИЯ 3.0, ЧЕРНОВИК')
c.showPage()
y=page_start('КАК ЧИТАТЬ');y=paragraph('История, в которой ваш выбор имеет значение.',title,42,y,W-84)-18
for t in ['Начните со сцены 001. В конце каждой сцены выберите один переход. В PDF нажмите на ссылку или найдите номер сцены. Собственные записи о пройденных сценах нужны только при чтении PDF: автономный HTML делает это автоматически.','Три тура кубка: в книге выберите исход по результату собственной партии или условно представьте его. В приложении результат передаст движок. Отношения не требуют победы.','Когда указано «только после», переход доступен, если соответствующая сцена пройдена. «Не после» означает, что переход закрыт при её наличии. Для варианта «иначе» выберите соответствующий номер.','События происходят в учебном зале, турнирном зале и кафе школы Кая, а одна суббота проходит на ярмарке го. Два финала заканчиваются в городе. Все основные персонажи взрослые. Ни одной действительной покупки, облачного режима или генерации текста.','Вы читаете многоветвевую книгу. Один проход короче всей рукописи; чтобы увидеть другие судьбы, начните заново.']:
    y=paragraph(t,style,42,y,W-84)-12
y=paragraph('Начать: сцена 001',choice,42,y-15,W-84);c.linkRect('', 's001',(42,y-5,W-42,y+20),relative=0,thickness=0);c.showPage()
sources=['01_common','02_rin','03_nana','04_mio','05_aya','06_go','07_alternatives','08_yuki','09_cup','10_shared','11_fair','12_january','13_moves','14_between','15_outside','16_visits','17_people','18_people','19_people','20_routes','21_people','22_trip','23_league','24_first_evenings','25_choices']
sections=['Общая история','Рин','Нана','Мио','Ая','Свободная игра','Другие развязки','Юки','Три тура кубка','Общая развязка','Ярмарка го','Эпилог','Листки и снегопад','Между четвергами','Вне школы','Гости и дорога','Вокруг доски','Вокруг доски','Вокруг доски','Главы пар','Вокруг доски','Горы и поиски','Городской турнир','Первые вечера','Решения']
for sid,s in data['scenes'].items():
    sect=sections[sources.index(s['source'].split('.')[0])]
    y=page_start(sect.upper())
    c.bookmarkPage('s'+sid)
    c.setFillColor(MUTED);c.setFont('Inter',9);c.drawString(42,y-8,'СЦЕНА '+sid)
    y=paragraph(s['title'],title,42,y-19,W-84)-12
    # Paragraphs stay together where possible; split long ones by reportlab.
    variant_text='';
    for condition,v in s.get('variants',{}).items():
        variant_text+=f"После сцены {condition}: {marked(v,s['variantVoices'].get(condition))}\n\n"
    if variant_text: variant_text='Прочитайте только вставку, соответствующую исходу школы.\n\n'+variant_text+'Далее читайте общий текст.\n\n'
    def context_prose(pos):
        lines=[]
        for item in s.get('historyInserts',[]):
            if item['position']!=pos: continue
            lines.append('Вставка ('+item['when']+'): '+marked(item['text'],item.get('voices')))
        return '\n\n'.join(lines)+('\n\n' if lines else '')
    sport_text=''
    for item in s.get('sportReactions',[]):
        sport_text+=f"\n\nКогда определены первые четыре приглашения: {item['person']} в списке: {marked(item['invited'],item.get('invitedVoices'))}\n\n{item['person']} вне списка: {marked(item['notInvited'],item.get('notInvitedVoices'))}"
    manuscript=variant_text+context_prose('before')+told(s).replace('[тут]',context_prose('here').strip())+'\n\n'+context_prose('after')+sport_text
    for text in plain(manuscript).split('\n\n'):
        if not text.strip(): continue
        p=Paragraph(escape(text).replace('\n','<br/>'),style)
        queue=[p]
        while queue:
            pp=queue.pop(0);_,h=pp.wrap(W-84,10000)
            if h>y-60:
                pieces=pp.split(W-84,y-60) if y-60>style.leading*2 else []
                if pieces:
                    first,*rest=pieces;_,fh=first.wrap(W-84,10000);first.drawOn(c,42,y-fh)
                    queue=rest+queue
                else:queue.insert(0,pp)
                c.showPage();y=page_start(sect.upper()+'  /  '+sid)
            else:pp.drawOn(c,42,y-h);y-=h+6
    if s['choices']:
        if y<95:c.showPage();y=page_start(sect.upper()+'  /  '+sid)
        y-=5;c.setStrokeColor(LINE);c.line(42,y,W-42,y);y-=12
        for ch in s['choices']:
            items=[(ch['to'],ch['label'],('если пройдена '+ch['ifVisited']) if ch['ifVisited'] else '')]
            if ch['otherwise']:items.append((ch['otherwise'],'тот же выбор','если не пройдена '+ch['ifVisited']))
            for dest,lab,condition in items:
                cons=[condition] if condition else []
                if ch['requires']:cons.append('только после '+', '.join(ch['requires']))
                if ch['forbids']:cons.append('не после '+', '.join(ch['forbids']))
                if ch.get('when'):cons.append('если '+conditions(ch['when']))
                if ch['place']:cons.append('если вы в списке четырёх' if ch['place']=='in' else 'если вас нет в списке')
                t=lab+' → '+dest+(' ('+'; '.join(cons)+')' if cons else '')
                p=Paragraph(escape(t),choice);_,h=p.wrap(W-84,1000)
                if y-h<60:c.showPage();y=page_start(sect.upper()+'  /  '+sid)
                old=y;p.drawOn(c,42,y-h);y-=h+8
                c.linkRect('', 's'+dest,(42,y+4,W-42,old+2),relative=0,thickness=0)
    c.showPage()
# Appendix: training games, the fair and the problems. The reader handles the conditions, here they are printed.
heading=ParagraphStyle('heading',fontName='LoraBold',fontSize=14,leading=18,textColor=GREEN)
def flow(items,label):
    y=page_start(label)
    for st,t,gap in items:
        for part in t.split('\n\n'):
            p=Paragraph(escape(part).replace('\n','<br/>'),st);_,h=p.wrap(W-84,1000);need=h+(70 if st in (heading,title) else 0)
            if y-need<56:c.showPage();y=page_start(label)
            p.drawOn(c,42,y-h);y-=h+gap
    return y
NAMES={'about':'Кто это','before':'Перед партией','win+':'Победа с запасом','win':'Победа','loss':'Поражение','loss+':'Поражение с большим отставанием','resign':'Сдача или просрочка','stop':'Партия прервана','talk':'Разговор'}
def opponents(people):
    out=[]
    for q in people:
        out.append((heading,' / '.join(q['labels'])+', '+q['rank'],8))
        for k,v in q['texts'].items():
            for i,t in enumerate(v):out+=[(small,NAMES[k]+(f' {i+1}' if len(v)>1 else ''),2),(style,t,7)]
    return out
flow([(title,'Тренировки в клубе',12),(style,'Необязательные партии. Их предлагают в конце некоторых сцен. Сыграйте с выбранным соперником и прочитайте ответ по результату. Один новый разговор с каждым за вечер. У случайных посетителей кафе две встречи.',14)]
     +[(small,('После финала' if e['end'] else 'Четверг '+str(e['week'])+', сцены '+', '.join(e['scenes']))+': '+e['text'],5) for e in data['club']['evenings']]+opponents(data['club']['people']),'ТРЕНИРОВКИ')
c.showPage()
fair=data['fair'];items=[(title,'Ярмарка го',12),(style,fair['intro'],8)]+[(small,g['name']+', жетонов: '+str(g['cost']),3) for g in fair['gifts']]+opponents(fair['people'])
for sid,q in fair['companions'].items():
    items.append((heading,q['name']+', сцена '+sid,8))
    for g in fair['gifts']:items+=[(small,g['name'],2),(style,q['gifts'][g['id']],7)]
flow(items,'ЯРМАРКА ГО');c.showPage()
def diagram(board,x,top,size,mark=None):
    s=size/9;px=lambda i:x+s/2+i*s;py=lambda i:top-s/2-i*s
    c.setFillColor(HexColor('#e3bf78'));c.rect(x,top-size,size,size,fill=1,stroke=0);c.setStrokeColor(HexColor('#7a5c33'));c.setLineWidth(.6)
    for i in range(9):c.line(px(0),py(i),px(8),py(i));c.line(px(i),py(0),px(i),py(8))
    for p,v in enumerate(board):
        if v!='.':c.setFillColor(INK if v=='B' else HexColor('#fffffc'));c.setStrokeColor(INK);c.circle(px(p%9),py(p//9),s*.46,fill=1,stroke=1)
    if mark is not None:c.setFillColor(HexColor('#c8553d'));c.circle(px(mark%9),py(mark//9),s*.2,fill=1,stroke=0)
for start in range(0,len(data['problems']),4):
    y=page_start('ЗАДАЧИ')
    if not start:y=paragraph('Задачи. Ход чёрных',title,42,y,W-84)-10
    else:y-=37
    for i,q in enumerate(data['problems'][start:start+4]):
        x=42+(i%2)*236;top=y-(i//2)*300;t=paragraph(f"{start+i+1}. {q['task']}",small,x,top,220);diagram(q['board'],x,top-32,220)
    c.showPage()
y=page_start('ОТВЕТЫ');y=paragraph('Ответы к задачам',title,42,y,W-84)-14
for i,q in enumerate(data['problems']):
    col,row=i%4,i//4;x=42+col*116;top=y-row*190;paragraph(str(i+1),small,x,top,100);b=list(q['board']);b[q['answer']]='B';diagram(b,x,top-16,104,q['answer']);paragraph(q['solved'],ParagraphStyle('tiny',parent=small,fontSize=7.6,leading=10),x,top-124,104)
c.showPage()
y=page_start('СЛОВАРИК');y=paragraph('Слова го',title,42,y,W-84)-14
for term,meaning in data['glossary']:
    y=paragraph(term+': '+meaning,style,42,y,W-84)-7
c.showPage()
c.save()
print('PDF pages',page)
