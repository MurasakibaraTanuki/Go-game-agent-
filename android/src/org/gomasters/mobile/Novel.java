package org.gomasters.mobile;

import java.util.*;
import java.util.regex.*;

/**
 * One reading of the novel: the packed book, the path of the reader and everything that follows from it. The rules
 * repeat reader_template.html of the book, NovelTest compares the two. No Android dependencies.
 */
final class Novel {
    /** The narrator, who is the player. */
    static final String ME="Я";
    static final String HERE="[тут]";

    enum Kind {TEXT, CARD, CUP, SEASON}

    /** How a game of the story ended for the player. */
    enum Outcome {WIN_BIG, WIN, LOSS, LOSS_BIG, RESIGN, TIMEOUT;
        boolean won() {return this==WIN_BIG||this==WIN;}
    }

    /** What the screen shows between two taps. */
    static final class Step {
        final Kind kind;
        final String text,who,label,bg;
        final List<String> people,props;
        /** Says whose story this is when the scene is told by somebody else, otherwise null. */
        String heading;
        /** The picture of the one who stands on the stage, or null. */
        String seen;
        /** Stands there and listens: the words belong to the hero or to the story. */
        boolean silent;
        Step(Kind kind,String text,String who,String label,String bg,List<String> people,List<String> props) {
            this.kind=kind;this.text=text;this.who=who;this.label=label;this.bg=bg;this.people=people;this.props=props;
        }
    }

    static final class Choice {
        final String to,label;
        Choice(String to,String label) {this.to=to;this.label=label;}
    }

    /** The form of the school from scene 236. */
    static final class Card {
        String name="",rank="",style="none",bird="";
        String band() {
            if(rank.isEmpty())return "none";
            int step=rankStep(rank);
            return step<=-9?"weak":step<=-1?"middle":"strong";
        }
    }

    /** The school cup after the rounds that the reader has seen. */
    static final class Cup {
        int max;
        List<List<String>> teams;
        final int[] points=new int[4];
        final List<List<Boolean>> results=new ArrayList<>();
        final List<String> invited=new ArrayList<>(),seats=new ArrayList<>();
    }

    static final int[][][] ROUNDS={{{0,1},{2,3}},{{0,2},{1,3}},{{0,3},{1,2}}};
    private static final List<String> CUP_GAMES=Arrays.asList("143","148","153");
    private static final Set<String> STOPS=new HashSet<>(Arrays.asList("146","151","156","162"));
    private static final Set<String> TABLES=new HashSet<>(Arrays.asList("141","146","147","151","152","156","157","162"));
    private static final Map<String,Integer> RANKS=new HashMap<>();
    static {
        String[] names={"Рин","Кэй","Юки","Ая","Нана","Дзюн","Мио","Сота",ME,"Мори"};
        int[] codes={5,4,4,2,1,1,0,0,1,3};
        for(int i=0;i<names.length;i++)RANKS.put(names[i],codes[i]);
    }
    /** Scenes after a big win, a win, a loss, a big loss, and a resignation or a flag. */
    private static final Map<String,String[]> OUTCOMES=new HashMap<>();
    static {
        OUTCOMES.put("030",new String[]{"191","192","193","194","195"});
        OUTCOMES.put("131",new String[]{"197","198","199","200","201"});
        OUTCOMES.put("143",new String[]{"179","144","145","180","181"});
        OUTCOMES.put("148",new String[]{"182","149","150","183","184"});
        OUTCOMES.put("153",new String[]{"185","154","155","186","187"});
    }
    /** A cup game that was not counted: the next scene tells whether the pair resigned or ran out of time. */
    private static final Map<String,String[]> REASONS=new HashMap<>();
    static {
        REASONS.put("181",new String[]{"143","209","210"});
        REASONS.put("184",new String[]{"148","211","212"});
        REASONS.put("187",new String[]{"153","213","214"});
    }
    /** A lead of this many points or less is "a few points" in the book. */
    static final double FEW=10;

    private final Map<String,Object> book,scenes,games,faces,ranks;
    final Card card=new Card();
    final List<String> history=new ArrayList<>();
    /** Outcomes of the games of the story by the scene that opened the board. */
    final Map<String,Outcome> played=new LinkedHashMap<>();
    int seed;
    /** The place inside the scene. */
    int step;
    final NovelClub club;
    /** Hashes of the texts read in earlier stories and in this one. An edited text counts as unread. */
    final Set<Integer> old=new HashSet<>(),now=new HashSet<>();
    /** Shows the whole scene instead of its short version. */
    private boolean full;

