package org.gomasters.mobile;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.Locale;

final class MobileScreens {
    enum Artwork {
        HOME("yuki.png"), MATCH("banner-match.jpg"), ARCHIVE("banner-archive.jpg");
        final String file;
        Artwork(String file) {this.file=file;}
    }

    static final int BACKGROUND=0xff1c1916, TEXT=0xffffedcf, GOLD=0xffe9ac58;
    private static final int MUTED=0xffcebca5, SURFACE=0xff302821, BORDER=0xff775638;
    private final Activity activity;
    private final EnumMap<Artwork,CompletableFuture<Drawable.ConstantState>> artwork=new EnumMap<>(Artwork.class);

    MobileScreens(Activity activity) {
        this.activity=activity;
    }

    private Drawable.ConstantState loadArtwork(Artwork kind) {
        Drawable.ConstantState state=null;
        try(InputStream in=activity.getAssets().open(kind.file)) {
            Drawable image=Drawable.createFromStream(in,kind.file);
            if(image!=null)state=image.getConstantState();
        } catch(IOException ex) {
            android.util.Log.w("GoMasters","Could not load "+kind.file,ex);
        }
        return state;
    }

    int dp(int size) {return Math.round(size*activity.getResources().getDisplayMetrics().density);}

    LinearLayout column() {
        LinearLayout result=new LinearLayout(activity);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    TextView text(String value,int size,int color,boolean serif) {
        TextView view=new TextView(activity);
        view.setText(value); view.setTextSize(size); view.setTextColor(color);
        if(serif) view.setTypeface(Typeface.SERIF,Typeface.BOLD);
        return view;
    }

    GradientDrawable surface(boolean prominent) {
        GradientDrawable result=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            prominent?new int[]{0xffffcf86,GOLD}:new int[]{0xff383027,SURFACE});
        result.setCornerRadius(dp(12));
        result.setStroke(dp(1),prominent?0xffffdca8:BORDER);
        return result;
    }

    Button button(String label, boolean prominent,Runnable action) {
        Button view=new Button(activity);
        view.setText(label); view.setAllCaps(false); view.setTextSize(16);
        view.setTextColor(prominent?0xff241608:TEXT);
        view.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        view.setMinHeight(dp(48)); view.setMinimumHeight(dp(48));
        view.setPadding(dp(12),dp(8),dp(12),dp(8));
        styleButton(view,prominent); view.setOnClickListener(v->action.run());
        return view;
    }

