package org.gomasters.mobile;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Reads the novel: a place, the one who speaks in front of it, one paragraph at a time, choices, the form of the school, tables and the way to the board. */
final class NovelScreen {
    interface Host {
        /** Opens the board. Everything else on the screen is replaced. */
        void play(StoryGame game,Novel novel,NovelArt art);
        void home();
        Goban board(int size,java.util.function.IntConsumer action);
    }

    /** A finger that hurries through the text must not choose what appears under it. */
    private static final long GUARD_MS=350;
    private static final int LOG_SCENES=6;

    private final Activity activity;
    private final MobileScreens screens;
    private final SharedPreferences prefs;
    private final Supplier<String> source;
    private final ClubMember member;
    private final Host host;
    private final NovelArt art;
    private CompletableFuture<Novel> loading;
    private Novel novel;
    private NovelClubScreen club;
    /** Titles of the scenes that were just skipped. */
    private List<String> skipped=Collections.emptyList();
    /** Size of the memory of read texts that is on the disk. */
    private int remembered=-1;
    private Layout root;
    private Stage stage;
    private LinearLayout card;
    private ScrollView scroll;
    private TextView title;
    private List<Novel.Step> steps;
    private long shownAt;
    /** The paragraph that is being written, or null. */
    private MobileScreens.Typing typing;
    /** The next paragraph is new. One that was on the screen before appears at once. */
    private boolean fresh;
    private boolean visible;

    NovelScreen(Activity activity,MobileScreens screens,SharedPreferences prefs,Supplier<String> source,ClubMember member,Host host) {
        this.activity=activity;this.screens=screens;this.prefs=prefs;this.source=source;this.member=member;this.host=host;
        art=new NovelArt(activity);
    }

    // ---- The saved reading ----

    private static String marks(Set<Integer> texts) {
        StringBuilder result=new StringBuilder();
        for(int mark:texts)result.append(result.length()>0?",":"").append(Integer.toString(mark,36));
        return result.toString();
    }

    private void readMarks(String key,Set<Integer> texts) {
        for(String mark:prefs.getString(key,"").split(","))
            try {if(!mark.isEmpty())texts.add(Integer.parseInt(mark,36));}
            catch(NumberFormatException ignored) {}
    }

    private void restore(Novel book) {
        readMarks("readBefore",book.old);readMarks("readNow",book.now);
        Novel.Card form=book.card;
        boolean asked=prefs.contains("name");
        form.name=prefs.getString("name",member.joined()?member.name():"");
        form.rank=asked?prefs.getString("rank",""):member.joined()?member.rank():"";
        if(Novel.rankStep(form.rank)==null)form.rank="";
        form.style=prefs.getString("style","none");form.bird=prefs.getString("bird","");
        String path=prefs.getString("path","");
        if(path.isEmpty())return;
        if(!book.restore(Arrays.asList(path.split(",")),prefs.getInt("seed",0),prefs.getInt("step",0))) {
            // Keep what cannot be read instead of writing over it.
            prefs.edit().putString("unread",path).apply();
            android.util.Log.w("GoMasters","The saved path does not fit the book");
            return;
        }
        for(String result:prefs.getString("played","").split(",")) {
            String[] part=result.split(":");
            if(part.length<2||!book.history.contains(part[0]))continue;
            try {book.played.put(part[0],Novel.Outcome.valueOf(part[1]));}
            catch(IllegalArgumentException ignored) {}
        }
        book.club.decode(prefs.getString("club",""));
        book.club.forgetAfter(book.history.size());
    }

    private SharedPreferences.Editor saved() {
        StringBuilder played=new StringBuilder();
        for(Map.Entry<String,Novel.Outcome> game:novel.played.entrySet())
            played.append(played.length()>0?",":"").append(game.getKey()).append(':').append(game.getValue().name());
        SharedPreferences.Editor edit=prefs.edit();
        int marks=novel.old.size()*100_003+novel.now.size();
        if(marks!=remembered)edit.putString("readBefore",marks(novel.old)).putString("readNow",marks(novel.now));
        remembered=marks;
        return edit.putString("club",novel.club.encode()).putString("path",String.join(",",novel.history)).putInt("seed",novel.seed).putInt("step",novel.step)
            .putString("played",played.toString()).putString("book",novel.version());
    }

    void save(StoryGame game) {prefs.edit().putString("match",game.encode()).apply();}

    /** The result and the next scene are written together with the end of the game, so it cannot be played twice. */
    void finished(StoryGame game,String result) {
        if(game.game.person!=null) {club.finished(game,result);return;}
        novel.finish(Novel.outcome(result,game.black));
        saved().remove("match").commit();
    }

    // ---- Showing ----

