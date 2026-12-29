package org.gomasters.mobile;

/** A route advances on a new game result or on a choice, never just by opening a screen. */
final class SchoolStory {
    enum Person {
        HANA("Хана","1k",24,0,"Любит атаки и рисует мангу",
            "Привет! Садись, тут свободно. Я просто рисую. Сыграем?",
            "Давай. А что рисуешь?", "Сыграем",
            "Я уже придумала, как нарисую свою победу… А тут такой финал! Давай поменяемся местами. Хочу увидеть доску твоими глазами.",
            "Пока шла партия, я успела сделать набросок. Вот, держи. У нас ещё будет реванш!",
            "Показать свой набросок", "Попросить реванш",
            "Смотри, вон тот киоск с масками! Давай выберем друг другу по маске, а я зарисую этот вечер.",
            "Выбрать для Ханы лису", "Предложить нарисовать друг друга",
            "Я оставила последнюю страницу пустой. Мне хочется, чтобы дальше мы рисовали нашу историю вдвоём.",
            "На выставке Хана вешает ваш общий рисунок рядом с турнирной сеткой. В уголке — крошечное сердце."),
        REN("Рэн","1d",26,1,"Бегает по утрам и играет блиц",
            "О, новое лицо! Сразу скажу: хожу быстро, думаю потом. Сыграем?",
            "Давай. И часто выигрываешь?", "Сыграем",
            "Вот что значит вовремя остановиться. Я снова торопился, а твой ход попал точно в слабое место. Пройдёмся до реки?",
            "Давай не будем сразу собирать камни. Я тоже раньше злился после проигрышей. Хочешь, покажу, где я сам чуть не сдался?",
            "Пройтись до реки", "Сравнить наши записи",
            "Я пробегаю здесь каждый день. А сегодня впервые заметил, как в воде отражаются фонари. Наверное, дело в компании.",
            "Замедлить шаг и взять за руку", "Устроить забег до моста",
            "Я всё придумывал поводы задержаться после занятий. Может, в следующий раз встретимся просто потому, что хочется?",
            "Рэн ждёт у моста с двумя бутылками чая. В расписании теперь есть вечер, когда вы оба никуда не торопитесь."),
        MIO("Мио","2d",25,2,"Собирает старые записи партий",
            "Привет. Разбираю старую партию, а в записи нет последней страницы. Сделаю перерыв. Сыграем?",
            "Давай. А что за партия?", "Сыграем",
            "В этот раз я не угадала твой план. Можно оставить запись у меня? Хочу изучить её за чаем.",
            "Знаешь, что я люблю в записях? К любому ходу можно вернуться. Поражение — всего лишь одна из веток.",
            "Оставить записку в книге", "Предложить другой вариант",
            "Нашла ту самую страницу в старом киоске! Но сначала давай загадаем, чем закончилась партия. Проигравший покупает тайяки.",
            "Разделить пирожок пополам", "Прочитать страницу у фонаря",
            "Между страницами лежит письмо. Я написала его тебе. Можно прочитаю вслух? Так мне будет чуть смелее.",
            "Мио вкладывает в книгу два билета на фестиваль. На этот раз последнюю страницу вы заполняете вместе."),
        HARU("Хару","3d",28,3,"Капитан команды и мастер чая",
            "Хару, капитан команды. Скоро турнир, смотрю, кто как играет. Есть время на партию?",
            "Есть. А что за команда?", "Есть. Начнём",
            "Теперь понимаю, почему Сёко советовала сыграть с тобой. Капитану тоже полезно проигрывать.",
            "Последнее слово за доской сегодня было моим. А вот на прогулке я хочу послушать тебя.",
            "Заварить чай для двоих", "Спросить про финал турнира",
            "В чайном домике сегодня людно. Я взял термос и два стаканчика. Под этим клёном нас никто не потревожит.",
            "Подвинуться поближе", "Попросить научить чайной церемонии",
            "Я так привык думать за всю команду, что редко говорю о себе. Мне хорошо рядом с тобой. Хочу встречаться и вне школы.",
            "После финала Хару оставляет капитанскую повязку в классе. Вы идёте к реке встречать рассвет."),
        YUKI("Сёко","3d",30,-1,"Тренер школы",
            "Занятия закончились, а домой пока не хочется. Сыграем? Без разборов и оценок.",
            "Давай. А как ты начала играть?", "Сыграем",
            "Вот это партия! Улыбаюсь и вспоминаю свой первый выигрыш у наставницы. Никогда её такой счастливой не видела.",
            "Когда я впервые проиграла на турнире, весь вечер шёл дождь. Мы с подругой съели по три моти. С тех пор это моя маленькая традиция.",
            "Пригласить Сёко на моти", "Расспросить о первом турнире",
            "Сегодня мы здесь вдвоём, без уроков и тетрадей. Давай напишем желания на бумажных лентах и повесим рядом?",
            "Пожелать нам больше таких вечеров", "Загадать поездку на турнир",
            "Хочу спросить тебя кое о чём личном. Мне дороги наши прогулки. Если ты тоже этого хочешь, давай будем парой. Занятия в любом случае останутся занятиями.",
            "На следующий праздник Сёко приносит две ленты. На обеих одно желание — возвращаться сюда вместе каждую осень."),
        // The people of the novel. YUKI above is the coach Shoko: her key is in saved games.
        RIN("Рин","3d",23,"Лезет в драку с первого хода","Садись. Поддаваться не буду."),
        KEI("Кэй","2d",24,"Всё пересчитывает по три раза","Рад знакомству. Сыграем? Торопить не буду."),
        NOVEL_YUKI("Юки","2d",22,"Играет ради удовольствия","Привет! Место у окна свободно. Сыграем, пока чай не остыл?"),
        AYA("Ая","1k",21,"Ведёт журнал и расписание","Привет! Журнал я отложила. Есть время на партию?"),
        NANA("Нана","2k",22,"Шутит и приносит печенье","Дамы и господа, у нас гости! Печенье вот тут. Сыграем?"),
        DZUN("Дзюн","2k",23,"Придумывает задачи","О, привет! Я как раз придумал задачу! Но сначала сыграем!"),
        SOTA("Сота","3k",24,"Тихо начинает и собирает своё в конце","Привет. Извини, тут крошки, сейчас уберу… Сыграем?"),
        NOVEL_MIO("Мио","3k",20,"Рисует птиц и составляет задачи","Привет. Сейчас дорисую птицу и освобожусь. Сыграем?"),
        MORI("Мори","5d",0,"Преподаёт го двадцать лет","Садись, доска свободна. Сегодня я не учитель. Сыграем?");

