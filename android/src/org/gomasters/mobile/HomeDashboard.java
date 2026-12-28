package org.gomasters.mobile;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Date;
import java.util.function.Consumer;

final class HomeDashboard {
    enum Page {HOME, PLAY, NEW_GAME, PUZZLES, ARCHIVE, SETTINGS, PROFILE, NOVEL_VISUALS}
    private static final int INK=0xff181512, CREAM=0xffffefd5, GOLD=0xffedb567, MUTED=0xffbbaa92, EDGE=0xff826043;
    private final Activity host;
    private final MobileScreens ui;

    HomeDashboard(Activity host,MobileScreens ui) {this.host=host;this.ui=ui;}

    void show(GameArchive.Entry last,boolean running,Consumer<Page> open,Runnable openLast) {
        LinearLayout shell=ui.column();
        shell.setBackgroundColor(INK);
        FrameLayout stage=new FrameLayout(host);
        shell.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        stage.addView(new Waves(),new FrameLayout.LayoutParams(-1,d(86),Gravity.BOTTOM));
        ScrollView scroll=new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        stage.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout body=ui.column();
        body.setPadding(d(14),d(8),d(14),d(18));
        scroll.addView(body);
        brand(body);
        ImageView hero=ui.artwork();
        hero.setBackground(panel(false,16));
        hero.setClipToOutline(true);
        ui.add(body,hero,Math.min(245,Math.max(162,host.getResources().getConfiguration().screenHeightDp/4)),12);
        ui.add(body,tile("Новая партия","board",true,()->open.accept(Page.NEW_GAME)),-2,15);
        ui.add(body,tile("Новелла: проверка сцен","board",false,()->open.accept(Page.NOVEL_VISUALS)),-2,8);
        ui.add(body,tile("Настройки","gear",false,()->open.accept(Page.SETTINGS)),-2,8);
        if(last!=null) {
            ui.section(body,running?"Продолжить партию":"Последняя партия");
            LinearLayout card=ui.column();
            card.setBackground(panel(false,14));
            card.setPadding(d(12),d(10),d(12),d(10));
            LinearLayout row=new LinearLayout(host);
            row.setGravity(Gravity.CENTER_VERTICAL);
            Goban diagram=new Goban(host,point->{});
            GameRecord record=new GameRecord(last.moves,last.komi);
            diagram.stones=record.position(record.size());
            diagram.last=record.last(record.size());diagram.moveCount=record.size();diagram.describe();
            diagram.setEnabled(false);
            diagram.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(diagram,new LinearLayout.LayoutParams(d(112),d(112)));
            LinearLayout info=ui.column();
            info.setPadding(d(15),0,0,0);
            info.addView(text("Юки  ·  "+last.rank,17,CREAM,true));
            ui.add(info,text("Ходов "+record.size()+"  ·  19 × 19",14,MUTED,false),-2,5);
            ui.add(info,text(last.label+"   ›",16,GOLD,true),-2,8);
            row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            card.addView(row);
            card.setContentDescription(running?"Продолжить партию":"Последняя партия");
            card.setFocusable(true);
            card.setOnClickListener(v->openLast.run());
            ui.add(body,card,-2,12);
        } else {
            ui.section(body,"Привет, я Юки!");
            ui.detail(body,"Сыграем? После партии вместе посмотрим, где можно было сыграть сильнее.");
        }
        shell.addView(bottom(Page.HOME,open));
        host.setContentView(shell);
    }

    private int d(int n) {return ui.dp(n);}

    private TextView text(String value,int size,int color,boolean bold) {
        TextView v=ui.text(value,size,color,false);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return v;
    }

