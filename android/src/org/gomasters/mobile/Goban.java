package org.gomasters.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Arrays;
import java.util.function.IntConsumer;

final class Goban extends View {
    static final int THEME_LIGHT=0, THEME_WALNUT=1, THEME_HIGH_CONTRAST=2;
    private static final int[] BASE={0xffdfb981,0xff875435,0xfff0d9a7};
    private static final int[] GRID={0xff593b21,0xff2e1b12,0xff211910};
    private static final int[] LABEL={0xff4d331e,0xffffe7bf,0xff211910};
    private static final String[] COLUMNS="A B C D E F G H J K L M N O P Q R S T".split(" ");
    private static final String[] ROWS="19 18 17 16 15 14 13 12 11 10 9 8 7 6 5 4 3 2 1".split(" ");
    private static final String[] CANDIDATE_LABELS={"A","B","C"};
    private static final Bitmap[] WOOD=new Bitmap[3];
    private static final Bitmap[][] STONE_ART=new Bitmap[3][2];
    private final Paint art=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF artBounds=new RectF();
    private final int[] moveNumbers=new int[361];
    private final String[] moveLabels=new String[361];
    private int theme=THEME_LIGHT;
    private boolean showCoordinates, showMoveNumbers;
    final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    final IntConsumer submit;
    char[] stones = new char[361];
    boolean active, precision = true, autoOut = true;
    private boolean naturalStoneOffsets = true;
    int last = -1, selected = -1, moveCount;
    int recommendation=-1, playedSuggestion=-1;
    double[] ownership;
    BoardInsights.Atari atari;
    void describe() {
        String desc="Доска го, 19 на 19. Ходов: "+moveCount+".";
        if(last>=0) desc+=" Последний ход: "+GoEngine.vertex(last)+".";
        if(selected>=0) desc+=" Выбран пункт: "+GoEngine.vertex(selected)+".";
        setContentDescription(desc);
    }
    int[] candidatePoints=new int[0];
    IntConsumer hintTap=i->{};
    float zoom = 1, panX, panY, downX, downY, prevX, prevY;
    boolean dragging;
    ValueAnimator animation;

    Goban(Context context, IntConsumer submit) {
        super(context);
        this.submit = submit;
        Arrays.fill(stones, '.');
        setContentDescription("Доска го, 19 на 19");
        setClickable(true);
    }

    float side() { return Math.min(getWidth(), getHeight()); }
    float left() { return (getWidth()-side())/2; }
    float top() { return (getHeight()-side())/2; }
    float gridMargin() { return showCoordinates ? 1.03f : .6f; }
    float step() { return side()/(18f + 2f*gridMargin()); }
    float clamp(float value, float scale) { return Math.max(side()*(1-scale), Math.min(0, value)); }

    void setNaturalStoneOffsets(boolean enabled) {
        if (naturalStoneOffsets == enabled) return;
        naturalStoneOffsets = enabled;
        invalidate();
    }

    void setTheme(int theme) {
        int next=theme>=THEME_LIGHT && theme<=THEME_HIGH_CONTRAST ? theme : THEME_LIGHT;
        if(this.theme==next)return;
        this.theme=next;
        invalidate();
    }

    void setShowCoordinates(boolean enabled) {
        if(showCoordinates==enabled)return;
        showCoordinates=enabled;
        resetCamera();
    }

    void setShowMoveNumbers(boolean enabled) {
        if(showMoveNumbers==enabled)return;
        showMoveNumbers=enabled;
        invalidate();
    }

    void setMoveNumbers(int[] byPoint) {
        boolean changed=false;
        for(int p=0;p<361;p++){
            int number=byPoint!=null && p<byPoint.length ? Math.max(0,byPoint[p]) : 0;
            if(moveNumbers[p]==number)continue;
            moveNumbers[p]=number;
            moveLabels[p]=number==0 ? null : Integer.toString(number);
            changed=true;
        }
        if(changed && showMoveNumbers)invalidate();
    }