    void show() {
        visible=true;
        if(novel!=null) {reopen();return;}
        LinearLayout page=screens.page("История",this::leave);
        screens.detail(page,"Открываем книгу…");
        if(loading==null)loading=CompletableFuture.supplyAsync(()->new Novel(source.get()));
        loading.whenComplete((book,error)->activity.runOnUiThread(()->{
            if(activity.isDestroyed())return;
            if(error!=null) {
                android.util.Log.e("GoMasters","The novel does not open",error);
                loading=null;
                if(visible)screens.detail(page,"Не удалось открыть книгу. Переустановите приложение, прочитанное сохранится.");
                return;
            }
            if(novel==null) {
                novel=book;restore(novel);
                club=new NovelClubScreen(activity,screens,prefs,novel,art,new NovelClubScreen.Host() {
                    @Override public Goban board(int size,java.util.function.IntConsumer action) {return host.board(size,action);}
                    @Override public void play(StoryGame game) {NovelScreen.this.save(game);host.play(game,novel,art);}
                    @Override public SharedPreferences.Editor saved() {return NovelScreen.this.saved();}
                    @Override public void story() {build();}
                });
            }
            if(visible)reopen();
        }));
    }

    private void reopen() {if(!club.resume())build();}

    void hide() {visible=false;quiet();}

    private void quiet() {
        if(typing!=null)typing.stop();
        typing=null;
    }

    void close() {art.close();}

    private void leave() {
        visible=false;
        host.home();
    }

    private void build() {
        root=new Layout(activity);
        stage=new Stage(activity);
        stage.setOnClickListener(v->next());
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(stage);
        card=screens.column();
        scroll=new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout fill=new FrameLayout(activity);
        fill.addView(card,new FrameLayout.LayoutParams(-1,-2));
        fill.setOnClickListener(v->next());
        scroll.addView(fill);
        FrameLayout panel=new FrameLayout(activity);
        panel.setBackground(screens.soft(0xff2b3b49,0xff1e2a37,0x66ffe0b0,Layout.ROUND));
        int side=screens.dp(18);
        panel.setPadding(side,screens.dp(14),side,screens.dp(12));
        panel.setMinimumHeight(screens.dp(Layout.LOW));
        panel.addView(scroll,new FrameLayout.LayoutParams(-1,-2));
        root.addView(panel);
        LinearLayout top=new LinearLayout(activity);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(screens.dp(6),screens.dp(4),screens.dp(6),0);
        top.addView(corner("‹","На шаг назад",this::back),new LinearLayout.LayoutParams(screens.dp(48),screens.dp(48)));
        title=screens.text("",18,MobileScreens.TEXT,true);
        title.setGravity(Gravity.CENTER);title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(corner("⋮","Меню новеллы",this::menu),new LinearLayout.LayoutParams(screens.dp(48),screens.dp(48)));
        root.addView(top);
        activity.setContentView(root);
        // The place in the book is always saved, so the button of the phone may simply leave.
        screens.backTo(this::leave);
        steps=novel.steps();
        fresh=novel.step==0&&novel.history.size()==1;
        render();
    }

    private TextView corner(String sign,String name,Runnable action) {
        TextView view=screens.text(sign,27,MobileScreens.TEXT,true);
        view.setGravity(Gravity.CENTER);
        view.setBackground(screens.soft(0xcc2b3b49,0xcc1e2a37,0x55ffe0b0,14));
        view.setContentDescription(name);
        view.setOnClickListener(v->action.run());
        return view;
    }

    private boolean last() {return novel.step>=steps.size()-1;}

    private void next() {
        if(typing!=null) {typing.finish();return;}
        if(last())return;
        novel.step++;
        fresh=true;
        saved().apply();
        render();
    }

    private void go(String to) {
        novel.go(to);skipped=Collections.emptyList();fresh=true;
        steps=novel.steps();
        saved().apply();
        render();
    }

    private void back() {
        if(!novel.back()) {leave();return;}
        skipped=Collections.emptyList();
        steps=novel.steps();
        saved().apply();
        render();
    }

    private void skip() {
        skipped=novel.skip();fresh=true;
        steps=novel.steps();
        saved().apply();
        render();
    }

    private void whole() {
        novel.showWhole();fresh=true;
        steps=novel.steps();
        saved().apply();
        render();
    }

    private void render() {
        quiet();
        boolean write=fresh;
        fresh=false;
        shownAt=SystemClock.uptimeMillis();
        novel.step=Math.max(0,Math.min(novel.step,steps.size()-1));
        Novel.Step step=steps.get(novel.step);
        title.setText(novel.title());
        List<String> names=pictures(step);
        art.load(names,images->{
            if(steps!=null&&novel.step<steps.size()&&steps.get(novel.step)==step)stage.show(step,images);
        });
        if(!last())art.prepare(pictures(steps.get(novel.step+1)));
        card.removeAllViews();
        TextView line=null;
        switch(step.kind) {
            case TEXT:line=text(step);break;
            case CARD:form();break;
            case CUP:cup();break;
            case SEASON:season();break;
        }
        boolean again=novel.step==0&&again();
        if(last())ending();
        else if(step.kind!=Novel.Kind.TEXT)button("Дальше",step.kind!=Novel.Kind.CARD,this::next);
        boolean things=!step.props.isEmpty()||step.seen!=null;
        root.beside(things||again||step.kind!=Novel.Kind.TEXT||last()&&(novel.game()!=null||novel.choices().size()>1||novel.club.fair()||novel.club.evening()!=null));
        scroll.scrollTo(0,0);
        if(line!=null&&write)write(line,step.text);
    }

