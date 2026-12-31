package org.gomasters.mobile;

import android.app.Activity;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** The board of a story game: one rival, or two rivals and a partner who take turns. It has an engine of its own. */
final class NovelMatch {
    interface Host {
        /** Called on a background thread. No other engine works at this time. */
        GoEngine engine(int size) throws IOException;
        Goban board(int size,IntConsumer action);
        boolean flat();
        void setFlat(boolean flat);
        /** Milliseconds added to every reply, or -1 when the pace follows the clock. */
        long delay();
        void save(StoryGame match);
        /** Called once, as soon as the result is known. A null result means that an optional game was stopped. */
        void finished(StoryGame match,String result);
        void archive(StoryGame match,String result);
        /** Back to the text. */
        void leave();
    }

    private final Activity activity;
    private final MobileScreens screens;
    private final Host host;
    private final StoryGame match;
    private final Novel novel;
    private final NovelArt art;
    private final ClubMember member;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Random random=new Random();
    /** The section of the remarks, null for a silent rival. */
    private final String voice;
    private final RivalTalk talk;
    private volatile GoEngine engine;
    private volatile boolean closed;
    private boolean ready,over,foreground=true,wide;
    private int pending=-1;
    private long releaseAt;
    private final Goban board;
    private final SeatView rival,own;
    private final TextView speech,status;
    private final LinearLayout buttons;
    private final FrameLayout root;
    private final Runnable hush;
    private final Runnable ticker=new Runnable() {
        @Override public void run() {
            tick();
            if(foreground&&!closed&&!over)ui.postDelayed(this,200);
        }
    };

    NovelMatch(Activity activity,MobileScreens screens,Host host,StoryGame match,Novel novel,NovelArt art,
               ClubMember member,RivalTalk.Script script) {
        this.activity=activity;this.screens=screens;this.host=host;this.match=match;
        this.novel=novel;this.art=art;this.member=member;
        voice=match.game.partner==null?match.game.voice:null;
        talk=new RivalTalk(random,script);
        board=host.board(match.game.size,this::human);
        board.setPlayer(match.black);
        rival=new SeatView(activity,screens);own=new SeatView(activity,screens);
        speech=screens.text("",13,0xff241a14,false);
        speech.setBackground(new SpeechBubble(screens.dp(2)));
        speech.setGravity(Gravity.CENTER_VERTICAL);
        speech.setPadding(screens.dp(11),screens.dp(4),screens.dp(7),screens.dp(4));
        speech.setMaxLines(6);speech.setIncludeFontPadding(false);speech.setMinHeight(screens.dp(36));
        speech.setVisibility(View.INVISIBLE);
        hush=()->speech.setVisibility(View.INVISIBLE);
        LinearLayout header=new LinearLayout(activity),footer=new LinearLayout(activity),controls=screens.column();
        header.addView(rival);header.addView(speech);
        status=screens.text("",15,MobileScreens.TEXT,false);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        footer.addView(own);footer.addView(status);
        buttons=new LinearLayout(activity);
        controls.setGravity(Gravity.BOTTOM);
        controls.addView(buttons);controls.addView(footer);
        BoardFrame frame=new BoardFrame(activity,header,board,BoardFrame.scrolling(controls)).slim();
        frame.onShape(side->{
            wide=side;
            int label=match.game.person!=null?120:voice!=null?86:190;
            rival.stack(side,label);own.stack(side,134);
            for(LinearLayout group:new LinearLayout[]{header,footer}) {
                group.setOrientation(side?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
                group.setGravity(Gravity.CENTER_VERTICAL);
            }
            buttons.setOrientation(side?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
            for(int i=0;i<buttons.getChildCount();i++)buttons.getChildAt(i).setLayoutParams(place());
            rival.setLayoutParams(new LinearLayout.LayoutParams(side?-1:-2,-2));
            own.setLayoutParams(new LinearLayout.LayoutParams(side?-1:-2,-2));
            LinearLayout.LayoutParams words=new LinearLayout.LayoutParams(side?-1:0,side?-2:screens.dp(54),side?0:1);
            words.setMargins(screens.dp(side?4:0),0,screens.dp(side?4:58),0);
            speech.setLayoutParams(words);
            // A longer line shrinks in the fixed place of an upright window.
            if(side) {
                speech.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
                speech.setTextSize(13);
            } else speech.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            status.setLayoutParams(new LinearLayout.LayoutParams(side?-1:0,-2,side?0:1));
            status.setPadding(screens.dp(4),0,screens.dp(4),side?screens.dp(6):0);
        });
        root=new FrameLayout(activity);
        root.setBackgroundColor(MobileScreens.BACKGROUND);
        root.addView(frame,new FrameLayout.LayoutParams(-1,-1));
        TextView more=screens.text("⋮",27,MobileScreens.TEXT,true);
        more.setGravity(Gravity.CENTER);
        more.setBackground(screens.surface(false));
        more.setContentDescription("Меню партии");
        more.setOnClickListener(v->menu());
        FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(screens.dp(48),screens.dp(48),Gravity.TOP|Gravity.END);
        corner.setMargins(0,screens.dp(3),screens.dp(6),0);
        root.addView(more,corner);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            android.view.DisplayCutout cutout=Build.VERSION.SDK_INT<28?null:insets.getDisplayCutout();
            view.setPadding(0,cutout==null?0:cutout.getSafeInsetTop(),cutout==null?0:cutout.getSafeInsetRight(),cutout==null?0:cutout.getSafeInsetBottom());
            return Build.VERSION.SDK_INT<28?insets:insets.consumeDisplayCutout();
        });
    }