    private static Bitmap wood(int theme) {
        if(WOOD[theme]!=null)return WOOD[theme];
        final int size=384;
        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int bright=theme==THEME_WALNUT?0xffa66b45:0xffecd09d;
        int dark=theme==THEME_WALNUT?0xff734329:0xffc39562;
        p.setShader(new LinearGradient(0,0,size,size,new int[]{bright,BASE[theme],dark},null,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,size,size,p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        Path path=new Path();
        java.util.Random noise=new java.util.Random(7711+theme);
        for(int i=0;i<210;i++){
            float y=noise.nextFloat()*size;
            float bend=noise.nextFloat()*12f-6f;
            float drift=noise.nextFloat()*10f-5f;
            int alpha=5+noise.nextInt(17);
            p.setColor((alpha<<24) | (i%4==0 ? 0x00ffeabe : 0x005f3925));
            p.setStrokeWidth(.45f+noise.nextFloat()*1.15f);
            path.reset();
            path.moveTo(-12,y);
            path.cubicTo(size*.34f,y+bend,size*.62f,y-bend,size+12,y+drift);
            canvas.drawPath(path,p);
        }
        WOOD[theme]=bitmap;
        return bitmap;
    }

    private static Bitmap stoneArt(int theme, boolean black) {
        int color=black?0:1;
        if(STONE_ART[theme][color]!=null)return STONE_ART[theme][color];
        Bitmap bitmap=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        if(theme==THEME_HIGH_CONTRAST){
            p.setColor(black?0xff101010:0xfffffff8);
            canvas.drawCircle(64,64,53,p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(black?0xff060606:0xff353025);
            canvas.drawCircle(64,64,51.5f,p);
        }else{
            p.setShader(new RadialGradient(68,70,57,new int[]{0x80402617,0x56402617,0x00402617},
                    new float[]{0f,.79f,1f},Shader.TileMode.CLAMP));
            canvas.drawCircle(68,70,57,p);
            int hi=black?0xff55595a:0xfffffff7;
            int mid=black?0xff282b2c:0xfff8f2e3;
            int rim=black?0xff101213:0xffd2c6aa;
            p.setShader(new RadialGradient(45,39,90,new int[]{hi,mid,rim},
                    new float[]{0f,.50f,1f},Shader.TileMode.CLAMP));
            canvas.drawCircle(64,64,53,p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            if(!black){
                Path clip=new Path();
                clip.addCircle(64,64,51,Path.Direction.CW);
                canvas.save();
                canvas.clipPath(clip);
                p.setColor(0x278a7758);
                p.setStrokeWidth(1.45f);
                Path fiber=new Path();
                for(int i=0;i<8;i++){
                    float y=31+i*9;
                    fiber.reset();fiber.moveTo(5,y+29);
                    fiber.cubicTo(48,y+25,74,y-14,121,y-20);
                    canvas.drawPath(fiber,p);
                }
                canvas.restore();
            }
            p.setColor(black?0xff0b0e0e:0xffbbac8f);
            p.setStrokeWidth(1.5f);
            canvas.drawCircle(64,64,52.2f,p);
        }
        STONE_ART[theme][color]=bitmap;
        return bitmap;
    }

    private void centeredText(Canvas c, String text, float x, float y, float size, int color) {
        pen.setTextSize(size);
        pen.setColor(color);
        c.drawText(text,x-pen.measureText(text)/2,y-(pen.ascent()+pen.descent())/2,pen);
    }

    private float stoneOffset(int point, int shift) {
        if (!naturalStoneOffsets || (stones[point] != 'X' && stones[point] != 'O')) return 0;
        // Mix the fixed intersection index, not frame/zoom state. Bound radial offset to 4% of a cell.
        int hash = (point + 1) * 0x9e3779b9;
        hash ^= hash >>> 16;
        hash *= 0x85ebca6b;
        hash ^= hash >>> 13;
        return (((hash >>> shift) & 255) / 127.5f - 1f) * .028f;
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) { resetCamera(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float s=side(), d=step(), edge=gridMargin()*d;
        if(s<=0)return;
        c.drawColor(0xff21221e);
        c.save();
        c.clipRect(left(), top(), left()+s, top()+s);
        c.translate(left()+panX, top()+panY);
        c.scale(zoom, zoom);
        if(theme==THEME_HIGH_CONTRAST){
            pen.setColor(BASE[theme]);
            c.drawRect(0,0,s,s,pen);
        }else{
            artBounds.set(0,0,s,s);
            c.drawBitmap(wood(theme),null,artBounds,art);
        }
        pen.setColor(GRID[theme]);
        pen.setStrokeWidth(Math.max(1,d*(theme==THEME_HIGH_CONTRAST?.044f:.027f)));
        for (int i=0;i<19;i++) {
            float p=edge+i*d;
            c.drawLine(edge,p,s-edge,p,pen); c.drawLine(p,edge,p,s-edge,pen);
        }
        for (int i=3;i<=15;i+=6) for(int j=3;j<=15;j+=6)
            c.drawCircle(edge+i*d,edge+j*d,.085f*d,pen);
        if(showCoordinates)for(int i=0;i<19;i++){
            float p=edge+i*d, border=edge*.25f;
            centeredText(c,COLUMNS[i],p,border,.34f*d,LABEL[theme]);
            centeredText(c,COLUMNS[i],p,s-border,.34f*d,LABEL[theme]);
            centeredText(c,ROWS[i],border,p,.34f*d,LABEL[theme]);
            centeredText(c,ROWS[i],s-border,p,.34f*d,LABEL[theme]);
        }
        for (int p=0;p<361;p++) {
            float x=edge+p%19*d, y=edge+p/19*d;
            if (stones[p]=='X' || stones[p]=='O') {
                x+=stoneOffset(p,0)*d; y+=stoneOffset(p,8)*d;
                boolean black=stones[p]=='X';
                artBounds.set(x-.55f*d,y-.55f*d,x+.55f*d,y+.55f*d);
                c.drawBitmap(stoneArt(theme,black),null,artBounds,art);
                int marker=black?0xfffff8e8:0xff262321;
                String number=showMoveNumbers?moveLabels[p]:null;
                if(number!=null){
                    if(p==last)ring(c,x,y,.34f*d,marker);
                    centeredText(c,number,x,y,(number.length()>2?.27f:.35f)*d,marker);
                }else if(p==last)ring(c,x,y,.18f*d,marker);
            } else if(p==selected){
                pen.setColor(0xee20342c);
                c.drawCircle(x,y,.43f*d,pen);
                ring(c,x,y,.36f*d,0xfffdf5de);
                ring(c,x,y,.16f*d,0xff76dcc2);
            }
        }
        if(ownership!=null)for(int p=0;p<361;p++) {
            int color=BoardInsights.ownershipColor(ownership[p]);
            if(color==0)continue;
            float x=edge+p%19*d,y=edge+p/19*d;
            pen.setColor(color);
            c.drawRect(x-.19f*d,y-.19f*d,x+.19f*d,y+.19f*d,pen);
        }
        if(atari!=null)for(int p=0;p<361;p++) {
            float x=edge+p%19*d,y=edge+p/19*d;
            if(atari.stones[p])ring(c,x+stoneOffset(p,0)*d,y+stoneOffset(p,8)*d,.43f*d,0xfff07818);
            if(atari.liberties[p])ring(c,x,y,.22f*d,0xffffd228);
        }
        if(playedSuggestion>=0 && playedSuggestion<361 && stones[playedSuggestion]=='.')
            hintRing(c,edge+playedSuggestion%19*d,edge+playedSuggestion/19*d,.30f*d,0xff143d8a);
        if(recommendation>=0 && recommendation<361 && stones[recommendation]=='.')
            hintRing(c,edge+recommendation%19*d,edge+recommendation/19*d,.40f*d,0xff134a34);
        for(int i=0;i<candidatePoints.length;i++){
            int p=candidatePoints[i];
            if(p<0||p>=361||stones[p]!='.')continue;
            float x=edge+p%19*d,y=edge+p/19*d;
            pen.setColor(0xfff8efd7);c.drawCircle(x,y,.43f*d,pen);
            pen.setColor(0xff143e35);c.drawCircle(x,y,.36f*d,pen);
            if(i<CANDIDATE_LABELS.length)centeredText(c,CANDIDATE_LABELS[i],x,y,.54f*d,0xfffff7e5);
        }
        c.restore();
    }

    private void hintRing(Canvas c,float x,float y,float size,int color) {
        ring(c,x,y,size,0xfff9efda);
        ring(c,x,y,size*.80f,color);
    }

    private void ring(Canvas c,float x,float y,float r,int color) {
        pen.setColor(color); pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(Math.max(1,r*.2f)); c.drawCircle(x,y,r,pen);pen.setStyle(Paint.Style.FILL);
    }

    int point(float x,float y) {
        if (x<left() || x>=left()+side() || y<top() || y>=top()+side()) return -1;
        int col=Math.round(((x-left()-panX)/zoom)/step()-gridMargin());
        int row=Math.round(((y-top()-panY)/zoom)/step()-gridMargin());
        return col<0||col>18||row<0||row>18 ? -1 : row*19+col;
    }

    void animateTo(float scale,float tx,float ty) {
        if (animation!=null) animation.cancel();
        float from=zoom, ox=panX, oy=panY;
        animation=ValueAnimator.ofFloat(0,1);
        animation.setDuration(200);
        animation.addUpdateListener(a->{
            float f=(float)a.getAnimatedValue();
            zoom=from+(scale-from)*f;
            panX=clamp(ox+(tx-ox)*f,zoom); panY=clamp(oy+(ty-oy)*f,zoom); invalidate();
        });
        animation.start();
    }

    void resetCamera() {
        if(animation!=null) animation.cancel();
        zoom=1; panX=panY=0; selected=-1; describe(); invalidate();
    }

    void committed() {
        selected=-1;
        if(autoOut && zoom>1) animateTo(1,0,0);
        invalidate();
    }

    boolean cancelSelection() {
        if(selected<0 && zoom==1) return false;
        selected=-1; describe(); animateTo(1,0,0); invalidate(); return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x=e.getX(),y=e.getY();
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX=prevX=x; downY=prevY=y; dragging=false; return true;
            case MotionEvent.ACTION_MOVE:
                if(Math.hypot(x-downX,y-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop()) dragging=true;
                if(dragging && zoom>1) {
                    if(animation!=null) animation.cancel();
                    panX=clamp(panX+x-prevX,zoom); panY=clamp(panY+y-prevY,zoom);invalidate();
                }
                prevX=x; prevY=y; return true;
            case MotionEvent.ACTION_UP:
                if(dragging || (animation!=null && animation.isRunning())) return true;
                performClick();
                int p=point(x,y);
                if(p<0 || stones[p]!='.') return true;
                if(!active){for(int i=0;i<candidatePoints.length;i++)if(candidatePoints[i]==p){hintTap.accept(i);break;}return true;}
                if(!precision || p==selected) { submit.accept(p); return true; }
                selected=p; describe();
                if(zoom==1) {
                    float factor=2.6f;
                    animateTo(factor,clamp((x-left())*(1-factor),factor),clamp((y-top())*(1-factor),factor));
                }
                invalidate(); return true;
            default: return true;
        }
    }
}
