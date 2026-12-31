package org.gomasters.mobile;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Free evenings of the novel: training games, the fair with its prizes, small problems and free play after the end. */
final class NovelClubScreen {
    interface Host {
        Goban board(int size,IntConsumer action);
        void play(StoryGame game);
        /** Writes the optional games, solved problems and presents. */
        SharedPreferences.Editor saved();
        /** Back to the text. */
        void story();
    }

    /** Separates the parts of a saved page. The book has no such sign. */
    private static final String PART="¦";

    private final Activity activity;
    private final MobileScreens screens;
    private final SharedPreferences prefs;
    private final Novel novel;
    private final NovelClub club;
    private final NovelArt art;
    private final Host host;
    /** The board was opened from here, so the way back leads here too. */
    private boolean playing;

    NovelClubScreen(Activity activity,MobileScreens screens,SharedPreferences prefs,Novel novel,NovelArt art,Host host) {
        this.activity=activity;this.screens=screens;this.prefs=prefs;this.novel=novel;this.art=art;this.host=host;
        club=novel.club;
    }

    /** Goes on after the board: to the talk after a finished game or to the people. False when the text is next. */
    boolean resume() {
        String[] after=prefs.getString("after","").split(PART,-1);
        boolean back=playing;
        playing=false;
        if(!club.fair()&&club.evening()==null)return false;
        if(after.length==4)try {
            after(club.person(after[0]),Integer.parseInt(after[1]),after[2],after[3]);
            return true;
        } catch(IllegalArgumentException damaged) {prefs.edit().remove("after").apply();}
        if(back)open();
        return back;
    }

    /** A null result means that the game was stopped. */
    void finished(StoryGame match,String result) {
        NovelClub.Person person=match.game.person;
        String out=result==null?NovelClub.STOP:NovelClub.outcome(person,Novel.outcome(result,match.black));
        String[] words=club.finish(person,match.game.week,out);
        host.saved().remove("match").putString("after",String.join(PART,person.id,String.valueOf(match.game.week),words[0],words[1])).commit();
    }

    private int week() {return club.fair()?0:club.evening().week;}
    private boolean free() {return !club.fair()&&club.evening().free;}

    /** A game that was put away on this evening, or null. */
    private StoryGame unfinished() {
        String saved=prefs.getString("match","");
        int at=saved.indexOf('@');
        if(at<0)return null;
        try {
            StoryGame match=StoryGame.decode(saved,club.game(club.person(saved.substring(0,at)),week()));
            return match==null||match.ply()==0?null:match;
        } catch(IllegalArgumentException unknown) {return null;}
    }

    private void home() {
        prefs.edit().remove("after").apply();
        host.story();
    }

    void open() {if(club.fair())fair();else evening();}

    // ---- Parts of a page ----

    private void prose(LinearLayout page,String text) {
        for(String part:text.split("\n\\s*\n"))if(!part.trim().isEmpty()) {
            TextView line=screens.text(part.trim(),18,MobileScreens.TEXT,false);
            line.setLineSpacing(0,1.12f);
            screens.add(page,line,-2,8);
        }
    }

    /** The one who is talked to, in front of the place where the evening goes on. */
    private void stage(LinearLayout page,NovelClub.Person person) {
        Novel.Step meeting=novel.meeting(person.labels.get(0));
        if(meeting==null)return;
        // On a small screen the button to the board stays in sight.
        int height=screens.wide()?150:Math.min(230,activity.getResources().getConfiguration().screenHeightDp/4);
        NovelScreen.Stage stage=new NovelScreen.Stage(activity);
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        stage.addOnLayoutChangeListener((v,l,t,r,b,a,c,d,e)->stage.free(0,0,r-l,b-t));
        art.load(NovelScreen.pictures(meeting),images->stage.show(meeting,images));
        screens.add(page,stage,height,6);
    }

    /** Words of a talk are written letter by letter, a tap on them shows the rest. */
    private void talk(LinearLayout page,String text) {
        String words=text.trim().replaceAll("\n\\s*\n","\n\n");
        if(words.isEmpty())return;
        TextView line=screens.text("",18,MobileScreens.TEXT,false);
        line.setLineSpacing(0,1.12f);
        screens.add(page,line,-2,8);
        MobileScreens.Typing typing=screens.type(line,words,0,null,()->{});
        line.setOnClickListener(v->{if(!typing.done())typing.finish();});
    }

    private void person(LinearLayout page,NovelClub.Person person,int week) {
        screens.action(page,club.name(person,week)+" · "+club.rank(person),false,()->before(person,week));
    }