    private LinearLayout.LayoutParams place() {
        LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(wide?-1:0,-2,wide?0:1);
        place.setMargins(screens.dp(5),screens.dp(4),screens.dp(5),screens.dp(4));
        return place;
    }

    private static long now() {return SystemClock.elapsedRealtime();}
    boolean over() {return over;}

    void open() {
        activity.setContentView(root);
        showPosition();
        if(match.ply()==0)say(RivalTalk.Moment.START);
        List<Integer> before=new ArrayList<>();
        for(int i=1;i<=match.ply();i++)before.add(match.record.last(i));
        boolean ended=match.ended();
        work(g->{
            g.initialize(match.game.strength.get(match.game.name(match.next(false))),StoryGame.RULES.komi,StoryGame.RULES);
            for(int i=0;i<before.size();i++)g.play(i,before.get(i));
            String score=ended?g.score(before,StoryGame.RULES.komi):null;
            post(()->{
                ready=true;
                if(score!=null)finish(score);
                else if(!over&&match.seat()!=0&&!match.ended())turn();
            });
        });
        if(ended)status.setText("Считаем очки…");else turn();
        ui.post(ticker);
    }

    private interface Task {void run(GoEngine engine) throws Exception;}

    /** Work for the engine is done in order, the first task loads it. */
    private void work(Task task) {
        if(closed)return;
        worker.execute(()->{
            if(closed)return;
            try {
                if(engine==null) {
                    GoEngine loaded=host.engine(match.game.size);
                    engine=loaded;
                    if(closed) {loaded.close();return;}
                }
                task.run(engine);
            } catch(Exception ex) {
                if(closed)return;
                android.util.Log.w("GoMasters","Story game interrupted",ex);
                post(()->fail(ex));
            }
        });
    }

    private void post(Runnable action) {ui.post(()->{if(!closed)action.run();});}

    /** The game is saved: it goes on from the same move after coming back to the board. */
    private void fail(Exception ex) {
        if(over)return;
        match.clock.stop(now());
        board.active=false;pending=-1;
        close();
        status.setText("Ошибка движка: "+ex.getMessage());
        button("К тексту",true,host::leave);
    }

    private void button(String label,boolean primary,Runnable action) {buttons.addView(screens.button(label,primary,action),place());}

    private void showPosition() {
        int ply=match.ply();
        board.stones=match.record.position(ply);
        board.moveCount=ply;board.last=match.record.last(ply);
        board.describe();board.invalidate();
        seats();
    }

