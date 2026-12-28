package org.gomasters.mobile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.gomasters.mobile.RivalTalk.Moment;
import org.gomasters.mobile.RivalTalk.Script;
import org.gomasters.mobile.SchoolStory.Person;

public final class RivalTalkTest {
    public static void main(String[] args) throws IOException {
        Script shipped=Script.parse(new String(Files.readAllBytes(Paths.get("android/assets/rival-lines.txt")),StandardCharsets.UTF_8));
        check(shipped.problems.isEmpty(),"rival-lines.txt: "+shipped.problems);
        for(List<String> group:shipped.all())for(String line:group)
            check(line.length()<=RivalTalk.LENGTH,"too long for the bubble: "+line);

        Script script=Script.parse("\uFEFF# note\nBLUNDER = a | b\nPASS=\n[REN]\nBLUNDER=c\nHURRY=h\nSTART=s\nWHAT=x\n[NOBODY]\n");
        check(script.problems.equals(Arrays.asList("WHAT=x","[NOBODY]")),"mistakes are reported");
        check(script.lines(Person.HANA,Moment.BLUNDER).equals(Arrays.asList("a","b")),"shared lines");
        check(script.lines(Person.REN,Moment.BLUNDER).equals(Arrays.asList("c")),"own lines come first");
        check(script.lines(Person.HANA,Moment.PASS).isEmpty(),"empty means silence");
        RivalTalk talk=new RivalTalk(new Random(1),script);
        check(talk.listens(Person.HANA)&&!new RivalTalk(new Random(1),Script.parse("START=s")).listens(Person.HANA),"estimates only when needed");
        check(talk.say(Person.REN,Moment.PASS,0)==null&&talk.say(Person.REN,Moment.START,0).equals("s"),"greeting");
        check(talk.say(Person.REN,Moment.BLUNDER,4)==null&&talk.say(Person.REN,Moment.BLUNDER,6)!=null,"no chatter");
        check(talk.say(Person.REN,Moment.HURRY,20)!=null&&talk.say(Person.REN,Moment.HURRY,60)==null,"one reminder of time");
        String first=talk.say(Person.HANA,Moment.BLUNDER,70);
        check(!first.equals(talk.say(Person.HANA,Moment.BLUNDER,80)),"no immediate repeat");

        talk=new RivalTalk(new Random(1),Script.parse("IDLE=x|y\n[REN]\nIDLE=z"));
        check("z".equals(talk.chat(Person.REN)),"own stories come first");
        check(!talk.chat(Person.REN).equals(talk.chat(Person.REN))&&talk.chat(Person.REN)==null,"every story once");

        List<Integer> moves=new ArrayList<>();
        talk=new RivalTalk(new Random(1),script);
        check(talk.judge(moves,false,.50)==null,"empty board");
        check(add(talk,moves,60,.50)==null,"steady");
        check(add(talk,moves,300,.70)==Moment.SLIP,"the opponent's own mistake is not the player's merit");
        check(add(talk,moves,72,.55)==Moment.BLUNDER,"the move lost the game");
        check(add(talk,moves,288,.55)==null,"steady again");
        check(add(talk,moves,200,.62)==Moment.GOOD_MOVE,"the move improved the game");
        moves.add(201);moves.add(202);
        check(talk.judge(moves,true,.10)==null,"no blame without an estimate just before the move");

        check(joseki(.50)==Moment.JOSEKI,"an even corner");
        check(joseki(.58)==null,"a corner with a mistake");
        check(RivalTalk.corner(180)==-1&&RivalTalk.corner(361)==-1&&RivalTalk.corner(0)==0&&RivalTalk.corner(360)==3,"corners");

        char[] before="XO.O".toCharArray(),after="X.X.".toCharArray();
        check(RivalTalk.captured(before,after,'X')==2&&RivalTalk.captured(before,after,'O')==0,"captured stones");
        System.out.println("Opponent remarks passed");
    }

    /** Six moves in the upper left corner, then one elsewhere. The first estimate is missing. */
    private static Moment joseki(double third) {
        RivalTalk talk=new RivalTalk(new Random(1),Script.parse("JOSEKI=x"));
        List<Integer> moves=new ArrayList<>();
        Moment result=null;
        int[] points={60,41,79,98,43,24};
        for(int i=0;i<points.length;i++)check(add(talk,moves,points[i],i==2?third:.50)==(i==2&&third>.55?Moment.GOOD_MOVE:null),"nothing yet");
        result=add(talk,moves,300,.50);
        return result;
    }

    private static Moment add(RivalTalk talk,List<Integer> moves,int point,double win) {
        moves.add(point);
        return talk.judge(moves,moves.size()%2==1,win);
    }

    private static void check(boolean pass,String what) {if(!pass)throw new AssertionError(what);}
}