    /** An open game is finished or stopped before the next one. */
    private boolean unfinished(LinearLayout page) {
        StoryGame match=unfinished();
        if(match==null)return false;
        screens.section(page,"Незаконченная партия");
        screens.detail(page,match.game.rivals.get(0)+". Ходов: "+match.ply()+".");
        screens.action(page,"Продолжить партию",true,()->play(match));
        screens.action(page,"Прервать её",false,()->{finished(match,null);resume();});
        return true;
    }

    private void tasks(LinearLayout page,boolean fair) {
        NovelClub.Problem next=club.next(fair);
        List<NovelClub.Problem> all=club.problems(fair);
        screens.action(page,(next==null?"Решить заново":"Решить задачу")+" · "+club.solved(fair)+" из "+all.size(),false,
            ()->problem(next==null?all.get(0):next));
    }

    private void play(StoryGame match) {
        playing=true;
        host.play(match);
    }

    // ---- The club ----

    private void evening() {
        NovelClub.Evening evening=club.evening();
        LinearLayout page=screens.page(evening.free?"Свободная игра":"Свободная доска",this::home);
        prose(page,evening.text);
        int[] score=club.tally(null,true);
        if(evening.free&&score[0]+score[1]+score[2]>0)
            screens.detail(page,"Побед: "+score[0]+", поражений: "+score[1]+(score[2]>0?", прервано: "+score[2]:"")+".");
        if(!unfinished(page)) {
            Boolean member=null;
            for(NovelClub.Person person:club.opponents(evening.week)) {
                if(member==null||member!=person.member())
                    screens.section(page,person.member()?"Свои":evening.free?"Гости кафе":"Незнакомцы в кафе");
                member=person.member();
                person(page,person,evening.week);
            }
        }
        screens.section(page,"Одному");
        tasks(page,false);
        screens.action(page,"Вернуться к истории",true,this::home);
    }

    private void before(NovelClub.Person person,int week) {
        Novel.Game game=club.game(person,week);
        LinearLayout page=screens.page(club.name(person,week),this::open);
        stage(page,person);
        talk(page,club.before(person,week));
        screens.detail(page,(club.known(person)?"Сила: "+person.rank:"Силу незнакомца узнаете после партии")+". Доска "+game.size+"×"+game.size+
            (novel.card.rank.isEmpty()?".":". Сила соперника подстроена под ваш ранг."));
        int[] time=NovelScreen.time(prefs,game);
        screens.clockChoice(page,time,()->NovelScreen.agree(prefs,game,time));
        screens.action(page,"Сесть за доску",true,()->play(new StoryGame(game,new Random().nextBoolean(),time)));
    }

    private void after(NovelClub.Person person,int week,String text,String talk) {
        Runnable people=()->{prefs.edit().remove("after").apply();open();};
        LinearLayout page=screens.page("После партии",people);
        stage(page,person);
        talk(page,talk==null?text:text+"\n\n"+talk);
        int[] score=club.tally(person.id,free());
        screens.detail(page,club.name(person,week)+(person.guest()?" · "+person.rank:"")+". Ваш счёт: "+score[0]+":"+score[1]+
            (score[2]>0?", прервано: "+score[2]:"")+"."+(week==0?" Жетонов: "+club.tokens()+".":""));
        screens.action(page,"Сыграть ещё раз",false,()->{prefs.edit().remove("after").apply();before(person,week);});
        screens.action(page,week==0?"К прилавкам":"Другой соперник",false,people);
        screens.action(page,"Вернуться к истории",true,this::home);
    }

    // ---- The fair ----

    private void fair() {
        int tokens=club.tokens();
        LinearLayout page=screens.page("Ярмарка го",this::home);
        screens.add(page,screens.text("Жетонов: "+tokens,21,MobileScreens.GOLD,true),-2,4);
        prose(page,club.intro());
        boolean open=unfinished(page);
        screens.section(page,"Стенд с задачами");
        tasks(page,true);
        if(!open) {
            screens.section(page,"Партии на доске 9×9");
            for(NovelClub.Person person:club.stalls())person(page,person,0);
        }
        screens.section(page,"Призы");
        for(NovelClub.Gift gift:club.prizes) {
            boolean given=club.given(gift),can=!given&&tokens>=gift.cost;
            LinearLayout row=new LinearLayout(activity),words=screens.column();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(screens.surface(false));
            int edge=screens.dp(9);
            row.setPadding(edge,edge,edge,edge);
            row.addView(art.view("gift-"+gift.id),new LinearLayout.LayoutParams(screens.dp(68),screens.dp(68)));
            screens.add(words,screens.text(gift.name,18,MobileScreens.TEXT,true),-2,0);
            String price="Жетонов: "+gift.cost,note=given?"Уже подарено":can?price+" · подарить "+club.companionTo():price;
            screens.add(words,screens.text(note,15,can?MobileScreens.GOLD:MobileScreens.MUTED,false),-2,3);
            LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(0,-2,1);
            place.leftMargin=screens.dp(12);
            row.addView(words,place);
            row.setContentDescription(gift.name+". "+note);
            row.setEnabled(can);
            row.setAlpha(can||given?1:.6f);
            if(can)row.setOnClickListener(v->gift(gift));
            screens.add(page,row,-2,8);
        }
        screens.action(page,"Уйти с ярмарки",true,this::home);
    }

