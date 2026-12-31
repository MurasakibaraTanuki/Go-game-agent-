package org.gomasters.mobile;

import java.util.*;

/**
 * What the reader may do between the scenes: games in the club, the fair with its prizes, small problems and free play
 * after the end. Nothing here moves the story. The rules repeat the reference reader, NovelClubTest compares them.
 * No Android dependencies.
 */
final class NovelClub {
    /** Outcomes of an optional game. Visitors do not tell a big win from a small one. */
    static final String WIN_BIG="win+",WIN="win",LOSS="loss",LOSS_BIG="loss+",RESIGN="resign",STOP="stop";

    static final class Person {
        final String id,kind,rank,kata;
        final List<String> labels;
        private final List<Object> where;
        private final Map<String,Object> texts;
        private Person(Map<String,Object> data) {
            id=(String)data.get("id");kind=(String)data.get("kind");rank=(String)data.get("rank");kata=(String)data.get("kata");
            labels=Json.list(data.get("labels"));where=Json.list(data.get("where"));texts=Json.map(data.get("texts"));
        }
        boolean member() {return kind.equals("member");}
        boolean guest() {return kind.equals("guest");}
        private List<String> texts(String key) {return Json.list(texts.get(key));}
    }

    static final class Problem {
        final String id,task,solved;
        final boolean fair;
        final int answer;
        final List<Integer> marks=new ArrayList<>();
        private final char[] board;
        private final Map<String,Object> replies;
        private Problem(Map<String,Object> data) {
            id=(String)data.get("id");task=(String)data.get("task");solved=(String)data.get("solved");
            fair="fair".equals(data.get("place"));answer=number(data.get("answer"));
            board=((String)data.get("board")).replace('B','X').replace('W','O').toCharArray();
            replies=Json.map(data.get("replies"));
            for(Object mark:Json.list(data.get("marks")))marks.add(number(mark));
        }
        char[] board() {return board.clone();}
    }

    /** The answer to a move in a problem. The board is null when the move is not allowed and does not count. */
    static final class Attempt {
        final char[] board;
        final int last;
        final boolean solved;
        final String note,words;
        private Attempt(char[] board,int last,boolean solved,String note,String words) {
            this.board=board;this.last=last;this.solved=solved;this.note=note;this.words=words;
        }
    }

    static final class Evening {
        final int week;
        final String text;
        /** After the end of a story everybody is there, and the games have a score of their own. */
        final boolean free;
        private Evening(int week,String text,boolean free) {this.week=week;this.text=text;this.free=free;}
    }

    static final class Gift {
        final String id,name;
        final int cost;
        private Gift(Map<String,Object> data) {id=(String)data.get("id");name=(String)data.get("name");cost=number(data.get("cost"));}
    }

    /** "at" is the length of the path: a step back takes later entries away. */
    private static final class Played {
        final String who,out;
        final int week,at;
        final boolean talk;
        Played(String who,int week,String out,boolean talk,int at) {this.who=who;this.week=week;this.out=out;this.talk=talk;this.at=at;}
        boolean won() {return out.equals(WIN)||out.equals(WIN_BIG);}
        boolean lost() {return out.equals(LOSS)||out.equals(LOSS_BIG)||out.equals(RESIGN);}
    }

    private final Novel novel;
    private final Map<String,Object> club,fair;
    private final List<Person> people=new ArrayList<>(),stalls=new ArrayList<>();
    final List<Problem> problems=new ArrayList<>();
    final List<Gift> prizes=new ArrayList<>();
    private int freeWeek;
    private final List<Played> games=new ArrayList<>();
    private final Map<String,Integer> solved=new LinkedHashMap<>(),gifts=new LinkedHashMap<>();

    NovelClub(Novel novel,Map<String,Object> book) {
        this.novel=novel;club=Json.map(book.get("club"));fair=Json.map(book.get("fair"));
        for(Object item:Json.list(club.get("people")))people.add(new Person(Json.map(item)));
        for(Object item:Json.list(fair.get("people")))stalls.add(new Person(Json.map(item)));
        for(Object item:Json.list(book.get("problems")))problems.add(new Problem(Json.map(item)));
        for(Object item:Json.list(fair.get("gifts")))prizes.add(new Gift(Json.map(item)));
        for(Object item:Json.list(club.get("evenings")))
            if((Boolean)Json.map(item).get("end"))freeWeek=number(Json.map(item).get("week"));
    }