    /** Everything under the words waits until they are written. */
    private void write(TextView line,String text) {
        List<View> later=new ArrayList<>();
        for(int i=1;i<card.getChildCount();i++)later.add(card.getChildAt(i));
        for(View view:later)view.setVisibility(View.INVISIBLE);
        typing=screens.type(line,text,0,said->follow(line,said),()->{
            typing=null;
            shownAt=SystemClock.uptimeMillis();
            for(View view:later)view.setVisibility(View.VISIBLE);
        });
    }

    /** A long paragraph moves up with the line that is being written. */
    private void follow(TextView line,int said) {
        android.text.Layout lines=line.getLayout();
        if(lines==null||line.getParent()==null)return;
        Rect place=new Rect(0,0,0,lines.getLineBottom(lines.getLineForOffset(Math.min(said,lines.getText().length()))));
        card.offsetDescendantRectToMyCoords(line,place);
        int below=place.bottom-scroll.getHeight();
        if(below>scroll.getScrollY())scroll.scrollTo(0,below);
    }

    static List<String> pictures(Novel.Step step) {
        List<String> names=new ArrayList<>(step.props);
        if(step.seen!=null)names.add(step.seen);
        if(step.bg!=null)names.add(step.bg);
        return names;
    }

    private TextView text(Novel.Step step) {
        LinearLayout words=screens.column();
        if(step.heading!=null)screens.add(words,screens.text(step.heading,15,MobileScreens.MUTED,false),-2,0);
        if(step.label!=null)
            screens.add(words,screens.text(step.label.equals(Novel.ME)?novel.called(Novel.ME):step.label,19,MobileScreens.GOLD,true),-2,0);
        TextView line=screens.text(step.text,18,MobileScreens.TEXT,false);
        line.setLineSpacing(0,1.12f);
        screens.add(words,line,-2,step.label==null?0:2);
        screens.add(card,words,-2,0);
        if(last())return line;
        TextView more=screens.text("▾",20,MobileScreens.GOLD,true);
        more.setGravity(Gravity.END);
        more.setContentDescription("Дальше");
        more.setOnClickListener(v->next());
        screens.add(card,more,-2,0);
        return line;
    }

    private void button(String label,boolean primary,Runnable action) {
        screens.action(card,label,primary,()->{
            if(SystemClock.uptimeMillis()-shownAt>=GUARD_MS)action.run();
        });
        soft(card.getChildAt(card.getChildCount()-1),primary);
    }

    /** The time that was agreed last on such a board. Games where nobody thinks of a clock begin without one. */
    static int[] time(SharedPreferences prefs,Novel.Game game) {
        int[] time=StoryGame.usual(game);
        if(!StoryGame.agreed(game))return time;
        String[] saved=prefs.getString(timeKey(game),"").split(",");
        if(saved.length==time.length)for(int i=0;i<time.length;i++)time[i]=Integer.parseInt(saved[i]);
        return time;
    }

    static void agree(SharedPreferences prefs,Novel.Game game,int[] time) {
        prefs.edit().putString(timeKey(game),time[0]+","+time[1]+","+time[2]).apply();
    }

    private static String timeKey(Novel.Game game) {return "time"+game.size+(StoryGame.usual(game)[0]==0?"free":"");}