    Novel(String json) {
        book=Json.map(Json.parse(json));
        scenes=Json.map(book.get("scenes"));games=Json.map(book.get("games"));
        faces=Json.map(book.get("faces"));ranks=Json.map(book.get("ranks"));
        club=new NovelClub(this,book);
        restart(new Random().nextInt());
    }

    void restart(int seed) {
        old.addAll(now);now.clear();full=false;club.clear();
        history.clear();history.add((String)book.get("start"));
        played.clear();
        this.seed=seed;step=0;
    }

    /** Continues a saved reading. A path that does not fit the book is refused and nothing changes. */
    boolean restore(List<String> path,int seed,int step) {
        if(path.isEmpty()||!path.get(0).equals(book.get("start"))||!scenes.keySet().containsAll(path))return false;
        history.clear();history.addAll(path);
        this.seed=seed;full=false;
        this.step=Math.max(0,Math.min(step,steps().size()-1));
        return true;
    }

    String version() {return (String)book.get("version");}
    String here() {return history.get(history.size()-1);}
    Set<String> sceneIds() {return scenes.keySet();}
    private Map<String,Object> scene(String id) {return Json.map(scenes.get(id));}
    private Map<String,Object> scene() {return scene(here());}
    String title() {return (String)scene().get("title");}
    List<List<String>> glossary() {return Json.list(book.get("glossary"));}
    List<List<String>> styles() {return Json.list(Json.map(book.get("card")).get("styles"));}
    List<List<String>> birds() {return Json.list(Json.map(book.get("card")).get("birds"));}

    /** The reason that Aya has written into the form, after the first choice of the book. */
    String reason() {
        for(Map.Entry<String,Object> reason:Json.map(Json.map(book.get("card")).get("reasons")).entrySet())
            if(history.contains(reason.getKey()))return (String)reason.getValue();
        return null;
    }

    // ---- Ranks ----

    /** 1 kyu is 0 and 1 dan is 1, so that neighbouring ranks differ by one. Null for anything else. */
    static Integer rankStep(String code) {
        Matcher m=Pattern.compile("(\\d{1,2})([kd])").matcher(code==null?"":code);
        if(!m.matches())return null;
        int n=Integer.parseInt(m.group(1));
        if(m.group(2).equals("k"))return n>=1&&n<=20?(Integer)(1-n):null;
        return n>=1&&n<=9?(Integer)n:null;
    }
    static String rankCode(int step) {return step>0?step+"d":(1-step)+"k";}
    static String rankName(String code) {return code.substring(0,code.length()-1)+(code.endsWith("k")?" кю":" дан");}
    private static String codeOf(String name) {return name.replace(" кю","k").replace(" дан","d");}

    /** Everybody moves by the distance between the reader and the hero, who plays as 2 kyu. */
    String engineRank(String code) {
        if(card.rank.isEmpty())return code;
        return rankCode(Math.max(-19,Math.min(9,rankStep(code)+rankStep(card.rank)-rankStep("2k"))));
    }

    // ---- The cup ----

    double[] randoms(int key,int count) {
        int x=seed^key;
        double[] result=new double[count];
        for(int i=0;i<count;i++) {
            x=x*1664525+1013904223;
            result[i]=(x&0xffffffffL)/4294967296.0;
        }
        return result;
    }

    /** Two D12 with the codes of the ranks. Equal sums are thrown again. */
    private boolean firstWins(int key,int dice,int first,int second) {
        double[] rolls=randoms(key,400);
        for(int i=0;i+1<rolls.length;i+=2) {
            int a=dice*(1+(int)(rolls[i]*12))+first,b=dice*(1+(int)(rolls[i+1]*12))+second;
            if(a!=b)return a>b;
        }
        return first>=second;
    }

    private String npcWinner(String match) {
        switch(match) {
            case "rin_kei":return firstWins(7101,1,5,4)?"Рин":"Кэй";
            case "yuki_rin":return firstWins(7202,1,4,5)?"Юки":"Рин";
            case "aya_mori":return firstWins(7303,1,2,3)?"Ая":"Мори";
            default:throw new IllegalArgumentException("Unknown match "+match);
        }
    }

