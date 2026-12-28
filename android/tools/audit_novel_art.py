#!/usr/bin/env python3
"""Inventory visual pack against an immutable author export. Does not edit runtime files."""
import argparse
import collections as C
import csv
import hashlib
import json
from pathlib import Path
import re

ANDROID = Path(__file__).resolve().parents[1]
VIS = ANDROID / "assets/novel"
OUT = ANDROID / "novel-review/audit"

# Human-reviewed purposes and dispositions. Reserve = no use in manual stage;
# revise = can be a temporary establishing image, not release-ready.
# All files are actual Android resources; planned additions are in ART_AUDIT.ru.md.
BG = {
    "cafe_autumn": ("Кафе, осень, занято", "revise", "две активные доски, посетители и чай; вечерний свет заменить в поздних сценах, витрина и часы"),
    "cafe_empty_autumn": ("Кафе, осень, пусто", "revise", "две закрытые пары чаш; сцена 070 требует ночной версии с двумя лампами"),
    "cafe_empty_spring": ("Кафе, весна, пусто", "reserve", "нет весеннего действия в основном сезоне"),
    "cafe_empty_winter": ("Кафе, зима, пусто", "revise", "пустое, снег; не заменяет живой клуб после закрытия"),
    "cafe_winter": ("Кафе, зима, занято", "revise", "посетители и две партии; проверить привязку к январскому составу, добавить часы/витрину"),
    "cafe_winter_day": ("Кафе, зимний день", "usable", "265–267: свет и пустые столы; Кэй и реквизит перед ним отдельными слоями"),
    "corridor": ("Коридор школы, зима", "usable", "вешалка, вечер; входы; январская рамка с абонементами отдельным слоем"),
    "corridor_autumn": ("Коридор школы, осень", "usable", "вешалка, обувь, переход в зал; анкета и сцены у входа"),
    "entry_winter": ("Вход школы, снег", "usable", "291: тяжёлая дверь и козырёк; Сота отдельным спрайтом"),
    "fair_market": ("Крытые торговые ряды", "reserve", "игры у боковых киосков, свободный проход; свет сумеречный, нужна дневная версия"),
    "fair_market_day": ("Крытый рынок, день", "replace", "стол с партией в центральном проходе; сцены 230–235: перенос в павильон, задачи у киосков"),
    "fair_tents_autumn": ("Палатки, осень", "reserve", "сезон не совпадает с ярмаркой в декабре; стол внутри палатки"),
    "fair_tents_winter": ("Палатки, зима", "reserve", "крытая палатка с игроками, но внешний вечерний ряд, не канонический крытый рынок днём"),
    "hall_active_rain": ("Турнирный зал, дождь", "reserve", "две доски, по четыре игрока; условные позиции"),
    "hall_active_snow": ("Турнирный зал, снег", "reserve", "две занятые доски с публикой; условные позиции"),
    "hall_cleared": ("Турнирный зал, свободный центр", "revise", "098: столы у стен, проход свободен; снег, метка autumn неверна; нужны устойчивые места"),
    "hall_empty_autumn": ("Турнирный зал, осень, пусто", "usable", "две доски по четыре места, закрытые чаши"),
    "hall_empty_winter": ("Турнирный зал, зима, пусто", "usable", "две доски по четыре места, закрытые чаши"),
    "hall_pair_autumn": ("Парный кубок, осень", "usable", "два стола, по четыре сидящих; только общий план, не точная партия"),
    "hall_pair_empty": ("Два стола перед турниром", "reserve", "дневной свет и пустые доски; не подставлять вместо ночного 152"),
    "hall_pair_empty_night": ("Два стола, ночной зал", "usable", "152: по четыре места, пустая доска и закрытые чаши"),
    "hall_pair_winter": ("Парный кубок, зима", "usable", "два стола по четыре участника, чаши у противоположных углов; условный ход"),
    "laundry": ("Прачечная", "revise", "123: спящий посетитель и ряд машин есть; автор требует ровно 11 машин, 8 стульев, TV; сверить планировку"),
    "museum": ("Музей водопровода", "revise", "124: трубы и кран; нужен кран под/без простыни, пожилой смотритель и отсутствие толпы"),
    "office_new": ("Новый офис, зима, вид на реку", "usable", "294: другой город; телефон отдельным UI"),
    "office_old": ("Кабинет начальника", "usable", "245,284,288–290 и 161; человек и анкета отдельно; мокрый снег"),
    "school_autumn": ("Учебный зал, осень, занято", "revise", "семь столов есть; не видны канонические стенд, табличка и отдельная лампа седьмой у дальней стены"),
    "school_closing": ("Учебный зал, зима, закрытие", "replace", "свет на передней центральной, не дальней седьмой; лампы/инвентарь должны соответствовать 112,172,292–293"),
    "school_closing_autumn": ("Учебный зал, осень, закрытие", "replace", "040: подсвечена передняя доска вместо седьмой у дальней стены"),
    "school_empty_autumn": ("Учебный зал, осень, пусто", "revise", "семь пустых досок, закрытые чаши; не годится для играющей пары без слоёв доски и игроков"),
    "school_empty_spring": ("Учебный зал, весна, пусто", "reserve", "семь пустых досок; весна вне основного сезона"),
    "school_empty_winter": ("Учебный зал, зима, пусто", "revise", "семь досок; не показывает полумрак 112 или отданный танцам зал 165/291"),
    "school_rain": ("Учебный зал, дождь", "reserve", "семь досок, две фоновые партии; подойдёт как временный общий план 001, не его точная постановка"),
    "school_review": ("Нана у настенной доски", "usable", "206: ученический доклад о ко, настоящая диаграмма, анонимные слушатели; без дублирования Наны спрайтом"),
    "school_review_empty": ("Настенная доска после доклада", "usable", "206: сохраняется диаграмма ко; горизонтальные доски чистые"),
    "school_winter": ("Учебный зал, зима, занято", "revise", "семь досок; нужен итог голосования, последовательная геометрия и табличка"),
    "school_yuki_lecture": ("Тренер Юки, групповое занятие", "reserve", "отдельная демонстрация, AlphaGo–Ли Седоль после 78; только для соответствующего урока"),
    "school_yuki_private": ("Юки, индивидуальный разбор", "usable", "128: локальный иллюстративный фрагмент, не точная запись партии Юки"),
    "station_winter": ("Зимний перрон, поезд", "reserve", "вечерний вариант, для 293 выбран отдельный ночной"),
    "station_winter_night": ("Зимний перрон, ночь", "usable", "293: поезд 22:40, электронное время/билет отдельно"),
    "street_autumn": ("Улица, осень, вечер", "usable", "239: без игровых столов"),
    "street_winter": ("Улица, зима, вечер", "usable", "100,124: прогулка, без игровых столов"),
    "train_winter": ("Вагон, зима, ночь", "usable", "293: переход в поезд, герой через аватар"),
}
# Issue ids are editorial art tasks, not new story IDs.
TASKS = {
 "A01": {"001","002","003","004","005","006","007","008","009","010","011","012","013","014","015","016","019","020","039","040","112","122","163","164","165","172","188","189","190","203","204","207","236","237","285","291","292","293","295"},
 "A02": {"070","112","163","164","165","172","291","292","293"},
 "A03": {"230","231","232","233","234","235"},
 "A04": {"001","002","003","007","008","009","012","014","020","039","040","098","112","128","142","144","145","149","150","152","154","155","179","180","181","182","183","184","185","186","187","206","209","210","211","212","213","214","256","257","260","261","263","265","291"},
 "A05": {"036","124","139","140","157","165","245","265","266","267","284","288","289","290","291"},
 "A06": {"004","005","006","008","010","012","013","014","015","016","017","018","019","039","040","070","112","122","128","164","203","204","206","207","224","230","231","232","233","234","235","236","237","245","250","265","266","267","268","269","270","271","272","273","274","275","276","277","278","279","282","283","284","285","286","287","288","289","290","291","292","293","294","295"},
 "A07": {"123","124"},
 "A08": {"006","020","164","206","207","291"},
 "A09": {"001","002","005","017","018","020","036","039","040","098","124","128","139","140","152","206","230","231","232","233","234","235","236","237","265","266","267","278","291","295"},
}

