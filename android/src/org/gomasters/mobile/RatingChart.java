package org.gomasters.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import java.util.Collections;
import java.util.List;

final class RatingChart extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Integer> ratings;
    private final int min,max;

    RatingChart(Context context,List<Integer> ratings) {
        super(context);
        this.ratings=ratings;
        min=Math.min(PlayerRating.INITIAL-50,Collections.min(ratings)/50*50);
        max=Math.max(PlayerRating.INITIAL+50,(Collections.max(ratings)+49)/50*50);
        setContentDescription("График локального рейтинга по партиям. Начальный рейтинг "+ratings.get(0)+
            ". Текущий рейтинг "+ratings.get(ratings.size()-1)+".");
    }

    private float dp(float value){return value*getResources().getDisplayMetrics().density;}

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left=dp(44),right=getWidth()-dp(14),top=dp(14),bottom=getHeight()-dp(27);
        if(right<=left||bottom<=top)return;
        paint.setTextSize(dp(11));paint.setStrokeWidth(dp(1));paint.setTextAlign(Paint.Align.RIGHT);
        for(int i=0;i<=4;i++) {
            float y=top+(bottom-top)*i/4;
            paint.setColor(0xff665441);
            canvas.drawLine(left,y,right,y,paint);
            paint.setColor(MobileScreens.TEXT);
            canvas.drawText(Integer.toString(max-(max-min)*i/4),left-dp(5),y+dp(3),paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("0",left,bottom+dp(16),paint);
        if(ratings.size()>1) {
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(Integer.toString(ratings.size()-1),right,bottom+dp(16),paint);
        }
        paint.setColor(MobileScreens.GOLD);paint.setStrokeWidth(dp(2));
        float x=left,y=bottom-(ratings.get(0)-min)*(bottom-top)/(max-min);
        canvas.drawCircle(x,y,dp(2.5f),paint);
        for(int i=1;i<ratings.size();i++) {
            float nextX=left+i*(right-left)/(ratings.size()-1);
            float nextY=bottom-(ratings.get(i)-min)*(bottom-top)/(max-min);
            canvas.drawLine(x,y,nextX,nextY,paint);
            x=nextX;y=nextY;
        }
        canvas.drawCircle(x,y,dp(3),paint);
    }
}
