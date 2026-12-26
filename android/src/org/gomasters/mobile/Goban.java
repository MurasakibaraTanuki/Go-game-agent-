package org.gomasters.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Arrays;
import java.util.function.IntConsumer;

final class Goban extends View {
    final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    final IntConsumer submit;
    final int size;
    char[] stones;
    boolean active, precision = true, autoOut = true, autoZoom;
    int[] candidates={};
    private int clearance;
    private float tilt=29, sin,cos,scale;
    private final RectF rect=new RectF();
    private final Paint texture=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final float[] offsetX,offsetY;
    private final Path face=new Path();
    private final float[] corners=new float[8];
    private Shader depthShader;
    private boolean aiming;
    private final Runnable hold=this::startAiming;
    private boolean coordinates;
    private boolean allSides=true;
    private boolean perspective;
    private final Matrix projection=new Matrix(),unproject=new Matrix();
    private final float[] touch=new float[2];

    private final Path depth=new Path();
    private BoardAppearance.Surface surface=BoardAppearance.Surface.KAYA;
    private BoardAppearance.Stones finish=BoardAppearance.Stones.MATTE;
    private Shader woodShader;
    private float shaderSide=-1;
    private final String[] rowNumbers;
    private static final char[] COLUMN_LETTERS=GoEngine.COLS.toCharArray();
    private static final Typeface COORDINATE_FONT=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    int last = -1, selected = -1, moveCount;
    int recommendation=-1, playedSuggestion=-1;
    double[] ownership;

    void describe() {
        String desc="Доска го, "+size+" на "+size+". Ходов: "+moveCount+".";
        if(last>=0) desc+=" Последний ход: "+vertex(last)+".";
        if(selected>=0) desc+=" Выбран пункт: "+vertex(selected)+".";
        if(coordinates)desc+=" Координаты показаны.";
        if(perspective)desc+=" 3D-доска.";
        setContentDescription(desc);
    }
    float zoom = 1, panX, panY, downX, downY, prevX, prevY;
    boolean dragging;
    ValueAnimator animation;

    Goban(Context context, IntConsumer submit) {
        this(context,19,submit);
    }

    Goban(Context context,int size,IntConsumer submit) {
        super(context);
        this.size=size;
        offsetX=new float[size*size];offsetY=new float[size*size];
        java.util.Random hand=new java.util.Random(7241+size);
        for(int i=0;i<offsetX.length;i++){
            offsetX[i]=(hand.nextFloat()-.5f)*.052f;offsetY[i]=(hand.nextFloat()-.5f)*.052f;
        }
        this.stones=new char[size*size];
        rowNumbers=new String[size];
        for(int i=0;i<size;i++)rowNumbers[i]=Integer.toString(size-i);
        this.submit = submit;
        Arrays.fill(stones, '.');
        describe();
        setClickable(true);
    }

    void setMenuClearance(int pixels) {
        if(clearance==pixels)return;
        clearance=pixels;updateProjection();resetCamera();
    }
    float side() {
        return Math.max(0,Math.min(Math.min(getWidth(),getHeight()),Math.max(getHeight(),getWidth())-2*clearance));
    }
    float left() { return (getWidth()-side())/2; }
    float top() { return (getHeight()-side())/2; }
    private String vertex(int point) {
        if(point==size*size)return "pass";
        return GoEngine.COLS.charAt(point%size)+Integer.toString(size-point/size);
    }

    void setCoordinates(boolean visible) {
        if(coordinates==visible)return;
        coordinates=visible;
        resetCamera();
    }
    void setAppearance(BoardAppearance.Surface surface,BoardAppearance.Stones finish,boolean allSides) {
        if(this.surface!=surface)shaderSide=-1;
        this.surface=surface;
        this.finish=finish;
        this.allSides=allSides;
        updateProjection();
        invalidate();
    }

    void setPerspective(boolean enabled) {
        if(perspective==enabled)return;
        perspective=enabled;
        updateProjection();
        resetCamera();
    }