def read(path): return json.loads(path.read_text())
def clean(value): return re.sub(r"\s+", " ", str(value)).strip()
def write(name, cols, rows):
    with (OUT/name).open("w", encoding="utf-8", newline="") as f:
        w=csv.writer(f, delimiter="\t", lineterminator="\n"); w.writerow(cols)
        for row in rows: w.writerow([clean(x) or "-" for x in row])
def uniq(seq): return list(dict.fromkeys(seq))
def refs(values): return ",".join(uniq(values))
def paragraphs(text): return re.split(r"\n\n+",text)
def variants(scene):
    if not scene: return {}
    out={"text":(scene["text"],"main","")}
    if scene.get("again"):out["again"]=(scene["again"],"again","")
    for i,x in enumerate(scene.get("eyes",[])):
        out[f"eyes:{i}"]=(x["text"],"eyes",x.get("who",""))
    for i,x in enumerate(scene.get("historyInserts",[])):
        out[f"insert:{i}"]=(x["text"], x["position"],x.get("when",""))
    for i,x in enumerate(scene.get("sportReactions",[])):
        for k in ("invited","notInvited"):
            out[f"sport:{i}:{k}"]=(x[k],"after",x["person"]+" / "+k)
    for k,t in scene.get("variants",{}).items():
        out[f"outcome:{k}"]=(t,"after","исход школы "+k)
    return out