        /** Everyone who can be met at the school, from the weakest. MIO left it, her games are kept. */
        static final Person[] SCHOOL={NOVEL_MIO,SOTA,NANA,DZUN,AYA,HANA,REN,KEI,NOVEL_YUKI,RIN,HARU,YUKI,MORI};
        /** The portrait is a file of its own, not a part of the common picture. */
        static final int OWN=-2;

        final String name,rank,bio,intro,first,second,win,loss,kind,study,date,close,curious,confess,ending;
        final int age,portrait;

        Person(String name,String rank,int age,int portrait,String bio,String intro,String first,String second,
               String win,String loss,String kind,String study,String date,String close,String curious,
               String confess,String ending) {
            this.name=name;this.rank=rank;this.age=age;this.portrait=portrait;this.bio=bio;
            this.intro=intro;this.first=first;this.second=second;this.win=win;this.loss=loss;
            this.kind=kind;this.study=study;this.date=date;this.close=close;this.curious=curious;
            this.confess=confess;this.ending=ending;
        }

        /** The novel tells their story itself. */
        Person(String name,String rank,int age,String bio,String intro) {
            this(name,rank,age,OWN,bio,intro,null,null,null,null,null,null,null,null,null,null,null);
        }

        String file(String prefix,String suffix) {return prefix+name().toLowerCase(java.util.Locale.ROOT)+suffix;}

        static Person find(String key) {
            for(Person person:values())if(person.name().equals(key))return person;
            return null;
        }
        String title() {
            int last=age%10;
            return name+"  ·  "+rank+(age==0?"":"  ·  "+age+" "+(last==1?"год":last>1&&last<5?"года":"лет"));
        }
    }

    enum Stage { INTRO, PRACTICE, REPLY, WALK, INVITE, DATE, FINAL, CONFESSION, FRIENDS, COUPLE }
    Stage stage=Stage.INTRO;
    int warmth,games,wins,points=-1,visits;
    String lastId="";