    private static int number(Object value) {return ((Double)value).intValue();}

    void clear() {games.clear();solved.clear();gifts.clear();}

    void forgetAfter(int length) {
        games.removeIf(g->g.at>length);
        solved.values().removeIf(at->at>length);
        gifts.values().removeIf(at->at>length);
    }

    // ---- Who is there ----

    Person person(String id) {
        for(List<Person> group:Arrays.asList(people,stalls))for(Person person:group)if(person.id.equals(id))return person;
        throw new IllegalArgumentException("Nobody called "+id);
    }

    /** The section of the remarks for a person of the story, or null for people without lines of their own. */
    String key(String name) {
        if(name.equals("Мори"))return "MORI";
        for(Person person:people)if(person.member()&&person.labels.get(0).equals(name))return person.id.toUpperCase(Locale.ROOT);
        return null;
    }

    /** Free time after the current scene, or null. */
    Evening evening() {
        for(Object item:Json.list(club.get("evenings"))) {
            Map<String,Object> evening=Json.map(item);
            boolean end=(Boolean)evening.get("end");
            if(end?novel.seasonEnds()||novel.finished():Json.list(evening.get("scenes")).contains(novel.here()))
                return new Evening(number(evening.get("week")),(String)evening.get("text"),end);
        }
        return null;
    }

    private int weeksBefore(String who,int week) {
        Set<Integer> weeks=new HashSet<>();
        for(Played game:games)if(game.who.equals(who)&&game.week!=0&&game.week!=week)weeks.add(game.week);
        return weeks.size();
    }

    /** Regulars come on evenings of their own. Two visitors are chosen by the seed, one met before comes first. */
    List<Person> opponents(int week) {
        List<Person> result=new ArrayList<>();
        if(week==freeWeek)return new ArrayList<>(people);
        Set<String> seen=new HashSet<>(novel.history);
        List<Person> guests=new ArrayList<>();
        for(Person person:people) {
            if(person.guest()) {guests.add(person);continue;}
            for(Object item:person.where) {
                Map<String,Object> evening=Json.map(item);
                if(number(evening.get("evening"))==week&&Collections.disjoint(seen,Json.list(evening.get("forbids")))) {
                    result.add(person);break;
                }
            }
        }
        double[] lots=novel.randoms(week*5021+77,guests.size());
        Map<Person,Double> lot=new HashMap<>();
        Map<Person,Integer> visits=new HashMap<>();
        for(int i=0;i<lots.length;i++) {
            lot.put(guests.get(i),lots[i]);visits.put(guests.get(i),weeksBefore(guests.get(i).id,week));
        }
        guests.removeIf(guest->{
            List<Object> weeks=Json.list(guest.where.get(Math.min(visits.get(guest),1)));
            return week<number(weeks.get(0))||week>number(weeks.get(1));
        });
        guests.sort(Comparator.comparing(lot::get));
        Person known=null;
        for(Person guest:guests)if(known==null&&visits.get(guest)==1)known=guest;
        Person first=known;
        guests.sort(Comparator.comparing((Person guest)->guest==first?0:visits.get(guest)>1?2:1).thenComparing(lot::get));
        result.addAll(guests.subList(0,Math.min(2,guests.size())));
        return result;
    }

    List<Person> stalls() {return stalls;}

    String name(Person person,int week) {return person.guest()?person.labels.get(Math.min(weeksBefore(person.id,week),1)):person.labels.get(0);}

    boolean known(Person person) {
        if(!person.guest())return true;
        for(Played game:games)if(game.who.equals(person.id))return true;
        return false;
    }
    String rank(Person person) {return known(person)?person.rank:"сила неизвестна";}

    // ---- Games ----

    private boolean met(String who,int week) {
        for(Played game:games)if(game.who.equals(who)&&game.week==week)return true;
        return false;
    }

    private static String turn(List<String> texts,int count) {return texts.get(count%texts.size());}

