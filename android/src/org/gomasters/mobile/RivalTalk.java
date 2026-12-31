package org.gomasters.mobile;

import java.util.*;
import org.gomasters.mobile.SchoolStory.Person;

/**
 * Decides when the opponent speaks during a game. The words come from assets/rival-lines.txt: a moment
 * without words is passed over in silence. No Android dependencies.
 */
final class RivalTalk {
    enum Moment {
        START, GOOD_MOVE, JOSEKI, BLUNDER, SLIP, CAPTURE, LOST, PASS, HURRY, IDLE, WIN, LOSE;
        /** Said at once, however recently the opponent has spoken. */
        boolean urgent() {return this==START||this==PASS||this==WIN||this==LOSE;}
        /** Needs the win rate before and after a move. */
        boolean judged() {return this==GOOD_MOVE||this==JOSEKI||this==BLUNDER||this==SLIP;}
    }

    /** Lines by speaker and moment. The speaker ALL covers everyone without lines of their own. */
    static final class Script {
        private final Map<String,List<String>> lines=new HashMap<>();
        /** Lines of the file that could not be understood. */
        final List<String> problems=new ArrayList<>();

        static Script parse(String text) {
            Script script=new Script();
            String speaker=ALL;
            for(String raw:text.split("\r?\n")) {
                String line=raw.replace("\uFEFF","").trim();
                if(line.isEmpty()||line.startsWith("#"))continue;
                if(line.startsWith("[")&&line.endsWith("]")) {
                    speaker=line.substring(1,line.length()-1).trim();
                    if(!speaker.equals(ALL)&&Person.find(speaker)==null)script.problems.add(line);
                    continue;
                }
                int equals=line.indexOf('=');
                if(equals<0||!known(line.substring(0,equals).trim())) {script.problems.add(line);continue;}
                String key=speaker+"."+line.substring(0,equals).trim();
                for(String words:line.substring(equals+1).split("\\|"))
                    if(!words.trim().isEmpty())script.lines.computeIfAbsent(key,k->new ArrayList<>()).add(words.trim());
            }
            return script;
        }

        private static boolean known(String name) {
            for(Moment moment:Moment.values())if(moment.name().equals(name))return true;
            return false;
        }

        List<String> lines(Person person,Moment moment) {return lines(person.name(),moment);}

        List<String> lines(String speaker,Moment moment) {
            List<String> own=lines.get(speaker+"."+moment);
            if(own==null)own=lines.get(ALL+"."+moment);
            return own==null?Collections.<String>emptyList():own;
        }

        Collection<List<String>> all() {return lines.values();}
    }

    static final String ALL="ALL";
    /** A captured group worth a remark, and the moves between two remarks. */
    static final int GROUP=3, GAP=6;
    /** Changes of the player's win rate caused by one move. */
    static final double GOOD=.06, BAD=.12, FAIR=.05;
    /** A joseki has at least this many moves in one corner and belongs to the opening. */
    static final int JOSEKI_MOVES=6, OPENING=100;
    /** Longest remark that fits the bubble. */
    static final int LENGTH=60;

    private final Random random;
    private final Script script;
    private final boolean[] praised=new boolean[4];
    /** Moves of each corner that kept the win rate steady. */
    private final int[] fair=new int[4];
    private int lastPly=-GAP,knownPly=-1;
    private double known;
    private String lastLine="";
    private boolean hurried;
    private final Set<String> told=new HashSet<>();

    RivalTalk(Random random,Script script) {this.random=random;this.script=script;}

    /** The estimates cost engine time. They are skipped until there is something to say about them. */
    boolean listens(Person person) {
        for(Moment moment:Moment.values())if(moment.judged()&&!script.lines(person,moment).isEmpty())return true;
        return false;
    }

    /** Words for the moment, or null when it is better to keep silent. */
    String say(Person person,Moment moment,int ply) {return say(person.name(),moment,ply);}

    String say(String speaker,Moment moment,int ply) {
        if(moment==null||moment==Moment.HURRY&&hurried)return null;
        if(!moment.urgent()&&ply-lastPly<GAP)return null;
        List<String> lines=script.lines(speaker,moment);
        if(lines.isEmpty())return null;
        int pick=random.nextInt(lines.size());
        if(lines.get(pick).equals(lastLine))pick=(pick+1)%lines.size();
        if(moment==Moment.HURRY)hurried=true;
        lastPly=ply;lastLine=lines.get(pick);
        return lastLine;
    }

    /** Something to pass the time while the player thinks. Every line is told once in a game. */
    String chat(Person person) {
        List<String> fresh=new ArrayList<>(script.lines(person,Moment.IDLE));
        List<String> common=script.lines.get(ALL+"."+Moment.IDLE);
        // Own stories come first, then what everybody knows.
        fresh.removeAll(told);
        if(fresh.isEmpty()&&common!=null) {fresh.addAll(common);fresh.removeAll(told);}
        if(fresh.isEmpty())return null;
        String line=fresh.get(random.nextInt(fresh.size()));
        told.add(line);
        return line;
    }

    /**
     * Takes the player's win rate in the position after all the given moves. The change since the previous
     * position belongs to the last move. Returns what is worth a remark, or null.
     */
    Moment judge(List<Integer> moves,boolean playerMoved,double win) {
        int ply=moves.size();
        boolean measured=knownPly==ply-1&&ply>0;
        double change=win-known;
        knownPly=ply;known=win;
        if(ply==0)return null;
        int corner=corner(moves.get(ply-1));
        // The first stone of a corner needs no estimate: the engine may still have been loading.
        if(corner>=0&&(measured?Math.abs(change)<=FAIR:count(moves,corner)==1))fair[corner]++;
        if(measured&&playerMoved&&change<=-BAD)return Moment.BLUNDER;
        if(measured&&!playerMoved&&change>=BAD)return Moment.SLIP;
        // A joseki ends when somebody plays elsewhere.
        int previous=ply>1?corner(moves.get(ply-2)):-1;
        if(previous>=0&&previous!=corner&&ply<=OPENING&&!praised[previous]) {
            int total=count(moves,previous);
            if(total>=JOSEKI_MOVES&&fair[previous]==total&&bothColours(moves,previous)) {
                praised[previous]=true;
                return Moment.JOSEKI;
            }
        }
        return measured&&playerMoved&&change>=GOOD?Moment.GOOD_MOVE:null;
    }

    /** Corner of a point, or -1 for the middle lines and a pass. */
    static int corner(int point) {
        int size=GameRecord.SIZE,column=point%size,row=point/size,middle=size/2;
        if(point<0||point>=size*size||column==middle||row==middle)return -1;
        return (row>middle?2:0)+(column>middle?1:0);
    }

    private static int count(List<Integer> moves,int corner) {
        int total=0;
        for(int move:moves)if(corner(move)==corner)total++;
        return total;
    }

    private static boolean bothColours(List<Integer> moves,int corner) {
        int black=0,white=0;
        for(int i=0;i<moves.size();i++)if(corner(moves.get(i))==corner) {if(i%2==0)black++;else white++;}
        return Math.min(black,white)>=JOSEKI_MOVES/2-1;
    }

    /** Stones of the other colour taken off the board by the move. */
    static int captured(char[] before,char[] after,char mover) {
        char other=mover=='X'?'O':'X';
        int count=0;
        for(int i=0;i<before.length;i++)if(before[i]==other&&after[i]=='.')count++;
        return count;
    }
}