    boolean finish(String id,int result) {
        if(id==null||id.isEmpty()||id.equals(lastId)||result<0||result>2)return false;
        lastId=id;games++;points=result;
        if(result==2)wins++;
        if(stage==Stage.PRACTICE||stage==Stage.FINAL) {
            add(result);
            stage=stage==Stage.PRACTICE?Stage.REPLY:Stage.CONFESSION;
        } else if(stage==Stage.COUPLE||stage==Stage.FRIENDS)add(result==2?1:0);
        return true;
    }

    void choose(boolean personal) {
        switch(stage) {
            case INTRO:add(personal?2:1);stage=Stage.PRACTICE;break;
            case REPLY:add(personal?2:1);stage=warmth<4?Stage.WALK:Stage.INVITE;break;
            case WALK:add(personal?2:1);stage=Stage.INVITE;break;
            case INVITE:stage=personal?Stage.DATE:Stage.FRIENDS;break;
            case DATE:add(personal?2:1);visits++;stage=Stage.FINAL;break;
            case CONFESSION:stage=personal?Stage.COUPLE:Stage.FRIENDS;break;
            case FRIENDS:if(personal)stage=Stage.DATE;break;
            case COUPLE:if(personal)visits++;else stage=Stage.FRIENDS;break;
            default:break;
        }
    }

    String status() {
        switch(stage) {
            case INTRO:return "Знакомство";
            case PRACTICE:return "Первая партия";
            case REPLY:return "После партии";
            case WALK:return "Дорога домой";
            case INVITE:return "Приглашение";
            case DATE:return "Первое свидание";
            case FINAL:return "Клубный турнир";
            case CONFESSION:return "Разговор у реки";
            case FRIENDS:return "Дружба";
            default:return "Вместе";
        }
    }

    String line(Person p) {
        switch(stage) {
            case INTRO:return p.intro;
            case PRACTICE:return warmth>1?"После партии расскажу. Доска свободна.":"Отлично. Доска свободна.";
            case REPLY:return points==2?p.win:points==0?p.loss:"Ничья! Как редко это бывает. Давай запомним этот вечер.";
            case WALK:return "Мы оба сегодня устали. До последнего поезда ещё полчаса. Сходим за горячим чаем или попробуем переиграть тот угол?";
            case INVITE:return warmth>=4?"Мне хочется побыть с тобой вдвоём. Как насчёт свидания на празднике фонарей?":"Мы неплохо ладим. Хочешь сходить на праздник фонарей вдвоём? Или останемся друзьями по клубу?";
            case DATE:return p.date;
            case FINAL:return "Сегодня финал клубного турнира. Мы играем друг с другом! Потом я буду ждать тебя у реки.";
            case CONFESSION:return (points==2?"Кубок теперь твой! ":points==0?"Кубок у меня, но я волнуюсь сильнее, чем до финала. ":"Мы разделили первое место. ")+p.confess;
            case FRIENDS:return "Здорово, что мы в одной команде. Можем потренироваться или просто погулять после занятий.";
            default:return p.ending;
        }
    }

    String evening(Person p) {
        if(visits%3==0)return "Вы оставляете доску в школе и идёте вдоль реки, держась за руки. Над водой загораются первые огни.";
        if(visits%3==1)return "Вы раскладываете на скамейке дорожный гобан. Сегодня проигравший выбирает маршрут домой.";
        switch(p) {
            case HANA:return "Хана показывает новую главу манги. Два героя целуются под клёном. Ты узнаёшь знакомую скамейку.";
            case REN:return "Рэн предлагает встретить рассвет на холме. Вместо секундомера он берёт с собой плед и два онигири.";
            case MIO:return "Мио читает тебе вслух любимую главу. Между страницами сохнет лист с вашей первой прогулки.";
            case HARU:return "Хару медленно взбивает матчу. На пенке дрожит маленькое сердце. Вы делите последнее сладкое моти.";
            default:return "Сёко приносит коробку моти. «Сегодня у нас новая традиция. Моти можно и после победы!»";
        }
    }

    private void add(int amount){warmth=Math.min(10,warmth+amount);}
}