    private void styleButton(Button button,boolean selected) {
        button.setTextColor(selected?0xff241608:TEXT);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
            ColorStateList.valueOf(selected?0x33241608:0x44e9ac58),surface(selected),null));
    }

    void action(LinearLayout root,String title,boolean primary,Runnable run) {
        add(root,button(title,primary,run),-2,7);
    }

    void add(LinearLayout root, View child,int height,int gap) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));
        p.topMargin=dp(gap);root.addView(child,p);
    }

    LinearLayout page(String title,Runnable back) {
        return page(title,back,null);
    }

    LinearLayout page(String title,Runnable back,Artwork cover) {
        ScrollView scroll=new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout body=column();
        body.setPadding(dp(18),dp(14),dp(18),dp(22));
        scroll.addView(body);
        activity.setContentView(scroll);
        if(back!=null) action(body,"‹  Назад",false,back);
        TextView brand=text("Yuki Go",back==null?34:24,TEXT,true);
        brand.setGravity(Gravity.CENTER);
        add(body,brand,-2,12);
        if(!title.isEmpty()) {
            TextView heading=text(title,30,TEXT,true);
            heading.setGravity(Gravity.CENTER);
            add(body,heading,-2,8);
        }
        if(cover!=null)hero(body,cover,112);
        return body;
    }

    private void hero(LinearLayout root,Artwork kind,int height) {
        ImageView hero=artwork(kind);
        hero.setBackground(surface(false)); hero.setClipToOutline(true);
        add(root,hero,height,10);
    }

    ImageView artwork() {
        return artwork(Artwork.HOME);
    }

    ImageView artwork(Artwork kind) {
        ImageView hero=new ImageView(activity);
        CompletableFuture<Drawable.ConstantState> image=artwork.computeIfAbsent(kind,
            key->CompletableFuture.supplyAsync(()->loadArtwork(key)));
        image.thenAccept(state->activity.runOnUiThread(()->{
            if(!activity.isDestroyed()&&state!=null)hero.setImageDrawable(state.newDrawable(activity.getResources()));
        }));
        hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return hero;
    }

    void section(LinearLayout root,String label) {
        add(root,text(label,23,TEXT,true),-2,19);
        View rule=new View(activity);rule.setBackgroundColor(BORDER);
        add(root,rule,1,6);
    }

    private LinearLayout card(LinearLayout root) {
        LinearLayout card=column();
        card.setPadding(dp(13),dp(10),dp(13),dp(11));
        card.setBackground(surface(false));
        add(root,card,-2,8);
        return card;
    }

    void detail(LinearLayout root,String label) {
        add(root,text(label,15,MUTED,false),-2,5);
    }

    void loading() {
        LinearLayout page=page("",null);
        hero(page,Artwork.MATCH,220);
        section(page,"Юки готовит доску");
        ProgressBar bar=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        bar.setIndeterminateTintList(ColorStateList.valueOf(GOLD));
        add(page,bar,12,18);
        detail(page,"Секунду, расставлю камни…");
    }

    void touchOptions(LinearLayout root,boolean[] enabled,
                      java.util.function.BiConsumer<Integer,Boolean> changed) {
        LinearLayout card=card(root);
        String[] labels={"Режим фокуса","Подтверждать ход","Приближать доску",
            "Отдалять после хода","Координаты на доске","3D-доска"};
        Switch[] switches=new Switch[labels.length];
        TextView hint=text("",14,MUTED,false);
        Runnable refresh=()->{
            boolean zoom=switches[2].isChecked();
            switches[3].setEnabled(zoom);
            switches[3].setAlpha(zoom?1f:.4f);
            if(switches[1].isChecked())hint.setText(zoom?
                "Первое касание приближает доску, повторное ставит камень.":
                "Коснитесь выбранного пункта ещё раз, чтобы поставить камень.");
            else hint.setText(zoom?"Касание ставит камень. Для приближения удерживайте палец, затем отпустите на нужном пункте.":
                "Камень ставится одним касанием.");
        };
        for(int index:new int[]{5,0,1,2,3,4}) {
            Switch toggle=new Switch(activity);
            switches[index]=toggle;
            toggle.setText(labels[index]);toggle.setTextColor(TEXT);toggle.setTextSize(16);
            toggle.setMinimumHeight(dp(49));toggle.setChecked(enabled[index]);
            toggle.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[0]},
                new int[]{GOLD,MUTED}));
            toggle.setOnCheckedChangeListener((button,on)->{changed.accept(index,on);refresh.run();});
            add(card,toggle,-2,0);
            if(index==2)add(card,hint,-2,0);
        }
        refresh.run();
    }

    interface Start {
        void play(String rank,int color,double komi,int minutes,int periodSeconds,int periods,boolean[] display);
    }

    void setup(String rank,int selectedColor,double komi,int minutes,int periodSeconds,int periods,boolean[] display,
               Runnable back,Start start) {
        LinearLayout root=page("Новая партия",back,Artwork.MATCH);
        LinearLayout color=card(root);
        add(color,text("Цвет камней",16,TEXT,false),-2,0);
        LinearLayout row=new LinearLayout(activity);
        add(color,row,-2,6);
        int[] choice={selectedColor};
        String[] colors={"Чёрные","Белые","Случайно"};
        Button[] options=new Button[colors.length];
        for(int i=0;i<colors.length;i++) {
            int index=i;
            options[i]=button(colors[i],i==choice[0],()->{
                choice[0]=index;
                for(int j=0;j<options.length;j++) styleButton(options[j],j==index);
            });
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
            if(i>0)p.leftMargin=dp(5);
            row.addView(options[i],p);
        }

        List<String> levels=new ArrayList<>();
        for(int k=20;k>=1;k--) levels.add(k+"k");
        for(int d=1;d<=9;d++) levels.add(d+"d");
        LinearLayout strength=card(root);
        NumberPicker rankWheel=selection(strength,"Сила Юки",levels,levels.indexOf(rank));

        LinearLayout rules=card(root);
        detail(rules,"Юки · 19 × 19 · китайские правила");
        LinearLayout komiRow=new LinearLayout(activity);
        komiRow.setGravity(Gravity.CENTER_VERTICAL);
        komiRow.addView(text("Коми",16,TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
        String[] values=new String[59];
        for(int i=0;i<values.length;i++)
            values[i]=String.format(Locale.getDefault(),"%.1f",(i-19)/2.0);
        NumberPicker komiWheel=wheel("Коми",0,58,(int)Math.round(komi*2)+19,values);
        komiRow.addView(komiWheel,new LinearLayout.LayoutParams(dp(116),dp(124)));
        add(rules,komiRow,-2,4);
        LinearLayout time=card(root);
        add(time,text("Время на игрока",16,TEXT,true),-2,0);
        LinearLayout clocks=new LinearLayout(activity);
        String[] minuteLabels=new String[121];
        minuteLabels[0]="∞";
        for(int i=1;i<minuteLabels.length;i++)minuteLabels[i]=Integer.toString(i);
        NumberPicker mainWheel=wheel("Основное время в минутах",0,120,minutes,minuteLabels);
        NumberPicker secondsWheel=wheel("Длительность периода бёёми в секундах",1,120,periodSeconds,null);
        NumberPicker countWheel=wheel("Количество периодов бёёми",0,20,periods,null);
        addClockWheel(clocks,"Минуты",mainWheel);
        addClockWheel(clocks,"Бёёми (с)",secondsWheel);
        addClockWheel(clocks,"Периоды",countWheel);
        add(time,clocks,-2,8);
        TextView timingSummary=text("",14,MUTED,false);
        add(time,timingSummary,-2,2);
        Runnable summarize=()->{
            boolean timed=mainWheel.getValue()>0;
            boolean overtime=timed&&countWheel.getValue()>0;
            countWheel.setEnabled(timed);countWheel.setAlpha(timed?1f:.4f);
            secondsWheel.setEnabled(overtime);secondsWheel.setAlpha(overtime?1f:.4f);
            timingSummary.setText(!timed?"Без ограничения времени":
                !overtime?mainWheel.getValue()+" мин · без бёёми":
                mainWheel.getValue()+" мин + "+secondsWheel.getValue()+" с × "+countWheel.getValue());
        };
        for(NumberPicker picker:new NumberPicker[]{mainWheel,secondsWheel,countWheel})
            picker.setOnValueChangedListener((v,oldValue,newValue)->summarize.run());
        summarize.run();
        touchOptions(root,display,(index,on)->display[index]=on);
        action(root,"Начать партию",true,()->start.play(levels.get(rankWheel.getValue()),choice[0],
            (komiWheel.getValue()-19)/2.0,mainWheel.getValue(),secondsWheel.getValue(),countWheel.getValue(),display));
    }

    private NumberPicker wheel(String label,int min,int max,int value,String[] displayed) {
        NumberPicker picker=new NumberPicker(activity);
        picker.setMinValue(min);picker.setMaxValue(max);
        if(displayed!=null)picker.setDisplayedValues(displayed);
        picker.setWrapSelectorWheel(false);
        picker.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        picker.setContentDescription(label);
        picker.setValue(Math.max(min,Math.min(max,value)));
        if(android.os.Build.VERSION.SDK_INT>=29)picker.setTextColor(TEXT);
        return picker;
    }

    private void addClockWheel(LinearLayout row,String label,NumberPicker wheel) {
        LinearLayout column=column();
        TextView caption=text(label,14,TEXT,false);
        caption.setGravity(Gravity.CENTER);
        column.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        column.addView(wheel,new LinearLayout.LayoutParams(-1,dp(124)));
        row.addView(column,new LinearLayout.LayoutParams(0,-2,1));
    }

    NumberPicker selection(LinearLayout root,String label,List<String> values,int selection) {
        LinearLayout row=new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text(label,16,TEXT,false),new LinearLayout.LayoutParams(0,-2,1));
        NumberPicker picker=wheel(label,0,values.size()-1,selection,values.toArray(new String[0]));
        if(android.os.Build.VERSION.SDK_INT>=29)picker.setTextSize(dp(15));
        row.addView(picker,new LinearLayout.LayoutParams(0,dp(118),1.65f));
        add(root,row,-2,3);
        return picker;
    }

    void choose(String title,String[] labels,int current,java.util.function.IntConsumer onSelect) {
        NumberPicker picker=wheel(title,0,labels.length-1,current,labels);
        if(android.os.Build.VERSION.SDK_INT>=29)picker.setTextSize(dp(16));
        LinearLayout box=column();
        box.setPadding(dp(12),0,dp(12),0);
        add(box,picker,156,5);
        new android.app.AlertDialog.Builder(activity).setTitle(title).setView(box)
            .setPositiveButton("Готово",(dialog,which)->onSelect.accept(picker.getValue()))
            .setNegativeButton("Отмена",null).show();
    }
}
