package org.gomasters.mobile;

import android.app.Activity;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class PuzzleScreen {
    private static final long REPLY_DELAY_MS=300, NEXT_DELAY_MS=1000;
    private final Activity activity;
    private final MobileScreens ui;
    private final Runnable home, picker;
    private final java.util.function.Supplier<View> navigation;
    private final java.util.function.Consumer<Goban> appearance;
    private final File archive;
    private final SharedPreferences progress;
    private final SharedPreferences attempts;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private List<PuzzleLibrary.Puzzle> bundled=Collections.emptyList();
    private CatalogIndex catalog=new CatalogIndex(Collections.emptyList(),Collections.emptyList());
    private boolean loaded, busy, library;
    private Exercise exercise;
    private String note="",rankFilter="",categoryFilter="";

    PuzzleScreen(Activity activity,MobileScreens ui,Runnable home,Runnable picker,
                 java.util.function.Supplier<View> navigation,java.util.function.Consumer<Goban> appearance,
                 SharedPreferences progress,SharedPreferences attempts) {
        this.activity=activity;this.ui=ui;this.home=home;this.picker=picker;
        this.navigation=navigation;
        this.appearance=appearance;
        archive=new File(activity.getFilesDir(),"puzzles.collection");
        this.progress=progress;
        this.attempts=attempts;
    }

    void hide() {library=false;leaveExercise();}
    void close() {hide();worker.shutdownNow();}
    int solvedCount() {
        int count=0;
        for(Object value:progress.getAll().values())if(Boolean.TRUE.equals(value))count++;
        return count;
    }

    int attemptedCount() {
        Set<String> ids=new HashSet<>(attempts.getAll().keySet());
        ids.addAll(progress.getAll().keySet());
        return ids.size();
    }

    void showLibrary() {
        leaveExercise();
        library=true;
        LinearLayout root=ui.page("Задачи",home);
        preload();
        if(catalog.cover!=null)addCover(root,catalog.cover);
        Set<String> ranks=catalog.ranks.keySet(),categories=catalog.categories.keySet();
        if(!rankFilter.isEmpty()&&!ranks.contains(rankFilter))rankFilter="";
        if(!categoryFilter.isEmpty()&&!categories.contains(categoryFilter))categoryFilter="";
        ui.section(root,"Выберите ранг и раздел");
        addFilter(root,ranks,rankFilter,"Все ранги",false);
        addFilter(root,categories,categoryFilter,"Все разделы",true);
        List<PuzzleLibrary.Puzzle> all=catalog.matching(rankFilter,categoryFilter);
        Map<String,?> solved=progress.getAll();
        List<PuzzleLibrary.Puzzle> unsolved=new ArrayList<>(all);
        unsolved.removeIf(p->Boolean.TRUE.equals(solved.get(p.id)));
        List<PuzzleLibrary.Puzzle> queue=unsolved.isEmpty()?all:unsolved;
        ui.detail(root,catalog.all.isEmpty()?(busy?"Загружаем задачи…":"Загрузите архив задач."):
            all.isEmpty()?"Для выбранных фильтров задач нет.":
            "Доступно задач: "+all.size()+"  ·  Решено: "+(all.size()-unsolved.size()));
        Button start=ui.button("Решать",true,()->solve(queue,0));
        start.setEnabled(!queue.isEmpty());
        start.setAlpha(start.isEnabled()?1f:.5f);
        ui.add(root,start,-2,14);
        if(!note.isEmpty())ui.detail(root,note);
        Button importButton=ui.button(!archive.isFile()?"Импортировать архив задач":"Заменить архив задач",
            false,()->{
                if(!archive.isFile())picker.run();
                else ui.dialog("Заменить архив задач?")
                    .message("Решения сохранены для задач, которые снова появятся в архиве.")
                    .button("Отмена",false,null).button("Выбрать файл",true,picker).show();
            });
        importButton.setEnabled(!busy);
        ui.add(root,importButton,-2,16);
    }

    private void addCover(LinearLayout root,PuzzleLibrary.Puzzle cover) {
        LinearLayout header=new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(ui.surface(false));
        header.setPadding(ui.dp(12),ui.dp(8),ui.dp(8),ui.dp(8));
        LinearLayout labels=ui.column();
        String category=categoryLabel(cover.category);
        labels.addView(ui.text(category.isEmpty()?cover.title:category,20,MobileScreens.TEXT,true));
        if(!cover.rank.isEmpty())labels.addView(ui.text("Ранг "+cover.rank,14,MobileScreens.GOLD,false));
        header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        Goban diagram=new Goban(activity,cover.size,p->{});
        diagram.stones=cover.position.clone();
        appearance.accept(diagram);
        diagram.setEnabled(false);
        diagram.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(diagram,new LinearLayout.LayoutParams(ui.dp(125),ui.dp(125)));
        ui.add(root,header,-2,10);
    }

    private void addFilter(LinearLayout root,Set<String> values,String selected,String all,boolean category) {
        List<String> options=new ArrayList<>(values);
        options.add(0,"");
        String[] labels=new String[options.size()];
        labels[0]=all;
        for(int i=1;i<labels.length;i++)labels[i]=category?categoryLabel(options.get(i)):options.get(i);
        String title=category?"Раздел":"Ранг";
        ui.detail(root,title);
        Button filter=ui.button(labels[options.indexOf(selected)],false,()->
            ui.choose(title,labels,options.indexOf(selected),index->{
                if(category)categoryFilter=options.get(index);else rankFilter=options.get(index);
                showLibrary();
            }));
        filter.setEnabled(!values.isEmpty());
        ui.add(root,filter,-2,4);
    }

    private static String categoryLabel(String category) {
        switch(category) {
            case "life and death":return "Жизнь и смерть";
            case "tesuji":return "Тэсудзи";
            case "opening":
            case "fuseki":return "Фусэки";
            case "endgame":return "Ёсэ";
            case "joseki":return "Дзёсэки";
            case "capturing race":return "Сэмэай";
            case "elementary":return "Основы";
            case "best move":return "Лучший ход";
            default:return category;
        }
    }

    private byte[] read(InputStream in) throws IOException {
        if(in==null)throw new IOException("Файл недоступен");
        try(InputStream source=in){return PuzzleLibrary.bounded(source,PuzzleLibrary.ARCHIVE_LIMIT);}
    }

    void preload() {
        if(!loaded&&!busy) {
            loaded=true;
            loadCollections();
        }
    }

    private void loadCollections() {
        busy=true;
        worker.execute(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            List<PuzzleLibrary.Puzzle> tasks=Collections.emptyList();
            String message="";
            try(InputStream source=activity.getAssets().open(PuzzleCatalog.ASSET)) {
                tasks=PuzzleCatalog.read(source);
            } catch(IOException|IllegalArgumentException ex) {message="Встроенный архив задач не открылся";}
            List<PuzzleLibrary.Puzzle> builtIn=tasks;
            CatalogIndex builtInIndex=new CatalogIndex(builtIn,Collections.emptyList());
            boolean hasStoredArchive=archive.isFile();
            String bundledMessage=message;
            activity.runOnUiThread(()->{
                if(activity.isDestroyed())return;
                bundled=builtIn;
                catalog=builtInIndex;
                busy=hasStoredArchive;
                note=bundledMessage;
                if(library)showLibrary();
            });
            if(!hasStoredArchive)return;
            try {
                loaded(new CatalogIndex(builtIn,readStoredArchive()),bundledMessage);
            } catch(IOException|IllegalArgumentException ex) {loaded(null,"Архив задач не открылся");}
        });
    }

    void importArchive(Uri uri) {
        if(busy)return;
        loaded=true;
        busy=true;
        note="";
        showLibrary();
        worker.execute(()->{
            try {
                byte[] data=read(activity.getContentResolver().openInputStream(uri));
                List<PuzzleLibrary.Puzzle> puzzles=PuzzleLibrary.read(data);
                storeArchive(puzzles);
                loaded(new CatalogIndex(bundled,puzzles),"Загружено задач: "+puzzles.size());
            } catch(IOException|IllegalArgumentException|SecurityException ex) {
                loaded(null,"Не удалось импортировать: "+ex.getMessage());
            }
        });
    }

    private List<PuzzleLibrary.Puzzle> readStoredArchive() throws IOException {
        try(InputStream source=new BufferedInputStream(new FileInputStream(archive))) {
            if(PuzzleCatalog.identified(source))return PuzzleCatalog.read(source);
            List<PuzzleLibrary.Puzzle> puzzles=PuzzleLibrary.read(PuzzleLibrary.bounded(source,PuzzleLibrary.ARCHIVE_LIMIT));
            try {storeArchive(puzzles);}
            catch(IOException ex) {android.util.Log.w("GoMasters","Could not update puzzle storage",ex);}
            return puzzles;
        }
    }

    private void storeArchive(List<PuzzleLibrary.Puzzle> puzzles) throws IOException {
        File temporary=File.createTempFile("puzzles-",".part",activity.getFilesDir());
        try {
            try(OutputStream out=new FileOutputStream(temporary)) {PuzzleCatalog.write(out,puzzles);}
            Files.move(temporary.toPath(),archive.toPath(),StandardCopyOption.REPLACE_EXISTING);
        } finally {temporary.delete();}
    }

    private void loaded(CatalogIndex updated,String message) {
        activity.runOnUiThread(()->{
            busy=false;
            if(activity.isDestroyed())return;
            if(updated!=null)catalog=updated;
            note=message;
            if(library)showLibrary();
        });
    }

    private static final class CatalogIndex {
        final List<PuzzleLibrary.Puzzle> all;
        final Map<String,List<PuzzleLibrary.Puzzle>> ranks=new TreeMap<>(
            Comparator.comparingInt(PuzzleLibrary::rankOrder).thenComparing(Comparator.naturalOrder()));
        final Map<String,List<PuzzleLibrary.Puzzle>> categories=new TreeMap<>();
        final PuzzleLibrary.Puzzle cover;

        CatalogIndex(List<PuzzleLibrary.Puzzle> bundled,List<PuzzleLibrary.Puzzle> imported) {
            Map<String,PuzzleLibrary.Puzzle> unique=new LinkedHashMap<>();
            for(PuzzleLibrary.Puzzle puzzle:bundled)unique.putIfAbsent(puzzle.id,puzzle);
            for(PuzzleLibrary.Puzzle puzzle:imported)unique.putIfAbsent(puzzle.id,puzzle);
            all=new ArrayList<>(unique.values());
            PuzzleLibrary.Puzzle first=all.isEmpty()?null:all.get(0);
            for(PuzzleLibrary.Puzzle puzzle:all) {
                if("Задача №1000".equals(puzzle.title)&&!"Задача №1000".equals(first.title))first=puzzle;
                if(!puzzle.rank.isEmpty())ranks.computeIfAbsent(puzzle.rank,key->new ArrayList<>()).add(puzzle);
                if(!puzzle.category.isEmpty())
                    categories.computeIfAbsent(puzzle.category,key->new ArrayList<>()).add(puzzle);
            }
            cover=first;
        }

        List<PuzzleLibrary.Puzzle> matching(String rank,String category) {
            if(rank.isEmpty())return category.isEmpty()?all:categories.get(category);
            List<PuzzleLibrary.Puzzle> atRank=ranks.get(rank);
            if(category.isEmpty())return atRank;
            List<PuzzleLibrary.Puzzle> selected=new ArrayList<>();
            for(PuzzleLibrary.Puzzle puzzle:atRank)
                if(category.equals(puzzle.category))selected.add(puzzle);
            return selected;
        }
    }

    private void solve(List<PuzzleLibrary.Puzzle> tasks,int index) {
        leaveExercise();
        library=false;
        exercise=new Exercise(tasks,index);
        activity.setContentView(exercise.build());
        MobileScreens.fullScreen(activity.getWindow(),true);
    }

    boolean solving() {return exercise!=null;}

    boolean backToFilters() {
        if(exercise==null)return false;
        showLibrary();
        return true;
    }

    private void leaveExercise() {
        if(exercise==null)return;
        exercise.cancelPending();
        exercise=null;
        MobileScreens.fullScreen(activity.getWindow(),ui.wide());
    }

    private final class Exercise {
        final PuzzleLibrary.Puzzle puzzle;
        final List<PuzzleLibrary.Puzzle> tasks;
        final int index;
        final String playerTurn;
        List<List<PuzzleLibrary.Move>> lines;
        LinearLayout root;
        Goban board;
        TextView turn,message;
        Button pass;
        Runnable pending;
        int ply;

        Exercise(List<PuzzleLibrary.Puzzle> tasks,int index) {
            this.tasks=tasks;this.index=index;this.puzzle=tasks.get(index);
            playerTurn=puzzle.color=='X'?"Ход чёрных":"Ход белых";
        }

        LinearLayout build() {
            root=ui.column();
            LinearLayout top=ui.column(),content=ui.column();
            top.setPadding(ui.dp(14),ui.dp(7),ui.dp(14),ui.dp(6));
            content.setPadding(ui.dp(14),0,ui.dp(14),ui.dp(8));
            TextView brand=ui.text("Koyo Go",23,MobileScreens.GOLD,true);
            brand.setGravity(Gravity.CENTER);
            ui.add(top,brand,-2,0);
            LinearLayout header=new LinearLayout(activity);
            header.setGravity(Gravity.CENTER_VERTICAL);
            Button back=ui.button("‹",false,PuzzleScreen.this::showLibrary);
            back.setContentDescription("К фильтрам задач");
            header.addView(back,new LinearLayout.LayoutParams(ui.dp(48),-2));
            LinearLayout info=ui.column();
            LinearLayout.LayoutParams infoSlot=new LinearLayout.LayoutParams(0,-2,1);
            infoSlot.leftMargin=ui.dp(12);
            header.addView(info,infoSlot);
            TextView title=ui.text(puzzle.title,21,MobileScreens.TEXT,true);
            title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            info.addView(title);
            String category=categoryLabel(puzzle.category);
            if(!category.isEmpty()||!puzzle.rank.isEmpty())
                info.addView(ui.text(category+(category.isEmpty()||puzzle.rank.isEmpty()?"":"  ·  ")+puzzle.rank,
                    14,MobileScreens.GOLD,false));
            ui.add(top,header,-2,6);
            turn=ui.text("",16,MobileScreens.GOLD,true);
            turn.setGravity(Gravity.CENTER);
            ui.add(top,turn,-2,6);
            board=new Goban(activity,puzzle.size,this::tryMove);
            board.setPlayer(puzzle.color=='X');
            board.precision=false;
            appearance.accept(board);
            LinearLayout controls=new LinearLayout(activity);
            if(index+1<tasks.size())addControl(controls,"Следующая задача",true,2.2f,()->solve(tasks,index+1));
            if(index>0)addControl(controls,"Назад",false,1,()->solve(tasks,index-1));
            addControl(controls,"Сброс",false,1,this::reset);
            if(puzzle.solutions.stream().anyMatch(this::canPass))
                pass=addControl(controls,"Пас",false,.8f,()->tryMove(puzzle.size*puzzle.size));
            ui.add(content,controls,-2,4);
            LinearLayout feedback=ui.column();
            feedback.setBackground(ui.surface(false));
            feedback.setPadding(ui.dp(12),ui.dp(7),ui.dp(12),ui.dp(7));
            message=ui.text("",15,MobileScreens.TEXT,true);
            message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            feedback.addView(message);
            TextView instruction=ui.text(puzzle.instruction,14,MobileScreens.TEXT,false);
            instruction.setMaxLines(3);
            instruction.setEllipsize(android.text.TextUtils.TruncateAt.END);
            instruction.setOnClickListener(v->{
                if(instruction.getLineCount()>=3||instruction.getMaxLines()>3)
                    instruction.setMaxLines(instruction.getMaxLines()==3?8:3);
            });
            feedback.addView(instruction);
            ui.add(content,feedback,-2,7);
            LinearLayout below=ui.column();
            below.addView(content);
            View tabs=navigation.get();
            below.addView(tabs);
            BoardFrame frame=new BoardFrame(activity,top,board,BoardFrame.scrolling(below));
            // The side panel has no room for the brand and tabs. The back button leads to them.
            frame.onShape(wide->{
                brand.setVisibility(wide?View.GONE:View.VISIBLE);
                tabs.setVisibility(wide?View.GONE:View.VISIBLE);
            });
            root.addView(frame,new LinearLayout.LayoutParams(-1,-1));
            reset();
            return root;
        }

        private boolean canPass(List<PuzzleLibrary.Move> line) {
            for(int i=0;i<line.size();i+=2)if(line.get(i).point==puzzle.size*puzzle.size)return true;
            return false;
        }

        private Button addControl(LinearLayout row,String label,boolean primary,float weight,Runnable action) {
            Button button=ui.button(label,primary,action);
            button.setTextSize(14);button.setPadding(ui.dp(4),ui.dp(6),ui.dp(4),ui.dp(6));
            LinearLayout.LayoutParams slot=new LinearLayout.LayoutParams(0,-2,weight);
            if(row.getChildCount()>0)slot.leftMargin=ui.dp(5);
            row.addView(button,slot);
            return button;
        }

        void cancelPending() {
            if(pending!=null){root.removeCallbacks(pending);pending=null;}
        }

        private void schedule(long delay,Runnable action) {
            pending=()->{
                pending=null;
                if(exercise==this)action.run();
            };
            root.postDelayed(pending,delay);
        }

        private void status(String text,int color) {
            message.setTextColor(color);message.setText(text);
            message.setVisibility(text.isEmpty()?View.INVISIBLE:View.VISIBLE);
        }

        private void acceptMoves(boolean accept) {
            board.active=accept;
            if(pass!=null)pass.setEnabled(accept);
        }

        void reset() {
            cancelPending();
            lines=puzzle.solutions;
            ply=0;
            board.stones=puzzle.position.clone();
            board.moveCount=0;board.last=-1;board.resetCamera();
            turn.setText(playerTurn);
            status("",MobileScreens.TEXT);
            acceptMoves(true);
        }

        private void tryMove(int point) {
            if(!board.active)return;
            if(!attempts.contains(puzzle.id))attempts.edit().putBoolean(puzzle.id,true).apply();
            List<List<PuzzleLibrary.Move>> matches=new ArrayList<>();
            for(List<PuzzleLibrary.Move> line:lines) {
                if(line.size()>ply&&line.get(ply).point==point)matches.add(line);
            }
            if(matches.isEmpty()) {
                status("Неправильно. Попробуйте другой ход",0xfff49b8c);
                return;
            }
            lines=matches;
            apply(lines.get(0).get(ply));
            if(solved())return;
            PuzzleLibrary.Move reply=lines.get(0).get(ply);
            acceptMoves(false);
            turn.setText("Ответ соперника");
            status("",MobileScreens.TEXT);
            schedule(REPLY_DELAY_MS,()->{
                apply(reply);
                lines.removeIf(line->line.size()<ply||line.get(ply-1).point!=reply.point);
                if(solved())return;
                turn.setText(playerTurn);
                status("Верный ход. Найдите продолжение",MobileScreens.GOLD);
                acceptMoves(true);
            });
        }

        private void apply(PuzzleLibrary.Move move) {
            if(move.point<board.stones.length) GameRecord.applyStone(board.stones,puzzle.size,move.point,move.color);
            board.last=move.point;board.moveCount=++ply;
            board.drop(move.point);
            board.describe();board.invalidate();
        }

        private boolean solved() {
            for(List<PuzzleLibrary.Move> line:lines) {
                if(line.size()==ply) {
                    progress.edit().putBoolean(puzzle.id,true).apply();
                    acceptMoves(false);
                    turn.setText("Задача решена");
                    boolean hasNext=index+1<tasks.size();
                    status(hasNext?"Правильно!":"Правильно! Тренировка завершена",0xffa8d5ab);
                    if(hasNext)schedule(NEXT_DELAY_MS,()->solve(tasks,index+1));
                    return true;
                }
            }
            return false;
        }
    }
}
