package org.gomasters.mobile;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.app.Dialog;
import android.graphics.drawable.Drawable;
import android.widget.Button;
import android.graphics.Typeface;

import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.*;
import java.util.function.Consumer;

final class HomeDashboard {
    enum Page {HOME, STORY, PLAY, NEW_GAME, PUZZLES, ARCHIVE, SETTINGS, PROFILE, SCHOOL, YUKI}
    private static final int INK=MobileScreens.BACKGROUND, CREAM=MobileScreens.TEXT, GOLD=MobileScreens.GOLD, MUTED=0xffb6d3c8;
    private final Activity host;
    private final MobileScreens ui;

    /** Text of assets/yuki-lines.txt. */
    private final String words;
    private SchoolDay light=SchoolDay.DAY;

    HomeDashboard(Activity host,MobileScreens ui,String words) {this.host=host;this.ui=ui;this.words=words;}

    private Runnable again;
    private boolean wide;

    /** The phone was turned: a wide window has a layout of its own. */
    void turn() {if(again!=null&&wide!=ui.wide())again.run();}

    void show(GameArchive.Entry last,boolean running,boolean archived,int solved,Consumer<Page> open,Runnable openLast) {
        again=()->show(last,running,archived,solved,open,openLast);
        wide=ui.wide();
        LinearLayout shell=ui.column();
        shell.setBackgroundColor(INK);
        FrameLayout stage=new FrameLayout(host);
        shell.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        SchoolScene garden=new SchoolScene(host,ui,true);
        stage.addView(garden);
        // On its side the garden has the full height of the left half, everything else stands on the right.
        LinearLayout halves=new LinearLayout(host),right=ui.column();
        FrameLayout left=new FrameLayout(host);
        if(wide) {
            halves.addView(left,new LinearLayout.LayoutParams(0,-1,1));
            halves.addView(right,new LinearLayout.LayoutParams(0,-1,1));
            stage.addView(halves,new FrameLayout.LayoutParams(-1,-1));
        }
        ScrollView scroll=new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        if(wide)right.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));else stage.addView(scroll);
        LinearLayout body=ui.column();
        body.setPadding(d(14),d(wide?6:10),d(14),d(wide?6:10));
        body.setGravity(wide?Gravity.CENTER_VERTICAL:Gravity.NO_GRAVITY);
        scroll.addView(body);
        LinearLayout header=new LinearLayout(host);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout brand=ui.column();
        TextView name=ui.text("Yuki Go",34,CREAM,true);
        name.setShadowLayer(d(3),0,d(3),INK);
        brand.addView(name);
        TextView school=ui.text("ШКОЛА ГО",14,GOLD,true);
        school.setLetterSpacing(.08f);
        school.setShadowLayer(d(3),0,d(2),INK);
        brand.addView(school);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button weather=ui.button(garden.seasonName(),false,()->{});
        weather.setTextSize(14);
        weather.setContentDescription("Погода и время, "+garden.seasonName());
        weather.setOnClickListener(v->garden.choose(()->{
            weather.setText(garden.seasonName());
            weather.setContentDescription("Погода и время, "+garden.seasonName());
        }));
        header.addView(weather);
        if(wide) {
            header.setPadding(d(16),d(10),d(14),0);
            left.addView(header,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
            MobileScreens.besideCamera(header,true,false);
            MobileScreens.besideCamera(right,false,true);
        } else ui.add(body,header,-2,0);
        // Let the garden breathe on taller screens. Keep the controls scrollable on small ones.
        View spacer=new View(host);
        if(!wide)body.addView(spacer,new LinearLayout.LayoutParams(-1,d(90),1));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int w=r-l,h=b-t;
            if(wide||w==or-ol&&h==ob-ot)return;
            LinearLayout.LayoutParams gap=(LinearLayout.LayoutParams)spacer.getLayoutParams();
            gap.height=Math.max(d(28),Math.min(d(180),h-d(395)));
            spacer.setLayoutParams(gap);
        });
        TextView welcome=ui.text("",16,CREAM,false);
        garden.onLight(day->{
            light=day;
            welcome.setText(running&&!"Сёко".equals(last.opponent)?last.opponent+" ждёт тебя за доской. Продолжим партию?":day.welcome(running,last!=null,solved));
        });
        View talk=speech(welcome,true);
        talk.setFocusable(true);
        talk.setOnClickListener(v->conversation(last,running,archived,open,openLast));
        ui.add(body,talk,-2,6);
        View club=tile("Школа го «Кая»","person",false,()->open.accept(Page.SCHOOL)),
            game=tile("Новая партия","board",true,()->open.accept(Page.NEW_GAME)),
            settings=tile("Настройки","gear",false,()->open.accept(Page.SETTINGS));
        if(wide) {
            ui.add(body,game,-2,5);
            LinearLayout pair=new LinearLayout(host);
            for(View half:new View[]{club,settings}) {
                // Half a row: the word shrinks instead of breaking.
                TextView label=(TextView)((LinearLayout)half).getChildAt(1);
                label.setMaxLines(1);
                label.setGravity(Gravity.CENTER_VERTICAL);
                label.setAutoSizeTextTypeUniformWithConfiguration(12,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                label.getLayoutParams().height=d(30);
            }
            pair.addView(club,new LinearLayout.LayoutParams(0,-1,1.25f));
            LinearLayout.LayoutParams second=new LinearLayout.LayoutParams(0,-1,1);
            second.leftMargin=d(6);
            pair.addView(settings,second);
            ui.add(body,pair,-2,5);
        } else {
            ui.add(body,club,-2,8);
            ui.add(body,game,-2,5);
            ui.add(body,settings,-2,5);
        }
        (wide?right:shell).addView(bottom(Page.HOME,open));
        host.setContentView(shell);
    }

    /**
     * The words appear letter by letter, as if she were speaking. The whole text has its place from the
     * beginning, and so have the answers, so nothing jumps. A tap on the panel shows the rest at once.
     */
    private void speak(TextView line,View panel,String text,View answers) {
        answers.setVisibility(View.INVISIBLE);
        android.text.SpannableString shown=new android.text.SpannableString(text);
        android.text.style.ForegroundColorSpan hidden=new android.text.style.ForegroundColorSpan(0);
        Runnable[] step=new Runnable[1];
        int[] said={android.animation.ValueAnimator.areAnimatorsEnabled()?0:text.length()};
        // A new answer stops the previous one.
        if(line.getTag() instanceof Runnable)line.removeCallbacks((Runnable)line.getTag());
        step[0]=()->{
            shown.removeSpan(hidden);
            if(said[0]<text.length())shown.setSpan(hidden,said[0],text.length(),0);
            line.setText(shown);
            line.setContentDescription(text);
            if(said[0]>=text.length()) {
                panel.setOnClickListener(null);panel.setClickable(false);
                line.setTag(null);
                answers.setVisibility(View.VISIBLE);
                return;
            }
            int wait=said[0]==0?200:YukiTalk.pause(text.charAt(said[0]-1));
            said[0]++;
            line.postDelayed(step[0],wait);
        };
        line.setTag(step[0]);
        panel.setOnClickListener(v->{line.removeCallbacks(step[0]);said[0]=text.length();step[0].run();});
        step[0].run();
    }

    private View speech(TextView line,boolean interactive) {
        LinearLayout row=new LinearLayout(host);
        row.setBackground(ui.surface(false));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(d(12),d(12),d(14),d(14));
        row.addView(ui.artwork(),new LinearLayout.LayoutParams(d(76),d(76)));
        LinearLayout words=ui.column();
        words.setPadding(d(11),0,d(4),0);
        TextView who=ui.text("Сёко",19,GOLD,true);
        words.addView(who);
        words.addView(line);
        row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        if(interactive)row.addView(text("›",24,GOLD,true));
        return row;
    }

    private void conversation(GameArchive.Entry last,boolean running,boolean archived,Consumer<Page> open,Runnable openLast) {
        Dialog dialog=new Dialog(host,android.R.style.Theme_Material_NoActionBar);
        ScrollView scroll=new ScrollView(host);
        scroll.setFillViewport(true);
        LinearLayout body=ui.column();
        body.setGravity(Gravity.BOTTOM);
        body.setPadding(d(14),d(22),d(14),d(20));
        scroll.addView(body);
        MobileScreens.besideCamera(scroll,true,true);
        TextView line=ui.text("",17,CREAM,false);
        // A shadow would give away the words that are not said yet.
        line.setShadowLayer(0,0,0,0);
        View box=speech(line,false);
        ui.add(body,box,-2,8);
        LinearLayout answers=ui.column();
        body.addView(answers);
        Consumer<Runnable> go=action->{dialog.dismiss();action.run();};
        SharedPreferences memory=host.getSharedPreferences("yuki",0);
        List<Long> stories=new ArrayList<>();
        for(String time:memory.getString("stories","").split(","))if(!time.isEmpty())stories.add(Long.parseLong(time));
        YukiTalk yuki=new YukiTalk(new Random(),words,memory.getStringSet("told",new HashSet<>()),stories);
        class Talk {
            void topics(String greeting) {
                answers.removeAllViews();
                if(last!=null&&running)ui.action(answers,"Продолжить партию",true,()->go.accept(openLast));
                ui.action(answers,"Помоги, пожалуйста, с тренировкой",!running,()->training());
                if(archived||last!=null&&!running)ui.action(answers,"Давай вспомним партию",false,()->go.accept(choose));
                ui.action(answers,"Расскажи о себе",false,()->answer(yuki.about(System.currentTimeMillis())));
                if(SchoolClub.STORY)ui.action(answers,"Сёко после занятий",false,()->go.accept(()->open.accept(Page.YUKI)));
                speak(line,box,greeting,answers);
            }
            /** An archived game to choose, or the last one when the archive is empty. */
            final Runnable choose=()->{if(archived)open.accept(Page.ARCHIVE);else openLast.run();};
            // An unfinished game is not replaced by a new one from here.
            void training() {answer(yuki.training(light,!running,archived||last!=null&&!running));}
            void answer(YukiTalk.Reply reply) {
                StringBuilder times=new StringBuilder();
                for(long time:yuki.stories)times.append(time).append(',');
                memory.edit().putStringSet("told",new HashSet<>(yuki.told)).putString("stories",times.toString()).apply();
                answers.removeAllViews();
                switch(reply.topic) {
                    case PLAY:ui.action(answers,"Сыграть",true,()->go.accept(()->open.accept(Page.NEW_GAME)));break;
                    case REVIEW:ui.action(answers,"Выбрать партию",true,()->go.accept(choose));break;
                    case PUZZLE:ui.action(answers,"Решить задачу",true,()->go.accept(()->open.accept(Page.PUZZLES)));break;
                    default:
                }
                ui.action(answers,"Спросить о другом",false,()->topics("Конечно. О чём ещё поговорим?"));
                speak(line,box,reply.words,answers);
            }
        }
        new Talk().topics(running?"Ходов сыграно: "+last.moves.size()+". Доска ждёт тебя.":"Садись, чай ещё горячий. О чём поговорим?");
        ui.action(body,"В сад",false,dialog::dismiss);
        FrameLayout room=new FrameLayout(host);
        room.addView(new SchoolScene(host,ui,false,true));
        room.addView(scroll);
        dialog.setContentView(room);
        if(ui.wide())MobileScreens.fullScreen(dialog.getWindow(),true);
        dialog.show();
    }

    private int d(int n) {return ui.dp(n);}

    private TextView text(String value,int size,int color,boolean bold) {
        TextView v=ui.text(value,size,color,false);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return v;
    }

    private LinearLayout tile(String title,String icon,boolean bright,Runnable action) {
        LinearLayout button=new LinearLayout(host);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(d(15),d(7),d(16),d(7));
        button.setMinimumHeight(d(56));
        button.setBackground(ripple(ui.surface(bright),bright?0x33241608:0x55e6ac65));
        int color=bright?0xff231608:GOLD;
        button.addView(new Symbol(icon,color),new LinearLayout.LayoutParams(d(22),d(22)));
        TextView label=ui.text(title,20,bright?color:CREAM,true);
        label.setMaxLines(2);
        LinearLayout.LayoutParams labelSlot=new LinearLayout.LayoutParams(0,-2,1);
        labelSlot.leftMargin=d(13);button.addView(label,labelSlot);
        button.addView(text("›",18,color,false));
        button.setFocusable(true);
        button.setContentDescription(title);
        button.setOnClickListener(v->action.run());
        return button;
    }

    View gameRow(GameArchive.Entry entry,Runnable open) {
        LinearLayout row=new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(d(10),d(8),d(10),d(8));
        row.setBackground(ripple(ui.surface(false),0x44e9ac58));
        row.addView(new Symbol("stones",GOLD),new LinearLayout.LayoutParams(d(30),d(30)));
        LinearLayout summary=ui.column();
        summary.setPadding(d(8),0,d(6),0);
        summary.addView(text(entry.opponent+" · "+entry.rank,14,CREAM,true));
        String date=entry.date>0?DateFormat.getDateInstance(DateFormat.SHORT).format(new Date(entry.date))+" · ":"";
        summary.addView(text(date+entry.moves.size()+" ходов",11,MUTED,false));
        row.addView(summary,new LinearLayout.LayoutParams(0,-2,1));
        TextView result=text(entry.label,11,0xffe2dbc3,true);
        result.setMaxLines(2);
        result.setGravity(Gravity.CENTER);
        result.setPadding(d(7),d(5),d(7),d(5));
        boolean lost=entry.label.startsWith("Поражение"),won=entry.label.startsWith("Победа");
        result.setTextColor(lost?0xffff9985:won?0xff89e7b2:GOLD);
        row.addView(result,new LinearLayout.LayoutParams(-2,-2));
        row.setFocusable(true);row.setOnClickListener(v->open.run());
        return row;
    }

    LinearLayout bottom(Page current,Consumer<Page> open) {
        LinearLayout rail=new LinearLayout(host);
        rail.setPadding(d(7),d(5),d(7),d(5));
        rail.setBackgroundColor(0xff12212c);
        String[] labels={"История","Задачи","Партии","Профиль"};
        String[] icons={"book","grid","stack","person"};
        Page[] pages={Page.STORY,Page.PUZZLES,Page.ARCHIVE,Page.PROFILE};
        for(int i=0;i<labels.length;i++) {
            Page page=pages[i];
            boolean selected=page==current;
            int color=selected?0xff251708:GOLD;
            LinearLayout tab=ui.column();
            tab.setGravity(Gravity.CENTER);
            tab.setBackground(ripple(selected?ui.surface(true):new android.graphics.drawable.ColorDrawable(0xff12212c),0x44ad743a));
            tab.addView(new Symbol(icons[i],color),new LinearLayout.LayoutParams(d(23),d(23)));
            TextView tabLabel=ui.text(labels[i],13,selected?color:CREAM,true);
            tabLabel.setGravity(Gravity.CENTER);
            tab.addView(tabLabel);
            tab.setFocusable(true);tab.setSelected(selected);tab.setContentDescription(labels[i]);
            tab.setOnClickListener(v->open.accept(page));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,d(58),1);
            p.leftMargin=d(2);p.rightMargin=d(2);rail.addView(tab,p);
        }
        return rail;
    }

    private RippleDrawable ripple(Drawable base,int tone) {
        return new RippleDrawable(ColorStateList.valueOf(tone),base,null);
    }

    private final class Symbol extends View {
        private final Paint pen=new Paint();
        private final int[] pixels;
        Symbol(String icon,int color) {
            super(host);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            pen.setColor(color);
            switch(icon) {
                case "book":pixels=new int[]{0,990,1503,1057,1503,1057,1503,1057,1503,2047,32};break;
                case "grid":pixels=new int[]{990,990,990,990,0,0,990,990,990,990};break;
                case "stack":pixels=new int[]{32,248,1022,2047,508,112,1543,508,112,1539,508};break;
                case "person":pixels=new int[]{248,508,508,508,248,112,0,508,1022,1799,2047};break;
                case "gear":pixels=new int[]{112,882,1022,924,1935,1935,1935,924,1022,882,112};break;
                case "board":pixels=new int[]{546,2047,546,546,546,2047,546,551,559,2047,551};break;
                default:pixels=new int[]{0,496,1016,920,919,959,895,127,62,28,0};
            }
        }
        @Override protected void onDraw(Canvas c) {
            float dx=getWidth()/11f,dy=getHeight()/11f;
            for(int y=0;y<pixels.length;y++)for(int x=0;x<11;x++)
                if((pixels[y]&(1<<x))!=0)c.drawRect(Math.round(x*dx),Math.round(y*dy),
                    Math.round((x+1)*dx),Math.round((y+1)*dy),pen);
        }
    }
}
