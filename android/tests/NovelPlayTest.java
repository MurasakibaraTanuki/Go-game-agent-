package org.gomasters.mobile;

import java.io.File;
import java.nio.file.*;
import java.util.*;

/** Repeats whole stories of the reference reader: reading again, skipping, training, the fair and the problems. */
public final class NovelPlayTest {
    private static void check(boolean condition,String message) {if(!condition)throw new AssertionError(message);}
    private static String hash(String text) {return Long.toString(Novel.mark(text)&0xffffffffL,36);}

    private static String join(int[] numbers) {return numbers[0]+","+numbers[1]+","+numbers[2];}

    private static String page(Novel novel) {
        List<String> lines=new ArrayList<>();
        String last=null,heading=null;
        for(Novel.Step step:novel.steps()) {
            if(step.kind!=Novel.Kind.TEXT)continue;
            if(step.heading!=null&&!step.heading.equals(heading))lines.add("~ "+step.heading);
            heading=step.heading==null?heading:step.heading;
            if(step.label!=null&&!step.label.equals(last))lines.add("# "+step.label);
            last=step.label;
            lines.add(step.text);
        }
        NovelClub club=novel.club;
        NovelClub.Evening evening=club.evening();
        StringBuilder free=new StringBuilder();
        if(club.fair())free.append("fair,").append(club.tokens());
        else if(evening!=null) {
            free.append(evening.week);
            for(NovelClub.Person person:club.opponents(evening.week))
                free.append(',').append(person.id).append('/').append(club.name(person,evening.week)).append('/').append(club.rank(person));
            free.append(',').append(join(club.tally(null,true)));
        }
        List<String> season=new ArrayList<>();
        if(novel.seasonEnds()) {
            boolean stopped=false;
            for(int[] row:novel.season().values())stopped|=row[2]>0;
            for(Map.Entry<String,int[]> row:novel.season().entrySet())
                season.add(row.getKey()+","+row.getValue()[0]+","+row.getValue()[1]+(stopped?","+row.getValue()[2]:""));
            // The order of the rows in the reference comes from the keys of JavaScript.
            Collections.sort(season);
        }
        return String.join("\n",lines)+"\n"+free+"\n"+String.join(";",season);
    }

    private static NovelClub.Gift gift(NovelClub club,String id) {
        for(NovelClub.Gift gift:club.prizes)if(gift.id.equals(id))return gift;
        throw new AssertionError("no gift "+id);
    }
    private static NovelClub.Problem problem(NovelClub club,String id) {
        for(NovelClub.Problem problem:club.problems)if(problem.id.equals(id))return problem;
        throw new AssertionError("no problem "+id);
    }

    public static void main(String[] args) throws Exception {
        File assets=new File("android/assets/novel");
        String book=new String(Files.readAllBytes(new File(assets,"book.json").toPath()),"UTF-8");
        Novel novel=new Novel(book),second=new Novel(book);
        NovelClub club=novel.club;
        Map<Character,Integer> count=new TreeMap<>();
        int number=0;
        for(String line:Files.readAllLines(Paths.get("android/tests/novel-play.txt"))) {
            number++;
            String[] part=line.split(" ");
            String where="line "+number+": "+line+" at "+novel.here();
            count.merge(line.charAt(0),1,Integer::sum);
            switch(line.charAt(0)) {
                case 'S':novel.restart(Integer.parseInt(part[1]));break;
                case '=': {
                    check(novel.here().equals(part[1]),where);
                    String page=page(novel);
                    check(hash(page).equals(part[2]),where+"\n"+page);
                    check(novel.whole()||novel.canSkipFar()==part[3].equals("1"),"skip, "+where);
                    // A saved reading comes back the same.
                    if(number%10==0) {
                        second.old.clear();second.old.addAll(novel.old);
                        check(second.restore(novel.history,novel.seed,0),where);
                        second.club.decode(club.encode());
                        check(second.club.encode().equals(club.encode())&&(novel.whole()||page(second).equals(page)),"restored, "+where);
                    }
                    break;
                }
                case 'g': {
                    NovelClub.Person person=club.person(part[1]);
                    int week=Integer.parseInt(part[2]);
                    Novel.Game game=club.game(person,week);
                    check(game.size==(week==0||person.id.equals("saki")?9:19)&&Novel.rankStep(game.strength.get(game.rivals.get(0)))!=null,"board, "+where);
                    String before=club.before(person,week);
                    String[] after=club.finish(person,week,part[3]);
                    String shown=before+"|"+after[0]+"|"+after[1]+"|"+join(club.tally(person.id,week==13))+"|"+club.tokens();
                    check(hash(shown).equals(part[4]),where+"\n"+shown);
                    break;
                }
                case 't': {
                    NovelClub.Attempt attempt=club.attempt(problem(club,part[1]),Integer.parseInt(part[2]),Integer.parseInt(part[3]));
                    String shown=attempt==null?"||":attempt.note+"|"+attempt.words+"|"+
                        (attempt.board==null?"":new String(attempt.board).replace('X','B').replace('O','W'));
                    check(hash(shown).equals(part[4]),where+"\n"+shown);
                    break;
                }
                case 'p': {
                    String words=club.give(gift(club,part[1]));
                    check(hash(words+club.tokens()).equals(part[2]),where+"\n"+words);
                    break;
                }
                case 'f':check(novel.brief(),where);novel.showWhole();check(!novel.brief(),where);break;
                case 'k':{String titles=String.join(", ",novel.skip());check(hash(titles).equals(part[1]),where+"\n"+titles);break;}
                case 'b':novel.step=0;check(novel.back(),where);break;
                default:novel.go(part[1]);
            }
        }
        for(char kind:"S=>bgtkfp".toCharArray())check(count.getOrDefault(kind,0)>=10,"too few records of "+kind+": "+count);
        saves(novel);
        assets(novel,assets);
        System.out.println("NovelPlayTest: "+count+" passed");
    }

