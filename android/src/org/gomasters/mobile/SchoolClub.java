package org.gomasters.mobile;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.HashSet;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;
import org.gomasters.mobile.SchoolStory.Person;
import org.gomasters.mobile.SchoolStory.Stage;

/** All relationship data lives in the active player's local profile. */
final class SchoolClub {
    /**
     * The scenes, sympathy and dates belong to the visual novel. They stay hidden until it is decided how the two
     * are joined. Saved progress is kept untouched.
     */
    static final boolean STORY=false;
    private final Activity host;
    private final MobileScreens ui;
    private final SharedPreferences prefs;
    private final Consumer<Person> challenge;
    private final ClubMember member;
    private final Runnable application;
    private final Function<String,String> asset;

    SchoolClub(Activity host,MobileScreens ui,SharedPreferences prefs,Consumer<Person> challenge,
               ClubMember member,Runnable application,Function<String,String> asset) {
        this.host=host;this.ui=ui;this.prefs=prefs;this.challenge=challenge;
        this.member=member;this.application=application;this.asset=asset;
    }

    SchoolStory read(Person person) {
        String key=person.name()+".";
        SchoolStory story=new SchoolStory();
        try {story.stage=Stage.valueOf(prefs.getString(key+"stage","INTRO"));}
        catch(IllegalArgumentException ignored) {}
        story.games=prefs.getInt(key+"games",0);
        story.wins=prefs.getInt(key+"wins",0);
        story.visits=prefs.getInt(key+"visits",0);
        story.points=prefs.getInt(key+"points",-1);
        story.warmth=prefs.getInt(key+"warmth",0);
        story.lastId=prefs.getString(key+"last","");
        return story;
    }

    private void save(Person person,SchoolStory story) {
        String key=person.name()+".";
        prefs.edit().putString(key+"stage",story.stage.name()).putString(key+"last",story.lastId)
            .putInt(key+"warmth",story.warmth).putInt(key+"games",story.games)
            .putInt(key+"wins",story.wins).putInt(key+"points",story.points)
            .putInt(key+"visits",story.visits).apply();
    }

    void record(Person person,String gameId,int points) {
        if(person==null)return;
        SchoolStory story=read(person);
        Stage stage=story.stage;
        int warmth=story.warmth;
        if(!story.finish(gameId,points))return;
        if(!STORY) {story.stage=stage;story.warmth=warmth;}
        save(person,story);
    }

    private int dp(int size){return ui.dp(size);}

