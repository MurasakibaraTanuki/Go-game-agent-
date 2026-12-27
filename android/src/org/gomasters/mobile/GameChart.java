package org.gomasters.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Plot positions on the original move axis, including the initial board. */
final class GameChart extends View {
    private final PositionAnalysis.TimelinePoint[] points;
    private final boolean score;
    private final IntConsumer select;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int selected;
    static final class Layer {android.graphics.Bitmap image;double limit;}
    private final Layer layer;
    private final Timeline timeline;

    GameChart(Context context,Timeline timeline,boolean score,IntConsumer select) {
        super(context);
        this.timeline=timeline;this.layer=score?timeline.lead:timeline.win;this.points=timeline.points;this.score=score;this.select=select;
        setContentDescription(score?"График перевеса чёрных":"График вероятности победы чёрных");
    }

    void highlight(int turn) {selected=turn;invalidate();}
    private float dp(float value) {return value*getResources().getDisplayMetrics().density;}
    private float left() {return dp(45);}
    private float right() {return Math.max(left()+1,getWidth()-dp(16));}
    private float x(int turn) {return left()+turn*(right()-left())/Math.max(1,points.length-1);}

    private float y(double value,double limit,float top,float bottom) {
        return bottom-(float)((score?(value+limit)/(2*limit):value)*(bottom-top));
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float top=dp(12),bottom=getHeight()-dp(22);
        if(bottom<=top)return;
        if(timeline.ready()) {
            android.graphics.Bitmap cached=layer.image;
            if(cached==null||cached.getWidth()!=getWidth()||cached.getHeight()!=getHeight()) {
                layer.image=android.graphics.Bitmap.createBitmap(getWidth(),getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
                plot(new Canvas(layer.image),top,bottom);
            }
            c.drawBitmap(layer.image,0,0,null);
        } else plot(c,top,bottom);
        paint.setStrokeWidth(dp(1));paint.setColor(0xffe0ccaa);
        c.drawLine(x(selected),top,x(selected),bottom,paint);
        PositionAnalysis.TimelinePoint p=points[selected];
        if(p!=null)c.drawCircle(x(selected),y(score?p.score:p.winrate,layer.limit,top,bottom),dp(4),paint);
    }

    private void plot(Canvas c,float top,float bottom) {
        double limit=5;
        if(score)for(PositionAnalysis.TimelinePoint p:points)
            if(p!=null)limit=Math.max(limit,Math.ceil(Math.abs(p.score)/5)*5);
        paint.setTextSize(dp(11));paint.setStrokeWidth(dp(1));
        for(int i=0;i<3;i++) {
            float line=top+i*(bottom-top)/2;
            paint.setColor(i==1?0xff81745f:0xff4b4337);
            c.drawLine(left(),line,right(),line,paint);
            paint.setColor(0xffd9cbb5);
            String label=score?(i==0?"+"+(int)limit:i==1?"0":"−"+(int)limit):((2-i)*50)+"%";
            c.drawText(label,dp(6),line+dp(4),paint);
        }
        c.drawText("0",left(),bottom+dp(15),paint);
        String last=Integer.toString(points.length-1);
        if(points.length>1)c.drawText(last,right()-paint.measureText(last),bottom+dp(15),paint);
        layer.limit=limit;
        paint.setColor(score?0xff93c4b2:0xffefb765);
        paint.setStrokeWidth(dp(2));
        for(int i=0;i<points.length;i++) {
            PositionAnalysis.TimelinePoint p=points[i];
            if(p==null)continue;
            float y=y(score?p.score:p.winrate,limit,top,bottom);
            PositionAnalysis.TimelinePoint prev=i==0?null:points[i-1];
            if(prev!=null)c.drawLine(x(i-1),y(score?prev.score:prev.winrate,limit,top,bottom),x(i),y,paint);
            c.drawCircle(x(i),y,dp(1.5f),paint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP) {
            float along=Math.max(0,Math.min(1,(event.getX()-left())/(right()-left())));
            select.accept(Math.round(along*(points.length-1)));
            if(action==MotionEvent.ACTION_UP)performClick();
            return true;
        }
        return false;
    }

    @Override public boolean performClick() {super.performClick();return true;}

    static String value(PositionAnalysis.TimelinePoint point) {
        return String.format(Locale.getDefault(),"Чёрные %.1f%%  ·  %+.1f очка",100*point.winrate,point.score);
    }
}