    private void seats() {
        int other=match.next(false),mine=match.next(true);
        String name=match.game.name(other);
        String rank=match.game.shown.get(name);
        rival.show(face(other),rank.isEmpty()?name:name+" · "+rank);
        own.show(face(mine),mine==0?novel.called(Novel.ME).equals(Novel.ME)?"Вы":novel.called(Novel.ME):
            match.game.name(mine)+" · "+match.game.shown.get(match.game.name(mine)));
        clocks();
    }

    private View face(int seat) {
        String name=match.game.name(seat);
        if(seat==0)return screens.avatar(member.avatar(),member.name());
        String slug=novel.face(match.game.person==null?match.game.scene:novel.here(),name,name);
        return slug==null?screens.initial(member.avatar()+1,name):art.view(slug);
    }

    private void clocks() {
        int side=match.black?0:1,running=match.clock.side();
        rival.time(match.clock.text(1-side,now()),side==1,running==1-side);
        own.time(match.clock.text(side,now()),side==0,running==side);
    }

    private void say(RivalTalk.Moment moment) {
        String words=voice==null?null:talk.say(voice,moment,match.ply());
        if(words==null)return;
        ui.removeCallbacks(hush);
        speech.setText(words);speech.setVisibility(View.VISIBLE);
        if(!over)ui.postDelayed(hush,9000);
    }

    private void turn() {
        int ply=match.ply(),seat=match.seat();
        String name=match.game.name(seat);
        seats();
        if(seat!=0&&!ready) {
            // The clock of the others starts only when the engine can think.
            match.clock.stop(now());clocks();
            status.setText(name+" готовится…");
            return;
        }
        match.clock.start(ply,now());
        if(!foreground)match.clock.stop(now());
        clocks();
        if(seat==0) {
            board.active=true;
            status.setText(match.pass(1)?match.game.name(match.game.seat(ply-1,match.black))+": пас. Ваш ход":"Ваш ход");
            if(match.clock.main>0&&match.clock.available(now())<60_000)say(RivalTalk.Moment.HURRY);
            return;
        }
        status.setText("Ходит "+name);
        char[] position=board.stones.clone();
        String strength=match.game.strength.get(name);
        long base=match.clock.base(),available=match.clock.available(now()),delay=host.delay();
        work(g->{
            g.strength(strength);
            int move=g.choose(ply);
            boolean difficult=g.difficultPosition(ply,position);
            post(()->{
                if(over||match.ply()!=ply)return;
                releaseAt=GameTiming.response(random,difficult,ply,match.clock.main,base,available,delay<0,Math.max(0,delay));
                pending=move;
                tick();
            });
        });
    }

    private void tick() {
        clocks();
        if(over||closed||match.clock.side()<0)return;
        long now=now();
        if(match.clock.available(now)==0) {
            int side=match.clock.side();
            finish(StoryGame.lost(side,'T'));
        } else if(pending>=0&&match.clock.turn(now)>=releaseAt) {
            int move=pending;
            pending=-1;
            play(move);
        }
    }

    private void human(int point) {if(board.active&&!over&&match.seat()==0)play(point);}

    private void play(int point) {
        boolean human=match.seat()==0;
        int ply=match.ply();
        GameRecord next;
        try {next=match.record.extend(point);}
        catch(IllegalArgumentException ex) {
            if(!human) {fail(ex);return;}
            board.selected=-1;board.describe();board.invalidate();
            status.setText("Недопустимый ход");
            return;
        }
        if(match.clock.available(now())==0) {tick();return;}
        board.active=false;
        int taken=RivalTalk.captured(board.stones,next.position(ply+1),(ply&1)==0?'X':'O');
        match.clock.press(now());
        match.record=next;
        boolean ends=match.ended();
        if(human&&point==next.pass&&!ends)say(RivalTalk.Moment.PASS);
        else if(taken>=RivalTalk.GROUP)say(human?RivalTalk.Moment.LOST:RivalTalk.Moment.CAPTURE);
        showPosition();
        if(human)board.committed();
        board.drop(point);
        List<Integer> moves=new ArrayList<>();
        for(int i=1;i<=next.size();i++)moves.add(next.last(i));
        work(g->{
            g.play(ply,point);
            if(!ends)return;
            String score=g.score(moves,StoryGame.RULES.komi);
            post(()->finish(score));
        });
        host.save(match);
        if(ends) {status.setText("Считаем очки…");return;}
        turn();
        if(!human&&point==next.pass&&match.seat()==0&&!(match.pass(2)))
            screens.dialog(match.game.name(match.game.seat(ply,match.black))+" пасует")
                .message("Спорных мест не осталось. Если вы согласны, спасуйте тоже, и мы посчитаем очки.")
                .button("Играть дальше",false,null).button("Пас и подсчёт",true,()->{
                    if(!closed&&match.ply()==ply+1)human(match.record.pass);
                }).show();
    }