    private static void saves(Novel novel) {
        NovelClub club=novel.club;
        club.decode("g:rin:3:win+:1:2,g:nobody:3:win:0:1,g:ono:3:win+:0:1,g:rin:x:win:0:1,g:rin:3:talk:0:1,s:hook:4,s:none:4,p:fan:4,p:,,");
        check(club.encode().equals("g:rin:3:win+:1:2,s:hook:4,p:fan:4,"),"damaged records: "+club.encode());
        club.forgetAfter(3);
        check(club.encode().equals("g:rin:3:win+:1:2,"),"a step back takes later records away");
        club.clear();
        check(club.encode().isEmpty()&&club.tokens()==0,"a new story");
        NovelClub.Person rin=club.person("rin"),ono=club.person("ono");
        check(NovelClub.outcome(rin,Novel.Outcome.TIMEOUT).equals("resign")&&NovelClub.outcome(rin,Novel.Outcome.LOSS_BIG).equals("loss+")&&
            NovelClub.outcome(ono,Novel.Outcome.WIN_BIG).equals("win")&&NovelClub.outcome(ono,Novel.Outcome.RESIGN).equals("loss"),"outcomes");
        Novel.Game game=club.game(ono,5);
        check(game.shown.get(game.rivals.get(0)).isEmpty(),"the rank of a stranger is hidden");
        StoryGame match=new StoryGame(game,true);
        match.record=match.record.extend(60);
        check(StoryGame.decode(match.encode(),game).ply()==1&&StoryGame.decode(match.encode(),club.game(rin,5))==null,"an unfinished training game");
    }

    private static void assets(Novel novel,File assets) throws Exception {
        for(NovelClub.Gift gift:novel.club.prizes)check(new File(assets,"art/gift-"+gift.id+".webp").isFile(),"no picture of "+gift.id);
        RivalTalk.Script script=RivalTalk.Script.parse(new String(Files.readAllBytes(new File(assets,"rival-lines.txt").toPath()),"UTF-8"));
        for(List<String> lines:script.all())for(String line:lines)check(line.length()<=RivalTalk.LENGTH,"too long for the bubble: "+line);
        List<NovelClub.Person> people=new ArrayList<>(novel.club.opponents(13));
        people.addAll(novel.club.stalls());
        check(people.size()==20,"people: "+people.size());
        for(NovelClub.Person person:people)for(RivalTalk.Moment moment:Arrays.asList(RivalTalk.Moment.START,RivalTalk.Moment.WIN,RivalTalk.Moment.LOSE))
            check(!script.lines(novel.club.game(person,1).voice,moment).isEmpty(),"no "+moment+" of "+person.id);
        // The scroll shows one word more after every paragraph that tells about it.
        for(String[] scene:new String[][]{{"474","0","1","2","3","4","5","6","7"},{"475","7","8","9"}}) {
            check(novel.restore(Arrays.asList("001",scene[0]),1,0),"scene "+scene[0]);
            Set<String> seen=new LinkedHashSet<>();
            for(Novel.Step step:novel.steps())seen.addAll(step.props);
            Set<String> expected=new LinkedHashSet<>();
            for(int i=1;i<scene.length;i++)expected.add("scroll-"+scene[i]);
            check(seen.equals(expected),"the scroll of "+scene[0]+": "+seen);
        }
    }
}