    void setTilt(float degrees) {
        if(tilt==degrees)return;
        tilt=degrees;updateProjection();resetCamera();
    }
    // Camera at 3 board widths. World units are board widths, with z pointing up.
    private float mag(float y,float z) {return scale/(1-(y*sin+z*cos)/3f);}
    private float px(float x,float y,float z){return getWidth()*.5f+x*mag(y,z);}
    private float py(float y,float z){return getHeight()*.5f+((y*cos-z*sin)*mag(y,z)-side()*.054f);}
    private void updateProjection() {
        if(!perspective||side()<=0)return;
        sin=(float)Math.sin(Math.toRadians(tilt));cos=(float)Math.cos(Math.toRadians(tilt));
        float x=left(),y=top(),s=side();
        scale=s*.964f*(1-sin/6);
        float[] flat={x,y,x+s,y,x+s,y+s,x,y+s};
        for(int i=0;i<4;i++){
            float wy=i<2?-.5f:.5f,wx=i==0||i==3?-.5f:.5f;
            corners[2*i]=px(wx,wy,0);corners[2*i+1]=py(wy,0);
        }
        projection.setPolyToPoly(flat,0,corners,0,4);
        projection.invert(unproject);
        face.reset();depth.reset();
        face.moveTo(corners[0],corners[1]);
        for(int i=1;i<4;i++)face.lineTo(corners[2*i],corners[2*i+1]);
        face.close();
        depth.moveTo(corners[6],corners[7]-1);depth.lineTo(corners[4],corners[5]-1);
        depth.lineTo(px(.5f,.5f,-.084f),py(.5f,-.084f));
        depth.lineTo(px(-.5f,.5f,-.084f),py(.5f,-.084f));depth.close();
        depthShader=new LinearGradient(0,corners[7],0,py(.5f,-.084f),
            new int[]{surface.dark,surface.grain?0xff663815:surface.grid,0xff271609},new float[]{0,.92f,1},Shader.TileMode.CLAMP);
    }

