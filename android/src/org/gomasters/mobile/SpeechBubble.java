package org.gomasters.mobile;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Stepped speech bubble. The tail points to the speaker at the upper left. */
final class SpeechBubble extends Drawable {
    private final Paint paint=new Paint();
    private final int unit;

    SpeechBubble(int unit) {this.unit=Math.max(1,unit);}

    private void block(Canvas c,int inset,int color) {
        Rect b=getBounds();
        int u=unit,left=b.left+2*u;
        paint.setColor(color);
        for(int step=0;step<3;step++) {
            int side=inset+(2-step)*u,edge=inset+step*u;
            c.drawRect(left+side,b.top+edge,b.right-side,b.bottom-edge,paint);
        }
        // The tail grows out of the left side.
        for(int step=0;step<2;step++)
            c.drawRect(left+inset-(step+1)*u,b.top+(5+step)*u+inset/2,left+inset,b.top+(9-step)*u-inset/2,paint);
    }

    @Override public void draw(Canvas canvas) {
        block(canvas,0,0xff1b120d);
        block(canvas,unit,0xfffff1cf);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() {return PixelFormat.TRANSLUCENT;}
}