    private static List<String> pair(String a,String b) {return new ArrayList<>(Arrays.asList(a,b));}

    /** The pair of the reader comes first. Yuki takes a place that the reader has refused. */
    static List<List<String>> pairsFor(int round,Set<String> seen) {
        List<List<String>> teams=new ArrayList<>();
        boolean sota=seen.contains("014");
        teams.add(pair(ME,sota?"Сота":"Кэй"));
        teams.add(pair("Рин",sota?"Нана":"Ая"));
        teams.add(sota?pair("Кэй","Ая"):pair("Сота","Нана"));
        teams.add(pair("Мио","Дзюн"));
        if(seen.contains("122")||seen.contains("142")||round>=2&&seen.contains("176")||round>=3&&seen.contains("177"))
            teams.get(0).set(0,"Юки");
        return teams;
    }

    private static int strength(List<String> team) {return RANKS.get(team.get(0))+RANKS.get(team.get(1));}

    Cup cup(Set<String> seen) {
        Cup cup=new Cup();
        cup.max=seen.contains("156")?3:seen.contains("151")?2:seen.contains("146")?1:0;
        cup.teams=pairsFor(Math.max(1,cup.max),seen);
        for(int i=0;i<4;i++)cup.results.add(new ArrayList<Boolean>());
        for(int r=1;r<=cup.max;r++) {
            List<List<String>> teams=pairsFor(r,seen);
            String[] outcomes=OUTCOMES.get(CUP_GAMES.get(r-1));
            for(int i=0;i<2;i++) {
                int a=ROUNDS[r-1][i][0],b=ROUNDS[r-1][i][1],win;
                if(teams.get(a).contains(ME))win=seen.contains(outcomes[0])||seen.contains(outcomes[1])?a:b;
                else win=firstWins(r*9137+i*717+23,2,strength(teams.get(a)),strength(teams.get(b)))?a:b;
                cup.points[win]++;
                cup.results.get(a).add(win==a);cup.results.get(b).add(win==b);
            }
        }
        double[] lots=randoms(73999,4);
        List<Integer> order=new ArrayList<>(Arrays.asList(0,1,2,3));
        order.sort((a,b)->cup.points[a]!=cup.points[b]?cup.points[b]-cup.points[a]:Double.compare(lots[a],lots[b]));
        List<String> queue=new ArrayList<>();
        for(int i=0;i<4;i++) {
            List<String> team=new ArrayList<>(cup.teams.get(order.get(i)));
            if(i<2)cup.invited.addAll(team);
            else {
                // In a pair the stronger one is asked first.
                team.sort((a,b)->RANKS.get(b)-RANKS.get(a));
                queue.addAll(team);
            }
        }
        // Who really studies in the closed group. Sota and Yuki refuse, the hero comes only if he agreed.
        queue.addAll(0,cup.invited);
        for(String name:queue)
            if(cup.seats.size()<4&&!name.equals("Сота")&&!name.equals("Юки")&&!(name.equals(ME)&&!seen.contains("203")))
                cup.seats.add(name);
        return cup;
    }

    Cup cup() {return cup(new HashSet<>(history));}

    private static int teamOf(Cup cup,String name) {
        for(int i=0;i<4;i++)if(cup.teams.get(i).contains(name))return i;
        return -1;
    }
    private static List<Integer> leaders(Cup cup) {
        int top=0;
        for(int points:cup.points)top=Math.max(top,points);
        List<Integer> result=new ArrayList<>();
        for(int i=0;i<4;i++)if(cup.points[i]==top)result.add(i);
        return result;
    }
    private static int[] sorted(Cup cup) {
        int[] points=cup.points.clone();
        Arrays.sort(points);
        return new int[]{points[3],points[2],points[1],points[0]};
    }
    private static String draw(Cup cup) {
        int[] s=sorted(cup);
        return s[1]!=s[2]?"none":s[0]>s[1]?"one":"two";
    }
    private static boolean byLot(Cup cup,String name) {
        int team=teamOf(cup,name);
        return team>=0&&!draw(cup).equals("none")&&cup.points[team]==sorted(cup)[1];
    }
    private static boolean lastRound(Cup cup,String name,boolean won) {
        int team=teamOf(cup,name);
        return team>=0&&cup.results.get(team).get(2)==won;
    }