    /** What happens before the first move. The week of the fair is 0. */
    String before(Person person,int week) {
        List<String> before=person.texts("before");
        int weeks=weeksBefore(person.id,week);
        return met(person.id,week)?turn(Json.<String>list(club.get("before")),games.size()):
            person.guest()?before.get(Math.min(weeks,1)):turn(before,weeks);
    }

    /** Records a game. The first text follows the result, the second one is a talk that happens once in an evening. */
    String[] finish(Person person,int week,String out) {
        int talks=0;
        boolean again=false;
        for(Played game:games) {
            if(!game.who.equals(person.id))continue;
            again|=game.out.equals(out);
            if(game.talk)talks++;
        }
        List<String> talk=person.texts("talk");
        boolean told=!met(person.id,week)&&week!=0&&talks<talk.size()&&(!person.guest()||talks==weeksBefore(person.id,week));
        String repeat=out.equals(STOP)?"afterStop":!person.member()?"afterAny":out.equals(RESIGN)?"afterResign":"after";
        String text=again?turn(Json.<String>list(club.get(repeat)),games.size()):person.texts(out).get(0);
        games.add(new Played(person.id,week,out,told,novel.history.size()));
        return new String[]{text,told?talk.get(talks):""};
    }

    static String outcome(Person person,Novel.Outcome outcome) {
        if(!person.member())return outcome.won()?WIN:LOSS;
        switch(outcome) {
            case WIN_BIG:return WIN_BIG;
            case WIN:return WIN;
            case LOSS:return LOSS;
            case LOSS_BIG:return LOSS_BIG;
            default:return RESIGN;
        }
    }

    /** Wins, losses and stopped games with one person, or with everybody for null. */
    int[] tally(String who,boolean free) {
        int[] result=new int[3];
        for(Played game:games) {
            if(who!=null&&!game.who.equals(who)||(game.week==freeWeek)!=free)continue;
            result[game.won()?0:game.lost()?1:2]++;
        }
        return result;
    }

    /** Games for the conditions of the story: free play and the fair are not among them. */
    boolean trained(Map<String,Object> rule) {
        for(Map.Entry<String,Object> need:rule.entrySet()) {
            int count=0;
            for(Played game:games)
                if(game.week!=0&&game.week!=freeWeek&&(need.getKey().equals("total")||game.who.equals(need.getKey())))count++;
            if(count<number(need.getValue()))return false;
        }
        return true;
    }

    /** Adds the optional games of the season to the table of the story. */
    void season(Map<String,int[]> rows) {
        for(Played game:games) {
            if(game.week==freeWeek)continue;
            Person person=person(game.who);
            int[] row=rows.computeIfAbsent(person.member()?person.labels.get(0):game.week!=0?"Незнакомцы в кафе":"Ярмарка",k->new int[3]);
            row[game.won()?0:game.lost()?1:2]++;
        }
    }

    /** The board for an optional game. Beginners and the fair have small ones. */
    Novel.Game game(Person person,int week) {
        Novel.Game game=new Novel.Game();
        String name=name(person,week);
        game.scene=person.id+"@"+novel.here();
        game.person=person;game.week=week;
        game.size=week==0||person.id.equals("saki")?9:19;
        game.rivals.add(name);
        game.shown.put(name,known(person)?person.rank:"");
        game.strength.put(name,novel.engineRank(person.kata));
        game.voice=person.id.toUpperCase(Locale.ROOT);
        return game;
    }

    // ---- The fair ----

    private Map<String,Object> companion() {return Json.map(Json.map(fair.get("companions")).get(novel.here()));}
    boolean fair() {return !companion().isEmpty();}
    boolean fair(String scene) {return Json.map(fair.get("companions")).containsKey(scene);}
    String intro() {return (String)fair.get("intro");}
    String companionName() {return (String)companion().get("name");}
    String companionTo() {return (String)companion().get("to");}

    int tokens() {
        int result=0;
        for(Problem problem:problems)if(problem.fair&&solved.containsKey(problem.id))result++;
        for(Played game:games)if(game.week==0)result+=game.won()?2:game.lost()?1:0;
        for(Gift gift:prizes)if(gifts.containsKey(gift.id))result-=gift.cost;
        return result;
    }

