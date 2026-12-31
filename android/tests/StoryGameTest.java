package org.gomasters.mobile;

import java.util.*;

public final class StoryGameTest {
    private static void check(boolean condition,String message) {if(!condition)throw new AssertionError(message);}

    private static Novel.Game game(int size,String partner,String... rivals) {
        Novel.Game game=new Novel.Game();
        game.scene=size==9?"318":"143";game.size=size;game.partner=partner;
        game.rivals.addAll(Arrays.asList(rivals));
        return game;
    }

    public static void main(String[] args) throws Exception {
        clock();
        small();
        saved();
        System.out.println("StoryGameTest passed");
    }

    private static void clock() {
        MatchClock clock=new MatchClock(60_000,30_000,5);
        check(clock.available(0)==Long.MAX_VALUE,"nobody moves yet");
        clock.start(0,1000);
        check(clock.text(0,11_000).equals("00:50")&&clock.available(11_000)==200_000,"main time: "+clock.text(0,11_000));
        clock.press(11_000);
        clock.start(1,11_000);
        // The interrupted turn goes on, the pause costs nothing.
        clock.stop(21_000);
        String saved=clock.encode();
        clock=new MatchClock(60_000,30_000,5);
        clock.decode(saved);
        clock.start(1,500_000);
        check(clock.used(0,500_000)==10_000&&clock.turn(500_000)==10_000,"a saved turn");
        // 50 s of the main time, one whole period and a part of the next one.
        clock.start(1,500_000);
        long later=500_000+50_000+30_000+10_000;
        check(clock.text(1,later).equals("00:20 ×4"),"byo-yomi: "+clock.text(1,later));
        clock.press(later);
        check(clock.left(1)==4&&clock.left(0)==5,"one period is spent");
        clock.start(2,later);clock.press(later);
        clock.start(3,later);
        check(clock.available(later)==120_000,"four periods: "+clock.available(later));
        clock.stop(later+120_000);
        check(clock.available(later+120_000)==Long.MAX_VALUE&&clock.text(1,later+120_000).equals("00:00"),"time is over");
        MatchClock free=new MatchClock(0,1,0);
        free.start(0,0);
        check(free.available(9_000_000)>1e15&&free.text(0,61_000).equals("01:01"),"no clock");
        free.press(61_000);
    }

    private static void small() throws Exception {
        check(GoEngine.vertex(0,9).equals("A9")&&GoEngine.vertex(80,9).equals("J1")&&GoEngine.vertex(81,9).equals("pass"),"9x9 points");
        for(int p=0;p<=81;p++)check(GoEngine.point(GoEngine.vertex(p,9),9)==p,"point "+p);
        for(String outside:new String[]{"K1","A10","T19"})
            try {GoEngine.point(outside,9);check(false,"outside "+outside);} catch(java.io.IOException expected) {}
        List<String> fields=new ArrayList<>(Arrays.asList("whiteWin","0.5","policy"));
        for(int i=0;i<81;i++)fields.add(i==40?"0.9":"NAN");
        fields.addAll(Arrays.asList("policyPass","0.1"));
        double[] policy=GoEngine.policy(fields,81);
        check(policy.length==82&&policy[40]==.9&&policy[81]==.1&&policy[0]<0&&!GoEngine.passIsBest(policy),"9x9 policy");
        // Two walls: 27 points of Black on the left, 36 of White on the right.
        List<Integer> moves=new ArrayList<>();
        for(int row=0;row<9;row++) {moves.add(row*9+3);moves.add(row*9+4);}
        GameRecord record=new GameRecord(moves,6.5,GameRules.JAPANESE,9);
        check(record.lines==9&&record.pass==81&&record.sgf("W+15.5").contains("SZ[9]"),"9x9 record");
        check(Counting.result(record,new HashSet<>(),new HashSet<>()).equals("W+15.5"),"9x9 count");
        check(BoardInsights.atari(record.position(1)).blackGroups==0,"9x9 atari");
        // Ko: the captured stone cannot be taken back at once.
        GameRecord ko=new GameRecord(Arrays.asList(1,2,9,12,19,20,81,10,11),6.5,GameRules.JAPANESE,9);
        try {ko.extend(10);check(false,"ko");} catch(IllegalArgumentException expected) {}
        ko.extend(81);
    }

    private static void saved() {
        StoryGame match=new StoryGame(game(19,"Сота","Рин","Нана"),false);
        check(match.seat()==1&&match.next(true)==0&&match.next(false)==1,"White waits for a rival");
        match.record=match.record.extend(60).extend(300);
        check(match.seat()==3&&match.next(true)==2,"then the partner");
        match.clock.start(0,0);match.clock.press(5000);
        StoryGame again=StoryGame.decode(match.encode(),match.game);
        check(again!=null&&!again.black&&again.ply()==2&&again.record.last(2)==300&&again.clock.used(0,9999)==5000,"a saved game");
        StoryGame quick=StoryGame.decode(new StoryGame(match.game,true,new int[]{5,20,3}).encode(),match.game);
        check(quick.clock.main==300_000&&quick.clock.period==20_000&&quick.clock.left(0)==3,"the agreed time is saved");
        check(StoryGame.decode(new StoryGame(match.game,true,new int[]{0,30,5}).encode(),match.game).clock.main==0,"agreed without a clock");
        StoryGame old=StoryGame.decode(match.encode().replaceAll(",\\d+,\\d+;60,300$",";60,300"),match.game);
        check(old!=null&&old.clock.main==1_800_000&&old.clock.period==30_000,"a game saved before the agreement");
        check(StoryGame.decode(match.encode(),game(19,"Кэй","Рин","Ая"))==null,"other people");
        check(StoryGame.decode(match.encode(),game(9,null,"Дзюн"))==null,"another scene");
        for(String damaged:new String[]{"","a;b;c;d",match.encode().replace("300","999"),match.encode().replace("60,","60,60,")})
            check(StoryGame.decode(damaged,match.game)==null,"damaged "+damaged);
        check(StoryGame.decode(new StoryGame(match.game,true).encode(),match.game).ply()==0,"no moves yet");
        match.record=match.record.extend(361);
        check(!match.ended()&&match.pass(1),"one pass");
        match.record=match.record.extend(361);
        check(match.ended(),"two passes");
        check(StoryGame.lost(0,'R').equals("W+R")&&StoryGame.lost(1,'T').equals("B+T"),"who has lost");
    }
}
