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
    /** Side of a drawn pixel. Moving things keep this size, but glide over the finer pixels of the screen. */
    private final int pixel;
    private int weather;
    private Bitmap scene;
    private SchoolDay light;
    private Consumer<SchoolDay> greeting;
    private Shader fade;
    /** The setting of the board light also switches the shafts in the garden and the classroom. */
    private final SharedPreferences game;
    private Bitmap shafts,glow;
    private SchoolDay shaftsLight;
    private boolean visible;
    private final Runnable clock=new Runnable() {
        @Override public void run() {
            if(!visible)return;
            SchoolDay next=SchoolDay.at(Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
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
        this.conversation=conversation;
        this.garden=garden;
        festival=garden&&conversation;
        prefs=host.getSharedPreferences("school",0);
        weather=prefs.getInt("weather",3);
        game=host.getSharedPreferences("game",0);
        pixel=Math.max(1,Math.round(1.4f*getResources().getDisplayMetrics().density));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setBackgroundColor(MobileScreens.BACKGROUND);
        ui.load(festival?MobileScreens.Artwork.FESTIVAL:garden?MobileScreens.Artwork.GARDEN:MobileScreens.Artwork.ROOM,
            image->{scene=image;invalidate();});
    }

    void onLight(Consumer<SchoolDay> update) {
        greeting=update;
        update.accept(SchoolDay.at(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)));
    }

    void nextWeather() {
        weather=(weather+1)%4;
        prefs.edit().putInt("weather",weather).apply();
        invalidate();
    }

    String weatherName(){return weather==0?"Листопад":weather==1?"Дождь":weather==2?"Штиль":"Автопогода";}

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
        if(scene==null||light==null||fade==null)return;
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

        boolean moving=weather!=2 && visible && hasWindowFocus() && ValueAnimator.areAnimatorsEnabled();
        double time=moving?(AnimationUtils.currentAnimationTimeMillis()%86400000L)/1000.0:0;
        float rain=weather==3?SchoolDay.rain(System.currentTimeMillis()):weather==1?1:0;
        if(rain<1)sunlight(canvas,1-rain);
        if(rain>0&&garden)canvas.drawARGB(Math.round(30*rain),40,62,92);
        if(!festival&&(light==SchoolDay.NIGHT||light==SchoolDay.DUSK)) {
            if(garden) {
                lantern(canvas,.302f,.28f,time);
                lantern(canvas,.702f,.28f,time);
            } else lantern(canvas,.906f,.175f,time);
        }
        if(moving) {
            canvas.save();
            if(!garden)canvas.clipRect(.19f*getWidth(),target.top+.14f*target.height(),
                .78f*getWidth(),target.top+.35f*target.height());
            if(!festival)water(canvas,time,rain);
            if(rain<1)leaves(canvas,time,1-rain);
            if(rain>0) {
                splashes(canvas,time,rain);
                rain(canvas,time,rain);
            }
            canvas.restore();
            postInvalidateOnAnimation();
        }
        paint.setColor(Color.WHITE);
        paint.setShader(fade);
        canvas.drawRect(0,0,getWidth(),getHeight(),paint);
        paint.setShader(null);
    }

    /** Changes little from frame to frame, but never repeats the same columns. */
    private static float random(int a,int b) {return (PixelBoard.noise(a,b)&0xffff)/65536f;}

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

    private void lantern(Canvas c,float x,float y,double t) {
        int cx=(int)(x*target.width()),cy=target.top+(int)(y*target.height());
        int r=Math.max(2,target.width()/32);
        if(glow==null)glow=Atmosphere.glow(Math.max(4,4*r/pixel));
        // Added light keeps the painted lantern visible. The flame breathes slowly.
        paint.setColor(Color.WHITE);
        paint.setXfermode(ADD);
        paint.setAlpha((int)(205+28*Math.sin(t*2.3+x*9)+14*Math.sin(t*5.1+x*4)));
        c.save();
        c.translate(cx/pixel*pixel,cy/pixel*pixel);
        c.scale(pixel,pixel);
        c.drawBitmap(glow,-glow.getWidth()/2,-glow.getHeight()/2,paint);
        c.restore();
        paint.setXfermode(null);
    }

    private void water(Canvas c,double t,float rain) {
        int w=target.width(),h=target.height();
        // Reflections on the pool, between the banks of the stream or behind the shoji.
        for(int i=0;i<16;i++) {
            double wave=t*(1.6+i%3*.5)+i*4.16;
            float x=(garden?.32f:.37f)+(i*17%31)*.009f;
            float y=garden?.69f+(i*7%13)*.008f:.291f+(i*7%13)*.004f;
            int left=(int)Math.round(x*w+Math.sin(wave)*pixel*2);
            int top=target.top+Math.round(y*h/pixel)*pixel;
            paint.setColor(0xffccfff0);
            paint.setAlpha((int)((1+Math.sin(wave))*66));
            int length=(2+i%5)*pixel;
            c.drawRect(left,top,left+length,top+pixel,paint);
            if(rain>.45f)c.drawRect(left+pixel,top+2*pixel,left+length-pixel,top+3*pixel,paint);
        }
        if(!garden)return;
        for(int i=0;i<14;i++) {
            int x=Math.round((.028f+i%6*.009f)*w);
            double fall=(t*1.8+i*.31)%1;
            int y=target.top+(int)((.343+fall*.106)*h);
            paint.setColor(0xffdcffff);
            paint.setAlpha((int)(170*Math.sin(Math.PI*fall)));
            c.drawRect(x,y,x+pixel,y+(2+i%4)*pixel,paint);
        }
    }

    /** Three depths: near drops are longer, brighter and faster. */
    private void rain(Canvas c,double t,float intensity) {
        float slant=(float)(.15+.025*Math.sin(t*.35));
        float left=garden?0:.19f*getWidth(),top=garden?0:target.top+.14f*target.height();
        float width=garden?target.width():.59f*getWidth(),height=garden?Math.min(getHeight(),target.bottom):.21f*target.height();
        int count=garden?300:80;
        for(int i=0;i<count;i++) {
            float strength=Math.min(1,count*intensity-i);
            if(strength<=0)break;
            int depth=i%6==0?2:i%2==0?1:0;
            int parts=garden?3+2*depth:2+depth;
            float length=parts*2*pixel;
            double run=t/((garden?1:.62)*(.98-.2*depth+.12*random(i,1)))+random(i,2);
            float y=(float)((run-Math.floor(run))*(height+length));
            float x=random(i,(int)((long)run%100000)+7)*(width+slant*height)-slant*height+slant*y;
            // The streak follows the path of the drop and fades towards its tail.
            for(int part=0;part<parts;part++) {
                float py=top+y-part*2*pixel,px=left+x-slant*part*2*pixel;
                if(py<top-2*pixel||px<left-pixel||px>left+width)continue;
                paint.setColor(0xffd2ecff);
                paint.setAlpha((int)(strength*(72+46*depth)*(parts-part)/parts));
                c.drawRect(Math.round(px),Math.round(py)-2*pixel,Math.round(px)+pixel,Math.round(py),paint);
            }
        }
    }

    /** Rings on the water and small sprays on everything else. The picture itself tells where the water is. */
    private void splashes(Canvas c,double t,float intensity) {
        int count=garden?70:18;
        for(int i=0;i<count*intensity;i++) {
            double run=t/(.55+.35*random(i,3))+random(i,4);
            float life=(float)(run-Math.floor(run));
            int turn=(int)((long)run%100000);
            float u=garden?.02f+.96f*random(i*7+1,turn):.22f+.54f*random(i*7+1,turn);
            float v=garden?.47f+.52f*random(i*7+2,turn):.285f+.06f*random(i*7+2,turn);
            int color=scene.getPixel((int)(u*scene.getWidth()),(int)(v*scene.getHeight()));
            boolean water=Color.blue(color)>Color.red(color)+40&&Color.green(color)>Color.red(color)+25;
            float x=target.left+u*target.width(),y=target.top+v*target.height();
            // Things farther away are higher in the picture and smaller.
            float size=pixel*(garden?1.5f+4*(v-.47f):1.4f);
            paint.setColor(0xffd2ecff);
            if(water) {
                float radius=size*(1+3.4f*life);
                paint.setAlpha((int)(170*(1-life)));
                int dots=8+(int)(6*life);
                for(int k=0;k<dots;k++) {
                    double angle=2*Math.PI*k/dots;
                    int px=Math.round(x+radius*(float)Math.cos(angle)),py=Math.round(y+radius*.42f*(float)Math.sin(angle));
                    c.drawRect(px,py,px+pixel,py+Math.max(1,pixel/2),paint);
                }
            } else if(life<.6f) {
                float jump=life/.6f;
                paint.setAlpha((int)(150*(1-jump)));
                for(int side=-1;side<=1;side++) {
                    float height=(side==0?2.6f:1.7f)*size*4*jump*(1-jump);
                    int px=Math.round(x+side*size*1.7f*jump),py=Math.round(y-height);
                    c.drawRect(px,py,px+pixel,py+pixel,paint);
                }
            }
        }
    }

    private void leaves(Canvas c,double t,float intensity) {
        float left=garden?0:.19f*getWidth(),top=garden?target.top:target.top+.14f*target.height();
        float width=garden?target.width():.59f*getWidth(),height=(garden?1:.21f)*target.height();
        int count=garden?30:9;
        for(int i=0;i<count;i++) {
            float strength=Math.min(1,count*intensity-i);
            if(strength<=0)break;
            double run=t/((garden?1:.5)*(13+7*random(i,5)))+random(i,6);
            float fall=(float)(run-Math.floor(run));
            int turn=(int)((long)run%100000);
            // A leaf glides from side to side: it slows down at the end of each swing and drops faster in between.
            double swing=t*(1.1+.5*random(i,8))+i*2.4;
            float reach=(garden?11:4)*pixel;
            float x=left+random(i,turn+9)*width*1.1f-fall*width*.12f+(float)Math.sin(swing)*reach;
            float y=top+fall*(height+8*pixel)-4*pixel-(float)Math.cos(2*swing)*reach*.22f;
            paint.setColor(i%3==0?0xffffdb74:i%3==1?0xffff7547:0xfff59943);
            paint.setAlpha((int)(255*strength*Math.min(1,Math.min(fall,1-fall)*12)));
            // It turns with the swing, so its two halves slide past each other.
            int px=Math.round(x),py=Math.round(y),shift=Math.round((float)Math.cos(swing)*pixel);
            c.drawRect(px,py,px+2*pixel,py+pixel,paint);
            c.drawRect(px+shift,py+pixel,px+shift+2*pixel,py+2*pixel,paint);
        }
    }
}
