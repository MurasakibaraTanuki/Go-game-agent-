"""Однократная редакционная сшивка основных ветвей и трёх турниров."""
from pathlib import Path
import re
p=Path(__file__).parent
def load():
 d={}
 for f in sorted(p.glob('[0-9]*.txt')):
  for n,s in re.findall(r'^@@ (\d{3}) \| (.*?)(?=^@@ |\Z)',f.read_text(),re.M|re.S):
   d[int(n)]=(f,s)
 return d
def replace(d,n,new):
 f,s=d[n]
 lines=s.splitlines()
 body='\n'.join(x for x in lines if not x.startswith('-> '))
 d[n]=(f,body.rstrip()+'\n'+new+'\n')
def save(d):
 for f in sorted(set(f for f,_ in d.values())):
  f.write_text(''.join(f'@@ {n:03} | {s.strip()}\n' for n,(g,s) in d.items() if g==f))
d=load()
# first tour
for n in [25,45,65,85,103,104,127,128]:
 replace(d,n,'-> 141 | Шестой четверг. Первый тур')
replace(d,141,'-> 143!122 | Сыграть запланированный матч\n-> 142 | Наблюдать; незанятое место передать резерву до конца кубка')
replace(d,146,'-> 026@025 | Рин\n-> 046@045 | Нана\n-> 066@065 | Мио\n-> 086@085 | Ая\n-> 105@104 | Свободная игра\n-> 105@103 | Свободная игра\n-> 129@127 | Юки\n-> 129@128 | Юки')
# second tour follows preceding route scenes via Jun's shared scene.
for n in [36,37,113,52,53,114,76,77,115,96,97,116,117,107,108,131,132]:
 replace(d,n,'-> 161 | Девятый четверг. Перед вторым туром')
replace(d,147,'-> 148!142 | Сыграть запланированный второй тур\n-> 176!142 | Отказаться от оставшихся туров и передать место резерву\n-> 151@142 | Наблюдать второй тур')
# third tour follows tenth-week route scene
for n in [38,39,59,78,79,98,99,110,137,138]:
 replace(d,n,'-> 157 | Десятый четверг. Переговоры в кафе')
replace(d,175,'-> 152 | Одиннадцатый четверг. Последний тур')
replace(d,152,'-> 153!142,176 | Сыграть последний матч\n-> 177!142,176 | Передать место резерву на последний матч\n-> 156@142 | Наблюдать последний тур\n-> 156@176 | Наблюдать последний тур')
replace(d,156,'-> 111@110 | Свободная игра после финала\n-> 162!110 | Двенадцатый четверг. Решение о школе')
replace(d,111,'-> 162 | Двенадцатый четверг. Решение о школе')
# shared chapters can only proceed through selected line.
save(d)
