package org.gomasters.mobile;

import android.app.*;
import android.content.*;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private static final String MAIN = "kata1-b10c128-s1141046784-d204142634.txt.gz";
    private static final String HUMAN = "b18c384nbt-humanv0.bin.gz";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService analysisWorker = Executors.newSingleThreadExecutor();
    private final ExecutorService timelineWorker = Executors.newSingleThreadExecutor();
    private final ExecutorService documentWorker = Executors.newSingleThreadExecutor();
    private final ArrayList<Integer> moves = new ArrayList<>();
    private final long[] elapsed = new long[2];
    private final int[] periods = {GameTiming.PERIODS, GameTiming.PERIODS};
    private final Random pace = new Random();
    /** Thinking time before the first story of the opponent, and the pause before the next one. */
    private static final long CHAT_MS=45_000,CHAT_PAUSE_MS=90_000;
    private int bored=-1;
    private long chatAt=CHAT_MS;
    private volatile int epoch;
    // Written by the worker and the UI, read by queued worker tasks.
    private volatile GoEngine engine;
    private GoEngine warmedEngine;
    private int warmGeneration;
    private boolean warmPending;
    private Goban board;
    private SeatView rivalSeat,ownSeat;
    private TextView speech;
    private LinearLayout header,footer,controls;
    private ClubMember member;
    private RivalTalk.Script script;
    private RivalTalk talk;
    /** Remarks of the people of the novel. */
    private RivalTalk.Script storyScript;
    private final Runnable hush=()->speech.setVisibility(View.INVISIBLE);
    private TextView status;
    private FrameLayout gameView;
    private View gameMenu;
    private GameDialog openMenu;
    private MobileScreens screens;
    private HomeDashboard dashboard;
    private GameArchive archive;
    private SharedPreferences prefs;
    private SharedPreferences gamePrefs;
    private LocalProfiles profiles;
    private PlayerStats playerStats;
    private boolean focus, foreground, botWhite, inGame, started, sessionStarted, engineReady, homeShown;
    private boolean widePanel;
    /** Side of the player in the game that is played or reviewed. */
    private boolean playerBlack=true;
    private char[] previousPosition;
    private int ticking = -1;
    private long since;
    private long mainTime, turnBase, releaseAt;
    private int periodSeconds;
    private long gameStartedAt, gameEndedAt;
    private int clockPly = -1, pendingMove = -1, timedOut = -1;
    private double komi;
    private GameRules rules=GameRules.CHINESE;
    private String gameId,scoreText;
    private String rank;
    private SchoolClub club;
    private SchoolStory.Person rival;
    private SchoolStory.Person opponent(){return rival==null?SchoolStory.Person.YUKI:rival;}
    private static final int EXPORT_SGF = 41;
    private static final int IMPORT_PUZZLES = 42;
    private String pendingSgf;
    private boolean gameOver, resigned;
    private boolean archivePending;
    private boolean reopenProfile;
    private GameDialog archivePrompt;
    private PositionAnalysis analysis;
    private final LinkedHashMap<String,Timeline> timelines=new LinkedHashMap<>(8,.75f,true);
    private LinearLayout balanceBox;
    private TextView balanceLabel;
    private BalanceBar balanceBar;
    private int balanceVersion;
    private final Map<String,List<ReviewBranch>> reviewBranches=new HashMap<>();
    private PuzzleScreen puzzles;
    private NovelScreen novel;
    private NovelMatch storyGame;
    private final Runnable ticker = new Runnable() {
        public void run() {
            updateClock();
            if(openMenu!=null&&openMenu.isShowing())openMenu.refresh();
            ui.postDelayed(this, 200);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        // The AVD GLES bridge can stall in glCreateProgram before the first focus event.
        // Use Canvas software rasterization there. Keep acceleration on physical devices.
        if(!Build.HARDWARE.equals("ranchu")&&!Build.HARDWARE.equals("goldfish"))
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        prefs=getSharedPreferences("game",MODE_PRIVATE);
        profiles=new LocalProfiles(this);
        gamePrefs=profiles.data("game");
        pendingSgf=state==null?null:state.getString("pendingSgf");
        gameView=new FrameLayout(this);
        gameView.setBackgroundColor(MobileScreens.BACKGROUND);
        // Controls keep clear of the camera. In a wide window the floor continues below it on the left.
        if(Build.VERSION.SDK_INT>=28)gameView.setOnApplyWindowInsetsListener((view,insets)->{
            android.view.DisplayCutout cutout=insets.getDisplayCutout();
            view.setPadding(0,cutout==null?0:cutout.getSafeInsetTop(),cutout==null?0:cutout.getSafeInsetRight(),cutout==null?0:cutout.getSafeInsetBottom());
            return insets.consumeDisplayCutout();
        });
        screens=new MobileScreens(this);
        dashboard=new HomeDashboard(this,screens,readLines("yuki-lines.txt"));
        script=RivalTalk.Script.parse(readLines("rival-lines.txt"));
        for(String problem:script.problems)android.util.Log.w("GoMasters","rival-lines.txt: "+problem);
        talk=new RivalTalk(pace,script);
        member=new ClubMember(profiles.data("club-member"),profiles.login());
        club=new SchoolClub(this,screens,profiles.data("school-club"),this::schoolMatch,member,this::showApplication,this::readLines);
        rival=SchoolStory.Person.find(gamePrefs.getString("rival",""));
        archive=new GameArchive(profiles.data("game-archive"));
        playerStats=new PlayerStats(profiles.data("player-stats"));
        playerStats.adoptArchive(archive);
        puzzles=new PuzzleScreen(this,screens,this::showHome,this::pickPuzzleArchive,
            ()->dashboard.bottom(HomeDashboard.Page.PUZZLES,this::openPage),this::applyAppearance,
            profiles.data("puzzle-progress"),profiles.data("puzzle-attempts"));
        novel=new NovelScreen(this,screens,profiles.data("novel"),()->readLines("novel/book.json"),member,new NovelScreen.Host() {
            @Override public void play(StoryGame game,Novel book,NovelArt art) {playStory(game,book,art);}
            @Override public Goban board(int size,java.util.function.IntConsumer action) {return storyBoard(size,action);}
            @Override public void home() {showHome();}
        });
        getWindow().setStatusBarColor(MobileScreens.BACKGROUND);
        getWindow().setNavigationBarColor(MobileScreens.BACKGROUND);
        board=newBoard(this::human);
        rivalSeat=new SeatView(this,screens);ownSeat=new SeatView(this,screens);
        // The opponent's words have a fixed place, so that the board never moves when they speak.
        speech=screens.text("",13,0xff241a14,false);
        speech.setBackground(new SpeechBubble(dp(2)));
        speech.setGravity(Gravity.CENTER_VERTICAL);
        speech.setPadding(dp(11),dp(4),dp(7),dp(4));
        speech.setIncludeFontPadding(false);
        speech.setMaxLines(6);speech.setMinHeight(dp(36));
        speech.setVisibility(View.INVISIBLE);
        speech.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        header=new LinearLayout(this);
        header.addView(rivalSeat);header.addView(speech);
        controls=screens.column();
        controls.setGravity(Gravity.BOTTOM);
        balanceBox=screens.column();
        balanceBox.setPadding(dp(16),0,dp(16),dp(7));
        balanceBox.setBackground(screens.surface(false));
        LinearLayout details=new LinearLayout(this);
        details.setGravity(Gravity.CENTER_VERTICAL);
        balanceLabel=screens.text("",14,MobileScreens.TEXT,false);
        details.addView(balanceLabel,new LinearLayout.LayoutParams(0,-2,1));
        Button hide=screens.button("Закрыть",false,this::hideBalance);
        hide.setTextSize(13);hide.setMinWidth(0);hide.setMinimumWidth(0);
        details.addView(hide);
        balanceBox.addView(details);
        balanceBar=new BalanceBar(this);
        screens.add(balanceBox,balanceBar,14,2);
        controls.addView(balanceBox);
        balanceBox.setVisibility(View.GONE);
        status=new TextView(this);status.setTextColor(MobileScreens.TEXT); status.setTextSize(16); status.setGravity(Gravity.CENTER);
        screens.pixelFont(status);
        footer=new LinearLayout(this);
        footer.addView(ownSeat);footer.addView(status);
        controls.addView(footer);
        BoardFrame frame=new BoardFrame(this,header,board,BoardFrame.scrolling(controls)).slim();
        frame.onShape(wide->{
            widePanel=wide;
            // The lines of an open menu are laid out for the other shape.
            if(openMenu!=null)ui.post(()->openMenu.dismiss());
            rivalSeat.stack(wide,86);ownSeat.stack(wide,134);
            for(LinearLayout group:new LinearLayout[]{header,footer}) {
                group.setOrientation(wide?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
                group.setGravity(Gravity.CENTER_VERTICAL);
            }
            rivalSeat.setLayoutParams(new LinearLayout.LayoutParams(wide?-1:-2,-2));
            ownSeat.setLayoutParams(new LinearLayout.LayoutParams(wide?-1:-2,-2));
            LinearLayout.LayoutParams words=new LinearLayout.LayoutParams(wide?-1:0,wide?-2:dp(54),wide?0:1);
            // The menu button stands to the right of the bubble in an upright window.
            words.setMargins(dp(wide?4:0),0,dp(wide?4:58),0);
            speech.setLayoutParams(words);
            // Longer lines shrink a little in the fixed place of an upright window.
            if(wide) {
                speech.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
                speech.setTextSize(13);
            } else speech.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            status.setLayoutParams(new LinearLayout.LayoutParams(wide?-1:0,-2,wide?0:1));
            status.setPadding(dp(4),0,dp(4),wide?dp(6):0);
            // The strip beside the board has no room for the text and the button in one row.
            details.setOrientation(wide?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
            balanceLabel.setLayoutParams(new LinearLayout.LayoutParams(wide?-1:0,-2,wide?0:1));
            hide.setLayoutParams(new LinearLayout.LayoutParams(wide?-1:-2,-2));
            int side=dp(wide?8:16);
            balanceBox.setPadding(side,wide?dp(8):0,side,dp(7));
            status.setTextSize(wide?14:16);
            updatePanel();
        });
        gameView.addView(frame,new FrameLayout.LayoutParams(-1,-1));
        TextView more=screens.text("⋮",27,MobileScreens.TEXT,true);
        more.setGravity(Gravity.CENTER);
        more.setBackground(screens.surface(false));
        more.setContentDescription("Меню партии");
        more.setOnClickListener(v->menu());
        FrameLayout.LayoutParams menuPosition=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END);
        menuPosition.setMargins(0,dp(3),dp(6),0);
        gameView.addView(more,menuPosition);
        gameMenu=more;
        board.precision=prefs.getBoolean("precision",true);
        board.autoZoom=prefs.getBoolean("autoZoom",board.precision);
        board.autoOut=prefs.getBoolean("autoOut",true);
        focus=prefs.getBoolean("focus",false);
        setFocus();
        rank=gamePrefs.getString("rank","5k"); botWhite=gamePrefs.getBoolean("botWhite",true);
        elapsed[0]=gamePrefs.getLong("blackMs",0); elapsed[1]=gamePrefs.getLong("whiteMs",0);
        periods[0]=gamePrefs.getInt("blackPeriods",GameTiming.PERIODS);
        periods[1]=gamePrefs.getInt("whitePeriods",GameTiming.PERIODS);
        mainTime=gamePrefs.getLong("mainTime",0);
        periodSeconds=Math.max(1,gamePrefs.getInt("periodSeconds",GameTiming.PERIOD_SECONDS));
        turnBase=gamePrefs.getLong("turnBase",0);
        clockPly=gamePrefs.getInt("clockPly",-1);
        timedOut=gamePrefs.getInt("timedOut",-1);
        komi=gamePrefs.getFloat("komi",7.5f);
        rules=GameRules.find(gamePrefs.getString("rules",null));
        gameId=gamePrefs.getString("gameId",UUID.randomUUID().toString());
        gameStartedAt=gamePrefs.getLong("gameStartedAt",0);
        gameEndedAt=gamePrefs.getLong("gameEndedAt",0);
        scoreText=gamePrefs.getString("scoreText",null);
        archivePending=gamePrefs.getBoolean("archivePending",false);
        resigned=gamePrefs.getBoolean("resigned",false);
        String history=gamePrefs.getString("history","");
        if(!history.isEmpty()) for(String p:history.split(",")) moves.add(Integer.parseInt(p));
        started=gamePrefs.getBoolean("started",!moves.isEmpty()||resigned);
        gameOver=resigned||timedOut>=0||twoPasses();
        if(started&&gameOver)recordOutcome();
        ui.postDelayed(()->{if(!isDestroyed()&&homeShown)puzzles.preload();},2200);
        if(state!=null&&state.getBoolean("openLocalProfile"))showProfile();
        else if(state!=null&&state.getBoolean("gameScreen")&&started) openGame();
        else if(!member.asked())showApplication();
        else showHome();
    }

    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private boolean humanTurn() { return ((moves.size()&1)==0)==botWhite; }
    private boolean twoPasses() {
        int n=moves.size();
        return n>=2 && moves.get(n-1)==GameRecord.PASS && moves.get(n-2)==GameRecord.PASS;
    }
    private void message(String text) {
        // The digits of the pixel font are hard to tell from letters.
        if(text.matches(".*[0-9].*"))status.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        else screens.pixelFont(status);
        status.setText(text);
    }

    private void leaveGame() {
        if(inGame) turnClock(ticking);
        hideBalance();
        inGame=false;
        setFocus();
        save();
    }

    private void showHome() {
        cancelWarmup();
        leaveGame();
        puzzles.hide();novel.hide();
        homeShown=true;
        List<GameArchive.Entry> history=archive.entries();
        GameArchive.Entry last=started?new GameArchive.Entry(gameId,rank,gameResult(),
            gameOver?outcomeLabel():humanTurn()?"Ваш ход":"Ход · "+opponent().name,gameEndedAt,komi,moves,opponent().name,rules):
            history.isEmpty()?null:history.get(0);
        boolean running=started&&!gameOver;
        dashboard.show(last,running,!history.isEmpty(),puzzles.solvedCount(),this::openPage,()->{
            if(running)openGame();else if(last!=null)reviewEntry(last);
        });
        // Load the networks while the player is still looking at the garden.
        if(running&&!sessionStarted)ui.postDelayed(()->{
            if(homeShown&&foreground&&!sessionStarted&&!isDestroyed())prepareEngine();
        },700);
    }

    private void openPage(HomeDashboard.Page page) {
        if(page!=HomeDashboard.Page.PUZZLES)puzzles.hide();
        novel.hide();
        switch(page) {
            case HOME:showHome();break;
            case STORY:showStory();break;
            case PLAY:openGame();break;
            case NEW_GAME:newGameDialog();break;
            case PUZZLES:homeShown=false;puzzles.showLibrary();break;
            case ARCHIVE:showArchive();break;
            case SETTINGS:settings();break;
            case PROFILE:showProfile();break;
            case SCHOOL:club.show(null);break;
            case YUKI:club.show(SchoolStory.Person.YUKI);break;
        }
    }

    private void showStory() {
        homeShown=false;
        setFocus();
        novel.show();
    }

    /** The engines of the usual game and of the novel never work at the same time: a phone has memory for one. */
    private void playStory(StoryGame game,Novel book,NovelArt art) {
        cancelWarmup();
        stopEngine();
        turnClock(-1);
        // The usual game starts again from its record.
        sessionStarted=false;engineReady=false;
        novel.hide();
        if(storyScript==null)storyScript=RivalTalk.Script.parse(readLines("novel/rival-lines.txt"));
        storyGame=new NovelMatch(this,screens,new NovelMatch.Host() {
            @Override public GoEngine engine(int size) throws IOException {return createEngine(size);}
            @Override public Goban board(int size,java.util.function.IntConsumer action) {
                return storyBoard(size,action);
            }
            @Override public boolean flat() {return !is3D();}
            @Override public void setFlat(boolean flat) {displaySetting(5,!flat);}
            @Override public long delay() {
                return prefs.getBoolean("adaptivePace",true)?-1:GameTiming.manualDelay(prefs.getInt("manualPace",0));
            }
            @Override public void save(StoryGame match) {novel.save(match);}
            @Override public void finished(StoryGame match,String result) {novel.finished(match,result);}
            @Override public void archive(StoryGame match,String result) {
                boolean won=Novel.outcome(result,match.black).won();
                List<Integer> played=new ArrayList<>();
                for(int i=1;i<=match.ply();i++)played.add(match.record.last(i));
                String shown=match.game.person!=null?match.game.person.rank:match.game.shown.get(match.game.rivals.get(0));
                archive.save(new GameArchive.Entry(UUID.randomUUID().toString(),
                    shown.replace(" кю","k").replace(" дан","d"),result,won?"Победа":"Поражение",System.currentTimeMillis(),
                    StoryGame.RULES.komi,played,String.join(" и ",match.game.rivals),StoryGame.RULES));
            }
            @Override public void leave() {closeStoryGame();showStory();}
        },game,book,art,member,storyScript);
        setFocus();
        storyGame.open();
    }

    private Goban storyBoard(int size,java.util.function.IntConsumer action) {
        Goban result=new Goban(this,size,action);
        applyAppearance(result);
        result.precision=board.precision;result.autoOut=board.autoOut;
        // The points of a small board are large enough for a finger.
        result.autoZoom=size==GameRecord.SIZE&&board.autoZoom;
        return result;
    }

    private void closeStoryGame() {
        if(storyGame==null)return;
        storyGame.pause();
        storyGame.close();
        storyGame=null;
    }

    private void showProfile() {
        homeShown=false;
        LinearLayout page=screens.page("Профиль",this::showHome);
        String login=profiles.login();
        LinearLayout card=new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(screens.avatar(member.avatar(),member.name()),new LinearLayout.LayoutParams(dp(84),dp(84)));
        TextView title=screens.text(member.title(),22,MobileScreens.GOLD,false);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setPadding(dp(14),0,0,0);
        card.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        screens.add(page,card,-2,8);
        screens.action(page,member.joined()?"Изменить анкету":"Заполнить анкету школы",!member.joined(),this::showApplication);
        screens.detail(page,login.isEmpty()?"Локальный профиль на этом устройстве":"Логин: "+login);
        screens.action(page,login.isEmpty()?"Войти по логину":"Сменить логин",false,this::loginDialog);
        PlayerStats.Snapshot summary=playerStats.snapshot();
        screens.section(page,"Партии");
        screens.detail(page,"Сыграно: "+summary.games()+"   ·   В архиве: "+archive.entries().size());
        screens.detail(page,"Победы: "+summary.count[2]+"   Ничьи: "+summary.count[1]+"   Поражения: "+summary.count[0]);
        screens.section(page,"Задачи");
        screens.detail(page,"Решено: "+puzzles.solvedCount()+" из "+puzzles.attemptedCount()+" начатых");
        screens.section(page,"Локальный рейтинг · "+summary.rating());
        screens.add(page,new RatingChart(this,summary.history),166,8);
        if(summary.games()==0)screens.detail(page,"График начнёт меняться после первой завершённой партии.");
    }

    private void loginDialog() {
        EditText entry=new EditText(this);
        entry.setSingleLine(true);entry.setHint("Логин");
        entry.setText(profiles.login());entry.selectAll();
        entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        entry.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        entry.setTextColor(MobileScreens.TEXT);
        GameDialog dialog=screens.dialog("Вход по логину").content(entry);
        dialog.button("Отмена",false,null).check("Войти",true,()->{
            try {
                boolean changed=profiles.select(entry.getText().toString());
                dialog.dismiss();
                if(changed) {
                    leaveGame();
                    reopenProfile=true;
                    recreate();
                } else showProfile();
            } catch(IllegalArgumentException|IllegalStateException ex) {
                entry.setError(ex.getMessage());
            }
        });
        dialog.show();
    }

    private void showArchive() {
        homeShown=false;
        LinearLayout page=screens.page("Архив",this::showHome);
        screens.section(page,"Завершённые партии");
        List<GameArchive.Entry> records=archive.entries();
        if(records.isEmpty())screens.detail(page,"Завершённые партии появятся здесь.");
        addArchiveRows(page,records,0);
    }

    private void addArchiveRows(LinearLayout page,List<GameArchive.Entry> records,int from) {
        int end=Math.min(from+30,records.size());
        for(int i=from;i<end;i++) {
            GameArchive.Entry entry=records.get(i);
            screens.add(page,dashboard.gameRow(entry,()->reviewEntry(entry)),-2,7);
        }
        if(end<records.size()) {
            Button more=screens.button("Показать ещё",false,null);
            more.setOnClickListener(v->{
                page.removeView(more);
                addArchiveRows(page,records,end);
            });
            screens.add(page,more,-2,12);
        }
    }

    private String gameResult() {
        if(resigned)return botWhite?"W+R":"B+R";
        return timedOut>=0?(timedOut==0?"W+T":"B+T"):scoreText;
    }

    private String outcomeLabel() {
        String result=gameResult();
        if(result==null||(!result.startsWith("B+")&&!result.startsWith("W+")))return "Завершена";
        boolean win=result.charAt(0)==(botWhite?'B':'W');
        return (win?"Победа":"Поражение")+(result.endsWith("+T")?" · время":"");
    }

    private void archiveCurrent() {
        archive.save(new GameArchive.Entry(gameId,rank,gameResult(),outcomeLabel(),
            gameEndedAt,komi,moves,opponent().name,rules));
    }

    private void offerArchive() {
        if(!started||!gameOver||!archivePending||!foreground||isFinishing()||archivePrompt!=null)return;
        archivePrompt=screens.dialog("Сохранить партию в архив?")
            .message(outcomeLabel()+(gameResult()==null?"":" · "+gameResult()))
            .button("Нет",false,()->completeArchiveChoice(false)).button("Да",true,()->completeArchiveChoice(true));
        archivePrompt.setCancelable(false);
        archivePrompt.setOnDismissListener(d->archivePrompt=null);
        archivePrompt.show();
    }

    private void completeArchiveChoice(boolean keep) {
        if(keep)archiveCurrent();
        archivePending=false;
        save();
        if(homeShown&&keep)showHome();
        try {
            playerBlack=botWhite;
            GameRecord record=new GameRecord(moves,komi,rules);
            showTimeline(record,gameResult(),record.size(),false,
                turn->review(record,gameResult(),true,gameId,turn),rival);
        } catch(IllegalArgumentException ex) {
            Toast.makeText(this,"Ошибка записи: "+ex.getMessage(),Toast.LENGTH_LONG).show();
        }
    }

    private void reviewEntry(GameArchive.Entry entry) {
        // An archived game keeps the outcome for the player and the winner, but not the player's colour.
        boolean lost=entry.label.startsWith("Поражение"),won=entry.label.startsWith("Победа");
        playerBlack=entry.id.equals(gameId)?botWhite:!(won||lost)||entry.result==null||entry.result.startsWith("B+")==won;
        try {review(new GameRecord(entry.moves,entry.komi,entry.rules),entry.result,true,entry.id,entry.moves.size());}
        catch(IllegalArgumentException ex) {
            Toast.makeText(this,"Не удалось открыть запись партии",Toast.LENGTH_LONG).show();
        }
    }

    private void openGame() {
        inGame=true;
        homeShown=false;
        since=SystemClock.elapsedRealtime();
        updateSeats();
        if(sessionStarted) {
            if(engineReady)cancelWarmup();
        } else start();
        revealBoard();
    }

    private void updateSeats() {
        playerBlack=botWhite;
        board.setPlayer(playerBlack);
        // The time of day can also be chosen on the home screen.
        board.setLight(appearanceIndex(Atmosphere.KEY,Atmosphere.CHOICES.size()));
        rivalSeat.show(screens.portrait(opponent()),opponent().name+" · "+rank);
        ownSeat.show(screens.avatar(member.avatar(),member.name()),member.title());
    }

    private void updatePanel() {
        boolean balance=balanceBox.getVisibility()==View.VISIBLE;
        header.setVisibility(focus?View.GONE:View.VISIBLE);
        footer.setVisibility(focus?View.GONE:View.VISIBLE);
        // The balance takes the place of the words in the narrow strip.
        if(widePanel&&balance)speech.setVisibility(View.GONE);
        else if(speech.getVisibility()==View.GONE)speech.setVisibility(View.INVISIBLE);
        ownSeat.showFace(!(widePanel&&balance));
        status.setVisibility(widePanel&&balance?View.GONE:View.VISIBLE);
        // Without the header the menu button lies above the first control of the side strip.
        controls.setPadding(0,widePanel&&focus?dp(54):0,0,0);
    }

    private void speak(RivalTalk.Moment moment) {
        String words=talk.say(opponent(),moment,moves.size());
        if(words==null)return;
        ui.removeCallbacks(hush);
        showWords(words);
        speech.setVisibility(widePanel&&balanceBox.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);
        if(moment!=RivalTalk.Moment.WIN&&moment!=RivalTalk.Moment.LOSE)ui.postDelayed(hush,9000);
    }

    private String readLines(String name) {
        try(java.io.InputStream in=getAssets().open(name)) {
            java.io.ByteArrayOutputStream text=new java.io.ByteArrayOutputStream();
            byte[] part=new byte[4096];
            for(int count;(count=in.read(part))>0;)text.write(part,0,count);
            return new String(text.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
        } catch(IOException missing) {return "";}
    }

    /** Runs on the engine thread. A failed estimate only costs a remark. */
    private void estimate(int id,GoEngine g,int ply,boolean playerMoved) {
        RivalTalk listener=talk;
        if(!listener.listens(opponent()))return;
        double win;
        try {
            GoEngine.Evaluation value=g.evaluate();
            win=botWhite?value.blackWin:value.whiteWin;
        } catch(IOException silent) {return;}
        post(id,()->{
            if(gameOver||listener!=talk||moves.size()<ply)return;
            speak(listener.judge(new ArrayList<>(moves.subList(0,ply)),playerMoved,win));
        });
    }

    private void showWords(String words) {
        speech.setText(words);
        if(speech.getWidth()==0) {
            // The greeting comes before the first layout of the game screen.
            speech.post(()->{if(speech.getWidth()>0&&words.contentEquals(speech.getText()))showWords(words);});
            return;
        }
        if(!widePanel)return;
        // A long word must not break in the narrow strip: shrink the text until it fits.
        float room=speech.getWidth()-speech.getPaddingLeft()-speech.getPaddingRight(),longest=0;
        speech.setTextSize(13);
        for(String word:words.split(" "))longest=Math.max(longest,speech.getPaint().measureText(word));
        if(room>0&&longest>room)speech.setTextSize(Math.max(9,(float)Math.floor(130*room/longest)/10));
    }

    private void silence() {
        ui.removeCallbacks(hush);
        speech.setText("");
        if(speech.getVisibility()==View.VISIBLE)speech.setVisibility(View.INVISIBLE);
    }

    private void showApplication() {
        homeShown=false;
        boolean first=!member.asked()&&!member.joined();
        screens.application(member,first?null:this::showHome,first?()->{member.postpone();showHome();}:null,moved->{
            // Yuki suggests a game at the player's own level.
            if(moved)gamePrefs.edit().putString("trainingRank",member.rank()).apply();
            showHome();
        });
    }

    private void revealBoard() {
        if(inGame) {
            if(gameView.getParent()==null||!gameView.isAttachedToWindow())setContentView(gameView);
            setFocus();
            renderTime();
        }
    }

    /** The lead and the winning chances beside stones of the same colour. */
    private CharSequence chances(String lead,double black,double white) {
        android.text.SpannableStringBuilder text=new android.text.SpannableStringBuilder(lead).append('\n');
        for(int side=0;side<2;side++) {
            if(side==1)text.append(widePanel?"\n":"      ");
            android.graphics.drawable.BitmapDrawable stone=new android.graphics.drawable.BitmapDrawable(getResources(),
                PixelBoard.stone(15,15,side==0,BoardAppearance.Stones.GLOSS,0));
            stone.setFilterBitmap(false);stone.setBounds(0,0,dp(15),dp(15));
            int at=text.length();
            text.append(side==0?"Чёрные":"Белые");
            text.setSpan(new android.text.style.ImageSpan(stone,android.text.style.ImageSpan.ALIGN_BASELINE),at,text.length(),0);
            text.append(String.format(Locale.getDefault()," %.1f%%",100*(side==0?black:white)));
        }
        return text;
    }

    private void setFocus() {
        board.setMenuClearance(focus?dp(54):0);
        updatePanel();
        // Nothing but the board stays on the screen.
        MobileScreens.fullScreen(getWindow(),inGame||storyGame!=null||puzzles.solving()||screens.wide());
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration shape) {
        super.onConfigurationChanged(shape);
        setFocus();
        if(homeShown)dashboard.turn();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus); if(hasFocus && status!=null) setFocus();
    }

    private void renderTime() {
        if(focus)return;
        int own=botWhite?0:1,other=1-own;
        rivalSeat.time(clockText(other),other==0,ticking==other);
        ownSeat.time(clockText(own),own==0,ticking==own);
    }

    private long used(int side) {
        return elapsed[side]+(foreground&&inGame&&ticking==side?SystemClock.elapsedRealtime()-since:0);
    }

    private long available(int side) {
        return GameTiming.remaining(mainTime,Math.min(mainTime,turnBase),periods[side],periodLength(),used(side)-turnBase);
    }

    private long periodLength() {return periodSeconds*1000L;}

    private String clockText(int side) {
        if(timedOut==side) return "00:00";
        long spent=used(side);
        if(mainTime==0) return format(spent);
        if(spent<mainTime) return format(mainTime-spent+999);
        if(periods[side]==0) return "00:00";
        long turn=ticking==side?spent-turnBase:0;
        long overtime=ticking==side?Math.max(0,turn-Math.max(0,mainTime-turnBase)):0;
        int left=Math.max(0,periods[side]-GameTiming.spentPeriods(mainTime,
            ticking==side?Math.min(mainTime,turnBase):mainTime,periodLength(),turn));
        long seconds=periodLength()-(overtime%periodLength());
        return format(left==0?0:seconds+999)+" ×"+left;
    }

    private void updateClock() {
        renderTime();
        if (!foreground || !inGame || ticking<0 || gameOver) return;
        if (available(ticking)==0) {
            timedOut=ticking;
            finishTimeout();
        } else if (pendingMove>=0 && used(ticking)>=releaseAt) {
            int move=pendingMove;
            pendingMove=-1;
            play(move,false);
        } else if(humanTurn())pastime();
    }

    /** The opponent gets bored while the player thinks for long, but keeps quiet when the time is short. */
    private void pastime() {
        if(bored!=moves.size()) {bored=moves.size();chatAt=CHAT_MS;}
        long thinking=used(ticking)-turnBase;
        if(thinking<chatAt||available(ticking)<60_000)return;
        if(focus||!hasWindowFocus()||speech.getVisibility()!=View.INVISIBLE)return;
        chatAt=thinking+CHAT_PAUSE_MS;
        String words=talk.chat(opponent());
        if(words==null)return;
        ui.removeCallbacks(hush);
        showWords(words);
        speech.setVisibility(View.VISIBLE);
        ui.postDelayed(hush,14_000);
    }

    private static String format(long ms) {
        long min=ms/60000,sec=ms/1000%60; return (min<10?"0":"")+min+(sec<10?":0":":")+sec;
    }
    private void turnClock(int next) {
        long now=SystemClock.elapsedRealtime();
        if(foreground && inGame && ticking>=0) elapsed[ticking]+=now-since;
        since=now; ticking=next; renderTime();
    }
    @Override protected void onResume() {
        super.onResume(); since=SystemClock.elapsedRealtime(); foreground=true; ui.post(ticker);
        if(storyGame!=null)storyGame.resume();
        offerArchive();
    }
    @Override protected void onPause() {
        if(storyGame!=null)storyGame.pause();
        turnClock(ticking); foreground=false; ui.removeCallbacks(ticker); save(); super.onPause();
    }
    private void save() {
        StringBuilder history=new StringBuilder();
        for(int move:moves) { if(history.length()>0)history.append(','); history.append(move); }
        gamePrefs.edit().putString("history",history.toString()).putString("rank",rank)
            .putString("rival",rival==null?"":rival.name()).putString("gameId",gameId).putString("scoreText",scoreText)
            .putLong("gameStartedAt",gameStartedAt).putLong("gameEndedAt",gameEndedAt)
            .putBoolean("archivePending",archivePending)
            .putBoolean("started",started).putLong("mainTime",mainTime).putFloat("komi",(float)komi).putString("rules",rules.name())
            .putInt("periodSeconds",periodSeconds)
            .putInt("blackPeriods",periods[0]).putInt("whitePeriods",periods[1]).putInt("timedOut",timedOut)
            .putInt("clockPly",clockPly).putLong("turnBase",turnBase)
            .putBoolean("botWhite",botWhite).putBoolean("resigned",resigned).putLong("blackMs",elapsed[0]).putLong("whiteMs",elapsed[1]).apply();
    }

    private File asset(String name) throws IOException {
        File dest=new File(getFilesDir(),name);
        if(!name.endsWith(".cfg") && dest.isFile() && dest.length()>0) return dest;
        File tmp=File.createTempFile("asset-", ".part",getFilesDir());
        try {
            // Android packaging expands assets with a .gz suffix.
            String bundledName = name.endsWith(".gz") ? name + ".model" : name;
            try(InputStream in=open(bundledName); OutputStream out=new FileOutputStream(tmp)) {
                byte[] buf=new byte[65536]; int count;
                while((count=in.read(buf))!=-1) out.write(buf,0,count);
            }
            Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING);
        } finally { tmp.delete(); }
        return dest;
    }

    /** An update has no networks: the app keeps the ones copied by the full version. */
    private InputStream open(String bundled) throws IOException {
        try {return getAssets().open(bundled);}
        catch(java.io.FileNotFoundException missing) {
            throw new IOException("нет нейросетей. Установите полную версию Koyo Go поверх этой, партии сохранятся.",missing);
        }
    }

    private synchronized void stopEngine() {
        epoch++;
        pendingMove=-1;
        if(engine!=null) { engine.close(); engine=null; }
    }

    private GoEngine createEngine() throws IOException {return createEngine(GameRecord.SIZE);}

    private GoEngine createEngine(int size) throws IOException {
        File main=asset(MAIN),human=asset(HUMAN),cfg=asset("game.cfg");
        return new GoEngine(analysisExecutable(),getFilesDir(),
            cfg.getAbsolutePath(),main.getAbsolutePath(),human.getAbsolutePath(),size);
    }

    private synchronized void prepareEngine() {
        if(engine!=null||(sessionStarted&&!engineReady&&!gameOver)||warmPending||warmedEngine!=null)return;
        int generation=++warmGeneration;
        warmPending=true;
        worker.execute(()->{
            try {
                synchronized(this) {if(generation!=warmGeneration)return;}
                GoEngine candidate=createEngine();
                synchronized(this) {
                    if(generation!=warmGeneration){candidate.close();return;}
                    warmedEngine=candidate;
                }
                candidate.awaitReady();
            } catch(Exception ex) {
                synchronized(this) {if(generation==warmGeneration)cancelWarmup();}
                android.util.Log.w("GoMasters","KataGo warm-up interrupted",ex);
            } finally {
                synchronized(this) {if(generation==warmGeneration)warmPending=false;}
            }
        });
    }

    private synchronized GoEngine takeWarmedEngine() {
        GoEngine ready=warmedEngine;
        warmedEngine=null;
        warmPending=false;
        warmGeneration++;
        return ready;
    }

    private synchronized void cancelWarmup() {
        GoEngine ready=takeWarmedEngine();
        if(ready!=null)ready.close();
    }

    private synchronized void reuseIdleEngine() {
        if(engine==null||!board.active)return;
        cancelWarmup();
        warmedEngine=engine;
        engine=null;
    }
    private synchronized boolean attach(int id,GoEngine next) {
        if(id!=epoch) {next.close(); return false;}
        engine=next;return true;
    }
    private void post(int id,Runnable action) { ui.post(()->{if(epoch==id) action.run();}); }
    private void error(int id,Exception ex) {
        post(id,()->{
            stopEngine(); board.active=false; turnClock(-1);
            sessionStarted=false;
            revealBoard();
            if(focus) {focus=false;setFocus();}
            message("Ошибка движка: "+ex.getMessage());
        });
    }

    private void start() {
        sessionStarted=true;
        gameOver=false;
        engineReady=false;
        stopEngine(); int id=epoch;
        board.active=false; board.moveCount=0; board.last=-1; board.resetCamera();
        board.stones=new char[GameRecord.PASS];Arrays.fill(board.stones,'.');previousPosition=null;
        turnClock(-1); message(opponent().name+" готовит доску…");
        if(resigned||timedOut>=0||(twoPasses()&&scoreText!=null)) {
            cancelWarmup();
            try {
                showPosition();
                gameOver=true;
                if(focus){focus=false;setFocus();}
                message(endMessage());
                offerArchive();
            } catch(IllegalArgumentException ex) {message("Ошибка записи: "+ex.getMessage());}
            return;
        }
        final ArrayList<Integer> previous=new ArrayList<>(moves);
        final boolean over=twoPasses();
        // The saved position needs no engine. The player can already move while the networks load.
        try {showPosition();}
        catch(IllegalArgumentException ex) {sessionStarted=false;message("Ошибка записи: "+ex.getMessage());return;}
        if(humanTurn()&&!over)nextTurn(null);
        final String selectedRank=rank;
        final double selectedKomi=komi;
        final GameRules selectedRules=rules;
        worker.execute(()->{
            try {
                if(id!=epoch) return;
                GoEngine g=takeWarmedEngine();
                if(g==null)g=createEngine();
                if(!attach(id,g)) return;
                g.initialize(selectedRank,selectedKomi,selectedRules);
                for(int i=0;i<previous.size();i++) g.play(i,previous.get(i));
                String score=over?g.score(previous,selectedKomi):null;
                if(!over&&previous.size()%2==0==botWhite)estimate(id,g,previous.size(),false);
                post(id,()->{
                    engineReady=true;
                    if(score!=null||!humanTurn()&&!twoPasses())nextTurn(score);
                });
            } catch(Exception ex) { error(id,ex); }
        });
    }

    private void showPosition() {
        GameRecord record=new GameRecord(moves,komi,rules);
        int ply=record.size();
        board.stones=record.position(ply);
        previousPosition=ply>0?record.position(ply-1):null;
        board.moveCount=ply;board.last=record.last(ply);
        board.describe();board.invalidate();
    }

    private void nextTurn(String result) {
        if(result!=null) {
            scoreText=result;
            finishGame();return;
        }
        boolean human=humanTurn();
        if(!human&&!engineReady) {
            // The opponent's clock starts only when the engine can actually think.
            turnClock(-1);message(opponent().name+" готовит доску…");
            return;
        }
        // Evaluate on the player's time: it must not delay the reply.
        if(human&&engineReady&&balanceBox.getVisibility()==View.VISIBLE)showEvaluation(true);
        int side=moves.size()&1;
        if(clockPly!=moves.size()) {
            clockPly=moves.size();
            turnBase=elapsed[side];
        }
        turnClock(side);
        if(human) {
            board.active=true;
            boolean passed=!moves.isEmpty()&&moves.get(moves.size()-1)==361;
            message(passed?opponent().name+" пасует. Ваш ход":"Ваш ход");
            if(mainTime>0&&available(side)<60_000)speak(RivalTalk.Moment.HURRY);
        } else {
            message("Ход · "+opponent().name); int id=epoch;
            final int ply=moves.size();
            final char[] snapshot=board.stones.clone();
            final long budget=mainTime, base=turnBase;
            final long remaining=GameTiming.remaining(budget,Math.min(budget,base),periods[side],periodLength(),0);
            worker.execute(()->{
                GoEngine g=engine;
                if(g==null||id!=epoch)return;
                try {
                    int move=g.choose(ply);
                    boolean difficult=g.difficultPosition(ply,snapshot);
                    post(id,()->{
                        boolean adaptive=prefs.getBoolean("adaptivePace",true);
                        long extraDelay=GameTiming.manualDelay(prefs.getInt("manualPace",0));
                        releaseAt=base+GameTiming.response(pace,difficult,ply,budget,base,remaining,adaptive,extraDelay);
                        pendingMove=move;
                        updateClock();
                        // Do not wait for the next clock tick.
                        if(pendingMove>=0&&ticking>=0)ui.postDelayed(this::updateClock,Math.max(1,releaseAt-used(ticking)));
                    });
                    // The estimate runs during the pause before the reply.
                    estimate(id,g,ply,true);
                } catch(Exception ex) { error(id,ex); }
            });
        }
    }
    private void human(int point) { if(board.active&&inGame) play(point,true); }
    private void play(int point,boolean human) {
        int id=epoch,ply=moves.size();
        boolean ends=ply>0 && point==361 && moves.get(ply-1)==361;
        char[] next;
        // The same moves as in the engine: simple ko, no suicide.
        try {next=GameRecord.after(board.stones,previousPosition,point,(ply&1)==0?'X':'O');}
        catch(IllegalArgumentException ex) {
            if(!human) {error(id,ex);return;}
            board.selected=-1;
            board.describe();
            board.invalidate();
            message("Недопустимый ход");
            if(focus)Toast.makeText(this,"Недопустимый ход",Toast.LENGTH_SHORT).show();
            return;
        }
        board.active=false;
        if(available(ply&1)==0) {
            timedOut=ply&1;
            finishTimeout();
            return;
        }
        if(human&&point==GameRecord.PASS&&!ends)speak(RivalTalk.Moment.PASS);
        else if(RivalTalk.captured(board.stones,next,(ply&1)==0?'X':'O')>=RivalTalk.GROUP)
            speak(human?RivalTalk.Moment.LOST:RivalTalk.Moment.CAPTURE);
        turnClock(-1);
        periods[ply&1]-=GameTiming.spentPeriods(mainTime,Math.min(mainTime,turnBase),
            periodLength(),elapsed[ply&1]-turnBase);
        previousPosition=board.stones;
        board.stones=next; board.last=point;
        board.drop(point);
        moves.add(point); board.moveCount=moves.size();
        if(human) board.committed(); else board.invalidate();
        board.describe();
        final List<Integer> played=ends?new ArrayList<>(moves):null;
        worker.execute(()->{
            GoEngine g=engine;
            if(g==null||id!=epoch)return;
            try {
                g.play(ply,point);
                if(!human&&!ends)estimate(id,g,ply+1,false);
                if(ends) {
                    String result=g.score(played,komi);
                    post(id,()->{nextTurn(result);save();});
                }
            } catch(Exception ex) {error(id,ex);}
        });
        if(ends)message("Считаем очки…");else nextTurn(null);
        save();
        // Asked once: a player who goes on knows what a pass means.
        if(!human&&!ends&&point==GameRecord.PASS&&!(ply>1&&moves.get(ply-2)==GameRecord.PASS))offerCounting();
    }

    private void offerCounting() {
        int ply=moves.size(),id=epoch;
        screens.dialog(opponent().name+" пасует").message("Спорных мест не осталось. Если вы согласны, спасуйте тоже, и мы посчитаем очки.")
            .button("Играть дальше",false,null).button("Пас и подсчёт",true,()->{
                if(id==epoch&&ply==moves.size()&&!gameOver)human(GameRecord.PASS);
            }).show();
    }

    private void finishResignation() {
        resigned=true;
        board.resetCamera();
        finishGame();
    }

    private void finishTimeout() {
        finishGame();
    }

    private String endMessage() {
        if(resigned)return "Партия завершена · вы сдались";
        if(timedOut>=0)return "Время истекло · "+(timedOut==0?"победили белые":"победили чёрные");
        return "Итог партии · "+scoreText;
    }

    private void recordOutcome() {
        String result=gameResult();
        int points;
        if("0".equals(result))points=1;
        else if(result!=null&&(result.startsWith("B+")||result.startsWith("W+")))
            points=result.charAt(0)==(botWhite?'B':'W')?2:0;
        else return;
        playerStats.record(gameId,rank,points);
        club.record(rival,gameId,points);
    }

    private void finishGame() {
        hideBalance();
        gameOver=true;
        gameEndedAt=System.currentTimeMillis();
        archivePending=true;
        recordOutcome();
        stopEngine(); board.active=false; turnClock(-1);
        if(focus){focus=false;setFocus();}
        String result=gameResult();
        if(result!=null&&(result.startsWith("B+")||result.startsWith("W+")))
            speak(result.charAt(0)==(botWhite?'B':'W')?RivalTalk.Moment.LOSE:RivalTalk.Moment.WIN);
        if(openMenu!=null)openMenu.dismiss();
        message(endMessage());save();offerArchive();
    }

    private void resignDialog() {
        if(!inGame||gameOver)return;
        screens.dialog("Сдаться?").message("Партия завершится. После этого можно разобрать ходы.")
            .button("Отмена",false,null).button("Сдаться",true,()->{
                if(inGame&&!gameOver)finishResignation();
            }).show();
    }

    private void menu() {
        List<GameDialog.Item> items=new ArrayList<>();
        items.add(new GameDialog.Item("Подсчёт очков",()->showEvaluation(false)));
        items.add(new GameDialog.Item("Баланс позиции",()->showEvaluation(true)));
        items.add(new GameDialog.Item("Пас",()->!gameOver&&board.active&&humanTurn(),()->human(GameRecord.PASS)));
        items.add(new GameDialog.Item("Сдаться",()->!gameOver,this::resignDialog));
        items.add(new GameDialog.Item(is3D()?"Перейти в 2D":"Перейти в 3D",()->displaySetting(5,!is3D())));
        items.add(new GameDialog.Item("Показать всю доску",board::closeUp,()->board.cancelSelection()));
        if(focus)items.add(new GameDialog.Item("Часы партии",()->
            screens.dialog("Часы партии").message("Чёрные  "+clockText(0)+"\nБелые  "+clockText(1)+
                (gameOver?"":moves.size()%2==0?"\nХод чёрных":"\nХод белых")).button("Закрыть",true,null).show()));
        items.add(new GameDialog.Item(focus?"Выйти из фокуса":"Режим фокуса",()->{
            focus=!focus;
            prefs.edit().putBoolean("focus",focus).apply();
            setFocus();
            renderTime();
        }));
        items.add(new GameDialog.Item("Просмотр партии / SGF",this::review));
        items.add(new GameDialog.Item("Ввод и отображение",this::settings));
        items.add(new GameDialog.Item("Новая партия",this::newGameDialog));
        items.add(new GameDialog.Item("На главный экран",this::showHome));
        if(openMenu!=null)openMenu.dismiss();
        openMenu=screens.dialog(null).items(widePanel,items.toArray(new GameDialog.Item[0])).corner();
        openMenu.show();
    }

    private void hideBalance() {
        balanceVersion++;
        balanceBox.setVisibility(View.GONE);updatePanel();
    }

    private void showEvaluation(boolean balance) {
        String title=balance?"Баланс позиции":"Подсчёт очков";
        GoEngine current=engine;
        if(current==null||gameOver) {
            screens.dialog(title).message(gameOver?endMessage():opponent().name+" ещё готовит партию.")
                .button("Закрыть",true,null).show();
            return;
        }
        int id=epoch,ply=moves.size();
        if(balance) {
            int version=++balanceVersion;
            balanceBox.setVisibility(View.VISIBLE);updatePanel();
            balanceLabel.setText("Секунду, считаю очки…");
            balanceBar.setVisibility(View.INVISIBLE);
            worker.execute(()->{
                try {
                    GoEngine.Evaluation e=current.evaluate();
                    ui.post(()->{
                        if(version!=balanceVersion||id!=epoch||ply!=moves.size())return;
                        String lead=Math.abs(e.whiteLead)<.05?"Счёт равный":
                            String.format(Locale.getDefault(),widePanel?"%s +%.1f":"%s +%.1f очк.",e.whiteLead>0?"Белые":"Чёрные",Math.abs(e.whiteLead));
                        balanceLabel.setText(chances(lead,e.blackWin,e.whiteWin));
                        balanceBar.show((float)e.blackWin);
                        balanceBar.setVisibility(View.VISIBLE);
                    });
                } catch(IOException ex) {
                    ui.post(()->{if(version==balanceVersion)balanceLabel.setText("Не удалось оценить позицию");});
                }
            });
            return;
        }
        GameDialog panel=screens.dialog(title).message("Секунду, считаю очки…").button("Закрыть",true,null);
        panel.show();
        worker.execute(()->{
            String message;
            try {
                double lead=current.evaluate().whiteLead;
                message=Math.abs(lead)<.05?"Сейчас счёт равный.":String.format(Locale.getDefault(),
                    "%s впереди на %.1f очка с учётом коми.",lead>0?"Белые":"Чёрные",Math.abs(lead));
            } catch(IOException ex) {message="Не удалось оценить позицию";}
            String result=message;
            ui.post(()->{
                if(panel.isShowing())panel.message(id==epoch&&ply==moves.size()?
                    result:"Позиция изменилась. Откройте оценку ещё раз.");
            });
        });
    }
    private void review() {
        playerBlack=botWhite;
        final GameRecord record;
        try { record=new GameRecord(moves,komi,rules); }
        catch(IllegalArgumentException ex) {
            Toast.makeText(this,"Ошибка записи: "+ex.getMessage(),Toast.LENGTH_LONG).show(); return;
        }
        review(record,gameResult(),gameOver,gameId,record.size());
    }

    private void review(GameRecord record,String result,boolean canAnalyze,String id,int initial) {
        final Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        LinearLayout root=screens.column();
        TextView heading=screens.text("",18,MobileScreens.TEXT,true);
        heading.setGravity(Gravity.CENTER); heading.setMinHeight(dp(48));
        Goban replay=newBoard(p->{});
        SeekBar slider=reviewSlider();
        slider.setMax(record.size()); slider.setEnabled(record.size()>0);
        root.addView(slider,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout nav=new LinearLayout(this);
        Button first=reviewButton(nav,"|◀"), prev=reviewButton(nav,"◀"), next=reviewButton(nav,"▶"), last=reviewButton(nav,"▶|");
        first.setContentDescription("Начало партии"); prev.setContentDescription("Предыдущий ход");
        next.setContentDescription("Следующий ход"); last.setContentDescription("Последний ход");
        root.addView(nav);
        LinearLayout actions=new LinearLayout(this);
        Button coach=reviewButton(actions,"Тренер"), graph=reviewButton(actions,"Винрейт");
        coach.setContentDescription("Спросить тренера");
        Button branches=reviewButton(actions,"Ветки");
        coach.setEnabled(canAnalyze);
        graph.setEnabled(canAnalyze);branches.setEnabled(canAnalyze);
        if(!canAnalyze) coach.setContentDescription("Разбор доступен после завершения партии");
        root.addView(actions);
        LinearLayout files=new LinearLayout(this);
        Button summary=reviewButton(files,"Сводка"),export=reviewButton(files,"SGF"), close=reviewButton(files,"Закрыть");
        summary.setEnabled(canAnalyze);
        summary.setOnClickListener(v->showTimeline(record,result,slider.getProgress(),false,slider::setProgress));
        root.addView(files);
        java.util.function.IntConsumer show=ply->{
            replay.stones=record.position(ply); replay.last=record.last(ply);
            replay.moveCount=ply; replay.describe(); replay.invalidate();
            String move=ply==0?"Начальная позиция":
                (((ply&1)==1?"Чёрные: ":"Белые: ")+(replay.last==GameRecord.PASS?"пас":GoEngine.vertex(replay.last)));
            heading.setText(ply+" / "+record.size()+"  ·  "+move);
            first.setEnabled(ply>0); prev.setEnabled(ply>0);
            next.setEnabled(ply<record.size()); last.setEnabled(ply<record.size());
        };
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int p,boolean user) { show.accept(p); }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        first.setOnClickListener(v->slider.setProgress(0));
        prev.setOnClickListener(v->slider.setProgress(Math.max(0,slider.getProgress()-1)));
        next.setOnClickListener(v->slider.setProgress(Math.min(record.size(),slider.getProgress()+1)));
        last.setOnClickListener(v->slider.setProgress(record.size()));
        coach.setOnClickListener(v->coach(record,slider.getProgress()));
        graph.setOnClickListener(v->showTimeline(record,result,slider.getProgress(),true,slider::setProgress));
        branches.setOnClickListener(v->chooseBranch(record,id,slider.getProgress()));
        export.setOnClickListener(v->{
            List<ReviewBranch> trialLines=reviewBranches.get(id);
            if(trialLines==null||trialLines.isEmpty()){exportSgf(record.sgf(result));return;}
            ReviewTree tree=new ReviewTree(record);
            for(ReviewBranch branch:trialLines) {
                ReviewTree.Node node=tree.main(branch.base);
                for(int move:branch.moves)node=tree.play(node,move);
            }
            exportSgf(tree.sgf(result));
        });
        close.setOnClickListener(v->dialog.dismiss());
        slider.setProgress(initial);show.accept(initial);
        screens.show(dialog,new BoardFrame(this,heading,replay,BoardFrame.scrolling(root)));
    }

    private Timeline timeline(GameRecord record) {
        String key=record.sgf();
        Timeline graph=timelines.computeIfAbsent(key,k->new Timeline(record.size()));
        if(graph.ready()||graph.task!=null)return graph;
        Iterator<Timeline> older=timelines.values().iterator();
        while(timelines.size()>4&&older.hasNext()) {
            Timeline item=older.next();
            if(item!=graph&&item.task==null&&item.listener==null)older.remove();
        }
        PositionAnalysis task=new PositionAnalysis();
        graph.task=task;graph.failed=false;
        PositionAnalysis.TimelinePoint[] saved=graph.points.clone();
        timelineWorker.execute(()->{
            try {
                File file=Timeline.file(getCacheDir(),key);
                Timeline.load(file,saved);
                if(!Arrays.asList(saved).contains(null)) {
                    ui.post(()->{
                        if(isDestroyed())return;
                        Runnable listener=graph.listener;graph.listener=null;
                        for(PositionAnalysis.TimelinePoint p:saved)graph.add(p);
                        graph.listener=listener;graph.notifyView();
                    });
                } else {
                    task.timeline(analysisExecutable(),getFilesDir(),asset("analysis.cfg"),asset(MAIN),record,saved,p->{
                        saved[p.turn]=p;
                        ui.post(()->{if(!isDestroyed())graph.add(p);});
                    });
                    Timeline.save(file,saved);
                }
            } catch(Exception ex) {
                ui.post(()->{graph.failed=true;graph.notifyView();});
            } finally {
                task.close();
                ui.post(()->{graph.task=null;});
            }
        });
        return graph;
    }

    private void summaryRow(LinearLayout root,String title,String black,String white,int color) {
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(35));
        row.addView(screens.text(title,15,color,false),new LinearLayout.LayoutParams(0,-2,1.8f));
        for(String value:new String[]{black,white}) {
            TextView cell=screens.text(value,15,MobileScreens.TEXT,false);
            cell.setGravity(Gravity.END);row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(row);
    }

    private String resultTitle(String result) {
        if(result==null)return "Сводка партии";
        if(result.equals("0"))return "Ничья";
        if(result.length()<3)return result;
        if(result.endsWith("+R"))return result.startsWith("B")?"Белые сдались":"Чёрные сдались";
        return (result.startsWith("B")?"Чёрные":"Белые")+(
            result.endsWith("+T")?" выиграли по времени":" +"+result.substring(2));
    }

    private void showTimeline(GameRecord record,String result,int initial,boolean showCharts,java.util.function.IntConsumer open) {
        showTimeline(record,result,initial,showCharts,open,null);
    }

    private void showTimeline(GameRecord record,String result,int initial,boolean showCharts,
                              java.util.function.IntConsumer open,SchoolStory.Person storyRival) {
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        LinearLayout root=screens.column();
        LinearLayout header=screens.column();
        TextView title=screens.text(resultTitle(result),20,MobileScreens.TEXT,true);
        title.setGravity(Gravity.CENTER);header.addView(title);
        if(SchoolClub.STORY&&storyRival!=null) {
            Button after=screens.button("После партии · "+storyRival.name,true,()->{
                dialog.dismiss();showHome();club.show(storyRival);
            });
            header.addView(after,new LinearLayout.LayoutParams(-1,-2));
        }
        Goban replay=newBoard(p->{});
        replay.setEnabled(false);
        TextView selection=screens.text("",14,MobileScreens.GOLD,false);
        selection.setGravity(Gravity.CENTER);root.addView(selection);
        SeekBar slider=reviewSlider();
        slider.setMax(record.size());slider.setEnabled(record.size()>0);
        root.addView(slider);
        ScrollView scroll=new ScrollView(this);
        LinearLayout body=screens.column();scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body.setBackground(screens.surface(false));body.setPadding(dp(12),dp(10),dp(12),dp(12));
        if(!showCharts)body.addView(screens.text("19 × 19   ·   Коми "+record.komi+"   ·   "+record.rules.title+" правила",13,MobileScreens.TEXT,false));
        TextView progress=screens.text("",15,MobileScreens.GOLD,false);
        screens.add(body,progress,-2,6);
        LinearLayout stats=screens.column();
        if(!showCharts)body.addView(stats);
        Timeline graph=timeline(record);
        GameChart winrate=new GameChart(this,graph,false,slider::setProgress);
        GameChart score=new GameChart(this,graph,true,slider::setProgress);
        if(showCharts) {
            screens.add(body,screens.text("Винрейт чёрных",16,MobileScreens.TEXT,true),-2,0);
            screens.add(body,winrate,112,2);
            body.addView(screens.text("Очки   ·   + у чёрных, − у белых",15,MobileScreens.TEXT,true));
            screens.add(body,score,112,2);
        }
        LinearLayout actions=new LinearLayout(this);
        Button jump=reviewButton(actions,"К позиции"),other=reviewButton(actions,showCharts?"Сводка":"Винрейт"),close=reviewButton(actions,"Закрыть");
        root.addView(actions);
        // The summary and the charts are two windows. The next one opens at the same move.
        other.setOnClickListener(v->{
            showTimeline(record,result,slider.getProgress(),!showCharts,open,storyRival);dialog.dismiss();
        });
        ReviewSummary[] summary={null};
        java.util.function.IntConsumer select=turn->{
            winrate.highlight(turn);score.highlight(turn);
            if(replay.moveCount!=turn||replay.stones==null||turn==0) {
                replay.stones=record.position(turn);replay.last=record.last(turn);
                replay.moveCount=turn;replay.describe();replay.invalidate();
            }
            PositionAnalysis.TimelinePoint p=graph.points[turn];
            String grade=turn>0&&summary[0]!=null?ReviewSummary.NAMES[summary[0].grade[turn]]:"";
            selection.setText("Ход "+turn+" / "+record.size()+(grade.isEmpty()?"":"  ·  "+grade)+
                (p==null?"":"\n"+GameChart.value(p)));
        };
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){select.accept(p);}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        slider.setProgress(initial);
        jump.setOnClickListener(v->{dialog.dismiss();open.accept(slider.getProgress());});
        close.setOnClickListener(v->dialog.dismiss());
        Runnable render=()->{
            if(graph.ready()&&summary[0]==null) {
                ReviewSummary info=summary[0]=new ReviewSummary(record,graph.points);
                progress.setText(info.key.isEmpty()?"Сводка партии":"Ключевые моменты");
                if(showCharts)progress.setVisibility(View.GONE);
                LinearLayout moments=new LinearLayout(this);
                for(int ply:info.key) {
                    Button moment=reviewButton(moments,"Ход "+ply);
                    moment.setOnClickListener(v->slider.setProgress(ply));
                }
                stats.addView(moments);
                summaryRow(stats,"Сводка","Чёрные","Белые",MobileScreens.GOLD);
                summaryRow(stats,"Точность Сёко",info.accuracy(0),info.accuracy(1),MobileScreens.TEXT);
                for(int i=0;i<info.count.length;i++)
                    summaryRow(stats,ReviewSummary.SYMBOLS[i]+"   "+ReviewSummary.NAMES[i],
                        ""+info.count[i][0],""+info.count[i][1],ReviewSummary.COLORS[i]);
                TextView method=screens.text("Как считается точность?",14,MobileScreens.GOLD,false);
                method.setMinHeight(dp(42));method.setGravity(Gravity.CENTER_VERTICAL);
                method.setOnClickListener(v->screens.dialog("Точность Сёко")
                    .message("Это средняя оценка ходов каждого цвета. Лучший ход по расчёту движка получает 100%. Для остальных каждый потерянный процентный пункт шанса на победу умножает оценку на 0,905. Категория также учитывает потерю очков. Ключевые моменты — самые большие изменения шансов.")
                    .button("Понятно",true,null).show());
                stats.addView(method);
            } else if(!graph.ready())progress.setText(graph.failed?"Не удалось закончить разбор. Открой его ещё раз.":
                "Давай посмотрим, как менялась игра…  "+graph.count+" / "+graph.points.length);
            select.accept(slider.getProgress());
        };
        graph.listener=render;
        dialog.setOnDismissListener(d->{if(graph.listener==render)graph.listener=null;});
        BoardFrame frame=new BoardFrame(this,header,replay,root,.54f);
        header.setPadding(dp(8),dp(6),dp(8),0);root.setPadding(dp(5),0,dp(5),dp(5));
        screens.show(dialog,frame);render.run();
    }

    private File analysisExecutable() {
        return new File(getApplicationInfo().nativeLibraryDir,"libkatago.so");
    }

    private static final class ReviewBranch {
        final int base;
        final GameRecord root;
        final List<Integer> moves=new ArrayList<>();
        GameRecord current;
        ReviewBranch(GameRecord root) {this.root=root;current=root;base=root.size();}
        void play(int point) {
            current=current.extend(point);
            moves.add(point);
        }
        void undo() {
            moves.remove(moves.size()-1);
            current=root.variation(base,moves);
        }
    }

    private void chooseBranch(GameRecord record,String id,int turn) {
        List<ReviewBranch> branches=reviewBranches.computeIfAbsent(id,k->new ArrayList<>());
        String[] labels=new String[branches.size()+1];
        labels[0]="Создать ветку от хода "+turn;
        for(int i=0;i<branches.size();i++) {
            ReviewBranch branch=branches.get(i);
            labels[i+1]="Ветка "+(i+1)+" · ход "+branch.base+" · +"+branch.moves.size()+"";
        }
        screens.choose("Ветки вариантов",labels,0,i->{
            if(i==0) {
                branches.add(new ReviewBranch(record.variation(turn,Collections.emptyList())));
                editBranch(branches.get(branches.size()-1));
            } else editBranch(branches.get(i-1));
        });
    }

    private void editBranch(ReviewBranch branch) {
        Goban[] field=new Goban[1];
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar) {
            // As in a game: the first step back leaves the chosen point.
            @Override public void onBackPressed() {if(!field[0].cancelSelection())super.onBackPressed();}
        };
        LinearLayout root=screens.column();
        TextView heading=screens.text("",17,MobileScreens.TEXT,true);
        heading.setPadding(dp(12),dp(12),dp(12),dp(6));
        LinearLayout movesRow=new LinearLayout(this);
        Button undo=reviewButton(movesRow,"Отменить ход"),pass=reviewButton(movesRow,"Пас");
        Runnable[] render=new Runnable[1];
        java.util.function.IntConsumer play=point->{
            try {
                branch.play(point);
                render[0].run();
                field[0].drop(point);field[0].committed();
            } catch(IllegalArgumentException ex) {
                field[0].cancelSelection();
                Toast.makeText(this,"Недопустимый ход в варианте",Toast.LENGTH_SHORT).show();
            }
        };
        Goban board=field[0]=newBoard(play);
        // Trial moves are chosen, enlarged and confirmed as in a game.
        board.active=true;
        board.precision=this.board.precision;board.autoZoom=this.board.autoZoom;board.autoOut=this.board.autoOut;
        root.addView(movesRow);
        LinearLayout actions=new LinearLayout(this);
        Button coach=reviewButton(actions,"Тренер"),close=reviewButton(actions,"К партии");
        coach.setContentDescription("Спросить тренера");
        root.addView(actions);
        render[0]=()->{
            GameRecord record=branch.current;
            int turn=record.size(),added=branch.moves.size();
            board.stones=record.position(turn);board.last=record.last(turn);
            board.moveCount=turn;board.describe();board.invalidate();
            heading.setText("Ветка от хода "+branch.base+" · пробных ходов: "+added+
                "\nХод "+((turn&1)==0?"чёрных":"белых"));
            undo.setEnabled(added>0);
        };
        undo.setOnClickListener(v->{board.cancelSelection();branch.undo();render[0].run();});
        pass.setOnClickListener(v->play.accept(GameRecord.PASS));
        coach.setOnClickListener(v->coach(branch.current,branch.current.size()));
        close.setOnClickListener(v->dialog.dismiss());
        render[0].run();
        screens.show(dialog,new BoardFrame(this,heading,board,BoardFrame.scrolling(root)));
    }

    private void coach(GameRecord record,int selected) {
        if(analysis!=null)return;
        final int turn=selected;
        final int played=-1;
        final char[] position=record.position(turn);
        final PositionAnalysis task=new PositionAnalysis();
        analysis=task;
        Dialog panel=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        LinearLayout root=screens.column();
        TextView header=screens.text("",18,MobileScreens.TEXT,true);header.setGravity(Gravity.CENTER);
        header.setPadding(dp(12),dp(8),dp(12),dp(8));
        header.setText("Сёко   ·   "+(selected==0?"Начальная позиция":"После хода "+selected));
        LinearLayout intro=new LinearLayout(this);
        intro.setGravity(Gravity.CENTER);
        ImageView portrait=screens.artwork();portrait.setBackground(screens.surface(false));portrait.setClipToOutline(true);
        intro.addView(portrait,new LinearLayout.LayoutParams(dp(56),dp(56)));intro.addView(header);
        Goban preview=newBoard(p->{});
        preview.stones=position; preview.moveCount=turn; preview.last=record.last(turn);
        preview.playedSuggestion=played; preview.describe();
        TextView explanation=screens.text("",16,MobileScreens.TEXT,false);
        explanation.setPadding(dp(16),dp(10),dp(16),dp(10));
        explanation.setText("М-м, давай посмотрим, что здесь можно придумать…");
        ScrollView scroll=new ScrollView(this);scroll.addView(explanation);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(136),1));
        LinearLayout layers=new LinearLayout(this);
        Button map=reviewButton(layers,"Карта");
        root.addView(layers);
        map.setEnabled(false);
        screens.action(root,"Закрыть",false,panel::dismiss);
        panel.setOnDismissListener(d->{task.close();if(analysis==task)analysis=null;});
        screens.show(panel,new BoardFrame(this,intro,preview,root));
        analysisWorker.execute(()->{
            try {
                PositionAnalysis.Result result=task.run(
                    analysisExecutable(),getFilesDir(),
                    asset("analysis.cfg"),asset(MAIN),record,turn,played);
                String advice=CoachText.describe(position,(turn&1)==0,result.best,result.played,played);
                ui.post(()->{
                    if(analysis!=task||!panel.isShowing())return;
                    preview.candidates=new int[result.variations.size()];
                    for(int i=0;i<preview.candidates.length;i++) {
                        PositionAnalysis.Variation line=result.variations.get(i);
                        preview.candidates[i]=line.candidate.point;
                        Button button=reviewButton(layers,"ABC".charAt(i)+" · "+CoachText.vertex(line.candidate.point));
                        button.setOnClickListener(v->variation(record,turn,line));
                    }
                    preview.invalidate();
                    map.setEnabled(true);
                    map.setOnClickListener(v->{
                        preview.ownership=preview.ownership==null?result.ownership:null;
                        map.setText(preview.ownership==null?"Карта":"Скрыть");
                        preview.invalidate();
                    });
                    explanation.setText(advice);
                });
            } catch(Exception ex) {
                ui.post(()->{
                    if(analysis==task&&panel.isShowing()) explanation.setText("Пока не получилось разобрать позицию. Давай попробуем ещё раз.");
                });
            } finally {task.close();}
        });
    }

    private void variation(GameRecord record,int turn,PositionAnalysis.Variation line) {
        final GameRecord hypothetical;
        try {hypothetical=record.variation(turn,line.moves);}
        catch(IllegalArgumentException ex){
            Toast.makeText(this,"Не удалось воспроизвести вариант",Toast.LENGTH_LONG).show();return;
        }
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        LinearLayout root=screens.column();
        TextView title=screens.text("",17,MobileScreens.TEXT,true);title.setGravity(Gravity.CENTER);
        title.setMinHeight(dp(48));
        Goban replay=newBoard(p->{});
        TextView note=screens.text("Вариант Сёко",14,MobileScreens.TEXT,false);
        note.setGravity(Gravity.CENTER);root.addView(note);
        SeekBar slider=reviewSlider();slider.setMax(line.moves.size());root.addView(slider);
        LinearLayout controls=new LinearLayout(this);
        Button prev=reviewButton(controls,"◀"),next=reviewButton(controls,"▶"),close=reviewButton(controls,"Закрыть");
        root.addView(controls);
        java.util.function.IntConsumer show=step->{
            int ply=turn+step;
            replay.stones=hypothetical.position(ply);replay.last=hypothetical.last(ply);
            replay.moveCount=ply;replay.describe();replay.invalidate();
            title.setText(step+" / "+line.moves.size()+" · "+(step==0?"Исходная позиция":
                (((ply&1)==1?"Чёрные: ":"Белые: ")+CoachText.vertex(replay.last))));
            prev.setEnabled(step>0);next.setEnabled(step<line.moves.size());
        };
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){show.accept(p);}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        prev.setOnClickListener(v->slider.setProgress(Math.max(0,slider.getProgress()-1)));
        next.setOnClickListener(v->slider.setProgress(Math.min(line.moves.size(),slider.getProgress()+1)));
        close.setOnClickListener(v->dialog.dismiss());
        show.accept(0);screens.show(dialog,new BoardFrame(this,title,replay,BoardFrame.scrolling(root)));
    }

    private Button reviewButton(LinearLayout row,String label) {
        Button button=screens.button(label,false,()->{});
        button.setMinWidth(0);button.setMinimumWidth(0);
        // One line that shrinks to its place keeps the buttons of a row equal.
        button.setMaxLines(1);
        button.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        button.setPadding(dp(5),dp(5),dp(5),dp(5));
        row.setBaselineAligned(false);
        button.setTextColor(new android.content.res.ColorStateList(
            new int[][]{new int[]{-android.R.attr.state_enabled},new int[0]},
            new int[]{0xff918374,MobileScreens.TEXT}));
        LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(0,dp(50),1);
        layout.setMargins(dp(3),dp(3),dp(3),dp(3));
        row.addView(button,layout);
        return button;
    }

    private SeekBar reviewSlider() {
        SeekBar slider=new SeekBar(this);
        android.content.res.ColorStateList gold=android.content.res.ColorStateList.valueOf(MobileScreens.GOLD);
        slider.setProgressTintList(gold);slider.setThumbTintList(gold);
        slider.setContentDescription("Ход партии");
        return slider;
    }

    private void exportSgf(String sgf) {
        pendingSgf=sgf;
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/x-go-sgf");
        intent.putExtra(Intent.EXTRA_TITLE,"GoMasters.sgf");
        try { startActivityForResult(intent,EXPORT_SGF); }
        catch(ActivityNotFoundException ex) {
            pendingSgf=null;
            Toast.makeText(this,"Нет приложения для сохранения файла",Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("pendingSgf",pendingSgf);
        state.putBoolean("gameScreen",inGame);
        state.putBoolean("openLocalProfile",reopenProfile);
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==IMPORT_PUZZLES) {
            if(result!=RESULT_OK)return;
            android.net.Uri uri=selectedDocument(data,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if(uri!=null)puzzles.importArchive(uri);
            return;
        }
        if(request!=EXPORT_SGF) return;
        String sgf=pendingSgf; pendingSgf=null;
        if(result!=RESULT_OK||sgf==null)return;
        android.net.Uri uri=selectedDocument(data,Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if(uri!=null)documentWorker.execute(()->{
            String message;
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")) {
                if(out==null) throw new IOException("Нет потока записи");
                out.write(sgf.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                message="SGF сохранён";
            } catch(IOException|SecurityException|IllegalArgumentException ex) {
                message="Не удалось сохранить SGF: "+ex.getMessage();
            }
            String status=message;
            ui.post(()->{if(!isDestroyed())Toast.makeText(this,status,Toast.LENGTH_SHORT).show();});
        });
    }

    private android.net.Uri selectedDocument(Intent result,int access) {
        android.net.Uri uri=result==null?null:result.getData();
        if(uri!=null&&ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())&&
            android.provider.DocumentsContract.isDocumentUri(this,uri)&&
            checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),access)
                ==android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return uri;
        }
        Toast.makeText(this,"Нет доступа к выбранному документу",Toast.LENGTH_SHORT).show();
        return null;
    }

    private void pickPuzzleArchive() {
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {startActivityForResult(intent,IMPORT_PUZZLES);}
        catch(ActivityNotFoundException ex) {
            Toast.makeText(this,"Не удалось открыть выбор файлов",Toast.LENGTH_LONG).show();
        }
    }

    private void settings() {
        boolean returnToGame=inGame;
        leaveGame();
        homeShown=false;
        LinearLayout page=screens.page("Настройки",returnToGame?this::openGame:this::showHome);
        Goban preview=new Goban(this,9,point->{});
        for(int point:new int[]{12,21,31,41,56,65})preview.stones[point]='X';
        for(int point:new int[]{13,22,23,40,46,66})preview.stones[point]='O';
        preview.setEnabled(false);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        applyAppearance(preview);
        screens.touchOptions(page,displayOptions(),(setting,enabled)->{
            displaySetting(setting,enabled);
            applyAppearance(preview);
        });
        screens.section(page,"Оформление доски");
        screens.add(page,preview,170,6);
        List<String> surfaces=new ArrayList<>(),stones=new ArrayList<>();
        for(BoardAppearance.Surface item:BoardAppearance.Surface.values())surfaces.add(item.label);
        for(BoardAppearance.Stones item:BoardAppearance.Stones.values())stones.add(item.label);
        appearanceOption(page,"Наклон 3D","cameraTilt",Arrays.asList("Лёгкий · 13°","Средний · 26°","Сильный · 39°"),preview);
        appearanceOption(page,"Свет",Atmosphere.KEY,Atmosphere.CHOICES,preview);
        appearanceOption(page,"Доска",BoardAppearance.SURFACE_KEY,surfaces,preview);
        appearanceOption(page,"Камни",BoardAppearance.STONES_KEY,stones,preview);
        appearanceOption(page,"Подписи",BoardAppearance.SIDES_KEY,
            Arrays.asList("Со всех сторон","Снизу и слева"),preview);
        screens.section(page,"Темп игры");
        Switch adaptive=new Switch(this);
        adaptive.setText("Адаптивный темп");adaptive.setTextColor(MobileScreens.TEXT);
        adaptive.setMinHeight(dp(48));adaptive.setChecked(prefs.getBoolean("adaptivePace",true));
        screens.add(page,adaptive,-2,4);
        NumberPicker manual=screens.selection(page,"Ручной темп",
            Arrays.asList("Обычный","Спокойный (+2 с)","Медленный (+5 с)"),prefs.getInt("manualPace",0));
        manual.setEnabled(!adaptive.isChecked());
        manual.setOnValueChangedListener((picker,old,position)->prefs.edit().putInt("manualPace",position).apply());
        adaptive.setOnCheckedChangeListener((button,enabled)->{
            prefs.edit().putBoolean("adaptivePace",enabled).apply();
            manual.setEnabled(!enabled);
        });
    }

    private void appearanceOption(LinearLayout page,String label,String key,List<String> choices,Goban preview) {
        NumberPicker control=screens.selection(page,label,choices,appearanceIndex(key,choices.size()));
        control.setOnValueChangedListener((picker,old,position)->{
            prefs.edit().putInt(key,position).apply();
            applyAppearance(board);
            applyAppearance(preview);
        });
    }

    private int appearanceIndex(String key,int size) {
        return Math.max(0,Math.min(size-1,prefs.getInt(key,key.equals("cameraTilt")?1:key.equals(BoardAppearance.STONES_KEY)?2:0)));
    }

    private void applyAppearance(Goban target) {
        BoardAppearance.Surface[] surfaces=BoardAppearance.Surface.values();
        BoardAppearance.Stones[] stones=BoardAppearance.Stones.values();
        target.setCoordinates(coordinatesEnabled());
        target.setAppearance(surfaces[appearanceIndex(BoardAppearance.SURFACE_KEY,surfaces.length)],
            stones[appearanceIndex(BoardAppearance.STONES_KEY,stones.length)],
            appearanceIndex(BoardAppearance.SIDES_KEY,2)==0);
        target.setTilt(new float[]{13,26,39}[appearanceIndex("cameraTilt",3)]);
        target.setPerspective(is3D());
        target.setLight(appearanceIndex(Atmosphere.KEY,Atmosphere.CHOICES.size()));
    }

    private void displaySetting(int setting,boolean enabled) {
        if(setting==0) focus=enabled;
        if(setting==1) {board.precision=enabled;board.resetCamera();}
        if(setting==2) {board.autoZoom=enabled;board.resetCamera();}
        if(setting==3) board.autoOut=enabled;
        if(setting==4) board.setCoordinates(enabled);
        if(setting==5) {
            prefs.edit().putInt(BoardAppearance.PERSPECTIVE_KEY,enabled?1:0).apply();
            board.setPerspective(enabled);
        } else prefs.edit().putBoolean(new String[]{"focus","precision","autoZoom","autoOut","coordinates"}[setting],enabled).apply();
        setFocus();
    }

    private boolean is3D(){return prefs.getInt(BoardAppearance.PERSPECTIVE_KEY,1)==1;}

    private boolean coordinatesEnabled() {return prefs.getBoolean("coordinates",true);}

    private boolean[] displayOptions() {
        return new boolean[]{focus,board.precision,board.autoZoom,board.autoOut,coordinatesEnabled(),is3D()};
    }

    private Goban newBoard(java.util.function.IntConsumer action) {
        Goban result=new Goban(this,action);
        result.setPlayer(playerBlack);
        applyAppearance(result);
        return result;
    }

    private void schoolMatch(SchoolStory.Person person) {
        if(started&&!gameOver&&rival==person){openGame();return;}
        newGameDialog(person);
    }

    private void newGameDialog() {newGameDialog(null);}

    private void newGameDialog(SchoolStory.Person person) {
        boolean returnToGame=inGame;
        leaveGame();
        homeShown=false;
        prepareEngine();
        screens.setup(person,gamePrefs.getString("trainingRank",rival==null?rank:"5k"),prefs.getInt("colorChoice",botWhite?0:1),rules,komi,
            prefs.getInt("setupMinutes",30),prefs.getInt("setupPeriodSeconds",GameTiming.PERIOD_SECONDS),
            prefs.getInt("setupPeriods",GameTiming.PERIODS),displayOptions(),
            returnToGame?this::openGame:this::showHome,(selectedRank,color,selectedRules,selectedKomi,minutes,seconds,periodCount,display)->{
                Runnable begin=()->{
                    reuseIdleEngine();
                    if(person==null||rival==null)
                        gamePrefs.edit().putString("trainingRank",person==null?selectedRank:rank).apply();
                    rival=person;
                    rank=selectedRank;
                    botWhite=color==0||(color==2&&pace.nextBoolean());
                    komi=selectedKomi;rules=selectedRules;
                    mainTime=minutes*60_000L;
                    periodSeconds=seconds;
                    for(int i=0;i<display.length;i++)displaySetting(i,display[i]);
                    prefs.edit().putInt("colorChoice",color).putInt("setupMinutes",minutes)
                        .putInt("setupPeriodSeconds",seconds).putInt("setupPeriods",periodCount).apply();
                    turnClock(-1);
                    gameOver=false;resigned=false;timedOut=-1;clockPly=-1;turnBase=0;started=true;
                    gameId=UUID.randomUUID().toString();scoreText=null;archivePending=false;
                    gameStartedAt=System.currentTimeMillis();gameEndedAt=0;
                    moves.clear(); Arrays.fill(elapsed,0); Arrays.fill(periods,minutes==0?0:periodCount);
                    sessionStarted=false;
                    save();openGame();
                    talk=new RivalTalk(pace,script);silence();speak(RivalTalk.Moment.START);
                };
                if(started&&!gameOver&&!moves.isEmpty())
                    screens.dialog("Начать новую партию?")
                        .message("Текущая партия будет заменена. Её можно заранее сохранить в SGF.")
                        .button("Отмена",false,null).button("Начать",true,begin).show();
                else begin.run();
            });
    }
    @Override public void onBackPressed() {
        if(puzzles.backToFilters())return;
        if(storyGame!=null) {
            if(!storyGame.cancelSelection()) {closeStoryGame();showStory();}
            return;
        }
        if(inGame&&board.cancelSelection()) return;
        if(inGame&&focus){ focus=false;setFocus();return;}
        if(!homeShown){if(inGame||!screens.goBack())showHome();return;}
        super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if(analysis!=null){analysis.close();analysis=null;}
        for(Timeline graph:timelines.values())if(graph.task!=null)graph.task.close();
        timelines.clear();
        analysisWorker.shutdownNow();timelineWorker.shutdownNow();documentWorker.shutdownNow();
        puzzles.close();
        closeStoryGame();novel.close();
        cancelWarmup(); stopEngine(); worker.shutdownNow(); ui.removeCallbacksAndMessages(null); super.onDestroy();
    }
}