    private void soft(View view,boolean primary) {
        view.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(primary?0x33241608:0x44e9ac58),
            primary?screens.soft(0xffffd691,0xfff0b765,0x66fff1cf,14):screens.soft(0xff3a4d5c,0xff324350,0x55ffe0b0,14),null));
    }

    private void note(String text) {screens.detail(card,text);}

    /** What a reader who knows the scene may want at its beginning. */
    private boolean again() {
        if(!skipped.isEmpty())note("Промотано: "+String.join(", ",skipped)+".");
        if(novel.brief())button(novel.told()?"Как это было в первый раз":"Показать сцену целиком",false,this::whole);
        if(novel.canSkipFar())button("Промотать знакомое",false,this::skip);
        return !skipped.isEmpty()||novel.brief()||novel.canSkipFar();
    }

    /** Free time in the club or a walk around the fair, next to the way on. */
    private void pastime() {
        NovelClub.Evening evening=novel.club.evening();
        if(novel.club.fair()) {
            note("На ярмарке есть стенд с задачами, доски 9×9 и прилавок с призами. Подарок можно вручить сразу.");
            button("Пройтись по ярмарке",false,club::open);
        } else if(evening!=null) {
            note(evening.text);
            button(evening.free?"Свободная игра, вне истории":"Потренироваться в клубе",false,club::open);
        }
    }

    private void ending() {
        Novel.Game game=novel.game();
        if(game!=null) {
            Novel.Outcome played=novel.played.get(game.scene);
            if(played!=null) {
                note("Эта партия уже сыграна: "+(played.won()?"победа.":"поражение."));
                button("Дальше",true,()->{novel.finish(played);fresh=true;steps=novel.steps();saved().apply();render();});
                return;
            }
            StoryGame unfinished=StoryGame.decode(prefs.getString("match",""),game);
            StringBuilder about=new StringBuilder();
            for(String rival:game.rivals)about.append(about.length()>0?" и ":"").append(rival).append(" · ").append(game.shown.get(rival));
            if(game.partner!=null)about.append("\nС вами играет ").append(game.partner).append(" · ").append(game.shown.get(game.partner));
            about.append("\nДоска ").append(game.size).append("×").append(game.size)
                .append(novel.card.rank.isEmpty()?".":". Сила соперников подстроена под ваш ранг.");
            boolean waiting=unfinished!=null&&unfinished.ply()>0;
            int[] time=time(prefs,game);
            if(!StoryGame.agreed(game))about.append("\nВремя по регламенту: ").append(MobileScreens.clockText(time[0],time[1],time[2])).append('.');
            note(about.toString());
            if(!waiting&&StoryGame.agreed(game))soft(screens.clockChoice(card,time,()->agree(prefs,game,time)),false);
            button(waiting?"Продолжить партию":"Сесть за доску",true,()->{
                // The colour is drawn once, going back to the text does not change it.
                StoryGame match=waiting?unfinished:new StoryGame(game,unfinished!=null?unfinished.black:new Random().nextBoolean(),time);
                save(match);
                host.play(match,novel,art);
            });
            return;
        }
        List<Novel.Choice> choices=novel.choices();
        for(Novel.Choice choice:choices)button(choice.label,choices.size()==1,()->go(choice.to));
        if(!choices.isEmpty()) {pastime();return;}
        button("Начать другую историю",true,this::restartDialog);
        pastime();
        button("На главный экран",false,this::leave);
    }

    // ---- Tables ----

    private TextView cell(TableRow row,String text,int color) {
        TextView view=screens.text(text,15,color,false);
        view.setPadding(0,screens.dp(3),screens.dp(10),screens.dp(3));
        row.addView(view);
        return view;
    }

    private void line(TableLayout table,int color,String... cells) {
        TableRow row=new TableRow(activity);
        for(String text:cells)cell(row,text,color);
        table.addView(row);
    }

    private String pair(List<String> team) {return novel.called(team.get(0))+" / "+novel.called(team.get(1));}

    private void cup() {
        Novel.Cup cup=novel.cup();
        int round=novel.tableRound();
        List<List<String>> teams=Novel.pairsFor(round,new HashSet<>(novel.history));
        screens.add(card,screens.text(cup.max==0?"Составы пар":"Таблица школьного кубка",20,MobileScreens.GOLD,true),-2,0);
        TableLayout table=new TableLayout(activity);
        table.setColumnShrinkable(0,true);table.setColumnStretchable(0,true);
        line(table,MobileScreens.GOLD,"Пара","I","II","III","Очки");
        List<Integer> order=new ArrayList<>(Arrays.asList(0,1,2,3));
        order.sort((a,b)->cup.points[b]-cup.points[a]);
        for(int team:order) {
            List<Boolean> results=cup.results.get(team);
            String[] cells={pair(teams.get(team)),"·","·","·",String.valueOf(cup.points[team])};
            for(int i=0;i<results.size();i++)cells[i+1]=results.get(i)?"1":"0";
            line(table,MobileScreens.TEXT,cells);
        }
        screens.add(card,table,-2,4);
        if(novel.beforeRound()) {
            StringBuilder matches=new StringBuilder("Матчи тура: ");
            for(int[] match:Novel.ROUNDS[round-1])matches.append(match==Novel.ROUNDS[round-1][0]?"":"; ")
                .append(pair(teams.get(match[0]))).append(" — ").append(pair(teams.get(match[1])));
            note(matches.append('.').toString());
        }
        if(novel.here().equals("162")) {
            List<String> invited=new ArrayList<>();
            for(String name:cup.invited)invited.add(novel.called(name));
            note("Первые приглашения: "+String.join(", ",invited)+". При отказе — очередь следующих участников.");
        }
    }

    private void season() {
        screens.add(card,screens.text("Ваши партии в этой истории",20,MobileScreens.GOLD,true),-2,0);
        TableLayout table=new TableLayout(activity);
        table.setColumnStretchable(0,true);
        table.setColumnShrinkable(0,true);
        Map<String,int[]> rows=novel.season();
        boolean stopped=false;
        for(int[] row:rows.values())stopped|=row[2]>0;
        List<String> head=new ArrayList<>(Arrays.asList("Соперник","Победы","Поражения"));
        if(stopped)head.add("Прервано");
        line(table,MobileScreens.GOLD,head.toArray(new String[0]));
        for(Map.Entry<String,int[]> row:rows.entrySet()) {
            String[] cells=new String[head.size()];
            cells[0]=row.getKey();
            for(int i=1;i<cells.length;i++)cells[i]=String.valueOf(row.getValue()[i-1]);
            line(table,MobileScreens.TEXT,cells);
        }
        screens.add(card,table,-2,4);
    }

    // ---- The form of the school ----

    private void form() {
        screens.add(card,screens.text("Анкета школы го «Кая»",20,MobileScreens.GOLD,true),-2,0);
        Novel.Card form=novel.card;
        note((form.name.trim().isEmpty()?"Имя не указано":form.name.trim())+" · "+
            (form.rank.isEmpty()?"ранг не указан":Novel.rankName(form.rank))+
            ". От ранга зависит сила соперников в партиях истории.");
        button("Заполнить анкету",false,this::editForm);
    }

    private void editForm() {
        Novel.Card form=novel.card;
        LinearLayout page=screens.page("Анкета",this::build);
        String reason=novel.reason();
        if(reason!=null)screens.detail(page,"Почему решили играть: "+reason);
        screens.section(page,"Имя");
        EditText name=new EditText(activity);
        name.setSingleLine(true);name.setTextColor(MobileScreens.TEXT);name.setHintTextColor(0xff8ea39c);
        name.setHint("Можно не указывать");name.setContentDescription("Имя");
        name.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PERSON_NAME|InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(20)});
        name.setText(form.name);
        screens.add(page,name,-2,2);
        List<String> codes=new ArrayList<>(MobileScreens.ranks()),ranks=new ArrayList<>();
        for(String code:codes)ranks.add(Novel.rankName(code));
        codes.add(0,"");ranks.add(0,"Не указан");
        NumberPicker rank=screens.selection(page,"Ранг",ranks,Math.max(0,codes.indexOf(form.rank)));
        List<String> styles=new ArrayList<>();
        int style=0;
        for(List<String> known:novel.styles()) {
            if(known.get(0).equals(form.style))style=styles.size();
            styles.add(known.get(1));
        }
        NumberPicker manner=screens.selection(page,"Как вы играете",styles,style);
        screens.section(page,"Птица на полях");
        String[] bird={form.bird};
        LinearLayout row=new LinearLayout(activity);
        row.setGravity(Gravity.CENTER);
        List<View> cells=new ArrayList<>();
        Runnable mark=()->{
            for(int i=0;i<cells.size();i++) {
                boolean chosen=novel.birds().get(i).get(0).equals(bird[0]);
                cells.get(i).setBackgroundColor(chosen?MobileScreens.GOLD:0xff38505a);
                cells.get(i).setSelected(chosen);
            }
        };
        for(List<String> known:novel.birds()) {
            FrameLayout cell=new FrameLayout(activity);
            int rim=screens.dp(3);
            cell.setPadding(rim,rim,rim,rim);
            ImageView picture=art.view("bird-"+known.get(0));
            picture.setBackgroundColor(0xffe9dfc6);
            cell.addView(picture,new FrameLayout.LayoutParams(-1,-1));
            cell.setContentDescription(known.get(1));
            cell.setOnClickListener(v->{bird[0]=bird[0].equals(known.get(0))?"":known.get(0);mark.run();});
            LinearLayout.LayoutParams place=new LinearLayout.LayoutParams(0,screens.dp(82),1);
            place.setMargins(screens.dp(3),0,screens.dp(3),0);
            row.addView(cell,place);
            cells.add(cell);
        }
        mark.run();
        screens.add(page,row,-2,8);
        screens.action(page,"Сохранить",true,()->{
            form.name=name.getText().toString().trim();
            form.rank=codes.get(rank.getValue());
            form.style=novel.styles().get(manner.getValue()).get(0);
            form.bird=bird[0];
            saved().putString("name",form.name).putString("rank",form.rank)
                .putString("style",form.style).putString("bird",form.bird).apply();
            activity.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(name.getWindowToken(),0);
            build();
        });
    }

    // ---- The menu ----

    private void menu() {
        screens.dialog(null).items("Меню новеллы",screens.wide(),
            new GameDialog.Item("Прочитанное",this::log),
            new GameDialog.Item("Промотать знакомое",novel::canSkipFar,this::skip),
            new GameDialog.Item("Анкета",this::editForm),
            new GameDialog.Item("Слова го",this::glossary),
            new GameDialog.Item("Начать заново",()->novel.history.size()>1||novel.step>0,this::restartDialog),
            new GameDialog.Item("На главный экран",this::leave)).corner().show();
    }

    private void restartDialog() {
        screens.dialog("Начать историю заново?").message("Текущее прохождение будет сброшено вместе с тренировками и подарками. Анкета останется, а знакомые сцены можно будет промотать.")
            .button("Отмена",false,null).button("Начать",true,()->{
                novel.restart(new Random().nextInt());
                skipped=Collections.emptyList();fresh=true;
                steps=novel.steps();
                saved().remove("match").remove("after").apply();
                render();
            }).show();
    }

    /** The last scenes up to the current line, the way they were shown. */
    private void log() {
        LinearLayout page=screens.page("Прочитанное",this::build);
        int current=novel.history.size()-1;
        for(int i=Math.max(0,current-LOG_SCENES+1);i<=current;i++) {
            screens.section(page,novel.titleAt(i));
            List<Novel.Step> shown=novel.stepsAt(i);
            String speaker=null;
            for(int k=0;k<shown.size()&&(i<current||k<=novel.step);k++) {
                Novel.Step step=shown.get(k);
                if(step.kind!=Novel.Kind.TEXT)continue;
                if(step.label!=null&&!step.label.equals(speaker))
                    screens.add(page,screens.text(step.label.equals(Novel.ME)?novel.called(Novel.ME):step.label,16,MobileScreens.GOLD,true),-2,10);
                speaker=step.label;
                screens.add(page,screens.text(step.text,16,MobileScreens.TEXT,false),-2,6);
            }
        }
        View end=page.getChildAt(page.getChildCount()-1);
        end.post(()->end.requestRectangleOnScreen(new Rect(0,0,end.getWidth(),end.getHeight()),true));
    }

    private void glossary() {
        LinearLayout page=screens.page("Слова го",this::build);
        for(List<String> word:novel.glossary()) {
            screens.add(page,screens.text(word.get(0),18,MobileScreens.GOLD,true),-2,12);
            screens.detail(page,word.get(1));
        }
    }

    // ---- Layout and picture ----

    /**
     * The picture fills the window. The text lies over its lower part and is as high as its words, up to a limit.
     * In a wide window it takes the right half when there is somebody to look at or a list that needs the height.
     */
    private static final class Layout extends ViewGroup {
        /** Corners and the smallest height of the window with the text, in dp. */
        static final int ROUND=20,LOW=92;
        private static final long SLIDE_MS=240;
        /** Upright, the part of the height that the text never covers. */
        static final float OPEN=.47f;
        private int left,top,right,bottom;
        private boolean beside;
        /** The window with the text comes to its new height, it does not jump. */
        private android.animation.ValueAnimator slide;
        Layout(Context context) {super(context);setBackgroundColor(MobileScreens.BACKGROUND);}

        void beside(boolean value) {
            if(beside==value)return;
            beside=value;requestLayout();
        }

        @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
            DisplayCutout cutout=android.os.Build.VERSION.SDK_INT<28?null:insets.getDisplayCutout();
            left=cutout==null?0:cutout.getSafeInsetLeft();top=cutout==null?0:cutout.getSafeInsetTop();
            right=cutout==null?0:cutout.getSafeInsetRight();bottom=cutout==null?0:cutout.getSafeInsetBottom();
            requestLayout();
            return insets;
        }

        private static int exactly(int size) {return MeasureSpec.makeMeasureSpec(Math.max(0,size),MeasureSpec.EXACTLY);}

        @Override protected void onMeasure(int widthSpec,int heightSpec) {
            int w=MeasureSpec.getSize(widthSpec),h=MeasureSpec.getSize(heightSpec);
            setMeasuredDimension(w,h);
            boolean wide=w>h;
            float dp=getResources().getDisplayMetrics().density;
            int bar=top+Math.round(56*dp),gap=Math.round(8*dp);
            Stage stage=(Stage)getChildAt(0);
            getChildAt(2).measure(exactly(w-left-right),MeasureSpec.makeMeasureSpec(h,MeasureSpec.AT_MOST));
            if(wide&&beside) {
                int half=(w-left-right)*11/20;
                stage.free(left,bar,w-right-half,h-bottom);
                stage.measure(exactly(w),exactly(h));
                getChildAt(1).measure(exactly(half-gap),MeasureSpec.makeMeasureSpec(h-bottom-bar-gap,MeasureSpec.AT_MOST));
                return;
            }
            int margin=Math.round((wide?6:8)*dp);
            int most=wide?Math.round(Math.max(h*.46f,Math.min(170*dp,h*.6f))):h-Math.round(h*OPEN);
            View panel=getChildAt(1);
            panel.measure(exactly(Math.min(w-left-right-Math.round(16*dp),Math.round(820*dp))),
                MeasureSpec.makeMeasureSpec(Math.max(0,most-bottom-margin),MeasureSpec.AT_MOST));
            stage.free(0,bar,w,h-bottom-margin-panel.getMeasuredHeight());
            stage.measure(exactly(w),exactly(h));
        }

        private void slide(float offset) {
            getChildAt(1).setTranslationY(offset);
            ((Stage)getChildAt(0)).follow(offset);
        }

        @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
            int w=r-l,h=b-t;
            View stage=getChildAt(0),panel=getChildAt(1),bar=getChildAt(2);
            stage.layout(0,0,w,stage.getMeasuredHeight());
            bar.layout(left,top,left+bar.getMeasuredWidth(),top+bar.getMeasuredHeight());
            int x=w>h&&beside?w-right-panel.getMeasuredWidth()-Math.round(4*getResources().getDisplayMetrics().density):left+(w-left-right-panel.getMeasuredWidth())/2;
            int y=h-bottom-panel.getMeasuredHeight()-Math.round((w>h?6:8)*getResources().getDisplayMetrics().density);
            int before=panel.getTop(),wide=panel.getWidth(),from=panel.getLeft();
            float offset=panel.getTranslationY();
            panel.layout(x,y,x+panel.getMeasuredWidth(),y+panel.getMeasuredHeight());
            if(wide==panel.getWidth()&&from==x&&before==y)return;
            if(slide!=null)slide.cancel();
            boolean same=!changed&&wide==panel.getWidth()&&from==x;
            slide(same?before+offset-y:0);
            if(!same)return;
            slide=android.animation.ValueAnimator.ofFloat(before+offset-y,0);
            slide.setDuration(SLIDE_MS);
            slide.addUpdateListener(a->slide((float)a.getAnimatedValue()));
            slide.start();
        }
    }

    /** The background fills the view. Things and people stand in the part that the text leaves free. */
    static final class Stage extends View {
        /** The figures reach the hips: their lower part goes behind the text, so the faces are larger. */
        private static final float CLOSER=1.3f;
        /** A painted scene goes on a little behind the corners of the longest text, in gaps. */
        private static final int ROOM=3;
        private static final int SHADE=0x40101820;
        /** Size of the painted original that the clock was placed on, and its place there. */
        private static final float CLOCK_BASE=1664,CLOCK_X=1508,CLOCK_Y=24,CLOCK=110;
        private static final long FADE_MS=420;
        private final Paint pen=new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF place=new RectF();
        /** The part of the picture that nothing covers. */
        private final Rect free=new Rect();
        /** Somebody or something on the stage. It stays in the list until it has faded away. */
        private static final class Item {
            final String name;final Bitmap image;final boolean person;
            float alpha,from,to;
            Item(String name,Bitmap image,boolean person) {this.name=name;this.image=image;this.person=person;}
        }
        /** Values that go from one paragraph to the next: a person is there, things are there, the person listens. */
        private static final int PERSON=0,THINGS=1,LISTENS=2;
        private final float[] now=new float[3],from=new float[3],to=new float[3];
        private final List<Item> items=new ArrayList<>();
        private String bg="",pastBg="";
        private Bitmap back,past,soft,softOf;
        /** How much of the new place is seen over the past one. */
        private float arrived=1;
        /** How far the window with the text is from its place. */
        private float slide;
        private boolean empty=true;
        private android.animation.ValueAnimator change;

        Stage(Context context) {super(context);}

        void free(int left,int top,int right,int bottom) {
            if(free.left==left&&free.top==top&&free.right==right&&free.bottom==bottom)return;
            free.set(left,top,right,bottom);invalidate();
        }

        void follow(float offset) {if(slide!=offset) {slide=offset;invalidate();}}

        /** What stays keeps its place, the rest comes and goes softly. The first picture is there at once. */
        void show(Novel.Step step,Map<String,Bitmap> images) {
            if(change!=null)change.cancel();
            Bitmap place=images.get(step.bg);
            if(!Objects.equals(bg,step.bg)) {
                past=back;pastBg=bg;back=place;bg=step.bg==null?"":step.bg;
                arrived=0;
            }
            for(Item item:items) {item.from=item.alpha;item.to=0;}
            boolean things=false;
            for(String name:step.props) {
                things|=!name.contains("-clock-");
                enter(name,images.get(name),false);
            }
            enter(step.seen,step.seen==null?null:images.get(step.seen),true);
            boolean person=step.seen!=null;
            System.arraycopy(now,0,from,0,now.length);
            to[PERSON]=person?1:0;
            to[THINGS]=things?1:0;
            to[LISTENS]=step.silent?1:0;
            // Whoever comes to an empty stage comes to the right place, and whoever leaves does not move.
            if(from[PERSON]==0) {from[THINGS]=to[THINGS];from[LISTENS]=to[LISTENS];}
            if(!person) {to[THINGS]=from[THINGS];to[LISTENS]=from[LISTENS];}
            float arrival=arrived;
            if(empty) {empty=false;move(1,arrival);return;}
            move(0,arrival);
            change=android.animation.ValueAnimator.ofFloat(0,1);
            change.setDuration(FADE_MS);
            change.addUpdateListener(a->move((float)a.getAnimatedValue(),arrival));
            change.start();
        }

        private void enter(String name,Bitmap image,boolean person) {
            if(image==null)return;
            for(Item item:items)if(item.name.equals(name)) {item.to=1;return;}
            Item item=new Item(name,image,person);
            item.to=1;
            items.add(item);
        }

        private void move(float part,float arrival) {
            arrived=arrival+(1-arrival)*part;
            for(int i=0;i<now.length;i++)now[i]=from[i]+(to[i]-from[i])*part;
            for(Item item:items)item.alpha=item.from+(item.to-item.from)*part;
            if(part==1) {
                items.removeIf(item->item.to==0);
                past=null;
            }
            invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if(change!=null)change.end();
        }

        private void fit(Bitmap image,float left,float top,float right,float bottom) {
            float scale=Math.min((right-left)/image.getWidth(),(bottom-top)/image.getHeight());
            float w=image.getWidth()*scale,h=image.getHeight()*scale,x=(left+right-w)/2,y=(top+bottom-h)/2;
            place.set(x,y,x+w,y+h);
        }

        private static int shade(int color,float part) {return Math.round((color>>>24)*part)<<24|color&0xffffff;}

        /** Leaves the area of the place, without the crop, in {@link #place}. */
        private void room(Canvas canvas,Bitmap image,String name,float part) {
            int w=getWidth(),h=getHeight();
            boolean upright=h>w;
            float height=h,down=0;
            // A painted scene keeps its middle and stands between the edge and the words, a soft copy of it fills the rest.
            if(upright&&(name.contains("-scenes-")||name.startsWith("2-21-"))) {
                Bitmap blur=softOf==image?soft:Bitmap.createScaledBitmap(image,24,14,true);
                soft=blur;softOf=image;
                cover(blur,w,h,.5f);
                pen.setAlpha(Math.round(255*part));
                canvas.drawBitmap(blur,null,place,pen);
                canvas.drawColor(shade(0x99101820,part));
                height=h*Layout.OPEN+ROOM*gap();
                down=Math.max(0,(free.bottom+slide-height)/2);
            }
            // In a wide window the free part is above the text, so the upper part of the room matters more.
            cover(image,w,height,upright?.5f:.3f);
            canvas.save();
            canvas.translate(0,down);
            canvas.clipRect(0,0,w,height);
            pen.setAlpha(Math.round(255*part));
            canvas.drawBitmap(image,null,place,pen);
            canvas.restore();
        }

        @Override protected void onDraw(Canvas canvas) {
            if(empty)return;
            int w=getWidth(),h=getHeight();
            boolean upright=h>w;
            float scale=1,x=0,y=0,gap=gap();
            if(past!=null)room(canvas,past,pastBg,1);
            if(back!=null) {
                room(canvas,back,bg,arrived);
                scale=place.width()/back.getWidth();x=place.left;y=place.top;
            }
            // The room steps back a little behind a person.
            canvas.drawColor(shade(SHADE,now[PERSON]));
            // A thing and a person share the free part.
            float middle=free.right-free.width()*.58f*now[PERSON];
            // Things do not change their size with every paragraph.
            float low=upright?Math.min(free.bottom,h*Layout.OPEN):free.bottom;
            for(Item item:items)if(item.person)person(canvas,item,upright);
            for(Item item:items) {
                if(item.person)continue;
                if(item.name.contains("-clock-")&&back!=null) {
                    float unit=back.getWidth()*scale/CLOCK_BASE,size=Math.max(CLOCK*unit,48*gap/8);
                    float left=Math.max(gap,Math.min(x+CLOCK_X*unit,free.right-size-gap)),top=Math.max(free.top+gap,y+CLOCK_Y*unit);
                    place.set(left,top,left+size,top+size);
                } else fit(item.image,free.left+gap,free.top+gap,middle-gap,low-gap);
                pen.setAlpha(Math.round(255*item.alpha));
                canvas.drawBitmap(item.image,null,place,pen);
            }
            pen.setAlpha(255);
        }

        /** One person has the same place at every paragraph, so nothing jumps when the text is longer. */
        private void person(Canvas canvas,Item item,boolean upright) {
            Bitmap figure=item.image;
            // Drawn to the hips. The others are cut out of portraits and stand right on the text.
            boolean whole=!item.name.startsWith("cut-");
            float gap=gap(),room=free.width()-2*gap,floor=free.bottom,size;
            if(upright) {
                if(whole)floor=getHeight()-Layout.LOW*gap/10;
                else floor+=slide+gap/2;
                size=Math.min(room/figure.getWidth(),(floor-free.top-gap/2)/figure.getHeight());
            } else size=Math.min(room/figure.getWidth(),(free.height()-gap/2)*(item.name.contains("-figures-")?CLOSER:1)/figure.getHeight());
            float wide=figure.getWidth()*size,tall=figure.getHeight()*size;
            float left=free.left+(free.width()-wide)/2;
            float aside=upright?left+free.width()*.2f:Math.min(free.left+free.width()*.42f,free.right-wide);
            left+=(aside-left)*now[THINGS];
            float head=upright?floor-tall:Math.max(free.top+gap/2,free.bottom-tall);
            place.set(left,head,left+wide,head+tall);
            int light=Math.round(255-101*now[LISTENS]),blue=Math.round(255-89*now[LISTENS]);
            pen.setColorFilter(light==255?null:new LightingColorFilter(0xff000000|light<<16|light<<8|blue,0));
            pen.setAlpha(Math.round(255*item.alpha));
            canvas.drawBitmap(figure,null,place,pen);
            pen.setColorFilter(null);
        }

        private float gap() {return 8*getResources().getDisplayMetrics().density;}

        /** Puts a picture over an area from the upper edge, returns its scale. */
        private float cover(Bitmap image,float w,float h,float share) {
            float scale=Math.max(w/image.getWidth(),h/image.getHeight());
            float x=(w-image.getWidth()*scale)/2,y=(h-image.getHeight()*scale)*share;
            place.set(x,y,x+image.getWidth()*scale,y+image.getHeight()*scale);
            return scale;
        }
    }
}