    private void finish(String result) {
        if(over)return;
        over=true;pending=-1;
        match.clock.stop(now());
        board.active=false;board.resetCamera();
        boolean won=Novel.outcome(result,match.black).won();
        seats();
        say(won?RivalTalk.Moment.LOSE:RivalTalk.Moment.WIN);
        status.setText((won?"Победа":"Поражение")+"\n"+describe(result,won));
        host.finished(match,result);
        close();
        if(match.game.size==GameRecord.SIZE) {
            Button[] keep=new Button[1];
            keep[0]=screens.button("В архив",false,()->{
                host.archive(match,result);
                keep[0].setEnabled(false);keep[0].setText("В архиве");keep[0].setAlpha(.6f);
            });
            buttons.addView(keep[0],place());
        }
        button("Дальше",true,host::leave);
    }

    /** Nobody wins. Only the games outside the story may end like this. */
    private void stop() {
        over=true;pending=-1;
        match.clock.stop(now());
        board.active=false;
        host.finished(match,null);
        close();
        host.leave();
    }

    static String describe(String result,boolean won) {
        String lead=result.substring(2);
        if(lead.equals("R"))return won?"Соперник сдался":"Вы сдались";
        if(lead.equals("T"))return "Время истекло";
        return (result.charAt(0)=='B'?"Чёрные":"Белые")+" +"+lead.replace('.',',');
    }

    private void menu() {
        List<GameDialog.Item> items=new ArrayList<>();
        items.add(new GameDialog.Item("Пас",()->!over&&board.active,()->human(match.record.pass)));
        items.add(new GameDialog.Item("Сдаться",()->!over&&!closed,()->screens.dialog("Сдаться?")
            .message(match.game.person!=null?"Партия закончится поражением.":"История пойдёт дальше с этим результатом.").button("Отмена",false,null)
            .button("Сдаться",true,()->{if(!over&&!closed)finish(StoryGame.lost(match.black?0:1,'R'));}).show()));
        if(match.game.person!=null)items.add(new GameDialog.Item("Прервать партию",()->!over&&!closed,()->screens.dialog("Прервать партию?")
            .message("Победителя не будет.").button("Отмена",false,null)
            .button("Прервать",true,()->{if(!over&&!closed)stop();}).show()));
        items.add(new GameDialog.Item(host.flat()?"Перейти в 3D":"Перейти в 2D",()->{
            host.setFlat(!host.flat());
            board.setPerspective(!host.flat());
        }));
        items.add(new GameDialog.Item("Показать всю доску",board::closeUp,board::cancelSelection));
        items.add(new GameDialog.Item(over?"Дальше":match.game.person!=null?"Отложить партию":"К тексту новеллы",host::leave));
        screens.dialog(null).items(wide,items.toArray(new GameDialog.Item[0])).corner().show();
    }

    /** The first press of the phone's button only takes back the chosen point. */
    boolean cancelSelection() {return board.cancelSelection();}

    void pause() {
        if(!foreground)return;
        foreground=false;
        ui.removeCallbacks(ticker);
        match.clock.stop(now());
        if(!over)host.save(match);
    }

    void resume() {
        if(foreground)return;
        foreground=true;
        if(over||closed)return;
        if(!match.ended()&&(match.seat()==0||ready))match.clock.start(match.ply(),now());
        ui.post(ticker);
    }

    void close() {
        closed=true;
        ui.removeCallbacks(ticker);
        GoEngine running=engine;
        if(running!=null)running.close();
        worker.shutdown();
    }
}
