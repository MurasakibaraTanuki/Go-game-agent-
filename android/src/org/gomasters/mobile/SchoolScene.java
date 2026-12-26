package org.gomasters.mobile;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.Calendar;
import java.util.function.Consumer;

/** Decorative layer only. Neither the weather nor the clock affects play. */
final class SchoolScene extends View {
    private final Paint paint=new Paint();
    private final Rect target=new Rect();
    private final boolean garden, conversation, festival;
    private final SharedPreferences prefs;
    private final int pixel;
    private int weather;
    private Bitmap scene;
    private SchoolDay light;
    private Consumer<SchoolDay> greeting;
    private Shader fade;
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
        int base=MobileScreens.BACKGROUND;
        fade=new LinearGradient(0,0,0,Math.max(1,target.bottom),
            garden||conversation?new int[]{0x77131b26,0x00131b26,0x00131b26,base}:
                   new int[]{0x85131b26,0x48131b26,0xdd131b26,base},
            garden||conversation?new float[]{0,.15f,.60f,1}:new float[]{0,.14f,.33f,1},Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        if(scene==null||light==null||fade==null)return;
        paint.setColor(Color.WHITE);
        paint.setFilterBitmap(false);
        if(target.right<getWidth()) {
            canvas.save();
            canvas.translate(getWidth(),0);
            canvas.scale(-1,1);
            canvas.drawBitmap(scene,null,target,paint);
            canvas.restore();
            canvas.drawColor(0xbe131b26);
        }
        canvas.drawBitmap(scene,null,target,paint);
        if(!festival)canvas.drawColor(light.tint);

        boolean moving=weather!=2 && visible && hasWindowFocus() && ValueAnimator.areAnimatorsEnabled();
        double time=moving?(SystemClock.uptimeMillis()%86400000L)/1000.0:0;
        float rain=weather==3?SchoolDay.rain(System.currentTimeMillis()):weather==1?1:0;
        if(rain>0)canvas.drawARGB(Math.round(70*rain),21,45,76);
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
            if(rain<1)particles(canvas,time,false,1-rain);
            if(rain>0)particles(canvas,time,true,rain);
            canvas.restore();
            postInvalidateDelayed(rain>0?64:90);
        }
        paint.setColor(Color.WHITE);
        paint.setShader(fade);
        canvas.drawRect(0,0,getWidth(),getHeight(),paint);
        paint.setShader(null);
    }

    private void lantern(Canvas c,float x,float y,double t) {
        int cx=(int)(x*target.width()),cy=target.top+(int)(y*target.height());
        int r=Math.max(2,target.width()/32);
        for(int i=4;i>0;i--) {
            paint.setColor(0xffffac36);
            paint.setAlpha((int)((28+5*Math.sin(t*3+x))/(i*.52)));
            c.drawCircle(cx,cy,i*r,paint);
        }
        paint.setColor(0xffffdc76);
        c.drawRect(cx-r/2,cy-r/2,cx+r/2,cy+r/2,paint);
    }

    private void water(Canvas c,double t,float rain) {
        int w=target.width(),h=target.height();
        // Reflections on the pool, between the banks of the stream or behind the shoji.
        for(int i=0;i<16;i++) {
            double wave=t*(1.6+i%3*.5)+i*4.16;
            float x=(garden?.32f:.37f)+(i*17%31)*.009f;
            float y=garden?.69f+(i*7%13)*.008f:.291f+(i*7%13)*.004f;
            int left=(int)Math.round((x*w+Math.sin(wave)*pixel*2)/pixel)*pixel;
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
            int y=target.top+(int)((.343+((t*1.8+i*.31)%1)*.106)*h);
            paint.setColor(0x99dcffff);
            c.drawRect(x,y,x+pixel,y+(2+i%4)*pixel,paint);
        }
    }

    private void particles(Canvas c,double t,boolean rain,float intensity) {
        int width=Math.max(1,target.width()/pixel),height=Math.max(1,target.height()/pixel);
        int count=garden?(rain?165:32):(rain?38:9);
        for(int i=0;i<count*intensity;i++) {
            double phase=(t/(rain?1.1+i%4*.09:10+i%7)+i*.618034)%1;
            int y=target.top+((int)(phase*(height+10))-5)*pixel;
            if(!garden)y=target.top+(int)((.14+((phase*4)%1)*.21)*height)*pixel;
            int x=(int)((width*(1+i*.38197)-phase*20+(rain?0:9*Math.sin(t*1.4+i)))%width)*pixel;
            if(!garden)x=(int)(width*.19f+x*.59f/pixel)*pixel;
            if(rain) {
                paint.setColor(0x86c8edff);
                c.drawRect(x,y,x+pixel,y+pixel*3,paint);
                c.drawRect(x-pixel,y+pixel*3,x,y+pixel*5,paint);
            } else {
                paint.setColor(i%3==0?0xffffdb74:i%3==1?0xffff7547:0xfff59943);
                int side=Math.sin(t*2+i)>0?pixel:-pixel;
                c.drawRect(x,y,x+pixel*2,y+pixel,paint);
                c.drawRect(x+side,y+pixel,x+side+pixel*2,y+2*pixel,paint);
            }
        }
    }
}
