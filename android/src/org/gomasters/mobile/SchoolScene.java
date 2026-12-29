package org.gomasters.mobile;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.View;
import android.view.animation.AnimationUtils;
import java.util.Calendar;
import java.util.function.Consumer;

/** Decorative layer only. Neither the weather nor the clock affects play. */
final class SchoolScene extends View {
    private final Paint paint=new Paint();
    private final Rect target=new Rect();
    private final boolean garden, conversation, festival;
    private final SharedPreferences prefs;
    private static final Xfermode ADD=new PorterDuffXfermode(PorterDuff.Mode.ADD);
    /** Strength of the lantern flame along its cycle. */
    private static final int[] FLAME={205,212,224,236,242,238,226,214,206,200,196,200,210,222,218,208};
    private final int pixel;
    private final MobileScreens ui;
    private int weather;
    private Season season;
    private Bitmap art;
    private Bitmap scene;
    // Water, rain and leaves on the grid of the picture. Its colours change a few times per second.
    private PixelFlow flow;
    private Bitmap overlay;
    private int painted=-1;
    private SchoolDay light;
    private Consumer<SchoolDay> greeting;
    private Shader fade;
    /** The setting of the board light also switches the shafts in the garden and the classroom. */
    private final SharedPreferences game;
    private Bitmap shafts,glow;
    private SchoolDay shaftsLight;
    private boolean visible;
    /** The garden lives on behind the window of the weather, so the choice is seen at once. */
    private boolean choosing;
    private final Runnable clock=new Runnable() {
        @Override public void run() {
            if(!visible)return;
            SchoolDay next=now();
            if(next!=light) {
                light=next;
                if(greeting!=null)greeting.accept(next);
            }
            invalidate();
            postDelayed(this,60000-System.currentTimeMillis()%60000);
        }
    };

    SchoolScene(Activity host,MobileScreens ui,boolean garden) {
        this(host,ui,garden,false);
    }

    SchoolScene(Activity host,MobileScreens ui,boolean garden,boolean conversation) {
        super(host);
        this.ui=ui;
        this.conversation=conversation;
        this.garden=garden;
        festival=garden&&conversation;
        prefs=host.getSharedPreferences("school",0);
        weather=prefs.getInt("weather",3);
        game=host.getSharedPreferences("game",0);
        pixel=Math.max(1,Math.round(1.4f*getResources().getDisplayMetrics().density));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setBackgroundColor(MobileScreens.BACKGROUND);
        MobileScreens.Artwork kind=festival?MobileScreens.Artwork.FESTIVAL:garden?MobileScreens.Artwork.GARDEN:MobileScreens.Artwork.ROOM;
        ui.load(kind,image->{
            art=image;flow=ui.flow(kind,image);
            overlay=Bitmap.createBitmap(PixelFlow.WIDTH,PixelFlow.HEIGHT,Bitmap.Config.ARGB_8888);
            repaint();
        });
    }

    void onLight(Consumer<SchoolDay> update) {
        greeting=update;
        update.accept(now());
    }

    /** The time of day of the board also rules here. */
    private SchoolDay now() {
        int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        SchoolDay chosen=Atmosphere.day(game.getInt(Atmosphere.KEY,0),hour);
        return chosen==null?SchoolDay.at(hour):chosen;
    }

    private void repaint() {
        Season wanted=Season.of(prefs.getInt("season",0),Calendar.getInstance().get(Calendar.MONTH));
        if(art==null)return;
        season=wanted;
        ui.season(festival?MobileScreens.Artwork.FESTIVAL:garden?MobileScreens.Artwork.GARDEN:MobileScreens.Artwork.ROOM,wanted,art,image->{
            if(season==wanted) {scene=image;invalidate();}
        });
    }

    /** Weather, season and time of day. Every change is visible at once. */
    void choose(Runnable changed) {
        android.widget.LinearLayout page=ui.column();
        ui.stepper(page,"Погода",java.util.Arrays.asList("По сезону","Дождь","Штиль","Меняется сама"),weather,
            value->{weather=value;prefs.edit().putInt("weather",value).apply();invalidate();changed.run();});
        ui.stepper(page,"Время года",java.util.Arrays.asList("По календарю","Весна","Лето","Осень","Зима"),prefs.getInt("season",0),
            value->{prefs.edit().putInt("season",value).apply();repaint();changed.run();});
        ui.stepper(page,"Время суток",Atmosphere.CHOICES,game.getInt(Atmosphere.KEY,0),value->{
            game.edit().putInt(Atmosphere.KEY,value).apply();
            removeCallbacks(clock);clock.run();changed.run();
        });
        GameDialog window=ui.dialog("Погода и время").content(page).button("Готово",true,null);
        window.setOnDismissListener(d->{choosing=false;invalidate();});
        choosing=true;
        invalidate();
        window.show();
    }

    String seasonName() {
        return Season.of(prefs.getInt("season",0),Calendar.getInstance().get(Calendar.MONTH)).label;
    }

