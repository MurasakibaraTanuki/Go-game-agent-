package org.gomasters.mobile;

import java.io.File;
import java.nio.file.*;
import java.util.*;

/** Compares the novel in the app with walks of the reference reader, then checks the pictures and the games. */
public final class NovelTest {
    private static void check(boolean condition,String message) {if(!condition)throw new AssertionError(message);}

    private static String mark(String text) {
        int x=0x811c9dc5;
        for(int i=0;i<text.length();i++)x=(x^text.charAt(i))*16777619;
        return Long.toString(x&0xffffffffL,36);
    }

    /** The prose with a name over it when the speaker changes, as the reference reader prints it. */
    private static String prose(Novel novel,List<Novel.Step> steps) {
        List<String> lines=new ArrayList<>();
        String last=null;
        for(Novel.Step step:steps) {
            if(step.kind!=Novel.Kind.TEXT)continue;
            if(step.label!=null&&!step.label.equals(last))lines.add("# "+step.label);
            last=step.label;
            lines.add(step.text);
        }
        Novel.Cup cup=novel.cup();
        List<Object> facts=new ArrayList<>();
        facts.add(cup.max);
        for(int points:cup.points)facts.add(points);
        facts.addAll(cup.invited);facts.addAll(cup.seats);
        StringBuilder state=new StringBuilder();
        for(Object fact:facts)state.append(state.length()==0?"":",").append(fact);
        return String.join("\n",lines)+"\n"+state;
    }

    public static void main(String[] args) throws Exception {
        File assets=new File("android/assets/novel");
        Novel novel=new Novel(new String(Files.readAllBytes(new File(assets,"book.json").toPath()),"UTF-8"));
        Set<String> visited=new HashSet<>(),pictures=new HashSet<>();
        List<String> path=new ArrayList<>();
        int seed=0,walks=0;
        for(String line:Files.readAllLines(Paths.get("android/tests/novel-walks.txt"))) {
            String[] part=line.split(" ",5);
            if(part[0].equals("W")) {
                seed=Integer.parseInt(part[1]);path.clear();walks++;
                novel.card.rank=part[2].equals("-")?"":part[2];novel.card.style=part[3];novel.card.name=part.length>4?part[4]:"";
                continue;
            }
            path.add(part[0]);
            check(novel.restore(path,seed,0),"path "+path);
            List<Novel.Step> steps=novel.steps();
            check(!steps.isEmpty(),"empty scene "+part[0]);
            String prose=prose(novel,steps);
            check(mark(prose).equals(part[1]),"scene "+part[0]+" differs after "+path+"\n"+prose);
            List<String> open=new ArrayList<>();
            for(Novel.Choice choice:novel.allChoices())open.add(choice.to);
            check(String.join(",",open).equals(part.length>2?part[2]:""),"choices of "+part[0]+": "+open);
            for(Novel.Step step:steps) {
                check(!step.text.contains("[[")&&!step.text.contains("{")&&!step.text.contains(Novel.HERE),"raw text in "+part[0]);
                if(step.bg!=null)pictures.add(step.bg);
                pictures.addAll(step.props);
                if(step.seen!=null)pictures.add(step.seen);
                check(step.people.isEmpty()||step.seen!=null&&(step.seen.startsWith("cut-")||!step.seen.contains("-portraits-")),"a portrait instead of a person in "+part[0]);
                check(!step.silent||step.people.isEmpty()&&step.seen!=null,"who is silent in "+part[0]);
            }
            if(novel.game()!=null)game(novel,novel.game());
            visited.add(part[0]);
        }
        check(visited.equals(novel.sceneIds()),"some scenes were not visited");
        for(String picture:pictures)check(new File(assets,"art/"+picture+".webp").isFile(),"no picture "+picture);
        people(novel);
        ranks(novel);
        outcomes(novel);
        moves(novel);
        System.out.println("NovelTest: "+walks+" walks, "+visited.size()+" scenes, "+pictures.size()+" pictures passed");
    }

    private static void game(Novel novel,Novel.Game game) {
        check(game.rivals.size()==(game.partner==null?1:2),"rivals of "+game.scene);
        check(game.size==9||game.size==19,"board of "+game.scene);
        for(String name:game.strength.keySet())
            check(Novel.rankStep(game.strength.get(name))!=null&&!game.shown.get(name).isEmpty(),"rank of "+name);
        if(game.partner!=null)check(Novel.pairsFor(1+Arrays.asList("143","148","153").indexOf(game.scene),
            new HashSet<>(novel.history)).get(0).get(0).equals(Novel.ME),"the reader does not play in "+game.scene);
    }