    private void brand(LinearLayout root) {
        LinearLayout row=new LinearLayout(host);
        row.setGravity(Gravity.CENTER);
        row.addView(new Symbol("brand",GOLD),new LinearLayout.LayoutParams(d(48),d(48)));
        TextView name=ui.text("Yuki Go",29,CREAM,true);
        LinearLayout.LayoutParams title=new LinearLayout.LayoutParams(-2,-2);
        title.leftMargin=d(10);row.addView(name,title);
        ui.add(root,row,57,0);
        View border=new View(host);
        border.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{INK,EDGE,GOLD,EDGE,INK}));
        ui.add(root,border,1,3);
    }

    private LinearLayout tile(String title,String icon,boolean bright,Runnable action) {
        LinearLayout button=new LinearLayout(host);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(d(15),d(7),d(16),d(7));
        button.setMinimumHeight(d(66));
        button.setBackground(ripple(panel(bright,11),bright?0x33241608:0x55e6ac65));
        int color=bright?0xff231608:GOLD;
        button.addView(new Symbol(icon,color),new LinearLayout.LayoutParams(d(22),d(22)));
        TextView label=text(title,18,bright?color:CREAM,true);
        label.setMaxLines(2);
        LinearLayout.LayoutParams labelSlot=new LinearLayout.LayoutParams(0,-2,1);
        labelSlot.leftMargin=d(7);button.addView(label,labelSlot);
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
        row.setBackground(ripple(panel(false,11),0x44e9ac58));
        row.addView(new Symbol("stones",GOLD),new LinearLayout.LayoutParams(d(30),d(30)));
        LinearLayout summary=ui.column();
        summary.setPadding(d(8),0,d(6),0);
        summary.addView(text("Юки · "+entry.rank,14,CREAM,true));
        String date=entry.date>0?DateFormat.getDateInstance(DateFormat.SHORT).format(new Date(entry.date))+" · ":"";
        summary.addView(text(date+entry.moves.size()+" ходов",11,MUTED,false));
        row.addView(summary,new LinearLayout.LayoutParams(0,-2,1));
        TextView result=text(entry.label,11,0xffe2dbc3,true);
        result.setMaxLines(2);
        result.setGravity(Gravity.CENTER);
        result.setPadding(d(7),d(5),d(7),d(5));
        boolean lost=entry.label.startsWith("Поражение"),won=entry.label.startsWith("Победа");
        result.setBackground(round(lost?0xff472d24:won?0xff343b29:0xff352b20,12,
            lost?0xffa36a58:won?0xff707459:EDGE));
        row.addView(result,new LinearLayout.LayoutParams(-2,-2));
        row.setFocusable(true);row.setOnClickListener(v->open.run());
        return row;
    }

    LinearLayout bottom(Page current,Consumer<Page> open) {
        LinearLayout rail=new LinearLayout(host);
        rail.setPadding(d(7),d(5),d(7),d(5));
        rail.setBackground(round(0xff262018,0,EDGE));
        String[] labels={"Домой","Задачи","Партии","Профиль"};
        String[] icons={"home","grid","stack","person"};
        Page[] pages={Page.HOME,Page.PUZZLES,Page.ARCHIVE,Page.PROFILE};
        for(int i=0;i<labels.length;i++) {
            Page page=pages[i];
            boolean selected=page==current;
            int color=selected?0xff251708:GOLD;
            LinearLayout tab=ui.column();
            tab.setGravity(Gravity.CENTER);
            tab.setBackground(ripple(selected?panel(true,12):round(0xff262018,12,0),0x44ad743a));
            tab.addView(new Symbol(icons[i],color),new LinearLayout.LayoutParams(d(23),d(23)));
            TextView tabLabel=text(labels[i],11,selected?color:CREAM,true);
            tabLabel.setGravity(Gravity.CENTER);
            tab.addView(tabLabel);
            tab.setFocusable(true);tab.setSelected(selected);tab.setContentDescription(labels[i]);
            tab.setOnClickListener(v->open.accept(page));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,d(51),1);
            p.leftMargin=d(2);p.rightMargin=d(2);rail.addView(tab,p);
        }
        return rail;
    }

    private GradientDrawable panel(boolean gold,int radius) {
        GradientDrawable shape=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            gold?new int[]{0xffffd18a,0xffdc994c}:new int[]{0xff383026,0xff262018});
        shape.setCornerRadius(d(radius));shape.setStroke(d(1),gold?0xfff1c684:EDGE);
        return shape;
    }

    private GradientDrawable round(int color,int radius,int border) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);shape.setCornerRadius(d(radius));
        if(border!=0)shape.setStroke(d(1),border);
        return shape;
    }

    private RippleDrawable ripple(GradientDrawable base,int tone) {
        return new RippleDrawable(ColorStateList.valueOf(tone),base,null);
    }

    private final class Waves extends View {
        private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        Waves() {
            super(host);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            pen.setColor(0x686a482c);
            pen.setStyle(Paint.Style.STROKE);
        }
        @Override protected void onDraw(Canvas c) {
            pen.setStrokeWidth(Math.max(1,getResources().getDisplayMetrics().density*.6f));
            float spacing=getWidth()/4f;
            for(int i=-1;i<=4;i++) {
                float center=i*spacing+spacing*.24f;
                float y=getHeight()*(i%2==0?1.13f:1.4f);
                for(int j=1;j<=6;j++) {
                    float r=spacing*(.23f+j*.10f);
                    c.drawArc(center-r,y-r,center+r,y+r,188,164,false,pen);
                }
            }
        }
    }

    private final class Symbol extends View {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        final String icon;
        final int color;
        Symbol(String icon,int color) {
            super(host);this.icon=icon;this.color=color;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas canvas) {
            canvas.save();canvas.scale(getWidth()/24f,getHeight()/24f);
            pen.setColor(color);pen.setStrokeWidth(1.45f);
            pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
            pen.setStyle(Paint.Style.STROKE);
            switch(icon) {
                case "brand":
                    canvas.drawArc(1.5f,1.5f,22.5f,22.5f,27,307,false,pen);
                    pen.setStrokeWidth(.55f);
                    for(int i=7;i<=17;i+=5) {
                        canvas.drawLine(i,5,i,19,pen);canvas.drawLine(5,i,19,i,pen);
                    }
                    stones(canvas);break;
                case "stones":stones(canvas);break;
                case "home":
                    shape(canvas,3,11,12,3,21,11,19,11,19,21,5,21,5,11,3,11);
                    shape(canvas,10,21,10,15,14,15,14,21);break;
                case "grid":
                    for(int x=4;x<=14;x+=10)for(int y=4;y<=14;y+=10)
                        canvas.drawRoundRect(x,y,x+6,y+6,1,1,pen);
                    break;
                case "stack":
                    shape(canvas,2,8,12,2,22,8,12,14,2,8);
                    shape(canvas,3,12,12,18,21,12);shape(canvas,3,16,12,22,21,16);break;
                case "person":
                    canvas.drawCircle(12,7,4,pen);canvas.drawRoundRect(4,13,20,22,4,4,pen);break;
                case "board":
                    for(int i=5;i<=19;i+=7){canvas.drawLine(i,2,i,22,pen);canvas.drawLine(2,i,22,i,pen);}
                    pen.setStyle(Paint.Style.FILL);canvas.drawCircle(19,19,3.4f,pen);break;
                case "play":shape(canvas,6,3,21,12,6,21,6,3);break;
                case "chart":
                    pen.setStyle(Paint.Style.FILL);
                    for(int i=0;i<4;i++) canvas.drawRoundRect(3+i*5,14-i*3,6+i*5,21,1,1,pen);
                    break;
                case "gear":
                    canvas.drawCircle(12,12,7,pen);canvas.drawCircle(12,12,3,pen);
                    for(int i=0;i<8;i++){
                        canvas.drawLine(12,2,12,5,pen);canvas.rotate(45,12,12);
                    }
                    break;
                default: break;
            }
            canvas.restore();
        }
        private void shape(Canvas canvas,float... coords) {
            Path path=new Path();path.moveTo(coords[0],coords[1]);
            for(int i=2;i<coords.length;i+=2)path.lineTo(coords[i],coords[i+1]);
            canvas.drawPath(path,pen);
        }
        private void stones(Canvas canvas) {
            pen.setStyle(Paint.Style.FILL);
            pen.setColor(0xff211b15);canvas.drawCircle(9.3f,11.5f,4.1f,pen);
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(.65f);
            pen.setColor(GOLD);canvas.drawCircle(9.3f,11.5f,4.1f,pen);
            pen.setStyle(Paint.Style.FILL);pen.setColor(CREAM);canvas.drawCircle(15.f,14.5f,4.1f,pen);
        }
    }
}