    // ---- Conditions ----

    private static List<String> names(Map<String,Object> rule,String key) {return Json.list(rule.get(key));}
    private static int number(Object value) {return ((Double)value).intValue();}

    private boolean cupApplies(Map<String,Object> rule,Cup cup) {
        if(rule.containsKey("mine"))
            return cup.max==2&&cup.points[0]==number(rule.get("mine"))&&
                (!rule.containsKey("hope")||(cup.points[3]==1)==(Boolean)rule.get("hope"));
        if(cup.max!=3)return false;
        if(rule.containsKey("champ")) {
            List<Integer> first=leaders(cup);
            if(first.size()!=1)return false;
            for(String name:names(rule,"champ"))if(teamOf(cup,name)!=first.get(0))return false;
        }
        if(rule.containsKey("share")&&leaders(cup).size()!=number(rule.get("share")))return false;
        if(rule.containsKey("total")&&!Json.<Object>list(rule.get("total")).contains((double)cup.points[0]))return false;
        if(!cup.invited.containsAll(names(rule,"in"))||!Collections.disjoint(cup.invited,names(rule,"out")))return false;
        if(!cup.seats.containsAll(names(rule,"seat"))||!Collections.disjoint(cup.seats,names(rule,"noSeat")))return false;
        for(String name:names(rule,"won"))if(!lastRound(cup,name,true))return false;
        for(String name:names(rule,"lost"))if(!lastRound(cup,name,false))return false;
        if(rule.containsKey("draw")&&!rule.get("draw").equals(draw(cup)))return false;
        for(String name:names(rule,"lot"))if(!byLot(cup,name))return false;
        for(String name:names(rule,"noLot"))if(byLot(cup,name))return false;
        return true;
    }

    private boolean applies(Map<String,Object> rule,Set<String> seen,Cup cup) {
        Map<String,Object> form=Json.map(rule.get("card"));
        if(form.containsKey("name")&&(Boolean)form.get("name")==card.name.trim().isEmpty())return false;
        if(form.containsKey("band")&&!form.get("band").equals(card.band()))return false;
        if(form.containsKey("style")&&!form.get("style").equals(card.style))return false;
        if(rule.get("gift")!=null&&!club.anyGift()||!club.trained(Json.map(rule.get("club"))))return false;
        if(!seen.containsAll(names(rule,"requires"))||!Collections.disjoint(seen,names(rule,"forbids")))return false;
        if(rule.containsKey("any")&&Collections.disjoint(seen,names(rule,"any")))return false;
        Map<String,Object> npc=Json.map(rule.get("npc"));
        if(!npc.isEmpty()&&!npcWinner((String)npc.get("match")).equals(npc.get("winner")))return false;
        return rule.get("cup")==null||cupApplies(Json.map(rule.get("cup")),cup);
    }

    // ---- What a scene shows ----

    private static final Pattern NAMED=Pattern.compile("\\[\\[(.*?)\\|(.*?)\\]\\]");