    boolean given(Gift gift) {return gifts.containsKey(gift.id);}
    boolean anyGift() {return !gifts.isEmpty();}

    /** The answer of the companion. */
    String give(Gift gift) {
        if(given(gift)||tokens()<gift.cost)throw new IllegalStateException("No tokens for "+gift.id);
        gifts.put(gift.id,novel.history.size());
        return (String)Json.map(companion().get("gifts")).get(gift.id);
    }

    // ---- Problems ----

    List<Problem> problems(boolean atFair) {
        List<Problem> result=new ArrayList<>();
        for(Problem problem:problems)if(problem.fair==atFair)result.add(problem);
        return result;
    }
    boolean solved(Problem problem) {return solved.containsKey(problem.id);}
    int solved(boolean atFair) {
        int result=0;
        for(Problem problem:problems(atFair))if(solved(problem))result++;
        return result;
    }
    /** The first unsolved problem, or null. */
    Problem next(boolean atFair) {
        for(Problem problem:problems(atFair))if(!solved(problem))return problem;
        return null;
    }

    private String words(boolean atFair,boolean right,int tries) {
        Map<String,Object> source=atFair&&fair()?companion():club;
        return turn(Json.<String>list(source.get(right?"right":"wrong")),solved.size()+tries);
    }

    /** Black plays at a free point, null for a taken one. "tries" is the number of wrong moves before this one. */
    Attempt attempt(Problem problem,int point,int tries) {
        char[] board=problem.board();
        if(point<0||point>=board.length||board[point]!='.')return null;
        try {GameRecord.applyStone(board,9,point,'X');}
        catch(IllegalArgumentException ex) {
            return new Attempt(null,-1,false,"Сюда ходить нельзя: у камня не будет ни одного дыхания. Попыткой это не считается.","");
        }
        if(point==problem.answer) {
            String words=words(problem.fair,true,tries);
            if(!solved(problem))solved.put(problem.id,novel.history.size());
            return new Attempt(board,point,true,problem.solved,words);
        }
        Object reply=problem.replies.get(String.valueOf(point));
        String words=words(problem.fair,false,tries);
        if(reply==null)return new Attempt(board,point,false,"Этот ход слишком далеко от дела.",words);
        GameRecord.applyStone(board,9,number(reply),'O');
        return new Attempt(board,number(reply),false,"Белые ответили, и ничего не вышло.",words);
    }

    // ---- Saving ----

    String encode() {
        StringBuilder result=new StringBuilder();
        for(Played game:games)result.append("g:").append(game.who).append(':').append(game.week).append(':').append(game.out)
            .append(':').append(game.talk?1:0).append(':').append(game.at).append(',');
        for(Map.Entry<String,Integer> entry:solved.entrySet())result.append("s:").append(entry.getKey()).append(':').append(entry.getValue()).append(',');
        for(Map.Entry<String,Integer> entry:gifts.entrySet())result.append("p:").append(entry.getKey()).append(':').append(entry.getValue()).append(',');
        return result.toString();
    }

    /** Damaged records are left out one by one. */
    void decode(String text) {
        clear();
        List<String> outs=Arrays.asList(WIN_BIG,WIN,LOSS,LOSS_BIG,RESIGN,STOP);
        for(String entry:text.split(",")) {
            String[] part=entry.split(":");
            try {
                if(part[0].equals("g")) {
                    if(person(part[1]).texts(part[3]).isEmpty()||!outs.contains(part[3]))continue;
                    games.add(new Played(part[1],Integer.parseInt(part[2]),part[3],part[4].equals("1"),Integer.parseInt(part[5])));
                } else if(part[0].equals("s")) {
                    for(Problem problem:problems)if(problem.id.equals(part[1]))solved.put(part[1],Integer.parseInt(part[2]));
                } else if(part[0].equals("p")) {
                    for(Gift gift:prizes)if(gift.id.equals(part[1]))gifts.put(part[1],Integer.parseInt(part[2]));
                }
            } catch(RuntimeException damaged) {continue;}
        }
    }
}