def main():
    a=argparse.ArgumentParser()
    a.add_argument("--story",type=Path,required=True,help="latest author JSON export")
    a.add_argument("--commit",required=True)
    args=a.parse_args()
    latest,old,manifest,cues=map(read,(args.story,VIS/"story.json",VIS/"manifest.json",VIS/"cues.json"))
    assert set(BG)==set(manifest["backgrounds"])
    assert hashlib.sha256((VIS/"story.json").read_bytes()).hexdigest()==cues["storySha256"]
    OUT.mkdir(exist_ok=True)
    uses=C.defaultdict(set); usesv=C.defaultdict(set); frames=C.Counter()
    for sid,vs in cues["scenes"].items():
        for vid,fs in vs.items():
            if vid.startswith(("insert:","sport:")):continue
            for f in fs:
                paths=[manifest["backgrounds"][f["background"]]["file"]]
                for x in f["cast"]:
                    c=manifest["characters"][x["character"]]
                    paths.extend((c["heads"][x["head"]]["file"],c["bodies"][x["body"]]["file"]))
                for p in paths:
                    uses[p].add(sid);usesv[p].add((sid,vid));frames[p]+=1
    def frame_summary(fs):
        return (refs(f["background"] for f in fs),
            refs(x["character"] for f in fs for x in f["cast"]),
            refs(x["character"]+":"+x["head"]+"/"+x["body"] for f in fs for x in f["cast"]))
    sr=[];vr=[];counts=C.Counter()
    for sid,s in sorted(latest["scenes"].items()):
        prev=old["scenes"].get(sid,{})
        vs=cues["scenes"].get(sid,{})
        prevv=variants(prev); curv=variants(s)
        bg,cast,states=frame_summary(vs.get("text",[]))
        tasks=refs(k for k,v in TASKS.items() if sid in v)
        diff=refs(k for k in ("text","stage","voices","choices","historyInserts","sportReactions","variants","again","eyes") if s.get(k)!=prev.get(k))
        if not prev: status="new"
        elif s["text"]!=prev["text"]:status="restage"
        else:status="reuse_candidate"
        if sid=="295": bg="PLAN:school_half_lit_cabinet (school_winter temporary; A01)";cast="aya";states="aya:sad/default-planner (suggested; phone layer A06)"
        sr.append((sid,s["title"],status,diff or "-",bg,cast,states,len(s.get("historyInserts",[])),len(s.get("variants",{})),tasks or "-",s.get("stage","")))
        counts["scenes_"+status]+=1
        for vid,(t,where,condition) in curv.items():
            olditem=prevv.get(vid)
            exact=olditem==(t,where,condition)
            fs=vs.get(vid,[])
            kind=vid.split(":")[0]
            if kind in ("insert","sport","outcome"):
                status2="not_staged"
                base=vs.get("text",[])
                if where=="before":anchor=0
                elif where=="after":anchor=len(base)-1
                else:
                    pp=paragraphs(prev.get("text",""))
                    anchor=next((i for i,x in enumerate(pp) if "[тут]" in x),-1)
                bg2=base[anchor]["background"] if base and 0<=anchor<len(base) else ""
                cast2=""
                # January condition overrides the old corridor anchor. No final art yet.
                if sid=="291" and vid.startswith("insert:"):
                    ins=s["historyInserts"][int(vid.split(":")[1])]
                    req=ins.get("requires",[])
                    if "163" in req: bg2="PLAN:school_january_open"
                    elif "164" in req: bg2="PLAN:school_glass_group/cafe_view"
                    elif "165" in req: bg2="PLAN:cafe_january_club/school_dance"
                    elif set(ins.get("any",[]))&{"163","164","165"}:bg2="PLAN:resolved_school_outcome"
                if not bg2:bg2=bg
            else:
                bg2,cast2,_=frame_summary(fs)
                status2="reuse_candidate" if exact and fs else ("restage" if fs else "new")
                if sid=="295":bg2=bg;cast2=cast
                # Even if text unchanged, latest new stage directives invalidate previous staging.
                if kind=="text" and prev and s.get("stage")!=prev.get("stage"):status2="restage"
            counts["variants_"+status2]+=1
            counts["kind_"+kind]+=1
            vr.append((sid,vid,kind,status2,"same" if exact else "changed_or_new",len(paragraphs(t)),bg2,cast2,where,condition,tasks or "-"))
    write("scene-index.tsv",["scene","title","text_status","changed_fields","old_backgrounds_or_new_candidate","old_cast_or_new_candidate","old_cast_states_or_new_candidate","history_inserts","school_outcomes","art_tasks","author_stage"],sr)
    write("variant-index.tsv",["scene","variant","kind","visual_status","text_comparison","paragraphs_latest","candidate_backgrounds","old_cast_if_available","anchor","condition_or_pov","art_tasks"],vr)
    ar=[]
    def av(kind,key,file,purpose,status):
        p=VIS/file
        ar.append((kind,key,file,p.stat().st_size,hashlib.sha256(p.read_bytes()).hexdigest(),len(uses[file]),len(usesv[file]),frames[file],refs(sorted(uses[file])),status,purpose))
    for k,v in sorted(manifest["backgrounds"].items()):
        loc,status,purpose=BG[k];av("background",k,v["file"],loc+"; "+purpose,status)
    for cid,ch in manifest["characters"].items():
        for k,v in ch["heads"].items():
            av("head",cid+"/"+k,v["file"],ch["name"]+"; "+v["label"],"usable" if frames[v["file"]] else "reserve")
        for k,v in ch["bodies"].items():
            av("body",cid+"/"+k,v["file"],ch["name"]+"; "+v["outfit"]+"; "+v["pose"],"usable" if frames[v["file"]] else "reserve")
    for v in manifest["avatars"]:av("avatar",v["id"],v["file"],v["name"]+"; профиль и HUD игрока","player_choice")
    assert {row[2] for row in ar}=={str(x.relative_to(VIS)) for x in VIS.rglob("*.webp")}
    write("asset-index.tsv",["kind","id","file_relative_to_assets_novel","bytes","sha256","scene_count_old","variant_count_old","frame_count_old","scenes_old","visual_status","purpose"],ar)
    # Existing scene art is not the same as a complete cast of interactive opponents.
    npcs=[]
    for place in ("club","fair"):
        for x in latest[place]["people"]:
            cid={"dzun":"jun"}.get(x["id"],x["id"])
            npcs.append((place,x["id"]," / ".join(x["labels"]),x["rank"],cid if cid in manifest["characters"] else "-", "exists" if cid in manifest["characters"] else "missing_portrait", "match: before / win / loss / stop"))
    write("opponents.tsv",["mode","opponent","name","rank","sprite_id","visual_status","purpose"],npcs)
    counts["runtime_images"]=len(ar)
    counts["backgrounds"]=len(manifest["backgrounds"])
    counts["used_backgrounds"]=sum(bool(frames[v["file"]]) for v in manifest["backgrounds"].values())
    counts["used_bodies"]=sum(bool(frames[v["file"]]) for ch in manifest["characters"].values() for v in ch["bodies"].values())
    counts["used_heads"]=sum(bool(frames[v["file"]]) for ch in manifest["characters"].values() for v in ch["heads"].values())
    counts["missing_opponents"]=sum(x[5]=="missing_portrait" for x in npcs)
    summary={"authorCommit":args.commit,"authorVersion":latest["version"],"authorSha256":hashlib.sha256(args.story.read_bytes()).hexdigest(),"visualStoryCommit":cues["storyCommit"],"visualStoryVersion":old["version"],"counts":dict(counts)}
    (OUT/"coverage.json").write_text(json.dumps(summary,ensure_ascii=False,indent=2)+"\n")
    print(json.dumps(summary,ensure_ascii=False,indent=2))

if __name__=="__main__":main()
