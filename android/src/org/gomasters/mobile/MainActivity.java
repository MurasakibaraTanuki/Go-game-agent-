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
    private final ArrayList<Integer> moves = new ArrayList<>();
    private final long[] elapsed = new long[2];
    private volatile int epoch;
    private GoEngine engine;
    private StoneSound stoneSound;
    private final int[] liveNumbers=new int[GameRecord.PASS];
    private Goban board;
    private GameClock clock;
    private TextView status;
    private SharedPreferences prefs;
    private boolean focus, foreground, botWhite;
    private int ticking = -1;
    private long since;
    private String rank;
    private static final int EXPORT_SGF = 41;
    private String pendingSgf;
    private boolean gameOver, resigned;
    private ReviewScreen reviewScreen;
    private final Runnable ticker = new Runnable() {
        public void run() { renderTime(); ui.postDelayed(this, 250); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("game",MODE_PRIVATE);
        if(!prefs.contains("gameId"))prefs.edit().putString("gameId",UUID.randomUUID().toString()).commit();
        pendingSgf=state==null?null:state.getString("pendingSgf");
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(0xff21221e);
        clock=new GameClock(this); clock.setGravity(Gravity.CENTER); clock.setTextSize(20);
        clock.setMinHeight(dp(48)); clock.setOnClickListener(v->menu());
        clock.setContentDescription("Часы и меню партии");
        layout.addView(clock);
        board=new Goban(this,this::human);
        layout.addView(board,new LinearLayout.LayoutParams(-1,0,1));
        status=new TextView(this); status.setTextSize(16); status.setGravity(Gravity.CENTER);
        status.setMinHeight(dp(48)); status.setOnClickListener(v->menu()); layout.addView(status);
        setContentView(layout);
        board.precision=prefs.getBoolean("precision",true);
        board.autoOut=prefs.getBoolean("autoOut",true);
        applyAppearance(board);
        if(prefs.getBoolean("stoneSound",false))stoneSound=new StoneSound(this);
        focus=prefs.getBoolean("focus",false);
        setFocus();
        rank=prefs.getString("rank","5k"); botWhite=prefs.getBoolean("botWhite",true);
        elapsed[0]=prefs.getLong("blackMs",0); elapsed[1]=prefs.getLong("whiteMs",0);
        resigned=prefs.getBoolean("resigned",false);
        String history=prefs.getString("history","");
        if(!history.isEmpty()) for(String p:history.split(",")) moves.add(Integer.parseInt(p));
        restoreLiveNumbers(moves);
        start();
    }

    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private boolean humanTurn() { return ((moves.size()&1)==0)==botWhite; }
    private void message(String text) { status.setText(text+"   ·   Меню"); }

    private void setFocus() {
        status.setVisibility(focus?View.GONE:View.VISIBLE);
        int flags=View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
        getWindow().getDecorView().setSystemUiVisibility(focus?flags:0);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus); if(hasFocus && status!=null) setFocus();
    }

    private void renderTime() {
        long now=SystemClock.elapsedRealtime();
        clock.showTime("●  "+format(elapsed[0]+(foreground&&ticking==0?now-since:0))+
                "       ○  "+format(elapsed[1]+(foreground&&ticking==1?now-since:0)));
    }

    private static final class GameClock extends TextView {
        private String time = "";

        GameClock(Context context) { super(context); }

        void showTime(String value) {
            if (value.equals(time)) return;
            time = value;
            // Redraw the stopwatch without broadcasting a text change every second.
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            Paint paint = getPaint();
            paint.setColor(getCurrentTextColor());
            canvas.drawText(time, (getWidth() - paint.measureText(time)) / 2f, getBaseline(), paint);
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setText(time);
        }
    }

    private static String format(long ms) {
        long sec=ms/1000; return String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);
    }
    private void turnClock(int next) {
        long now=SystemClock.elapsedRealtime();
        if(foreground && ticking>=0) elapsed[ticking]+=now-since;
        since=now; ticking=next; renderTime();
    }
    @Override protected void onResume() {
        super.onResume(); since=SystemClock.elapsedRealtime(); foreground=true; ui.post(ticker);
    }
    @Override protected void onPause() {
        turnClock(ticking); foreground=false; ui.removeCallbacks(ticker); save(); super.onPause();
    }
    private void save() {
        StringBuilder history=new StringBuilder();
        for(int move:moves) { if(history.length()>0)history.append(','); history.append(move); }
        prefs.edit().putString("history",history.toString()).putString("rank",rank)
            .putBoolean("botWhite",botWhite).putBoolean("resigned",resigned).putLong("blackMs",elapsed[0]).putLong("whiteMs",elapsed[1]).apply();
    }

    private File asset(String name) throws IOException {
        File dest=new File(getFilesDir(),name);
        if(!name.endsWith(".cfg") && dest.isFile() && dest.length()>0) return dest;
        File tmp=File.createTempFile("asset-", ".part",getFilesDir());
        try {
            // Android packaging expands assets with a .gz suffix.
            String bundledName = name.endsWith(".gz") ? name + ".model" : name;
            try(InputStream in=getAssets().open(bundledName); OutputStream out=new FileOutputStream(tmp)) {
                byte[] buf=new byte[65536]; int count;
                while((count=in.read(buf))!=-1) out.write(buf,0,count);
            }
            Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING);
        } finally { tmp.delete(); }
        return dest;
    }

    private synchronized void stopEngine() {
        epoch++;
        if(engine!=null) { engine.close(); engine=null; }
    }
    private synchronized boolean attach(int id,GoEngine next) {
        if(id!=epoch) {next.close(); return false;}
        engine=next;return true;
    }
    private void post(int id,Runnable action) { ui.post(()->{if(epoch==id) action.run();}); }
    private void error(int id,Exception ex) {
        post(id,()->{
            stopEngine(); board.active=false; turnClock(-1);
            if(focus) {focus=false;setFocus();}
            message("Ошибка движка: "+ex.getMessage());
        });
    }

    private void start() {
        gameOver=false;
        stopEngine(); int id=epoch;
        board.active=false; board.moveCount=0; board.last=-1; board.resetCamera(); Arrays.fill(board.stones,'.');
        turnClock(-1); message("Загрузка KataGo…");
        if(resigned) {
            try {
                GameRecord record=new GameRecord(moves);
                board.stones=record.position(record.size());
                board.moveCount=record.size();board.last=record.last(record.size());
                board.describe();board.invalidate();
                finishResignation();
            } catch(IllegalArgumentException ex) {message("Ошибка записи: "+ex.getMessage());}
            return;
        }
        final ArrayList<Integer> previous=new ArrayList<>(moves);
        final String selectedRank=rank;
        worker.execute(()->{
            try {
                File main=asset(MAIN),human=asset(HUMAN),cfg=asset("game.cfg");
                if(id!=epoch) return;
                GoEngine g=new GoEngine(new File(getApplicationInfo().nativeLibraryDir,"libkatago.so"),
                    getFilesDir(),cfg.getAbsolutePath(),main.getAbsolutePath(),human.getAbsolutePath());
                if(!attach(id,g)) return;
                g.initialize(selectedRank);
                for(int i=0;i<previous.size();i++) g.play(i,previous.get(i));
                char[] snapshot=g.board();
                boolean over=previous.size()>=2 && previous.get(previous.size()-1)==361 && previous.get(previous.size()-2)==361;
                String score=over?g.score():null;
                post(id,()->{
                    board.stones=snapshot; board.last=previous.isEmpty()?-1:previous.get(previous.size()-1);
                    board.moveCount=previous.size(); board.describe(); board.invalidate(); nextTurn(score);
                });
            } catch(Exception ex) { error(id,ex); }
        });
    }

    private void nextTurn(String result) {
        if(result!=null) {
            board.active=false; turnClock(-1); save();
            gameOver=true; stopEngine();
            if(focus) {focus=false;setFocus();}
            message("Оценка KataGo: "+result); return;
        }
        turnClock(moves.size()&1);
        if(humanTurn()) {
            board.active=true;
            boolean passed=!moves.isEmpty()&&moves.get(moves.size()-1)==361;
            message(passed?"Бот пасовал. Ваш ход":"Ваш ход");
        } else {
            message("Ход бота"); int id=epoch; GoEngine g=engine;
            final long start=SystemClock.uptimeMillis();
            worker.execute(()->{
                try {
                    int move=g.choose();
                    post(id,()->{
                        long delay=prefs.getBoolean("pace",true)?ThreadLocalRandom.current().nextLong(600,1201):0;
                        ui.postAtTime(()->{if(id==epoch) play(move,false);},start+delay);
                    });
                } catch(Exception ex) { error(id,ex); }
            });
        }
    }
    private void human(int point) { if(board.active) play(point,true); }
    private void play(int point,boolean human) {
        int id=epoch,ply=moves.size(); GoEngine g=engine;
        boolean ends=ply>0 && point==361 && moves.get(ply-1)==361;
        board.active=false;
        worker.execute(()->{
            try {
                if(human && !g.legal(point)) {
                    post(id,()->{board.selected=-1;board.describe();board.active=true;board.invalidate();message("Недопустимый ход");});
                    return;
                }
                g.play(ply,point); char[] snapshot=g.board(); String result=ends?g.score():null;
                post(id,()->{
                    board.stones=snapshot; board.last=point;
                    if(human) board.committed(); else board.invalidate();
                    moves.add(point); board.moveCount=moves.size();
                    if(point>=0&&point<GameRecord.PASS)liveNumbers[point]=moves.size();
                    board.setMoveNumbers(liveNumbers);
                    playStoneSound(point);board.describe();nextTurn(result);save();
                });
            } catch(Exception ex) {error(id,ex);}
        });
    }

    private void finishResignation() {
        resigned=true;gameOver=true;
        stopEngine();board.active=false;board.resetCamera();turnClock(-1);
        if(focus){focus=false;setFocus();}
        message("Партия завершена: вы сдались");save();
    }

    private void resignDialog() {
        if(!board.active||!humanTurn()||gameOver)return;
        new AlertDialog.Builder(this).setTitle("Сдаться?")
            .setMessage("Партия завершится. После этого можно разобрать ходы.")
            .setNegativeButton("Отмена",null).setPositiveButton("Сдаться",(d,w)->{
                if(board.active&&humanTurn()&&!gameOver)finishResignation();
            }).show();
    }

    private void menu() {
        String[] items={"Пас","Новая партия","Ввод и отображение",focus?"Выйти из фокуса":"Режим фокуса","Отменить выбор / вся доска","Просмотр партии / SGF","Сдаться"};
        new AlertDialog.Builder(this).setItems(items,(dialog,i)->{
            if(i==0) human(361);
            if(i==1) newGameDialog();
            if(i==2) settings();
            if(i==3) {focus=!focus; prefs.edit().putBoolean("focus",focus).apply();setFocus();}
            if(i==4) board.cancelSelection();
            if(i==5) review();
            if(i==6) resignDialog();
        }).show();
    }
    private void review() {
        try { reviewScreen=new ReviewScreen(new GameRecord(moves)); reviewScreen.open(); }
        catch(IllegalArgumentException ex) {
            Toast.makeText(this,"Ошибка записи: "+ex.getMessage(),Toast.LENGTH_LONG).show();
        }
    }

    private final class ReviewScreen {
        final GameRecord record;
        ReviewTree tree;
        final Dialog dialog;
        final Goban replay;
        final TextView heading, explanation, graphStatus;
        final Button prev, next, branch, toGame, branches, coach, pass, map, atari, pin;
        final LinearLayout candidates, chartRow;
        final ReviewChart chart;
        final android.util.AtomicFile reviewFile;
        final boolean finished=gameOver;
        final String resultCode=resigned?(botWhite?"W+R":"B+R"):null;
        final ExecutorService reviewWorker=Executors.newSingleThreadExecutor();
        PositionAnalysis coachTask, graphTask;
        PositionAnalysis.Result output;
        ReviewTree.Node node;
        GameRecord preview;
        PositionAnalysis.Variation previewLine;
        int previewIndex;
        boolean edit, graphReady, graphOpen, ended;
        final ArrayList<PositionAnalysis.Variation> visibleLines=new ArrayList<>();

        ReviewScreen(GameRecord record) {
            this.record=record;
            reviewFile=new android.util.AtomicFile(new File(getFilesDir(),"review-"+prefs.getString("gameId","")+".txt"));
            tree=loadTree(record);
            node=tree.main(record.size());
            dialog=new Dialog(MainActivity.this,android.R.style.Theme_Material_NoActionBar);
            LinearLayout root=new LinearLayout(MainActivity.this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(0xff21221e);
            root.setPadding(dp(3),0,dp(3),0);
            heading=caption(16);
            root.addView(heading,new LinearLayout.LayoutParams(-1,dp(32)));
            replay=new Goban(MainActivity.this,this::playReview);
            replay.precision=prefs.getBoolean("precision",true);
            replay.autoOut=prefs.getBoolean("autoOut",true);
            applyAppearance(replay);
            replay.hintTap=this::showCandidate;
            root.addView(replay,new LinearLayout.LayoutParams(-1,0,1));

            chart=new ReviewChart(record.size(),i->go(tree.main(i)));
            chart.setVisibility(View.GONE);
            root.addView(chart,new LinearLayout.LayoutParams(-1,dp(50)));
            chartRow=new LinearLayout(MainActivity.this);
            Button toggle=compact(chartRow,"График");
            Button metric=compact(chartRow,"Очки");
            metric.setVisibility(View.GONE);
            root.addView(chartRow);
            graphStatus=caption(12);
            graphStatus.setVisibility(View.GONE);
            root.addView(graphStatus);
            toggle.setOnClickListener(v->{
                graphOpen=!graphOpen;
                chart.setVisibility(graphOpen?View.VISIBLE:View.GONE);
                metric.setVisibility(graphOpen?View.VISIBLE:View.GONE);
                graphStatus.setVisibility(graphOpen?View.VISIBLE:View.GONE);
                if(graphOpen) startChart();
                else stopChart();
            });
            toggle.setEnabled(finished&&record.size()>0);
            metric.setOnClickListener(v->{
                chart.winrate=!chart.winrate; chart.invalidate();
                metric.setText(chart.winrate?"Шансы":"Очки");
                if(graphReady) graphStatus.setText(chart.winrate?"Шанс победы чёрных · быстрый расчёт":"Перевес чёрных в очках · быстрый расчёт");
            });

            LinearLayout nav=new LinearLayout(MainActivity.this);
            Button first=compact(nav,"|◀");
            prev=compact(nav,"◀");next=compact(nav,"▶");
            Button last=compact(nav,"▶|");
            toGame=compact(nav,"К партии");
            first.setContentDescription("Начало партии");
            last.setContentDescription("Последний ход");
            prev.setContentDescription("Предыдущий ход");
            next.setContentDescription("Следующий ход");
            root.addView(nav);
            first.setOnClickListener(v->go(tree.root()));
            last.setOnClickListener(v->go(tree.main(record.size())));
            prev.setOnClickListener(v->step(-1));
            next.setOnClickListener(v->step(1));
            toGame.setOnClickListener(v->{
                if(preview!=null) go(node);
                else { ReviewTree.Node n=node; while(!n.mainLine)n=n.parent; go(n); }
            });

            LinearLayout actions=new LinearLayout(MainActivity.this);
            branch=compact(actions,"Попробовать ход"); coach=compact(actions,"Спросить тренера");
            Button more=compact(actions,"Ещё");
            root.addView(actions);
            branch.setOnClickListener(v->{
                if(preview!=null) go(node);
                edit=!edit; replay.cancelSelection(); clearCoach(); redraw();
            });
            coach.setOnClickListener(v->analyze(false));
            more.setOnClickListener(v->{
                PopupMenu popup=new PopupMenu(MainActivity.this,more);
                popup.getMenu().add("Оценить сыгранный ход").setEnabled(finished&&preview==null&&node.ply>0);
                popup.getMenu().add("Сохранить SGF");
                popup.getMenu().add("Закрыть разбор");
                popup.setOnMenuItemClickListener(item->{
                    String name=item.getTitle().toString();
                    if(name.equals("Оценить сыгранный ход")) analyze(true);
                    else if(name.equals("Сохранить SGF")) exportSgf(tree.sgf(resultCode));
                    else dialog.dismiss();
                    return true;
                });popup.show();
            });

            LinearLayout extra=new LinearLayout(MainActivity.this);
            branches=compact(extra,"Ветки"); pass=compact(extra,"Пас");
            root.addView(extra);
            branches.setOnClickListener(v->chooseBranches());
            pass.setOnClickListener(v->playReview(GameRecord.PASS));

            explanation=caption(14);
            explanation.setMaxLines(3);
            explanation.setVisibility(View.GONE);
            root.addView(explanation);
            candidates=new LinearLayout(MainActivity.this);
            candidates.setVisibility(View.GONE);
            root.addView(candidates);
            LinearLayout overlays=new LinearLayout(MainActivity.this);
            map=compact(overlays,"Карта"); atari=compact(overlays,"Атари"); pin=compact(overlays,"Сохранить вариант");
            map.setVisibility(View.GONE); atari.setVisibility(View.GONE); pin.setVisibility(View.GONE);
            overlays.setVisibility(View.GONE); root.addView(overlays);
            map.setOnClickListener(v->{
                if(output==null||preview!=null)return;
                replay.ownership=replay.ownership==null?output.ownership:null;
                replay.atari=null; replay.invalidate();
            });
            atari.setOnClickListener(v->{
                if(preview!=null)return;
                replay.atari=replay.atari==null?BoardInsights.atari(node.position()):null;
                if(replay.atari!=null)Toast.makeText(MainActivity.this,replay.atari.summary(),Toast.LENGTH_SHORT).show();
                replay.ownership=null;replay.invalidate();
            });
            pin.setOnClickListener(v->pinPreview());
            dialog.setContentView(root);
            dialog.setOnDismissListener(d->shutdown());
            if(finished&&record.size()>0&&getResources().getConfiguration().screenHeightDp>=650)toggle.performClick();
        }

        void open() {
            dialog.show();
            if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);
            redraw();
        }

        void shutdown() {
            ended=true;
            stopChart();
            if(coachTask!=null) {coachTask.close();coachTask=null;}
            reviewWorker.shutdownNow();
            if(reviewScreen==this)reviewScreen=null;
        }

        void go(ReviewTree.Node target) {
            if(target==null||(target==node&&preview==null))return;
            clearCoach();
            preview=null;previewLine=null;node=target;
            replay.cancelSelection();
            redraw();
            if(graphOpen&&!graphReady)startChart();
        }

        void step(int direction) {
            if(preview!=null) {
                if(direction<0&&previewIndex==0) {go(node);return;}
                previewIndex=Math.max(0,Math.min(previewLine.moves.size(),previewIndex+direction));
                redraw();return;
            }
            if(direction<0)go(node.parent);
            else if(!node.children().isEmpty())go(node.children().get(0));
        }

        void playReview(int point) {
            if(!edit||preview!=null)return;
            try {
                ReviewTree.Node child=tree.play(node,point);
                persist();
                clearCoach();node=child;replay.committed();playStoneSound(point);redraw();
            } catch(IllegalArgumentException ex) {
                replay.cancelSelection();
                Toast.makeText(MainActivity.this,"Недопустимый ход",Toast.LENGTH_SHORT).show();
            }
        }

        ReviewTree loadTree(GameRecord original) {
            try {
                String saved=new String(reviewFile.readFully(),java.nio.charset.StandardCharsets.UTF_8);
                return ReviewTree.restore(original,saved);
            } catch(FileNotFoundException absent) {
                // Migrate review data written by the first development build.
                try {
                    return ReviewTree.restore(original,getSharedPreferences("reviews",MODE_PRIVATE)
                        .getString("tree:"+prefs.getString("gameId",""),""));
                } catch(IllegalArgumentException badSave) {
                    android.util.Log.w("GoMasters","Legacy review could not be restored",badSave);
                }
            } catch(IOException|IllegalArgumentException badSave) {
                android.util.Log.w("GoMasters","Review could not be restored",badSave);
                Toast.makeText(MainActivity.this,"Не удалось загрузить сохранённые ветки",Toast.LENGTH_LONG).show();
            }
            return new ReviewTree(original);
        }

        void persist() {
            FileOutputStream stream=null;
            try {
                stream=reviewFile.startWrite();
                stream.write(tree.serialize().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                reviewFile.finishWrite(stream);
            } catch(IOException error) {
                if(stream!=null)reviewFile.failWrite(stream);
                android.util.Log.e("GoMasters","Could not save review variations",error);
                Toast.makeText(MainActivity.this,"Не удалось сохранить вариант. Можно экспортировать SGF.",Toast.LENGTH_LONG).show();
            }
        }

        void chooseBranches() {
            if(preview!=null) {go(node);return;}
            ReviewTree.Node fork=node;
            while(fork.children().size()<2&&fork.parent!=null&&!fork.mainLine)fork=fork.parent;
            final ReviewTree.Node selected=fork;
            List<ReviewTree.Node> children=new ArrayList<>(selected.children());
            ArrayList<String> labels=new ArrayList<>();
            for(ReviewTree.Node child:children)labels.add((child.mainLine?"Партия: ":"Вариант: ")+CoachText.vertex(child.point));
            if(!node.mainLine)labels.add("Удалить текущий вариант");
            if(labels.isEmpty())return;
            new AlertDialog.Builder(MainActivity.this).setTitle("Ветки после хода "+selected.ply)
                .setItems(labels.toArray(new String[0]),(d,i)->{
                    if(i<children.size()) {go(children.get(i));return;}
                    ReviewTree.Node delete=node;
                    new AlertDialog.Builder(MainActivity.this).setMessage("Удалить этот ход и продолжения варианта?")
                        .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dd,w)->{
                            if(tree.delete(delete)){persist();go(delete.parent);}
                        }).show();
                }).setNegativeButton("Закрыть",null).show();
        }

        void clearCoach() {
            if(coachTask!=null){coachTask.close();coachTask=null;}
            output=null;visibleLines.clear();candidates.removeAllViews();candidates.setVisibility(View.GONE);
            explanation.setVisibility(View.GONE);
            replay.ownership=null;replay.atari=null;replay.playedSuggestion=-1;replay.recommendation=-1;
            replay.candidatePoints=new int[0];
        }

        void redraw() {
            int ply=preview==null?node.ply:node.ply+previewIndex;
            replay.stones=preview==null?node.position():preview.position(ply);
            replay.last=preview==null?node.point:preview.last(ply);
            replay.moveCount=ply; replay.active=edit&&preview==null;
            if(prefs.getBoolean("boardMoveNumbers",false)) {
                GameRecord path=preview==null?node.record():preview;
                int[] numbers=new int[GameRecord.PASS];
                for(int i=1;i<=ply;i++) {
                    int point=path.last(i);
                    if(point>=0&&point<GameRecord.PASS)numbers[point]=i;
                }
                replay.setMoveNumbers(numbers);
            }
            replay.describe(); replay.invalidate();
            String mode=preview!=null?"Линия KataGo "+previewIndex+"/"+previewLine.moves.size():node.mainLine?"Партия":"Ваш вариант";
            heading.setText(mode+" · "+ply+" · ход "+((ply&1)==0?"чёрных":"белых"));
            prev.setEnabled(preview!=null||node.parent!=null);
            next.setEnabled(preview!=null?previewIndex<previewLine.moves.size():!node.children().isEmpty());
            toGame.setEnabled(preview!=null||!node.mainLine);
            branches.setEnabled(preview!=null||node.children().size()>1||!node.mainLine||
                (!node.children().isEmpty()&&!node.children().get(0).mainLine));
            pass.setVisibility(edit&&preview==null?View.VISIBLE:View.GONE);
            branch.setText(edit?"Смотреть":"Попробовать ход");
            coach.setEnabled(finished&&preview==null&&coachTask==null);
            chart.cursor=node.mainLine&&preview==null?node.ply:-1;chart.invalidate();
            pin.setVisibility(preview!=null?View.VISIBLE:View.GONE);
            map.setVisibility(output!=null&&preview==null?View.VISIBLE:View.GONE);
            atari.setVisibility(output!=null&&preview==null?View.VISIBLE:View.GONE);
            ((View)map.getParent()).setVisibility(output!=null||preview!=null?View.VISIBLE:View.GONE);
        }

        void showCandidate(int i) {
            if(output==null||i<0||i>=visibleLines.size()||preview!=null)return;
            PositionAnalysis.Variation line=visibleLines.get(i);
            try {
                preview=node.record().variation(node.ply,line.moves);
                previewLine=line;previewIndex=1;
                replay.candidatePoints=new int[0];candidates.setVisibility(View.GONE);replay.atari=null;replay.ownership=null;replay.playedSuggestion=-1;
                redraw();
            } catch(IllegalArgumentException ex) {
                Toast.makeText(MainActivity.this,"Не удалось открыть линию",Toast.LENGTH_SHORT).show();
            }
        }

        void pinPreview() {
            if(preview==null)return;
            ReviewTree.Node start=node;
            try {
                ReviewTree draft=ReviewTree.restore(record,tree.serialize());
                ReviewTree.Node[] added=new ReviewTree.Node[previewLine.moves.size()];
                ReviewTree.Node n=draft.node(start.id);
                for(int i=0;i<added.length;i++) {n=draft.play(n,previewLine.moves.get(i)); added[i]=n;}
                tree=draft;persist();
                go(added[Math.max(0,previewIndex-1)]);
            } catch(IllegalArgumentException ex) {
                Toast.makeText(MainActivity.this,"Линия не соответствует правилам партии",Toast.LENGTH_SHORT).show();
            }
        }

        void analyze(boolean playedMode) {
            if(!finished||preview!=null)return;
            stopChart();clearCoach();edit=false;
            final ReviewTree.Node target=node;
            final GameRecord line=target.record();
            final int turn=playedMode?target.ply-1:target.ply;
            final int played=playedMode?target.point:-1;
            if(turn<0) return;
            PositionAnalysis task=new PositionAnalysis();
            coachTask=task;
            explanation.setText(playedMode?"KataGo проверяет сыгранный ход…":"KataGo анализирует позицию…");
            explanation.setVisibility(View.VISIBLE);redraw();
            reviewWorker.execute(()->{
                try {
                    PositionAnalysis.Result result=task.run(engineFile(),getFilesDir(),asset("analysis.cfg"),asset(MAIN),line,turn,played);
                    String note=CoachText.describe(line.position(turn),(turn&1)==0,result.best,result.played,played);
                    ui.post(()->{
                        if(ended||coachTask!=task||node!=target)return;
                        coachTask=null;
                        explanation.setText((playedMode?"До хода "+CoachText.vertex(played)+" · ":"")+
                            blackLead(result.blackScoreLead)+"\n"+note);
                        if(!playedMode) {
                            output=result;
                            for(PositionAnalysis.Variation candidate:result.variations) {
                                if(candidate.candidate.visits<4)continue;
                                int i=visibleLines.size();visibleLines.add(candidate);
                                Button select=compact(candidates,((char)('A'+i))+" "+CoachText.vertex(candidate.candidate.point));
                                select.setOnClickListener(v->showCandidate(i));
                            }
                            replay.candidatePoints=new int[visibleLines.size()];
                            for(int i=0;i<visibleLines.size();i++) replay.candidatePoints[i]=visibleLines.get(i).candidate.point;
                            candidates.setVisibility(visibleLines.isEmpty()?View.GONE:View.VISIBLE);
                        }
                        redraw();
                        if(graphOpen&&!graphReady) startChart();
                    });
                } catch(Exception ex) {
                    ui.post(()->{
                        if(ended||coachTask!=task)return;
                        coachTask=null;explanation.setText("Разбор недоступен: "+ex.getMessage());redraw();
                        if(graphOpen&&!graphReady) startChart();
                    });
                } finally {task.close();}
            });
        }

        void startChart() {
            if(!finished||graphReady||graphTask!=null||coachTask!=null||ended)return;
            PositionAnalysis task=new PositionAnalysis();
            graphTask=task; graphStatus.setText("KataGo считает график…");
            reviewWorker.execute(()->{
                try {
                    task.runGraph(engineFile(),getFilesDir(),asset("analysis.cfg"),asset(MAIN),record,p->
                        ui.post(()->{
                            if(!ended&&graphTask==task)chart.accept(p);
                        }));
                    ui.post(()->{
                        if(ended||graphTask!=task)return;
                        graphTask=null; graphReady=true;
                        graphStatus.setText(chart.winrate?"Шанс победы чёрных · быстрый расчёт":"Перевес чёрных в очках · быстрый расчёт");
                    });
                } catch(Exception ex) {
                    ui.post(()->{
                        if(ended||graphTask!=task)return;
                        graphTask=null;graphStatus.setText("График не рассчитан. Сверните и откройте снова.");
                    });
                } finally {task.close();}
            });
        }

        void stopChart() {
            if(graphTask!=null){graphTask.close();graphTask=null;}
        }
    }

    private File engineFile(){return new File(getApplicationInfo().nativeLibraryDir,"libkatago.so");}
    private static String blackLead(double value) {
        return Double.isFinite(value)?String.format(Locale.ROOT,"Примерно %s +%.1f очка",value>=0?"чёрные":"белые",Math.abs(value)):"Оценка недоступна";
    }
    private TextView caption(int size) {
        TextView view=new TextView(this); view.setGravity(Gravity.CENTER);view.setTextSize(size);return view;
    }

    private Button compact(LinearLayout row,String label) {
        Button b=reviewButton(row,label);b.setAllCaps(false);b.setMinHeight(dp(42));b.setMinimumHeight(dp(42));
        b.setPadding(dp(2),0,dp(2),0);return b;
    }

    private final class ReviewChart extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final double[] score,wins;
        final java.util.function.IntConsumer select;
        int cursor=-1; boolean winrate;
        ReviewChart(int max,java.util.function.IntConsumer select) {
            super(MainActivity.this);this.select=select;
            score=new double[max+1];wins=new double[max+1];
            Arrays.fill(score,Double.NaN);Arrays.fill(wins,Double.NaN);
            setContentDescription("График партии. Для перехода по ходам доступны стрелки.");
        }
        void accept(PositionAnalysis.GraphPoint p) {
            if(p.ply>=0&&p.ply<score.length){score[p.ply]=p.blackScoreLead;wins[p.ply]=p.blackWinrate;invalidate();}
        }
        float x(int i){return dp(8)+i*(getWidth()-2f*dp(8))/Math.max(1,score.length-1);}
        @Override protected void onDraw(Canvas canvas){
            float center=getHeight()/2f, span=Math.max(1,center-dp(4));
            paint.setColor(0xff5d645b);paint.setStrokeWidth(dp(1));canvas.drawLine(x(0),center,x(score.length-1),center,paint);
            if(cursor>=0){paint.setColor(0xffd7ac67);canvas.drawLine(x(cursor),0,x(cursor),getHeight(),paint);}
            double[] data=winrate?wins:score;double scale=winrate?.5:5;
            if(!winrate)for(double v:data)if(Double.isFinite(v))scale=Math.max(scale,Math.abs(v));
            paint.setColor(0xff8ac4a0);paint.setStrokeWidth(dp(2));
            float prev=0;
            for(int i=0;i<data.length;i++) {
                if(!Double.isFinite(data[i]))continue;
                float y=center-(float)((data[i]-(winrate?.5:0))/scale)*span;
                if(i>0&&Double.isFinite(data[i-1]))canvas.drawLine(x(i-1),prev,x(i),y,paint);
                canvas.drawCircle(x(i),y,dp(2),paint);prev=y;
            }
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if(e.getAction()==MotionEvent.ACTION_DOWN)return true;
            if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_MOVE){
                int i=Math.round((e.getX()-x(0))*(score.length-1)/Math.max(1,x(score.length-1)-x(0)));
                select.accept(Math.min(score.length-1,Math.max(0,i)));
                if(e.getAction()==MotionEvent.ACTION_UP)performClick();
            }
            return true;
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }

    private Button reviewButton(LinearLayout row,String label) {
        Button b=new Button(this); b.setText(label); b.setMinWidth(0);
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1)); return b;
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
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=EXPORT_SGF) return;
        String sgf=pendingSgf; pendingSgf=null;
        if(result!=RESULT_OK || data==null || data.getData()==null || sgf==null) return;
        try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")) {
            if(out==null) throw new IOException("Нет потока записи");
            out.write(sgf.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Toast.makeText(this,"SGF сохранён",Toast.LENGTH_SHORT).show();
        } catch(IOException|SecurityException ex) {
            Toast.makeText(this,"Не удалось сохранить SGF: "+ex.getMessage(),Toast.LENGTH_LONG).show();
        }
    }

    private void applyAppearance(Goban target) {
        target.setTheme(prefs.getInt("boardTheme",Goban.THEME_LIGHT));
        target.setShowCoordinates(prefs.getBoolean("boardCoordinates",false));
        target.setShowMoveNumbers(prefs.getBoolean("boardMoveNumbers",false));
        target.setNaturalStoneOffsets(prefs.getBoolean("naturalStones",true));
    }

    private void restoreLiveNumbers(List<Integer> history) {
        Arrays.fill(liveNumbers,0);
        for(int i=0;i<history.size();i++) {
            int p=history.get(i);
            if(p>=0&&p<GameRecord.PASS)liveNumbers[p]=i+1;
        }
        board.setMoveNumbers(liveNumbers);
    }

    private void playStoneSound(int point) {
        if(point<0||point>=GameRecord.PASS||!prefs.getBoolean("stoneSound",false))return;
        if(stoneSound==null)stoneSound=new StoneSound(this);
        stoneSound.play(prefs.getInt("stoneVolume",50)/100f);
    }

    private void settings() {
        ScrollView scroll=new ScrollView(this);
        LinearLayout controls=new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL); controls.setPadding(dp(16),dp(6),dp(16),dp(14));
        scroll.addView(controls);

        Goban sample=new Goban(this,p->{});
        int[] numbers=new int[GameRecord.PASS];
        int[] points={160,180,181,200,199,201,141,142,123,124,140,220,221,222};
        for(int i=0;i<points.length;i++) {
            sample.stones[points[i]]=(i&1)==0?'X':'O';numbers[points[i]]=i+1;
        }
        sample.last=points[points.length-1];
        sample.setMoveNumbers(numbers);
        sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        controls.addView(sample,new LinearLayout.LayoutParams(-1,dp(188)));
        applyAppearance(sample);
        sample.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->v.setContentDescription("Предпросмотр доски"));
        TextView themeStatus=caption(14);controls.addView(themeStatus);
        String[] names={"Светлое дерево","Орех","Контраст"};
        RadioGroup choices=new RadioGroup(this);controls.addView(choices);
        choices.setOrientation(RadioGroup.HORIZONTAL);
        for(int i=0;i<names.length;i++) {
            RadioButton choice=new RadioButton(this);
            choice.setId(View.generateViewId());choice.setText(names[i]);choice.setTextSize(13);
            choice.setMinHeight(dp(48));choice.setGravity(Gravity.CENTER_VERTICAL);
            choices.addView(choice,new RadioGroup.LayoutParams(0,-2,1));
        }
        int current=Math.max(0,Math.min(names.length-1,prefs.getInt("boardTheme",Goban.THEME_LIGHT)));
        choices.check(choices.getChildAt(current).getId());
        themeStatus.setText("Тема: "+names[current]);
        choices.setOnCheckedChangeListener((g,id)->{
            for(int i=0;i<names.length;i++) if(g.getChildAt(i).getId()==id) {
                prefs.edit().putInt("boardTheme",i).apply();
                applyAppearance(sample);applyAppearance(board);
                themeStatus.setText("Тема: "+names[i]);break;
            }
        });
        settingsHeading(controls,"Отображение");
        appearanceToggle(controls,"Координаты","boardCoordinates",false,()->{
            applyAppearance(sample);applyAppearance(board);
        });
        appearanceToggle(controls,"Номера ходов","boardMoveNumbers",false,()->{
            applyAppearance(sample);applyAppearance(board);
        });
        appearanceToggle(controls,"Лёгкое смещение камней","naturalStones",true,()->{
            applyAppearance(sample);applyAppearance(board);
        });

        settingsHeading(controls,"Звук");
        TextView volumeLabel=new TextView(this);
        SeekBar volume=new SeekBar(this); volume.setMax(100);
        volume.setProgress(prefs.getInt("stoneVolume",50));
        volumeLabel.setText("Громкость: "+volume.getProgress()+"%");
        volume.setContentDescription("Громкость камней");
        CheckBox sound=appearanceToggle(controls,"Звук камней","stoneSound",false,()->{
            boolean enabled=prefs.getBoolean("stoneSound",false);
            volume.setEnabled(enabled);
            if(enabled)playStoneSound(0);
        });
        volume.setEnabled(sound.isChecked());
        controls.addView(volumeLabel);controls.addView(volume,new LinearLayout.LayoutParams(-1,dp(45)));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar v,int value,boolean user) {
                volumeLabel.setText("Громкость: "+value+"%");
                if(user&&!v.isPressed())prefs.edit().putInt("stoneVolume",value).apply();
            }
            public void onStartTrackingTouch(SeekBar v) {}
            public void onStopTrackingTouch(SeekBar v) {
                prefs.edit().putInt("stoneVolume",v.getProgress()).apply();
                playStoneSound(0);
            }
        });

        settingsHeading(controls,"Управление");
        appearanceToggle(controls,"Приближать и подтверждать ход","precision",true,()->{
            board.precision=prefs.getBoolean("precision",true);board.resetCamera();
        });
        appearanceToggle(controls,"Отдалять после хода","autoOut",true,()->board.autoOut=prefs.getBoolean("autoOut",true));
        appearanceToggle(controls,"Пауза перед ответом бота","pace",true,()->{});
        new AlertDialog.Builder(this).setTitle("Ввод и отображение").setView(scroll)
            .setPositiveButton("Готово",null).show();
    }

    private void settingsHeading(LinearLayout root,String title) {
        TextView heading=new TextView(this); heading.setText(title);heading.setTextSize(16);
        heading.setPadding(0,dp(8),0,0);root.addView(heading);
    }

    private CheckBox appearanceToggle(LinearLayout root,String label,String key,boolean defaultValue,Runnable apply) {
        CheckBox toggle=new CheckBox(this);toggle.setText(label);toggle.setMinHeight(dp(44));
        toggle.setChecked(prefs.getBoolean(key,defaultValue));
        toggle.setOnCheckedChangeListener((v,checked)->{
            prefs.edit().putBoolean(key,checked).apply();apply.run();
        });
        root.addView(toggle);return toggle;
    }

    private void newGameDialog() {
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(20),0,dp(20),0);
        List<String> ranks=new ArrayList<>();for(int k=20;k>=1;k--)ranks.add(k+"k");for(int d=1;d<=9;d++)ranks.add(d+"d");
        Spinner levels=new Spinner(this); levels.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,ranks));
        levels.setSelection(ranks.indexOf(rank));box.addView(levels);
        CheckBox white=new CheckBox(this);white.setText("Играть белыми");white.setChecked(!botWhite);box.addView(white);
        new AlertDialog.Builder(this).setTitle("Новая партия · ранг бота").setView(box)
            .setNegativeButton("Отмена",null).setPositiveButton("Начать",(d,w)->{
                turnClock(-1); rank=(String)levels.getSelectedItem();botWhite=!white.isChecked();
                resigned=false;
                moves.clear();restoreLiveNumbers(moves);Arrays.fill(elapsed,0);
                prefs.edit().putString("gameId",UUID.randomUUID().toString()).putString("history","").commit();
                save();start();
            }).show();
    }
    @Override public void onBackPressed() {
        if(board.cancelSelection()) return;
        if(focus){ focus=false;setFocus();return;}
        super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if(reviewScreen!=null)reviewScreen.dialog.dismiss();
        if(stoneSound!=null)stoneSound.close();
        stopEngine(); worker.shutdownNow(); ui.removeCallbacksAndMessages(null); super.onDestroy();
    }
}
