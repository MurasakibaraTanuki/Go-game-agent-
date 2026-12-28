package org.gomasters.mobile;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Winning chances: the black part on the left, the white part on the right. */
final class BalanceBar extends View {
    private final Paint paint=new Paint();
    private float black=.5f;

    BalanceBar(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void show(float chance) {black=chance;invalidate();}

    @Override protected void onDraw(Canvas canvas) {
        int unit=Math.max(1,Math.round(1.5f*getResources().getDisplayMetrics().density)),w=getWidth(),h=getHeight();
        paint.setColor(0xff557573);canvas.drawRect(0,0,w,h,paint);
        int split=unit+Math.round((w-2*unit)*black);
        paint.setColor(0xff0c0f16);canvas.drawRect(unit,unit,split,h-unit,paint);
        paint.setColor(0xfff8f0df);canvas.drawRect(split,unit,w-unit,h-unit,paint);
    }
}