    private float rail() {
        return coordinates?Math.min(side()*.09f,18*getResources().getDisplayMetrics().density):0;
    }
    private float edge() {return rail()+.6f*step();}
    float step() {return (side()-2*rail())/(size+.2f);}
    float clamp(float value, float scale) { return Math.max(side()*(1-scale), Math.min(0, value)); }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        updateProjection();resetCamera();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float s = side(), d = step(), edge = edge(), rail=rail();
        c.drawColor(MobileScreens.BACKGROUND);
        if(s<=0)return;
        GobanMaterials material=GobanMaterials.current();
        c.save();
        if(perspective) {
            if(material!=null&&material.table!=null) {
                float fill=Math.max(getWidth()/(float)material.table.getWidth(),getHeight()/(float)material.table.getHeight());
                float width=fill*material.table.getWidth(),height=fill*material.table.getHeight();
                rect.set((getWidth()-width)/2,(getHeight()-height)/2,(getWidth()+width)/2,(getHeight()+height)/2);
                c.drawBitmap(material.table,null,rect,texture);
            }
            for(int j=6;j>0;j--) {
                pen.setColor(0x20090000);float pad=j*s*.007f;
                c.drawRoundRect(corners[6]-pad,corners[7]-.04f*s,corners[4]+pad,py(.5f,-.084f)+pad,pad,pad,pen);
            }
            pen.setAlpha(255);pen.setShader(depthShader);c.drawPath(depth,pen);pen.setShader(null);
            c.concat(projection);
        }
        c.save();
        c.clipRect(left(), top(), left()+s, top()+s);
        c.translate(left(),top());
        paintSurface(c,s);
        c.clipRect(rail,rail,s-rail,s-rail);
        c.translate(panX,panY);
        c.scale(zoom, zoom);
        pen.setColor(surface.grid);
        pen.setStrokeWidth(Math.max(1,d*.026f));
        for (int i=0;i<size;i++) {
            float p=edge+i*d;
            c.drawLine(edge,p,s-edge,p,pen); c.drawLine(p,edge,p,s-edge,pen);
        }
        int inset=size>=13?3:2;
        if(size==19||size==13||size==9) {
            int[] stars=size==19?new int[]{inset,size/2,size-1-inset}:new int[]{inset,size-1-inset};
            for(int i:stars) for(int j:stars) c.drawCircle(edge+i*d,edge+j*d,.085f*d,pen);
            if(size<19)c.drawCircle(edge+(size/2)*d,edge+(size/2)*d,.085f*d,pen);
        }
        c.restore();
        if(coordinates)drawCoordinates(c,s,d,edge,rail);
        c.restore();
        c.save();
        if(perspective)c.clipPath(face);
        else c.clipRect(left(),top(),left()+s,top()+s);
        // Render contact shadows before the stones, from the far row towards the viewer.
        for(int pass=0;pass<2;pass++)for(int p=0;p<stones.length;p++) {
            if(stones[p]!='X'&&stones[p]!='O')continue;
            float bx=panX+(edge+(p%size+offsetX[p])*d)*zoom,by=panY+(edge+(p/size+offsetY[p])*d)*zoom;
            if(bx<rail||by<rail||bx>s-rail||by>s-rail)continue;
            float wx=bx/s-.5f,wy=by/s-.5f,r=.473f*d*zoom/s;
            float z=pass==0?0:r*.42f;
            float x=perspective?px(wx,wy,z):left()+bx,y=perspective?py(wy,z):top()+by;
            float rx=r*(perspective?mag(wy,z):s);
            float ry=perspective?rx*(float)Math.sqrt(cos*cos+.22f*sin*sin):rx;
            if(pass==0) {
                if(material!=null) {
                    rect.set(x-1.12f*rx,y-1.08f*ry,x+1.45f*rx,y+1.48f*ry);
                    c.drawBitmap(material.shadow,null,rect,texture);
                }
            } else {
                boolean black=stones[p]=='X';
                rect.set(x-rx,y-ry,x+rx,y+ry);
                if(material==null) {pen.setColor(black?0xff12171a:0xfffcf6e6);c.drawOval(rect,pen);}
                else c.drawBitmap(material.stones[finish.ordinal()][black?0:1+(p*37+p/size)%4],null,rect,texture);
                if(p==last)ring(c,x,y,rx*.32f,black?0xfff7e9cf:0xff514334);
            }
        }
        c.restore();
        c.save();
        if(perspective)c.concat(projection);
        c.translate(left(),top());
        c.clipRect(rail,rail,s-rail,s-rail);
        c.translate(panX,panY);c.scale(zoom,zoom);
        if(selected>=0) {
            float x=edge+selected%size*d,y=edge+selected/size*d;
            pen.setColor(0xb5456757);
            c.drawCircle(x,y,.43f*d,pen);ring(c,x,y,.19f*d,0xfffcf3da);
        }
        if(ownership!=null)for(int p=0;p<361;p++) {
            int color=BoardInsights.ownershipColor(ownership[p]);
            if(color==0)continue;
            float x=edge+p%19*d,y=edge+p/19*d;
            pen.setColor(color);
            c.drawRect(x-.19f*d,y-.19f*d,x+.19f*d,y+.19f*d,pen);
        }
        for(int i=0;i<candidates.length;i++) {
            int p=candidates[i];if(p<0||p>=stones.length)continue;
            float x=edge+p%size*d,y=edge+p/size*d;
            pen.setColor(i==0?0xff006350:i==1?0xff20588b:0xff892f51);
            c.drawCircle(x,y,.48f*d,pen);
            ring(c,x,y,.47f*d,0xfffff2d6);
            pen.setTextSize(.64f*d);pen.setTypeface(Typeface.DEFAULT_BOLD);
            pen.setTextAlign(Paint.Align.CENTER);c.drawText("ABC",i,i+1,x,y-(pen.ascent()+pen.descent())*.5f,pen);
            pen.setTextAlign(Paint.Align.LEFT);
        }
        c.restore();
    }

    private void paintSurface(Canvas c,float side) {
        if(shaderSide!=side) {
            shaderSide=side;
            woodShader=new LinearGradient(0,0,side*.72f,side,surface.light,surface.dark,Shader.TileMode.CLAMP);
        }
        rect.set(0,0,side,side);
        pen.setColor(Color.WHITE);
        pen.setShader(woodShader);c.drawRect(rect,pen);pen.setShader(null);
        GobanMaterials m=GobanMaterials.current();
        if(m!=null&&m.wood!=null) {
            texture.setAlpha(surface==BoardAppearance.Surface.KAYA?150:surface.grain?64:13);
            c.drawBitmap(m.wood,null,rect,texture);texture.setAlpha(255);
        }
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(side*.004f);
        pen.setColor(0x69fff4d2);c.drawRect(rect,pen);pen.setStyle(Paint.Style.FILL);
    }

    private void drawCoordinates(Canvas c,float side,float step,float edge,float rail) {
        c.save();
        c.translate(left(),top());
        pen.setColor(surface.coordinates);
        pen.setTypeface(COORDINATE_FONT);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTextSize(Math.min(rail*.75f,Math.min(step*.8f,13*getResources().getDisplayMetrics().scaledDensity)));
        float baseline=-(pen.ascent()+pen.descent())*.5f;
        float start=rail*.5f,end=side-start;
        for(int i=0;i<size;i++) {
            float point=edge+i*step;
            float x=point*zoom+panX,y=point*zoom+panY;
            if(x>=rail&&x<=side-rail) {
                if(allSides)c.drawText(COLUMN_LETTERS,i,1,x,start+baseline,pen);
                c.drawText(COLUMN_LETTERS,i,1,x,end+baseline,pen);
            }
            if(y>=rail&&y<=side-rail) {
                c.drawText(rowNumbers[i],start,y+baseline,pen);
                if(allSides)c.drawText(rowNumbers[i],end,y+baseline,pen);
            }
        }
        pen.setTextAlign(Paint.Align.LEFT);
        c.restore();
    }

    private void ring(Canvas c,float x,float y,float r,int color) {
        pen.setColor(color); pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(Math.max(1,r*.2f)); c.drawCircle(x,y,r,pen);pen.setStyle(Paint.Style.FILL);
    }

    int point(float x,float y) {
        float rail=rail();
        if(x<left()+rail||x>=left()+side()-rail||y<top()+rail||y>=top()+side()-rail)return -1;
        int col=Math.round(((x-left()-panX)/zoom-edge())/step());
        int row=Math.round(((y-top()-panY)/zoom-edge())/step());
        return col<0||col>=size||row<0||row>=size ? -1 : row*size+col;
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
        removeCallbacks(hold);aiming=false;
        if(animation!=null) animation.cancel();
        zoom=1; panX=panY=0; selected=-1; describe(); invalidate();
    }

    void committed() {
        selected=-1;
        if(autoOut && zoom>1) animateTo(1,0,0);
        invalidate();
    }

    boolean cancelSelection() {
        removeCallbacks(hold);aiming=false;
        if(selected<0 && zoom==1) return false;
        selected=-1; describe(); animateTo(1,0,0); invalidate(); return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    private void startAiming(){
        if(!active||dragging||precision||!autoZoom||point(downX,downY)<0)return;
        aiming=true;zoom=2.6f;
        panX=clamp((downX-left())*(1-zoom),zoom);panY=clamp((downY-top())*(1-zoom),zoom);
        selected=point(downX,downY);invalidate();
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        GobanMaterials.prepare(getContext()).thenRun(this::postInvalidate);
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(hold);super.onDetachedFromWindow();}

    @Override public boolean onTouchEvent(MotionEvent e) {
        if(!isEnabled()||!isClickable())return false;
        float x=e.getX(),y=e.getY();
        if(perspective) {
            touch[0]=x;touch[1]=y;
            unproject.mapPoints(touch);
            x=touch[0];y=touch[1];
        }
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX=prevX=x; downY=prevY=y; dragging=false;
                if(active&&!precision&&autoZoom&&zoom==1)postDelayed(hold,310);
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);if(aiming)resetCamera();return true;
            case MotionEvent.ACTION_MOVE:
                if(aiming){selected=point(x,y);invalidate();return true;}
                if(Math.hypot(x-downX,y-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop()) dragging=true;
                if(dragging && zoom>1) {
                    if(animation!=null) animation.cancel();
                    panX=clamp(panX+x-prevX,zoom); panY=clamp(panY+y-prevY,zoom);invalidate();
                }
                prevX=x; prevY=y; return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                if(aiming){
                    int target=point(x,y);aiming=false;selected=-1;
                    if(active&&target>=0&&stones[target]=='.')submit.accept(target);else resetCamera();
                    return true;
                }
                if(dragging || !active || (animation!=null && animation.isRunning())) return true;
                performClick();
                int p=point(x,y);
                if(p<0 || stones[p]!='.') return true;
                if(!precision || p==selected) { submit.accept(p); return true; }
                selected=p; describe();
                if(autoZoom&&zoom==1) {
                    float factor=2.6f;
                    animateTo(factor,clamp((x-left())*(1-factor),factor),clamp((y-top())*(1-factor),factor));
                }
                invalidate(); return true;
            default: return true;
        }
    }
}