    private String fill(String text,Cup cup) {
        if(text.indexOf('{')<0&&!text.contains("[["))return text;
        String name=card.name.trim();
        Matcher m=NAMED.matcher(text);
        StringBuffer out=new StringBuffer();
        while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(m.group(name.isEmpty()?1:2)));
        m.appendTail(out);
        List<String> four=new ArrayList<>(cup.seats);
        four.remove(ME);
        String last=four.isEmpty()?"":four.remove(four.size()-1);
        return out.toString().replace("{name}",name).replace("{rank}",card.rank.isEmpty()?"":rankName(card.rank))
            .replace("{four}",four.isEmpty()?last:String.join(", ",four)+" и "+last);
    }

    /** The picture at a paragraph, counted from one: the last matching record, conditional or not. */
    private Map<String,Object> frame(Map<String,Object> scene,int at,Set<String> seen,Cup cup) {
        Map<String,Object> found=null;
        for(Object item:Json.list(scene.get("frames"))) {
            Map<String,Object> frame=Json.map(item);
            if(number(frame.get("at"))>at)break;
            if(frame.get("if")==null||applies(Json.map(frame.get("if")),seen,cup))found=frame;
        }
        return found;
    }

    /** The face that a speaker has in this scene, or the usual one. Null for people who have no portrait. */
    String face(String sceneId,String who,String label) {
        Map<String,Object> scene=scene(sceneId),voices=Json.map(scene.get("voices"));
        for(Object item:Json.list(scene.get("frames"))) {
            Map<String,Object> frame=Json.map(item);
            List<String> voice=Json.list(voices.get(String.valueOf(number(frame.get("at"))-1))),people=Json.list(frame.get("people"));
            if(!voice.isEmpty()&&voice.get(0).equals(who)&&people.size()==1&&!who.equals(ME))return people.get(0);
        }
        Object usual=faces.get(who+"|"+label);
        return usual==null?null:(String)usual;
    }

    // ---- Reading again ----

    static int mark(String text) {
        int x=0x811c9dc5;
        for(int i=0;i<text.length();i++)x=(x^text.charAt(i))*16777619;
        return x;
    }
    private boolean isOld(Object text) {return old.contains(mark((String)text));}

    /** A scene known from an earlier story: once through the eyes of everybody whose story was read, then in short. Or null. */
    private Map<String,Object> shortOf(Map<String,Object> scene) {
        if(full||scene.get("again")==null||!isOld(scene.get("text")))return null;
        for(Object item:Json.list(scene.get("eyes"))) {
            Map<String,Object> eyes=Json.map(item);
            boolean known=false;
            for(String id:names(eyes,"after"))known|=isOld(scene(id).get("text"));
            if(known&&!isOld(eyes.get("text")))return eyes;
        }
        Map<String,Object> result=new HashMap<>();
        result.put("text",scene.get("again"));result.put("voices",scene.get("againVoices"));
        return result;
    }

    boolean brief() {return shortOf(scene())!=null;}
    /** The short version is a story of somebody else. */
    boolean told() {return brief()&&shortOf(scene()).get("who")!=null;}
    boolean whole() {return full;}
    void showWhole() {full=true;step=0;}

    /** The texts that the scene shows right now. */
    private List<String> blocks() {
        Map<String,Object> scene=scene(),brief=shortOf(scene);
        Set<String> seen=new HashSet<>(history);
        Cup cup=cup(seen);
        List<String> result=new ArrayList<>();
        for(String outcome:new String[]{"163","164","165"}) {
            if(!seen.contains(outcome))continue;
            Object variant=Json.map(scene.get("variants")).get(outcome);
            if(variant!=null)result.add((String)variant);
            break;
        }
        result.add((String)(brief==null?scene:brief).get("text"));
        for(Object item:Json.list(scene.get("inserts")))
            if(applies(Json.map(item),seen,cup))result.add((String)Json.map(item).get("text"));
        if(cup.max==3&&seen.contains("164"))for(Object item:Json.list(scene.get("sportReactions"))) {
            Map<String,Object> reaction=Json.map(item);
            result.add((String)reaction.get(cup.invited.contains(reaction.get("person"))?"invited":"notInvited"));
        }
        return result;
    }

    /** The current scene has been read. */
    void remember() {
        for(String text:blocks())now.add(mark(text));
        if(brief())now.add(mark((String)scene().get("text")));
    }

    /** Skipping decides nothing: it stops at new words, a choice, a game, the form, the fair and the table of the cup. */
    private boolean canSkip() {
        String id=here();
        if(games.containsKey(id)||STOPS.contains(id)||id.equals(formScene())||club.fair(id)||allChoices().size()!=1)return false;
        for(String text:blocks())if(!isOld(text))return false;
        return true;
    }

    /** One known scene is just a few taps, so skipping is offered for two in a row. */
    boolean canSkipFar() {
        if(!canSkip())return false;
        boolean shown=full;
        history.add(allChoices().get(0).to);full=false;
        try {return canSkip();}
        finally {history.remove(history.size()-1);full=shown;}
    }

    /** Goes on to the first new place and returns the titles on the way. The skipped scenes stay on the path. */
    List<String> skip() {
        List<String> titles=new ArrayList<>();
        while(canSkip()) {titles.add(title());go(allChoices().get(0).to);}
        return titles;
    }

    private String formScene() {return (String)Json.map(book.get("card")).get("scene");}
    /** The last page of the season. The decision of the hero and January come after it. */
    boolean seasonEnds() {return !Json.list(scene().get("choices")).isEmpty()&&((String)scene().get("text")).contains("[КОНЕЦ");}
    boolean finished() {return Json.list(scene().get("choices")).isEmpty();}

    /** The figure that stands for a portrait at a place. The full figures of the placement stay as they are. */
    private String figure(String face,String bg) {
        Map<String,Object> stage=Json.map(book.get("stage"));
        List<String> pair=Json.list(Json.map(stage.get("figures")).get(face));
        return pair.isEmpty()?face:pair.get(Json.list(stage.get("winter")).contains(bg)?1:0);
    }

    /** A person at the place where the current scene has ended, or null for people without a portrait. */
    Step meeting(String who) {
        String face=face(here(),who,who);
        if(face==null)return null;
        List<Step> steps=steps();
        List<String> none=Collections.emptyList();
        Step result=new Step(Kind.TEXT,"",who,who,steps.get(steps.size()-1).bg,none,none);
        result.seen=figure(face,result.bg);
        return result;
    }

    private final class Script {
        final List<Step> steps=new ArrayList<>();
        final String id=here();
        final Map<String,Object> scene=scene();
        final Set<String> seen=new HashSet<>(history);
        final Cup cup=cup(seen);

        /**
         * The one who spoke stays while the hero answers, and through the story between two of their lines.
         * A new place, a new thing to look at or somebody else's words end it.
         */
        private void stay() {
            for(int i=1;i<steps.size();i++) {
                Step step=steps.get(i),before=steps.get(i-1);
                if(step.seen!=null||before.seen==null||step.who!=null&&!step.who.equals(ME)||!same(step,before))continue;
                boolean here=step.who!=null;
                for(int k=i+1;k<steps.size()&&!here&&same(steps.get(k),step);k++) {
                    Step next=steps.get(k);
                    if(next.seen!=null)here=next.seen.equals(before.seen);
                    if(next.seen!=null||next.who!=null&&!next.who.equals(ME))break;
                }
                if(here) {step.seen=before.seen;step.silent=true;}
            }
        }

        private boolean same(Step a,Step b) {return Objects.equals(a.bg,b.bg)&&a.props.equals(b.props)&&a.heading==null;}

        /** Paragraphs with voices and numbers of their own over a picture of the scene. */
        void aside(String text,Object voices,Map<String,Object> frame) {
            String[] parts=text.split("\n\\s*\n");
            for(int i=0;i<parts.length;i++) {
                List<String> voice=Json.list(Json.map(voices).get(String.valueOf(i)));
                String face=voice.isEmpty()?null:face(id,voice.get(0),voice.get(1));
                add(parts[i],voice,frame,face==null?Collections.<String>emptyList():Collections.singletonList(face));
            }
        }

        void add(String text,List<String> voice,Map<String,Object> frame,List<String> people) {
            String words=fill(text,cup).trim();
            if(words.isEmpty())return;
            steps.add(new Step(Kind.TEXT,words,voice.isEmpty()?null:voice.get(0),voice.isEmpty()?null:voice.get(1),
                (String)frame.get("bg"),people,Json.<String>list(frame.get("props"))));
            if(!people.isEmpty())steps.get(steps.size()-1).seen=figure(people.get(0),(String)frame.get("bg"));
        }

        void inserts(String position,Map<String,Object> frame) {
            for(Object item:Json.list(scene.get("inserts"))) {
                Map<String,Object> insert=Json.map(item);
                if(!position.equals(insert.get("position"))||!applies(insert,seen,cup))continue;
                aside((String)insert.get("text"),insert.get("voices"),
                    insert.get("frame")==null?frame:Json.map(insert.get("frame")));
            }
        }

        List<Step> build() {
            Map<String,Object> first=frame(scene,1,seen,cup),last=first;
            for(String outcome:new String[]{"163","164","165"}) {
                if(!seen.contains(outcome))continue;
                Object variant=Json.map(scene.get("variants")).get(outcome);
                if(variant!=null)aside((String)variant,Json.map(scene.get("variantVoices")).get(outcome),first);
                break;
            }
            inserts("before",first);
            String[] parts=((String)scene.get("text")).split("\n\\s*\n");
            Map<String,Object> voices=Json.map(scene.get("voices")),brief=shortOf(scene);
            if(brief!=null) {
                // The records of the pictures count the paragraphs of the whole text.
                int from=steps.size();
                aside((String)brief.get("text"),brief.get("voices"),first);
                for(Step step:steps.subList(from,steps.size())){if(brief.get("who")!=null)step.heading="Глазами "+brief.get("who");}
                last=frame(scene,parts.length,seen,cup);
            } else for(int i=0;i<parts.length;i++) {
                last=frame(scene,i+1,seen,cup);
                if(parts[i].trim().equals(HERE))inserts("here",last);
                else add(parts[i],Json.<String>list(voices.get(String.valueOf(i))),last,Json.<String>list(last.get("people")));
            }
            int told=steps.size();
            inserts("after",last);
            if(brief!=null&&brief.get("who")!=null&&steps.size()>told)steps.get(told).heading="И снова я";
            if(cup.max==3&&seen.contains("164"))for(Object item:Json.list(scene.get("sportReactions"))) {
                Map<String,Object> reaction=Json.map(item);
                String key=cup.invited.contains(reaction.get("person"))?"invited":"notInvited";
                aside((String)reaction.get(key),reaction.get(key+"Voices"),last);
            }
            stay();
            String bg=(String)last.get("bg");
            List<String> none=Collections.emptyList();
            if(id.equals(formScene()))steps.add(new Step(Kind.CARD,"",null,null,bg,none,none));
            if(TABLES.contains(id))steps.add(new Step(Kind.CUP,"",null,null,bg,none,none));
            if(seasonEnds()&&!season().isEmpty())
                steps.add(new Step(Kind.SEASON,"",null,null,bg,none,none));
            return steps;
        }
    }

    List<Step> steps() {return new Script().build();}

    /** An earlier scene of the path as it was shown then: later scenes do not change it. */
    List<Step> stepsAt(int position) {
        List<String> path=new ArrayList<>(history);
        history.subList(position+1,history.size()).clear();
        try {return steps();}
        finally {history.clear();history.addAll(path);}
    }
    String titleAt(int position) {return (String)scene(history.get(position)).get("title");}

    /** The choices that the reader may see now. A scene with a game has none: the board decides. */
    List<Choice> choices() {
        if(game()!=null)return Collections.emptyList();
        String[] reason=REASONS.get(here());
        Outcome end=reason==null?null:played.get(reason[0]);
        List<Choice> result=new ArrayList<>();
        for(Choice choice:allChoices())
            if(end!=Outcome.RESIGN&&end!=Outcome.TIMEOUT||choice.to.equals(reason[end==Outcome.RESIGN?1:2]))result.add(choice);
        return result;
    }

    /** As in the book, before the results of the games are taken into account. */
    List<Choice> allChoices() {
        Set<String> seen=new HashSet<>(history);
        boolean invited=cup(seen).invited.contains(ME);
        List<Choice> result=new ArrayList<>();
        for(Object item:Json.list(scene().get("choices"))) {
            Map<String,Object> choice=Json.map(item);
            if(!seen.containsAll(names(choice,"requires"))||!Collections.disjoint(seen,names(choice,"forbids")))continue;
            if(choice.get("place")!=null&&"in".equals(choice.get("place"))!=invited)continue;
            Object visited=choice.get("ifVisited");
            result.add(new Choice((String)choice.get(visited!=null&&!seen.contains(visited)?"otherwise":"to"),(String)choice.get("label")));
        }
        return result;
    }

    // ---- Moving through the book ----

    void go(String to) {
        if(!scenes.containsKey(to))throw new IllegalArgumentException("No scene "+to);
        remember();
        history.add(to);step=0;full=false;
        if(finished())remember();
    }

    /** One tap back, into the previous scene when this one has just begun. False at the very beginning. */
    boolean back() {
        if(step>0) {step--;return true;}
        if(history.size()==1)return false;
        // A played game keeps its result as long as its scene is on the path.
        played.remove(history.remove(history.size()-1));
        club.forgetAfter(history.size());
        full=false;
        step=steps().size()-1;
        return true;
    }

    // ---- Games of the story ----

    /** A game that the current scene opens, with everybody who sits at the board. */
    static final class Game {
        String scene;
        int size;
        /** The player is not in the lists: rivals are one or two, a partner exists only in the cup. */
        final List<String> rivals=new ArrayList<>();
        String partner;
        /** The section of the remarks of a single rival. Null for people without lines of their own. */
        String voice;
        /** An optional game of the club or the fair, which has the week 0. Null for the games of the story. */
        NovelClub.Person person;
        int week;
        /** Ranks for the eyes and for the engine. They differ on purpose, see scene 510. */
        final Map<String,String> shown=new HashMap<>(),strength=new HashMap<>();

        /** 0 is the player, 1 and 3 are rivals, 2 is the partner. The seats take turns around the board. */
        int seat(int ply,boolean black) {
            int turn=black?ply:ply+1;
            boolean own=turn%2==0;
            if(partner==null)return own?0:1;
            // One of us, one of them, the second of us, the second of them. White lets a rival begin.
            int round=ply/2%2;
            return own?2*round:1+2*round;
        }
        String name(int seat) {return seat==0?ME:seat==2?partner:rivals.get(seat/2);}
    }

    Game game() {
        Map<String,Object> data=Json.map(games.get(here()));
        if(data.isEmpty())return null;
        Game game=new Game();
        game.scene=here();
        game.size=number(data.get("size"));
        if(data.get("pairs")!=null) {
            int round=CUP_GAMES.indexOf(here())+1;
            List<List<String>> teams=pairsFor(round,new HashSet<>(history));
            game.partner=teams.get(0).get(1);
            game.rivals.addAll(teams.get(round));
            List<String> people=new ArrayList<>(game.rivals);
            people.add(game.partner);
            for(String name:people) {
                String code=(String)ranks.get(name);
                game.shown.put(name,rankName(code));game.strength.put(name,engineRank(code));
            }
        } else {
            String name=(String)data.get("opponent"),rank=(String)data.get("rank");
            Object hidden=data.get("hiddenRank");
            game.rivals.add(name);
            game.voice=club.key(name);
            game.shown.put(name,rank);
            game.strength.put(name,engineRank(codeOf(hidden==null?rank:(String)hidden)));
        }
        return game;
    }

    /** "result" is "B+3.5", "W+12" or "0"; resignation and time are told apart by "loss". */
    static Outcome outcome(String result,boolean black) {
        if(result.equals("0"))return Outcome.LOSS;
        boolean won=result.charAt(0)==(black?'B':'W');
        String lead=result.substring(2);
        if(lead.equals("R"))return won?Outcome.WIN_BIG:Outcome.RESIGN;
        if(lead.equals("T"))return won?Outcome.WIN_BIG:Outcome.TIMEOUT;
        boolean few=Double.parseDouble(lead)<=FEW;
        return won?few?Outcome.WIN:Outcome.WIN_BIG:few?Outcome.LOSS:Outcome.LOSS_BIG;
    }

    /** Records the result of the game of this scene and opens the next one. */
    void finish(Outcome outcome) {
        Map<String,Object> data=Json.map(games.get(here()));
        if(data.isEmpty())throw new IllegalStateException("No game in scene "+here());
        String[] five=OUTCOMES.get(here());
        String to=five!=null?five[Math.min(4,outcome.ordinal())]:Json.<String>list(data.get(outcome.won()?"win":"loss")).get(0);
        played.put(here(),outcome);
        go(to);
    }

    /** Wins, losses and stopped games of the season by opponent. */
    Map<String,int[]> season() {
        Set<String> seen=new HashSet<>(history);
        Map<String,int[]> result=new LinkedHashMap<>();
        for(Object item:games.values()) {
            Map<String,Object> game=Json.map(item);
            int wins=0,losses=0;
            for(String id:names(game,"win"))if(seen.contains(id))wins++;
            for(String id:names(game,"loss"))if(seen.contains(id))losses++;
            if(wins+losses==0)continue;
            int[] row=result.computeIfAbsent((String)game.get("opponent"),k->new int[3]);
            row[0]+=wins;row[1]+=losses;
        }
        club.season(result);
        return result;
    }

    /** The round whose pairs a table names: the coming one before a round, otherwise the last one. */
    int tableRound() {
        switch(here()) {
            case "141":return 1;
            case "147":return 2;
            case "152":return 3;
            default:return Math.max(1,cup().max);
        }
    }
    boolean beforeRound() {return Arrays.asList("141","147","152").contains(here());}
    String called(String name) {return name.equals(ME)&&!card.name.trim().isEmpty()?card.name.trim():name;}
}