    @Override public void onVisibilityAggregated(boolean shown) {
        super.onVisibilityAggregated(shown);
        visible=shown;
        removeCallbacks(clock);
        if(shown)clock.run();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(focused)invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        visible=false;
        removeCallbacks(clock);
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        boolean split=garden&&!festival&&w>h*1.25f;
        int width=split?w/2:w;
        int imageHeight=Math.round(1.5f*width);
        int top=garden?0:-Math.round(imageHeight*.075f);
        if(imageHeight>h*1.6f)top=Math.min(top,Math.round(h*.50f-imageHeight*(garden?.34f:.24f)));
        target.set(0,top,width,top+imageHeight);
        shafts=null;glow=null;
        int base=MobileScreens.BACKGROUND;
        fade=new LinearGradient(0,0,0,Math.max(1,target.bottom),
            garden||conversation?new int[]{0x77131b26,0x00131b26,0x00131b26,base}:
                   new int[]{0x60131b26,0x38131b26,0x9a131b26,base},
            garden||conversation?new float[]{0,.15f,.60f,1}:new float[]{0,.12f,.40f,.92f},Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        if(scene==null||season==null||light==null||fade==null)return;
        paint.setColor(Color.WHITE);
        paint.setFilterBitmap(false);
        paint.setColorFilter(festival?null:garden?Atmosphere.outdoors(light):Atmosphere.indoors(light));
        if(target.right<getWidth()) {
            canvas.save();
            canvas.translate(getWidth(),0);
            canvas.scale(-1,1);
            canvas.drawBitmap(scene,null,target,paint);
            canvas.restore();
            canvas.drawColor(0xbe131b26);
        }
        canvas.drawBitmap(scene,null,target,paint);
        if(!garden) {
            // Only the view behind the window follows the sky.
            canvas.save();
            canvas.clipRect(target.left+.185f*target.width(),target.top+.135f*target.height(),
                target.left+.783f*target.width(),target.top+.353f*target.height());
            paint.setColorFilter(Atmosphere.outdoors(light));
            canvas.drawBitmap(scene,null,target,paint);
            canvas.restore();
        }
        paint.setColorFilter(null);

        boolean moving=visible && (choosing || hasWindowFocus()) && ValueAnimator.areAnimatorsEnabled();
        long now=AnimationUtils.currentAnimationTimeMillis();
        int tick=moving?(int)(now/PixelFlow.TICK_MS&0x3fffffff):Math.max(0,painted);
        float rain=weather==3?SchoolDay.rain(System.currentTimeMillis()):weather==1?1:0;
        if(rain<1)sunlight(canvas,1-rain);
        if(rain>0&&garden&&season!=Season.WINTER)canvas.drawARGB(Math.round(30*rain),40,62,92);
        if(!festival&&(light==SchoolDay.NIGHT||light==SchoolDay.DUSK)) {
            if(garden) {
                lantern(canvas,.302f,.28f,tick);
                lantern(canvas,.702f,.28f,tick+7);
            } else lantern(canvas,.906f,.175f,tick);
        }
        // Under another window the picture stands still, nothing disappears from it.
        if(moving||painted>=0) {
            if(tick!=painted) {
                painted=tick;
                // In calm weather nothing falls through the air. The water runs always.
                boolean calm=weather==2;
                flow.paint(tick,rain,calm?0:garden?170:60,calm?0:garden?26:8,festival?Season.AUTUMN:season,light==SchoolDay.NIGHT||light==SchoolDay.DUSK);
                overlay.setPixels(flow.pixels,0,PixelFlow.WIDTH,0,0,PixelFlow.WIDTH,PixelFlow.HEIGHT);
            }
            paint.setColor(Color.WHITE);
            paint.setColorFilter(festival?null:Atmosphere.outdoors(light));
            canvas.drawBitmap(overlay,null,target,paint);
            paint.setColorFilter(null);
            // Sleep until the colours change again.
            if(moving)postInvalidateDelayed(PixelFlow.TICK_MS-now%PixelFlow.TICK_MS);
        }
        paint.setColor(Color.WHITE);
        paint.setShader(fade);
        canvas.drawRect(0,0,getWidth(),getHeight(),paint);
        paint.setShader(null);
    }

    private void sunlight(Canvas c,float strength) {
        if(festival||light==SchoolDay.NIGHT||Atmosphere.day(game.getInt(Atmosphere.KEY,0),12)==null)return;
        if(shafts==null||shaftsLight!=light) {
            shaftsLight=light;
            shafts=Atmosphere.shafts(light,target.width()/pixel+1,target.height()/pixel+1);
        }
        paint.setColor(Color.WHITE);
        paint.setAlpha(Math.round(255*strength));
        c.save();
        c.translate(target.left,target.top);
        c.scale(pixel,pixel);
        c.drawBitmap(shafts,0,0,paint);
        c.restore();
        paint.setAlpha(255);
    }

    private void lantern(Canvas c,float x,float y,int tick) {
        int cx=(int)(x*target.width()),cy=target.top+(int)(y*target.height());
        int r=Math.max(2,target.width()/32);
        if(glow==null)glow=Atmosphere.glow(Math.max(4,4*r/pixel));
        // Added light keeps the painted lantern visible.
        paint.setColor(Color.WHITE);
        paint.setXfermode(ADD);
        paint.setAlpha(FLAME[(tick/2&0x3fffffff)%FLAME.length]);
        c.save();
        c.translate(cx/pixel*pixel,cy/pixel*pixel);
        c.scale(pixel,pixel);
        c.drawBitmap(glow,-glow.getWidth()/2,-glow.getHeight()/2,paint);
        c.restore();
        paint.setXfermode(null);
    }
}