    private void gift(NovelClub.Gift gift) {
        String words=club.give(gift);
        host.saved().apply();
        LinearLayout page=screens.page(gift.name,this::fair);
        LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(screens.dp(190),screens.dp(190));
        place.gravity=Gravity.CENTER_HORIZONTAL;
        place.topMargin=screens.dp(8);
        page.addView(art.view("gift-"+gift.id),place);
        prose(page,words);
        screens.action(page,"К прилавкам",false,this::fair);
        screens.action(page,"Уйти с ярмарки",true,this::home);
    }

    // ---- Problems ----

    private void problem(NovelClub.Problem problem) {new Exercise(problem);}

    /** One problem on the board. The buttons keep their places, so the board does not change its size. */
    private final class Exercise {
        private final NovelClub.Problem problem;
        private final Goban board;
        private final TextView message;
        private final Button action;
        private int tries;
        private boolean solved;

        Exercise(NovelClub.Problem problem) {
            this.problem=problem;
            List<NovelClub.Problem> pool=club.problems(problem.fair);
            int index=pool.indexOf(problem);
            LinearLayout header=screens.column(),controls=screens.column(),row=new LinearLayout(activity);
            header.setPadding(screens.dp(12),screens.dp(8),screens.dp(12),screens.dp(6));
            controls.setPadding(screens.dp(12),0,screens.dp(12),screens.dp(10));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(screens.button("‹  Назад",false,NovelClubScreen.this::open));
            TextView title=screens.text("Задача "+(index+1)+" из "+pool.size(),21,MobileScreens.TEXT,true);
            title.setGravity(Gravity.END);
            row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            screens.add(header,row,-2,0);
            screens.add(header,screens.text("Ход чёрных. "+problem.task,17,MobileScreens.GOLD,false),-2,6);
            message=screens.text("",16,MobileScreens.TEXT,false);
            message.setMinLines(4);
            message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            screens.add(controls,message,-2,6);
            action=screens.button("",true,()->{
                if(!solved) {reset();return;}
                NovelClub.Problem next=club.next(problem.fair);
                problem(next!=null?next:pool.get((index+1)%pool.size()));
            });
            screens.add(controls,action,-2,6);
            board=host.board(9,this::move);
            board.setPlayer(true);
            board.precision=false;board.autoZoom=false;
            BoardFrame frame=new BoardFrame(activity,header,board,BoardFrame.scrolling(controls));
            activity.setContentView(frame);
            screens.backTo(NovelClubScreen.this::open);
            reset();
        }

        private void show(char[] stones,int last,boolean active) {
            board.stones=stones;board.last=last;board.active=active;
            board.marks=new int[problem.marks.size()];
            for(int i=0;i<board.marks.length;i++)board.marks[i]=problem.marks.get(i);
            board.describe();board.invalidate();
            action.setVisibility(active?View.INVISIBLE:View.VISIBLE);
        }

        private void reset() {
            message.setText("");
            show(problem.board(),-1,true);
        }

        private void move(int point) {
            NovelClub.Attempt attempt=club.attempt(problem,point,tries);
            board.selected=-1;
            if(attempt==null) {board.describe();board.invalidate();return;}
            if(attempt.board==null) {
                message.setText(attempt.note);
                board.describe();board.invalidate();
                return;
            }
            solved=attempt.solved;
            if(solved)host.saved().apply();else tries++;
            message.setText((attempt.note+"\n"+attempt.words.replaceAll("\n\\s*\n","\n")).trim());
            action.setText(solved?"Следующая задача":"Попробовать ещё раз");
            show(attempt.board,attempt.last,false);
            board.drop(attempt.last);
        }
    }
}