    /** Who stands on the stage at every paragraph, a star for the one who only listens. */
    private static String stage(Novel novel,String scene) {
        check(novel.restore(Arrays.asList("001",scene),1,0),scene);
        StringBuilder result=new StringBuilder();
        for(Novel.Step step:novel.steps())
            result.append(result.length()==0?"":" ").append(step.silent?"*":"")
                .append(step.seen==null?"-":step.seen.replaceAll("^(characters-figures|cut-2-2\\d-portraits)-",""));
        return result.toString();
    }

    private static void people(Novel novel) {
        // The hero answers and she stays, he goes home and is gone, the morning is another place.
        String night=stage(novel,"302");
        check(night.equals("- mori - rin *rin rin - - - rin *rin rin *rin rin *rin rin *rin rin *rin rin"),"302: "+night);
        String snow=stage(novel,"416");
        check(snow.startsWith("- kei-winter *kei-winter kei-winter"),"winter clothes: "+snow);
        check(stage(novel,"473").contains("suzuki *suzuki"),"people without a figure: "+stage(novel,"473"));
    }

    private static void ranks(Novel novel) {
        check(novel.restore(Arrays.asList("001","496"),1,0),"496");
        novel.card.rank="";
        check(novel.game().shown.get("Сакаки").equals("2 кю")&&novel.game().strength.get("Сакаки").equals("4d"),"Sakaki");
        novel.card.rank="10k";
        check(novel.game().strength.get("Сакаки").equals("5k"),"Sakaki for 10 kyu: "+novel.game().strength);
        novel.card.rank="20k";
        novel.restore(Arrays.asList("001","355"),1,0);
        check(novel.game().strength.get("Мама Юки").equals("20k")&&novel.game().size==9,"the weakest engine");
        check(Novel.rankStep("0k")==null&&Novel.rankStep("10d")==null&&Novel.rankStep("")==null,"wrong ranks");
        novel.card.rank="";
    }

    private static void outcomes(Novel novel) {
        check(Novel.outcome("B+R",true)==Novel.Outcome.WIN_BIG&&Novel.outcome("B+R",false)==Novel.Outcome.RESIGN,"resignation");
        check(Novel.outcome("W+T",true)==Novel.Outcome.TIMEOUT&&Novel.outcome("W+9.5",false)==Novel.Outcome.WIN,"time and a few points");
        check(Novel.outcome("B+10",true)==Novel.Outcome.WIN&&Novel.outcome("B+10.5",false)==Novel.Outcome.LOSS_BIG,"ten points");
        String[][] table={{"030","191","192","193","194","195","195"},{"131","197","198","199","200","201","201"},
            {"143","179","144","145","180","181","181"},{"148","182","149","150","183","184","184"},
            {"153","185","154","155","186","187","187"},{"373","374","374","375","375","375","375"}};
        String[][] reasons={{"143","209","210"},{"148","211","212"},{"153","213","214"}};
        for(String[] row:table)for(Novel.Outcome outcome:Novel.Outcome.values()) {
            check(novel.restore(Arrays.asList("001",row[0]),1,0)&&novel.choices().isEmpty(),"a board instead of choices");
            novel.finish(outcome);
            check(novel.here().equals(row[1+outcome.ordinal()]),row[0]+" "+outcome+" leads to "+novel.here());
            for(String[] reason:reasons)if(reason[0].equals(row[0])&&outcome.ordinal()>=4)
                check(novel.choices().size()==1&&novel.choices().get(0).to.equals(reason[outcome.ordinal()-3]),"reason "+outcome);
            // The result stays while the scene of the game is on the path.
            check(novel.back()&&novel.here().equals(row[0])&&novel.played.get(row[0])==outcome,"back to the game");
            while(novel.here().equals(row[0]))check(novel.back(),"back to the start");
            check(novel.played.isEmpty(),"the game is open again");
        }
        novel.restart(5);
        check(novel.step==0&&!novel.back(),"nothing before the first line");
        check(!novel.restore(Arrays.asList("002"),1,0)&&!novel.restore(Arrays.asList("001","999"),1,0)&&novel.here().equals("001"),"damaged saves");
    }

    private static String seats(Novel.Game game,boolean black) {
        StringBuilder result=new StringBuilder();
        for(int ply=0;ply<8;ply++)result.append(game.seat(ply,black));
        return result.toString();
    }

    private static void moves(Novel novel) {
        novel.restore(Arrays.asList("001","014","143"),1,0);
        Novel.Game pairs=novel.game();
        check(pairs.partner.equals("Сота")&&pairs.rivals.equals(Arrays.asList("Рин","Нана")),"first round");
        check(seats(pairs,true).equals("01230123")&&seats(pairs,false).equals("10321032"),"order: "+seats(pairs,true)+" "+seats(pairs,false));
        check(pairs.name(1).equals("Рин")&&pairs.name(2).equals("Сота")&&pairs.name(3).equals("Нана"),"seats");
        novel.restore(Arrays.asList("001","030"),1,0);
        check(seats(novel.game(),true).equals("01010101")&&seats(novel.game(),false).equals("10101010"),"two players");
    }
}