    private LinearLayout card(Person person,SchoolStory story,boolean compact) {
        LinearLayout row=new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12),dp(12),dp(12),dp(14));
        if(compact)row.setBackground(ui.surface(false));
        int side=dp(compact?74:86);
        row.addView(ui.portrait(person),new LinearLayout.LayoutParams(side,side));
        LinearLayout labels=ui.column();
        labels.setPadding(dp(12),0,0,0);
        labels.addView(ui.text(person.title(),18,MobileScreens.GOLD,true));
        labels.addView(ui.text(compact||!STORY?person.bio:story.status(),15,MobileScreens.TEXT,false));
        String progress=compact&&STORY?story.status():"Партий "+story.games+"   ·   Побед "+story.wins;
        labels.addView(ui.text(progress,14,0xff9cdfc6,false));
        if(STORY&&(!compact||story.stage!=Stage.INTRO))
            labels.addView(ui.text("Симпатия  "+story.warmth+" / 10",14,0xffffacb3,false));
        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        if(compact)row.addView(ui.text("›",24,MobileScreens.GOLD,false));
        return row;
    }

    void show(Person selected) {
        Dialog dialog=new Dialog(host,android.R.style.Theme_Material_NoActionBar);
        dialog.setOnKeyListener((d,key,event)->{
            if(key!=android.view.KeyEvent.KEYCODE_BACK||dialog.findViewById(android.R.id.list)!=null)return false;
            if(event.getAction()==android.view.KeyEvent.ACTION_UP)roster(dialog);
            return true;
        });
        if(selected==null)roster(dialog);else scene(dialog,selected);
        dialog.show();
    }

    private LinearLayout page(Dialog dialog,boolean festival) {
        FrameLayout stage=new FrameLayout(host);
        stage.addView(new SchoolScene(host,ui,festival,true));
        ScrollView scroll=new ScrollView(host);
        scroll.setFillViewport(true);
        LinearLayout body=ui.column();
        body.setGravity(Gravity.BOTTOM);
        body.setPadding(dp(14),dp(14),dp(14),dp(18));
        scroll.addView(body);
        MobileScreens.besideCamera(scroll,true,true);
        stage.addView(scroll);
        dialog.setContentView(stage);
        if(ui.wide())MobileScreens.fullScreen(dialog.getWindow(),true);
        return body;
    }

    private void roster(Dialog dialog) {
        LinearLayout body=page(dialog,false);
        body.setId(android.R.id.list);
        LinearLayout heading=new LinearLayout(host);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(ui.button("‹  В сад",false,dialog::dismiss));
        TextView title=ui.text("Школа го «Кая»",23,MobileScreens.TEXT,true);
        title.setGravity(Gravity.END);
        title.setShadowLayer(dp(4),0,dp(2),0xff111a26);
        heading.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        body.addView(heading);
        body.addView(new View(host),new LinearLayout.LayoutParams(-1,dp(60),1));
        LinearLayout own=new LinearLayout(host);
        own.setGravity(Gravity.CENTER_VERTICAL);
        own.setPadding(dp(12),dp(12),dp(12),dp(14));
        own.setBackground(ui.surface(false));
        own.addView(ui.avatar(member.avatar(),member.name()),new LinearLayout.LayoutParams(dp(56),dp(56)));
        LinearLayout labels=ui.column();
        labels.setPadding(dp(12),0,0,0);
        TextView me=ui.text(member.title(),17,MobileScreens.TEXT,false);
        me.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        labels.addView(me);
        labels.addView(ui.text(member.joined()?"Ваша анкета":"Заполнить анкету школы",14,0xff9cdfc6,false));
        own.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        own.addView(ui.text("›",24,MobileScreens.GOLD,false));
        own.setFocusable(true);
        own.setOnClickListener(v->{dialog.dismiss();application.run();});
        ui.add(body,own,-2,5);
        LinearLayout pair=null;
        for(Person p:Person.SCHOOL) {
            LinearLayout row=card(p,read(p),true);
            row.setFocusable(true);
            row.setOnClickListener(v->scene(dialog,p));
            if(!ui.wide()) {ui.add(body,row,-2,5);continue;}
            // Two in a row on a wide screen.
            boolean left=pair==null;
            if(left) {pair=new LinearLayout(host);ui.add(body,pair,-2,5);}
            LinearLayout.LayoutParams half=new LinearLayout.LayoutParams(0,-1,1);
            if(!left)half.leftMargin=dp(6);
            pair.addView(row,half);
            if(!left)pair=null;
        }
        if(pair!=null)pair.addView(new View(host),new LinearLayout.LayoutParams(0,1,1));
    }

    private void scene(Dialog dialog,Person p) {
        SchoolStory story=read(p);
        Stage stage=story.stage;
        boolean evening=STORY&&(stage==Stage.DATE||stage==Stage.COUPLE||stage==Stage.CONFESSION||stage==Stage.WALK);
        LinearLayout body=page(dialog,evening);
        LinearLayout conversation=ui.column();
        conversation.setBackground(ui.surface(false));
        conversation.addView(card(p,story,false));
        TextView line=ui.text(STORY?story.line(p):"",17,MobileScreens.TEXT,false);
        line.setPadding(dp(16),0,dp(16),dp(18));
        conversation.addView(line);
        body.addView(conversation);
        Runnable play=()->{dialog.dismiss();challenge.accept(p);};
        if(!STORY) {
            LinearLayout answers=ui.column();
            body.addView(answers);
            talk(p,line,conversation,answers,play,story.games==0?p.intro:"Сыграем ещё?");
            ui.action(body,"‹  В школу",false,()->roster(dialog));
            return;
        }
        Consumer<Boolean> choose=personal->{
            if(read(p).stage!=stage)return;
            story.choose(personal);
            save(p,story);
            scene(dialog,p);
        };
        switch(stage) {
            case INTRO:options(body,p.first,p.second,choose);break;
            case PRACTICE:case FINAL:
                ui.action(body,stage==Stage.FINAL?"Сыграть финал":"Сыграть партию",true,play);
                break;
            case REPLY:options(body,p.kind,p.study,choose);break;
            case WALK:options(body,"Взять чай и поговорить","Разобрать угол вместе",choose);break;
            case INVITE:options(body,"Пойти на свидание","Останемся друзьями",choose);break;
            case DATE:options(body,p.close,p.curious,choose);break;
            case CONFESSION:options(body,"Я тоже хочу быть с тобой","Давай останемся друзьями",choose);break;
            case FRIENDS:
                ui.action(body,"Дружеская партия",true,play);
                ui.action(body,"Предложить свидание",false,()->choose.accept(true));
                break;
            case COUPLE:
                ui.action(body,"Провести вечер вместе",true,()->{
                    story.choose(true);save(p,story);
                    line.setText(story.evening(p));
                });
                ui.action(body,"Сыграть вдвоём",false,play);
                ui.action(body,"Вернуться к дружбе",false,()->ui.dialog("Вернуться к дружбе?")
                    .message("Закончить романтические отношения и остаться друзьями?")
                    .button("Нет",false,null).button("Да",true,()->choose.accept(false)).show());
                break;
        }
        ui.action(body,"‹  В школу",false,()->roster(dialog));
    }

    /** Two things to ask for: a game or a story. After a story only another question is offered. */
    private void talk(Person p,TextView line,View panel,LinearLayout answers,Runnable play,String words) {
        answers.removeAllViews();
        ui.action(answers,"Давай сыграем",true,play);
        ui.action(answers,"Расскажи о себе",false,()->{
            answers.removeAllViews();
            ui.action(answers,"Спросить о другом",false,()->talk(p,line,panel,answers,play,"Сыграем или ещё поговорим?"));
            ui.speak(line,panel,about(p),answers);
        });
        ui.speak(line,panel,words,answers);
    }

    /** A story or an excuse. The coach remembers here what she has already told at home. */
    private String about(Person person) {
        String key=person.name().toLowerCase(Locale.ROOT);
        SharedPreferences memory=host.getSharedPreferences(key,0);
        YukiTalk talk=new YukiTalk(new Random(),asset.apply(person.file("","-lines.txt")),
            memory.getStringSet("told",new HashSet<>()),YukiTalk.times(memory.getString("stories","")));
        String words=talk.about(System.currentTimeMillis()).words;
        memory.edit().putStringSet("told",new HashSet<>(talk.told)).putString("stories",talk.times()).apply();
        return words;
    }

    private void options(LinearLayout body,String first,String second,Consumer<Boolean> choose) {
        ui.action(body,first,true,()->choose.accept(true));
        ui.action(body,second,false,()->choose.accept(false));
    }
}
