package org.gomasters.mobile;

import java.util.*;

/** A game of the novel on the board: who plays, the moves and the clock. It can be put away and continued. No Android dependencies. */
final class StoryGame {
    /** Everybody plays by the Japanese rules, without a handicap. */
    static final GameRules RULES=GameRules.JAPANESE;
    /** At home, on a train and in the office after hours nobody has a clock. */
    private static final List<String> NO_CLOCK=Arrays.asList("355","365","369","373");

    /** The cup, the match of the schools and the qualifier have their regulations. In 131 the text asks for the same time. */
    private static final List<String> REGULATED=Arrays.asList("131","143","148","153","331","496","503","507");

    /** The players may agree about the time: everywhere except the tournaments. */
    static boolean agreed(Novel.Game game) {return !REGULATED.contains(game.scene);}

    /** Minutes, seconds of a period and periods that are offered at first, or the regulations. */
    static int[] usual(Novel.Game game) {
        return new int[]{NO_CLOCK.contains(game.scene)?0:game.size==9?10:30,GameTiming.PERIOD_SECONDS,GameTiming.PERIODS};
    }

    final Novel.Game game;
    final boolean black;
    final MatchClock clock;
    GameRecord record;

    private StoryGame(Novel.Game game,boolean black,int[] time,List<Integer> moves) {
        this.game=game;this.black=black;
        if(time[0]<0||time[1]<1||time[2]<0)throw new IllegalArgumentException("time");
        clock=new MatchClock(time[0]*60_000L,time[1]*1000L,time[2]);
        record=new GameRecord(moves,RULES.komi,RULES,game.size);
    }

    StoryGame(Novel.Game game,boolean black) {this(game,black,usual(game));}
    StoryGame(Novel.Game game,boolean black,int[] time) {this(game,black,time,Collections.<Integer>emptyList());}

    int ply() {return record.size();}
    /** 0 is the player, see Novel.Game. */
    int seat() {return game.seat(ply(),black);}
    boolean pass(int back) {return ply()>=back&&record.last(ply()-back+1)==record.pass;}
    boolean ended() {return pass(1)&&pass(2);}
    /** Who sits on this side and moves next. */
    int next(boolean own) {
        for(int ply=ply();;ply++) {
            int seat=game.seat(ply,black);
            if((seat&1)==(own?0:1))return seat;
        }
    }

    /** The result when a side has resigned or lost on time. */
    static String lost(int side,char how) {return (side==0?"W+":"B+")+how;}

    private static String people(Novel.Game game) {return game.scene+":"+game.partner+":"+String.join(",",game.rivals);}

    String encode() {
        StringBuilder moves=new StringBuilder();
        for(int i=1;i<=ply();i++)moves.append(i>1?",":"").append(record.last(i));
        return people(game)+";"+black+";"+clock.encode()+","+clock.main/60_000+","+clock.period/1000+";"+moves;
    }

    /** Null when nothing is saved for this game: another scene, other people or a damaged record. */
    static StoryGame decode(String saved,Novel.Game game) {
        String[] part=saved.split(";",-1);
        if(part.length!=4||!part[0].equals(people(game)))return null;
        try {
            List<Integer> moves=new ArrayList<>();
            if(!part[3].isEmpty())for(String move:part[3].split(","))moves.add(Integer.parseInt(move));
            // Games from the time before the agreement have six numbers and the usual time.
            String[] time=part[2].split(",");
            int[] agreed=usual(game);
            if(time.length>6) {agreed[0]=Integer.parseInt(time[6]);agreed[1]=Integer.parseInt(time[7]);}
            StoryGame result=new StoryGame(game,Boolean.parseBoolean(part[1]),agreed,moves);
            result.clock.decode(part[2]);
            return result;
        } catch(RuntimeException damaged) {return null;}
    }
}
