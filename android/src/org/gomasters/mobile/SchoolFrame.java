package org.gomasters.mobile;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Stepped corners and an inset highlight, snapped to the logical pixel grid. */
final class SchoolFrame extends Drawable {
    private final Paint paint=new Paint();
    private final int unit;
    private final boolean gold;

    SchoolFrame(int unit,boolean gold) {
        this.unit=unit;
        this.gold=gold;
    }

    @Override public void draw(Canvas canvas) {
        Rect b=getBounds();
        int p=Math.min(unit,Math.min(b.height(),b.width())/12);
        if(p<1)return;
        canvas.save();
        canvas.translate(b.left,b.top);
        int w=b.width(),h=b.height();
        layer(canvas,w,h,0,3*p,0xff101422);
        layer(canvas,w,h,p,2*p,gold?0xffb66532:0xff557573);
        layer(canvas,w,h,2*p,p,gold?0xffffdf95:0xff344c50);
        layer(canvas,w,h-2*p,3*p,p,gold?0xffffbd5b:0xf4192b35);
        paint.setColor(gold?0xffef9a43:0xff15222e);
        canvas.drawRect(4*p,h-5*p,w-4*p,h-3*p,paint);
        canvas.restore();
    }

    private void layer(Canvas c,int w,int h,int pad,int step,int color) {
        paint.setColor(color);
        c.drawRect(pad+step,pad,w-pad-step,h-pad,paint);
        c.drawRect(pad,pad+step,w-pad,h-pad-step,paint);
        if(step>unit)c.drawRect(pad+unit,pad+unit,w-pad-unit,h-pad-unit,paint);
    }

    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
}
