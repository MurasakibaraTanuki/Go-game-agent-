package org.gomasters.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Arrays;
import java.util.function.IntConsumer;

final class Goban extends View {
    // No smoothing anywhere: the board is drawn in logical pixels and enlarged as a whole.
    private final Paint pen = new Paint();
    final IntConsumer submit;
    final int size;
    char[] stones;
    boolean active, precision = true, autoOut = true, autoZoom;
    int[] candidates={};
    /** Stones with a triangle. */
    int[] marks={};
    private int clearance;
    private float tilt=29, sin,cos,scale,centerY;
    // Floor, shadow, board body and wood in logical pixels. They change only with the size or the appearance.
    private Bitmap scene;
    // The scene with the current lines, labels and stones.
    private Bitmap frame;
    private Canvas frameCanvas;
    private final Rect target=new Rect();
    private final Path face=new Path();
    private final float[] corners=new float[8];
    private int lightChoice;
    private SchoolDay light;
    private ColorFilter grade;
    // Shafts of light over the board and the shading of the room, in logical pixels. The graphics processor blends them.
    private Bitmap air,shade;
    private static final Xfermode MULTIPLY=new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY);
    // Dust moves over an unchanged picture, so the board is not painted again for it.
    private boolean changed=true;
    private static final int DUST=22,DUST_MS=80;
    private final Runnable dust=()->super.invalidate();
    private boolean aiming;
    private final Runnable hold=this::startAiming;
    private boolean coordinates;
    private boolean allSides=true;
    private boolean perspective;
    private boolean nearBlack=true;
    private final Matrix projection=new Matrix(),unproject=new Matrix();
    private final float[] touch=new float[2];

    private final Path depth=new Path();
    private BoardAppearance.Surface surface=BoardAppearance.Surface.KAYA;
    private BoardAppearance.Stones finish=BoardAppearance.Stones.MATTE;
    private static final float THICKNESS=.084f, CLOSE=2.6f;
    /** Lines from the rim that count as the edge of the board. */
    private static final int NEAR_EDGE=4;
    private static final long REPEAT_TAP_MS=700;
    private float selectedX,selectedY;
    private long selectedAt;
    int last = -1, selected = -1, moveCount;
    int recommendation=-1, playedSuggestion=-1;
    double[] ownership;

    void describe() {
        String desc="Доска го, "+size+" на "+size+". Ходов: "+moveCount+".";
        if(last>=0) desc+=" Последний ход: "+vertex(last)+".";
        if(selected>=0) desc+=" Выбран пункт: "+vertex(selected)+".";
        for(int i=0;i<marks.length;i++)if(marks[i]<stones.length&&stones[marks[i]]!='.')desc+=" Отмечен камень: "+vertex(marks[i])+".";
        if(coordinates)desc+=" Координаты показаны.";
        if(perspective)desc+=" 3D-доска.";
        setContentDescription(desc);
    }
    float zoom = 1, panX, panY, downX, downY, prevX, prevY;
    boolean dragging;
    ValueAnimator animation;
    // A new stone comes down on the board. "lift" goes from 1 to 0.
    private ValueAnimator landing;
    private int landingPoint=-1;
    private float lift;
    private static final int CAMERA_MS=380,LANDING_MS=260;

    Goban(Context context, IntConsumer submit) {
        this(context,19,submit);
    }

    Goban(Context context,int size,IntConsumer submit) {
        super(context);
        this.size=size;
        this.stones=new char[size*size];
        this.submit = submit;
        Arrays.fill(stones, '.');
        describe();
        setClickable(true);
    }

    /** Shows the stone a little above its point and sets it down. */
    void drop(int point) {
        if(landing!=null)landing.cancel();
        if(point<0||point>=stones.length)return;
        landingPoint=point;lift=1;
        landing=ValueAnimator.ofFloat(1,0);
        landing.setDuration(LANDING_MS);
        landing.addUpdateListener(a->{lift=(float)a.getAnimatedValue();invalidate();});
        landing.start();
    }

    void setMenuClearance(int pixels) {
        if(clearance==pixels)return;
        clearance=pixels;updateProjection();resetCamera();
    }
    float side() {
        int small=Math.min(getWidth(),getHeight());
        // Leave a strip of tatami around a flat board, but not around thumbnails.
        float margin=perspective||small<160*getResources().getDisplayMetrics().density?0:.012f*small;
        return Math.max(0,Math.min(small-2*margin,Math.max(getHeight(),getWidth())-2*clearance));
    }
    float left() { return (getWidth()-side())/2; }
    float top() { return (getHeight()-side())/2; }
    private String vertex(int point) {
        if(point==size*size)return "pass";
        return GoEngine.COLS.charAt(point%size)+Integer.toString(size-point/size);
    }

    /** The bowl on the viewer's side holds the stones they play with. */
    void setPlayer(boolean black) {
        if(nearBlack==black)return;
        nearBlack=black;scene=null;invalidate();
    }

    void setCoordinates(boolean visible) {
        if(coordinates==visible)return;
        coordinates=visible;
        resetCamera();
    }
    void setAppearance(BoardAppearance.Surface surface,BoardAppearance.Stones finish,boolean allSides) {
        this.surface=surface;
        this.finish=finish;
        this.allSides=allSides;
        updateProjection();
        invalidate();
    }

    /** Index in Atmosphere.CHOICES. */
    void setLight(int choice) {
        if(lightChoice==choice)return;
        lightChoice=choice;invalidate();
    }

    @Override public void invalidate() {
        changed=true;
        super.invalidate();
    }

    private void updateLight(int w,int h,int unit) {
        SchoolDay now=Atmosphere.day(lightChoice,java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY));
        // A thumbnail is too small for light in the air, but keeps the colours of the hour.
        boolean room=now!=null&&side()>=140*getResources().getDisplayMetrics().density;
        if(now==light&&(shade!=null)==room&&(shade==null||shade.getWidth()==w&&shade.getHeight()==h))return;
        // The sunny strips on the floor disappear at night.
        if((now==SchoolDay.NIGHT)!=(light==SchoolDay.NIGHT))scene=null;
        light=now;
        grade=now==null?null:Atmosphere.grade(now);
        air=room&&now!=SchoolDay.NIGHT?Atmosphere.air(now,w,h):null;
        shade=room?Atmosphere.shade(now,w,h,w/2f,h/2f,side()/2/unit):null;
    }

    private void paintDust(Canvas canvas,int unit) {
        removeCallbacks(dust);
        if(!hasWindowFocus()||!isShown()||!ValueAnimator.areAnimatorsEnabled())return;
        int w=shade.getWidth(),h=shade.getHeight();
        double time=(android.view.animation.AnimationUtils.currentAnimationTimeMillis()%86400000L)/1000.0;
        for(int i=0;i<DUST;i++) {
            double fall=(time/(38+i%5*7)+i*.618034)%1;
            float y=(float)(fall*h);
            // Each speck stays near one shaft and sways a little.
            double lane=i%3==0?.46:i%3==1?.785:.185+i%4*.02;
            float x=(float)(lane*(w+Atmosphere.SLANT*h)-Atmosphere.SLANT*(h-y)+6*Math.sin(time*.5+i*2.1)+i%7*3-9);
            float shine=x<0||x>=w?0:air==null?.4f:Atmosphere.shaft(x,y,w,h);
            if(shine<.2f)continue;
            pen.setColor(0xfffff4d8);
            pen.setAlpha((int)(shine*(165+75*Math.sin(time*1.3+i*1.7))));
            int left=(int)x*unit,top=(int)y*unit,speck=(1+i%2)*unit;
            canvas.drawRect(left,top,left+speck,top+speck,pen);
        }
        postDelayed(dust,DUST_MS);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(focused)super.invalidate();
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
    private float py(float y,float z){return centerY+(y*cos-z*sin)*mag(y,z);}
    private void updateProjection() {
        scene=null;
        if(!perspective||side()<=0)return;
        sin=(float)Math.sin(Math.toRadians(tilt));cos=(float)Math.cos(Math.toRadians(tilt));
        float x=left(),y=top(),s=side();
        // Fit the outline of the tilted board, not a square: a wide window gets a noticeably larger board.
        scale=1;
        float near=mag(.5f,0),upper=-.5f*cos*mag(-.5f,0),lower=(.5f*cos+THICKNESS*sin)*mag(.5f,-THICKNESS);
        float reserve=2*clearance;
        boolean tall=getHeight()>=getWidth();
        scale=Math.max(1,Math.min((getWidth()-(tall?0:reserve))*.964f/near,(getHeight()-(tall?reserve:0))*.955f/(lower-upper)));
        centerY=getHeight()*.5f-(upper+lower)*.5f*scale;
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
        depth.lineTo(px(.5f,.5f,-THICKNESS),py(.5f,-THICKNESS));
        depth.lineTo(px(-.5f,.5f,-THICKNESS),py(.5f,-THICKNESS));depth.close();
    }

    /** Screen pixels per logical pixel. Thumbnails use finer pixels so that the stones stay readable. */
    private int unit() {
        int regular=Math.max(1,Math.round(.8f*getResources().getDisplayMetrics().density));
        return Math.max(1,Math.min(regular,(int)(side()/(size*14))));
    }
    /** Whole multiples keep the letters square. Zero means that there is no room for labels. */
    private int labelScale() {
        float pitch=side()/(size+3)/unit();
        return pitch<PixelBoard.GLYPH+1?0:pitch<18?1:2;
    }
    private float rail() {
        return coordinates&&labelScale()>0?12*unit()*labelScale():0;
    }
    private float edge() {return rail()+.6f*step();}
    float step() {return (side()-2*rail())/(size+.2f);}
    // The camera never leaves the scene: "extent" is the width or the height of the view.
    private static float clamp(float value,float scale,int extent) {return Math.max(extent*(1-scale),Math.min(0,value));}

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        updateProjection();resetCamera();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float s=side();
        if(s<=0)return;
        int unit=unit();
        if(changed)updateLight((getWidth()+unit-1)/unit,(getHeight()+unit-1)/unit,unit);
        if(scene==null)scene=composeScene(unit);
        if(frame==null||frame.getWidth()!=scene.getWidth()||frame.getHeight()!=scene.getHeight()) {
            frame=Bitmap.createBitmap(scene.getWidth(),scene.getHeight(),Bitmap.Config.ARGB_8888);
            // Opaque pictures are copied without blending.
            frame.setHasAlpha(false);
            frameCanvas=new Canvas(frame);
            changed=true;
        }
        if(changed)compose(s,unit);
        target.set(0,0,frame.getWidth()*unit,frame.getHeight()*unit);
        pen.setColor(Color.WHITE);
        pen.setColorFilter(grade);
        canvas.drawBitmap(frame,null,target,pen);
        pen.setColorFilter(null);
        if(shade==null)return;
        pen.setXfermode(MULTIPLY);
        pen.setColorFilter(Atmosphere.fading(light,(CLOSE-zoom)/(CLOSE-1)));
        canvas.drawBitmap(shade,null,target,pen);
        pen.setColorFilter(null);
        pen.setXfermode(null);
        if(air!=null)canvas.drawBitmap(air,null,target,pen);
        paintDust(canvas,unit);
    }

    private void compose(float s,int unit) {
        changed=false;
        pen.setColor(Color.WHITE);
        // The camera moves over the whole scene: floor and rims slide out of view as it approaches.
        frameCanvas.save();
        frameCanvas.translate(panX/unit,panY/unit);
        frameCanvas.scale(zoom,zoom);
        frameCanvas.drawBitmap(scene,0,0,pen);
        frameCanvas.restore();
        paintBoard(frameCanvas,s,unit);
    }

    /** Logical position of a point given in board pixels, seen through the camera. */
    private float screenX(float bx,float by,float z,float s,int unit) {
        return (panX+zoom*(perspective?px(bx/s-.5f,by/s-.5f,z):left()+bx))/unit;
    }
    private float screenY(float by,float z,float s,int unit) {
        return (panY+zoom*(perspective?py(by/s-.5f,z):top()+by))/unit;
    }

    private void paintBoard(Canvas c,float s,int unit) {
        float d=step(),edge=edge(),rail=rail();
        boolean moving=animation!=null&&animation.isRunning();
        c.save();
        c.scale(1f/unit,1f/unit);
        c.translate(panX,panY);
        c.scale(zoom,zoom);
        if(perspective)c.concat(projection);
        c.translate(left(),top());
        pen.setColor(surface.grid);
        // Zero is one logical pixel at any scale.
        pen.setStrokeWidth(zoom>1.5f?.045f*d:0);
        for(int i=0;i<size;i++) {
            float p=edge+i*d;
            c.drawLine(edge,p,s-edge,p,pen);c.drawLine(p,edge,p,s-edge,pen);
        }
        c.restore();
        if(size==19||size==13||size==9) {
            int inset=size>=13?3:2,middle=size/2;
            for(int row=inset;row<size;row++)for(int column=inset;column<size;column++) {
                boolean corner=(row==inset||row==size-1-inset)&&(column==inset||column==size-1-inset);
                boolean center=row==middle&&column==middle;
                boolean flank=size==19&&(row==middle||row==inset||row==size-1-inset)&&(column==middle||column==inset||column==size-1-inset);
                if(!corner&&!center&&!flank)continue;
                int x=Math.round(screenX(at(column),at(row),0,s,unit)),y=Math.round(screenY(at(row),0,s,unit));
                int r=Math.max(1,Math.round(.08f*d*zoom/unit));
                c.drawRect(x-r,y-r,x+r+1,y+r+1,pen);
            }
        }
        if(rail>0)paintLabels(c,s,rail,unit);
        // Contact shadows lie below every stone. Rows go from the far side towards the viewer.
        for(int pass=0;pass<2;pass++)for(int p=0;p<stones.length;p++) {
            if(stones[p]!='X'&&stones[p]!='O')continue;
            float bx=at(p%size),by=at(p/size),radius=.485f*d;
            float z=perspective&&pass==1?radius/s*.42f:0;
            float cx=screenX(bx,by,z,s,unit),cy=screenY(by,z,s,unit);
            float rx=zoom*(perspective?radius/s*mag(by/s-.5f,z):radius)/unit;
            if(cx<-2*rx||cy<-2*rx||cx>frame.getWidth()+2*rx||cy>frame.getHeight()+2*rx)continue;
            float ry=perspective?rx*(float)Math.sqrt(cos*cos+.22f*sin*sin):rx;
            int w=Math.max(2,Math.round(2*rx)),h=Math.max(2,Math.round(2*ry));
            float high=p==landingPoint?lift:0;
            // The stone rises towards the light, its shadow moves away from it.
            int x=Math.round(cx-w/2f-(pass==1?high*rx*.10f:0)),y=Math.round(cy-h/2f-(pass==1?high*rx*.75f:0));
            if(pass==0) {
                int drop=Math.max(1,Math.round(rx*(.2f+.3f*high)));
                pen.setColor(0x70170c08);
                c.drawOval(x+drop,y+drop,x+w+drop,y+h+drop,pen);
                continue;
            }
            boolean black=stones[p]=='X';
            pen.setColor(Color.WHITE);
            if(moving) {
                // Sizes change with every frame of the camera. Reuse a few sprites instead of making hundreds.
                target.set(x,y,x+w,y+h);
                c.drawBitmap(PixelBoard.stone((w+7)/8*8,(h+7)/8*8,black,finish,p*37+p/size),null,target,pen);
            } else c.drawBitmap(PixelBoard.stone(w,h,black,finish,p*37+p/size),x,y,pen);
            if(p==last) {
                int mark=Math.max(2,w/3),mx=x+(w-mark)/2,my=y+(h-mark)/2;
                pen.setColor(black?0xffffc56b:0xffc4452f);
                c.drawRect(mx,my,mx+mark,my+mark,pen);
            }
        }
        paintMarks(c,s,d,unit);
    }

    private float at(int index) {return edge()+index*step();}

    private void paintLabels(Canvas c,float s,float rail,int unit) {
        pen.setColor(surface.coordinates);
        int scale=labelScale()*(zoom>1.8f?2:1);
        float near=rail*.5f,far=s-rail*.5f;
        for(int i=0;i<size;i++) {
            float x=at(i),y=at(i);
            for(int side=0;side<2;side++) {
                if(side==0&&!allSides)continue;
                float rowY=side==0?near:far;
                PixelBoard.column(c,i,Math.round(screenX(x,rowY,0,s,unit)),Math.round(screenY(rowY,0,s,unit)),scale,pen);
            }
            for(int side=0;side<2;side++) {
                if(side==1&&!allSides)continue;
                float columnX=side==0?near:far;
                PixelBoard.number(c,size-i,Math.round(screenX(columnX,y,0,s,unit)),Math.round(screenY(y,0,s,unit)),scale,pen);
            }
        }
    }

    private void paintMarks(Canvas c,float s,float d,int unit) {
        if(selected>=0) {
            float by=at(selected/size),r=.43f*d*zoom/unit*(perspective?mag(by/s-.5f,0)/s:1);
            int x=Math.round(screenX(at(selected%size),by,0,s,unit)),y=Math.round(screenY(by,0,s,unit));
            int half=Math.max(3,Math.round(r)),line=Math.max(1,half/6),arm=Math.max(2,half*2/3);
            pen.setColor(0x80456757);
            c.drawRect(x-half,y-half,x+half+1,y+half+1,pen);
            pen.setColor(0xfffff1cf);
            for(int sx=-1;sx<=1;sx+=2)for(int sy=-1;sy<=1;sy+=2) {
                int cx=sx<0?x-half:x+half+1,cy=sy<0?y-half:y+half+1;
                c.drawRect(Math.min(cx,cx-sx*arm),Math.min(cy,cy-sy*line),Math.max(cx,cx-sx*arm),Math.max(cy,cy-sy*line),pen);
                c.drawRect(Math.min(cx,cx-sx*line),Math.min(cy,cy-sy*arm),Math.max(cx,cx-sx*line),Math.max(cy,cy-sy*arm),pen);
            }
            c.drawRect(x-line,y-line,x+line+1,y+line+1,pen);
        }
        if(ownership!=null)for(int p=0;p<stones.length&&p<ownership.length;p++) {
            int color=BoardInsights.ownershipColor(ownership[p]);
            if(color==0)continue;
            float by=at(p/size);
            int x=Math.round(screenX(at(p%size),by,0,s,unit)),y=Math.round(screenY(by,0,s,unit)),r=Math.max(1,Math.round(.19f*d*zoom/unit));
            pen.setColor(color);
            c.drawRect(x-r,y-r,x+r+1,y+r+1,pen);
        }
        for(int p:marks) {
            if(p<0||p>=stones.length||stones[p]=='.')continue;
            float by=at(p/size);
            int x=Math.round(screenX(at(p%size),by,0,s,unit)),y=Math.round(screenY(by,0,s,unit)),r=Math.max(3,Math.round(.2f*d*zoom/unit));
            pen.setColor(stones[p]=='X'?0xffffc56b:0xffc4452f);
            for(int i=0;i<=2*r;i++)c.drawRect(x-i/2,y-r+i,x+i/2+1,y-r+i+1,pen);
        }
        for(int i=0;i<candidates.length;i++) {
            int p=candidates[i];if(p<0||p>=stones.length)continue;
            float by=at(p/size);
            int x=Math.round(screenX(at(p%size),by,0,s,unit)),y=Math.round(screenY(by,0,s,unit));
            int scale=Math.max(1,labelScale())*(zoom>1.8f?2:1),half=6*scale;
            pen.setColor(0xfffff2d6);
            c.drawRect(x-half,y-half+scale,x+half+1,y+half+1-scale,pen);
            c.drawRect(x-half+scale,y-half,x+half+1-scale,y+half+1,pen);
            pen.setColor(i==0?0xff006350:i==1?0xff20588b:0xff892f51);
            c.drawRect(x-half+scale,y-half+scale,x+half+1-scale,y+half+1-scale,pen);
            pen.setColor(0xfffff2d6);
            PixelBoard.column(c,i,x+(scale==1?0:1),y+(scale==1?0:1),scale,pen);
        }
    }

    private Bitmap composeScene(int unit) {
        int w=(getWidth()+unit-1)/unit,h=(getHeight()+unit-1)/unit;
        float s=side();
        Path outline=new Path();
        float leftEdge,rightEdge,topEdge,bottomEdge;
        if(perspective) {
            outline.addPath(face);outline.addPath(depth);
            leftEdge=corners[6];rightEdge=corners[4];topEdge=corners[1];bottomEdge=py(.5f,-THICKNESS);
        } else {
            leftEdge=left();rightEdge=leftEdge+s;topEdge=top();bottomEdge=topEdge+s;
            outline.addRect(leftEdge,topEdge,rightEdge,bottomEdge,Path.Direction.CW);
        }
        Bitmap image=Tatami.floor(w,h,w/2,h/2,Math.max(24,Math.round(s*.62f/unit)),light!=SchoolDay.NIGHT).copy(Bitmap.Config.ARGB_8888,true);
        Canvas c=new Canvas(image);
        Paint plain=new Paint();
        boolean wide=getWidth()-(rightEdge-leftEdge)>getHeight()-(bottomEdge-topEdge);
        // Bowls stand on the floor beside the board, seen by the same camera. They never hide behind it.
        float farRoom=(wide?leftEdgeAt(-.32f):topEdge)/unit,nearRoom=wide?(getWidth()-rightEdge)/unit:h-bottomEdge/unit;
        bowl(image,!nearBlack,true,wide,farRoom,Math.min(farRoom,nearRoom),-.34f,unit,plain);
        bowl(image,nearBlack,false,wide,nearRoom,Math.min(farRoom,nearRoom),.36f,unit,plain);
        // Stepped contact shadow, away from the light.
        Matrix shrink=new Matrix();
        shrink.setScale(1f/unit,1f/unit);
        outline.transform(shrink);
        plain.setColor(0x3c0b1018);
        for(int i=1;i<=4;i++) {
            c.save();c.translate(i*2,i*3);c.drawPath(outline,plain);c.restore();
        }
        c.scale(1f/unit,1f/unit);
        if(perspective) {
            // The front of the board in flat bands.
            float upper=corners[7],height=bottomEdge-upper;
            c.save();
            c.clipPath(depth);
            float[] stops={0,.12f,.5f,.82f,1};
            float[] shade={.35f,.62f,.8f,1.1f};
            for(int i=0;i<4;i++) {
                plain.setColor(shade[i]<1?PixelBoard.mix(surface.dark,0xff2a180c,shade[i]*.7f):0xff24160e);
                c.drawRect(0,upper+height*stops[i]-1,getWidth(),upper+height*stops[i+1]+unit,plain);
            }
            c.restore();
        }
        c.save();
        if(perspective)c.concat(projection);
        c.translate(left(),top());
        plain.setColor(Color.WHITE);
        int grain=Math.max(1,Math.round(s/unit));
        c.drawBitmap(PixelBoard.surface(surface,grain),null,new RectF(0,0,s,s),plain);
        c.restore();
        c.scale(unit,unit);
        plain.setStyle(Paint.Style.STROKE);
        plain.setColor(0xff1b120d);
        c.drawPath(outline,plain);
        // A bright rim along the near edge separates the top from the front.
        plain.setColor(PixelBoard.mix(surface.light,Color.WHITE,.45f));
        float rim=(perspective?corners[7]:bottomEdge)/unit-1;
        c.drawLine((perspective?corners[6]:leftEdge)/unit+1,rim,(perspective?corners[4]:rightEdge)/unit-1,rim,plain);
        image.setHasAlpha(false);
        return image;
    }

    /** Left side of the board at the given depth, in screen pixels. */
    private float leftEdgeAt(float y) {return perspective?px(-.5f,y,0):left();}

    private void bowl(Bitmap image,boolean black,boolean far,boolean wide,float room,float least,float depth,int unit,Paint paint) {
        int w=image.getWidth(),h=image.getHeight();
        float sine=perspective?sin:0,cosine=perspective?cos:1;
        float board=side()/unit,near=perspective?mag(depth,0)/mag(.36f,0):1;
        if(perspective)board=mag(.36f,0)/unit;
        // A real bowl is a third as wide as the board. Beside a large board it may be smaller.
        int radius=Math.round(near*Math.min(board*.158f,least*(wide?.45f:.40f)));
        if(radius<board*.085f||radius<14)return;
        int stone=Math.max(4,Math.round(.97f*step()/side()*board*near*Math.min(1,radius/(board*near*.135f))));
        int bh=PixelBoard.bowlHeight(radius,sine,cosine),x,y;
        if(wide) {
            x=Math.round((room-2*radius)/2);x=far?x:w-x-2*radius;
            y=far?h/10:h-h/10-bh;
        } else {
            x=far?w/10:w-w/10-2*radius;
            y=Math.round((room-bh)/2);y=far?y:h-y-bh;
        }
        Bitmap bowl=PixelBoard.bowl(black,radius,stone,sine,cosine,surface,finish);
        Canvas c=new Canvas(image);
        // The same stepped shadow as below the board.
        Bitmap shape=bowl.extractAlpha();
        paint.setColor(0x3c0b1018);
        for(int i=1;i<=4;i++)c.drawBitmap(shape,x+i*2,y+i*2,paint);
        paint.setColor(Color.WHITE);
        c.drawBitmap(bowl,x,y,paint);
    }

    /** Board point below a position in the view, or -1. */
    private int pointAt(float x,float y) {
        touch[0]=(x-panX)/zoom;touch[1]=(y-panY)/zoom;
        if(perspective)unproject.mapPoints(touch);
        return point(touch[0],touch[1]);
    }

    /** Camera offset that keeps the touched place still, but shows the rim and its labels next to an edge. */
    private void approach(int point,float x,float y) {
        float s=side(),far=getHeight(),by=at(point/size);
        int column=point%size,row=point/size,unit=unit();
        float tx=x*(1-CLOSE),ty=y*(1-CLOSE);
        float before=panX,beforeY=panY,was=zoom;
        // Positions of the rims in the resting camera.
        panX=panY=0;zoom=1;
        float leftRim=screenX(0,by,0,s,unit)*unit,rightRim=screenX(s,by,0,s,unit)*unit;
        float topRim=screenY(0,0,s,unit)*unit,bottomRim=screenY(s,0,s,unit)*unit;
        panX=before;panY=beforeY;zoom=was;
        float pad=2*unit;
        if(column<NEAR_EDGE)tx=Math.max(tx,-(leftRim-pad)*CLOSE);
        if(column>=size-NEAR_EDGE)tx=Math.min(tx,getWidth()-(rightRim+pad)*CLOSE);
        if(row<NEAR_EDGE)ty=Math.max(ty,-(topRim-pad)*CLOSE);
        if(row>=size-NEAR_EDGE)ty=Math.min(ty,far-(bottomRim+pad)*CLOSE);
        animateTo(CLOSE,clamp(tx,CLOSE,getWidth()),clamp(ty,CLOSE,getHeight()));
    }

    int point(float x,float y) {
        if(x<left()||x>=left()+side()||y<top()||y>=top()+side())return -1;
        int col=Math.round((x-left()-edge())/step());
        int row=Math.round((y-top()-edge())/step());
        return col<0||col>=size||row<0||row>=size ? -1 : row*size+col;
    }

    void animateTo(float scale,float tx,float ty) {
        if (animation!=null) animation.cancel();
        float from=zoom, ox=panX, oy=panY;
        animation=ValueAnimator.ofFloat(0,1);
        animation.setDuration(CAMERA_MS);
        animation.addUpdateListener(a->{
            float f=(float)a.getAnimatedValue();
            // Equal steps of magnification look like an even approach. The offset follows, so the target stays in place.
            zoom=from*(float)Math.pow(scale/from,f);
            if(Math.abs(scale-from)>.01f)f=(zoom-from)/(scale-from);
            panX=clamp(ox+(tx-ox)*f,zoom,getWidth()); panY=clamp(oy+(ty-oy)*f,zoom,getHeight()); invalidate();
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

    boolean closeUp() {return selected>=0||zoom!=1;}

    boolean cancelSelection() {
        removeCallbacks(hold);aiming=false;
        if(selected<0 && zoom==1) return false;
        selected=-1; describe(); animateTo(1,0,0); invalidate(); return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }

    private void startAiming(){
        if(!active||dragging||precision||!autoZoom||pointAt(downX,downY)<0)return;
        aiming=true;
        selected=pointAt(downX,downY);
        animateTo(CLOSE,clamp(downX*(1-CLOSE),CLOSE,getWidth()),clamp(downY*(1-CLOSE),CLOSE,getHeight()));
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(hold);removeCallbacks(dust);if(landing!=null)landing.cancel();lift=0;scene=frame=air=shade=null;super.onDetachedFromWindow();}

    @Override public boolean onTouchEvent(MotionEvent e) {
        if(!isEnabled()||!isClickable())return false;
        float x=e.getX(),y=e.getY();
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX=prevX=x; downY=prevY=y; dragging=false;
                if(active&&!precision&&autoZoom&&zoom==1)postDelayed(hold,310);
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);if(aiming)cancelSelection();return true;
            case MotionEvent.ACTION_MOVE:
                if(aiming){selected=pointAt(x,y);invalidate();return true;}
                if(Math.hypot(x-downX,y-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop()) dragging=true;
                if(dragging && zoom>1) {
                    if(animation!=null) animation.cancel();
                    panX=clamp(panX+x-prevX,zoom,getWidth()); panY=clamp(panY+y-prevY,zoom,getHeight());invalidate();
                }
                prevX=x; prevY=y; return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                if(aiming){
                    int target=pointAt(x,y);aiming=false;selected=-1;
                    if(active&&target>=0&&stones[target]=='.')submit.accept(target);else cancelSelection();
                    return true;
                }
                if(dragging || !active) return true;
                performClick();
                int p=pointAt(x,y);
                // Near an edge the camera slides away from the finger. A quick second tap still means the same point.
                if(precision&&selected>=0&&e.getEventTime()-selectedAt<REPEAT_TAP_MS&&
                    Math.hypot(x-selectedX,y-selectedY)<ViewConfiguration.get(getContext()).getScaledTouchSlop()*2)p=selected;
                else if(animation!=null&&animation.isRunning())return true;
                if(p<0 || stones[p]!='.') return true;
                if(!precision || p==selected) { submit.accept(p); return true; }
                selected=p; describe();
                selectedX=x;selectedY=y;selectedAt=e.getEventTime();
                if(autoZoom&&zoom==1)approach(p,x,y);
                invalidate(); return true;
            default: return true;
        }
    }
}
