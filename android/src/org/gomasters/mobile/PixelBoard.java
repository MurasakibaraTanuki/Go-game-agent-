package org.gomasters.mobile;

import android.graphics.*;
import java.util.HashMap;
import java.util.stream.IntStream;

/** Board sprites in logical pixels: wood, stones and labels. Used from the UI thread only. */
final class PixelBoard {
    // One base-32 digit per row, top to bottom. Letters are 5 pixels wide and digits 4.
    private static final String[] DIGITS={"6999996","2622227","691248f","e11611e","26aaf22","f8e1196","688e996","f112244","6996996","6997116"};
    private static final String[] LETTERS={"ehhvhhh","uhhuhhu","fgggggf","uhhhhhu","vgguggv","vgguggg","fggjhhf","hhhvhhh","72222ic","hikokih","ggggggv","hrllhhh","hppljjh","ehhhhhe","uhhuggg","ehhhlid","uhhukih","fgge11u","v444444"};
    static final int GLYPH=7;
    private static final int[] BLACK={0xff0c0f16,0xff171d28,0xff252d3b,0xff3b4759,0xffa9bccb};
    private static final int[] WHITE={0xffb3a48f,0xffd3c5ae,0xffe9ddc6,0xfff8f0df,0xffffffff};
    private static final HashMap<Integer,Bitmap> STONES=new HashMap<>(),GLYPHS=new HashMap<>();

    private PixelBoard() {}

    /** Straight kaya grain, or plain lacquer for boards without grain. */
    static Bitmap surface(BoardAppearance.Surface surface,int side) {
        int[] pixels=new int[side*side],shades=new int[256];
        for(int i=0;i<256;i++)shades[i]=mix(surface.light,surface.dark,i/255f);
        IntStream.range(0,side).parallel().forEach(y->{
            for(int x=0;x<side;x++) {
                float tone;
                if(surface.grain) {
                    int shift=noise(x/9,2)%80,bend=(y+shift)/90;
                    int ring=noise(x+bend%2,3)%11;
                    tone=.18f+(noise(x/3,1)%3)*.06f+(ring==0?.36f:ring<3?.17f:0);
                    if(noise(x,y/12+100)%29==0)tone+=.12f;
                } else tone=.3f+(noise(x,y)%37==0?.2f:0);
                // Three flat steps of light across the board.
                tone+=((x+y)*3/(2*side))*.07f;
                pixels[y*side+x]=shades[Math.min(255,Math.round(tone*255))];
            }
        });
        return Bitmap.createBitmap(pixels,side,side,Bitmap.Config.ARGB_8888);
    }

    static Bitmap stone(int width,int height,boolean black,BoardAppearance.Stones finish,int grain) {
        width=Math.max(2,width);height=Math.max(2,height);
        boolean shell=!black&&finish==BoardAppearance.Stones.SHELL&&width>=18;
        int key=((width*512+height)*2+(black?1:0))*16+finish.ordinal()*4+(shell?grain&3:0);
        Bitmap cached=STONES.get(key);
        if(cached!=null)return cached;
        // Zooming passes through many sizes. They are cheap to make again.
        if(STONES.size()>400)STONES.clear();
        int[] pixels=new int[width*height];
        int[] ramp=black?BLACK:WHITE;
        for(int j=0;j<height;j++)for(int i=0;i<width;i++) {
            if(!inside(i,j,width,height))continue;
            int color;
            if(width>6&&!(inside(i-1,j,width,height)&&inside(i+1,j,width,height)&&inside(i,j-1,width,height)&&inside(i,j+1,width,height)))
                color=black?0xff05070b:0xff6f6152;
            else {
                double x=(2*i+1.0)/width-1,y=(2*j+1.0)/height-1,z=Math.sqrt(Math.max(0,1-x*x-y*y));
                double light=-.42*x-.52*y+.74*z;
                int tone=light<.18?0:light<.5?1:light<.86?2:3;
                double spot=finish==BoardAppearance.Stones.GLOSS?.955:finish==BoardAppearance.Stones.SHELL?.975:2;
                if(-.45*x-.55*y+.70*z>spot)tone=4;
                else if(shell&&tone>1&&Math.floorMod((int)((y+.25*x*x+(grain&3)*.13)*width/2),4)==0)tone--;
                color=ramp[tone];
            }
            pixels[j*width+i]=color;
        }
        Bitmap image=Bitmap.createBitmap(pixels,width,height,Bitmap.Config.ARGB_8888);
        STONES.put(key,image);
        return image;
    }

    private static boolean inside(int i,int j,int w,int h) {
        double x=(2*i+1.0)/w-1,y=(2*j+1.0)/h-1;
        return x*x+y*y<=1.0;
    }

    /**
     * Turned wooden bowl with stones, seen by the camera of the board and lit by the same light.
     * "radius" is the half width of the picture. The mouth lies "rise" pixels above the foot.
     */
    static Bitmap bowl(boolean black,int radius,int stone,float sin,float cos,BoardAppearance.Surface surface,BoardAppearance.Stones finish) {
        // The body is an ellipsoid of radius 1, cut at the floor and at the mouth.
        float middle=.50f,half=.74f,top=.98f;
        float mouth=(float)Math.sqrt(1-(top-middle)*(top-middle)/(half*half)),hole=mouth-.13f;
        int w=2*radius,h=bowlHeight(radius,sin,cos),foot=h-Math.round(radius*(cos*.98f+.02f))-1;
        int[] pixels=new int[w*h];
        int[] wood=new int[8];
        int dark=mix(surface.dark,0xff2a120c,.72f),body=mix(surface.dark,0xff7a3b20,.5f),bright=mix(surface.light,0xffd08a4c,.35f);
        for(int i=0;i<8;i++)wood[i]=i<4?mix(dark,body,i/4f):mix(body,bright,(i-4)/3f);
        for(int j=0;j<h;j++)for(int i=0;i<w;i++) {
            float x=(i+.5f-radius)/radius,s=(j+.5f-foot)/radius;
            // Points on the ray of this pixel: (x, s*cos+t*sin, t*cos-s*sin).
            float t=(top+s*sin)/cos,y=s*cos+t*sin,far=(float)Math.hypot(x,y),light;
            if(far<hole) {
                // Shaded wall behind the stones.
                pixels[j*w+i]=mix(0xff160c0c,wood[1],Math.max(0,Math.min(1,.4f-y*.6f)));
                continue;
            }
            if(far<mouth) {
                // The lip is rounded: its outer half faces out, its inner half faces the stones.
                float side=(far-(mouth+hole)/2)/(mouth-hole)*1.5f;
                light=(-.42f*x-.52f*y)/far*side+.80f;
                light+=noise((int)(Math.atan2(y,x)*24)+200,7)%5==0?-.09f:0;
            } else {
                float a=x*x,qy=sin,qz=cos/half,y0=s*cos,z0=(-s*sin-middle)/half;
                float A=qy*qy+qz*qz,B=y0*qy+z0*qz,D=B*B-A*(a+y0*y0+z0*z0-1);
                if(D<0)continue;
                t=(-B+(float)Math.sqrt(D))/A;
                y=y0+t*qy;
                float n=z0+t*qz,z=n*half+middle;
                if(z<0)continue;
                n/=half;
                float length=(float)Math.sqrt(a+y*y+n*n);
                light=(-.42f*x-.52f*y+.74f*n)/length*.52f+.42f;
                // Rings from the lathe follow the round body, a groove runs below the lip.
                int ring=noise(Math.round(z*radius*.8f),5)%7;
                light+=ring==0?-.08f:ring<3?.03f:0;
                if(z>top-.13f&&z<top-.08f)light-=.16f;
                light-=Math.max(0,.3f-z)*.5f;
            }
            light+=((i+j)&1)==0?.018f:-.018f;
            pixels[j*w+i]=wood[Math.max(0,Math.min(7,(int)(light*8)))];
        }
        int[] edge=pixels.clone();
        for(int j=0;j<h;j++)for(int i=0;i<w;i++)
            if(pixels[j*w+i]!=0&&(i==0||j==0||i==w-1||j==h-1||pixels[j*w+i-1]==0||pixels[j*w+i+1]==0||pixels[(j-1)*w+i]==0||pixels[(j+1)*w+i]==0))
                edge[j*w+i]=0xff1b120d;
        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        image.setPixels(edge,0,w,0,0,w,h);
        Canvas c=new Canvas(image);
        Paint paint=new Paint();
        float centre=foot-top*sin*radius;
        Path inside=new Path();
        inside.addOval(radius-hole*radius,centre-hole*radius*cos,radius+hole*radius,centre+hole*radius*cos,Path.Direction.CW);
        c.clipPath(inside);
        // The same stones as on the board, in two loose layers.
        int tall=Math.max(2,Math.round(stone*(float)Math.sqrt(cos*cos+.22f*sin*sin)));
        for(int layer=0;layer<2;layer++) {
            float reach=(layer==0?hole-.04f:hole*.66f)*radius,step=stone*(layer==0?.86f:1.02f);
            int rows=(int)(reach/(step*.8f))+1;
            for(int row=-rows;row<=rows;row++)for(int column=-rows-1;column<=rows;column++) {
                int random=noise(row*31+column+500,layer*13+9);
                float x=(column+((row&1)==0?0:.5f))*step+random%5-2,y=row*step*.8f+random/7%5-2;
                if(x*x+y*y>reach*reach)continue;
                float drop=layer==0?.12f*radius:.02f*radius;
                int px=Math.round(radius+x-stone/2f),py=Math.round(centre+y*cos+drop*sin-tall/2f);
                paint.setColor(0x70170c08);
                c.drawOval(px+1,py+2,px+stone+1,py+tall+2,paint);
                paint.setColor(Color.WHITE);
                c.drawBitmap(stone(stone,tall,black,finish,random),px,py,paint);
            }
        }
        return image;
    }

    static int bowlHeight(int radius,float sin,float cos) {
        return 2*radius-Math.round(radius*(1-cos)*.9f)+Math.round(radius*.42f*sin)+2;
    }

    static void column(Canvas c,int column,int x,int y,int scale,Paint paint) {
        glyph(c,LETTERS[column],5,x-5*scale/2,y-GLYPH*scale/2,scale,paint);
    }

    static void number(Canvas c,int value,int x,int y,int scale,Paint paint) {
        int width=value>9?9:4,left=x-width*scale/2,top=y-GLYPH*scale/2;
        if(value>9) {
            glyph(c,DIGITS[value/10],4,left,top,scale,paint);
            left+=5*scale;
        }
        glyph(c,DIGITS[value%10],4,left,top,scale,paint);
    }

    /** Clock text: digits, a colon, a space and the multiplication sign. */
    static void time(Canvas c,String text,int x,int y,int scale,Paint paint) {
        for(int i=0;i<text.length();i++) {
            char sign=text.charAt(i);
            if(sign>='0'&&sign<='9')glyph(c,DIGITS[sign-'0'],4,x,y,scale,paint);
            else if(sign==':') {
                c.drawRect(x,y+2*scale,x+scale,y+3*scale,paint);c.drawRect(x,y+5*scale,x+scale,y+6*scale,paint);
            } else if(sign=='×')for(int k=0;k<3*scale;k++) {
                int row=y+3*scale+k,thick=Math.max(1,scale/2+scale%2);
                c.drawRect(x+k,row,x+k+thick,row+1,paint);c.drawRect(x+3*scale-thick-k,row,x+3*scale-k,row+1,paint);
            }
            x+=advance(sign)*scale;
        }
    }

    static int timeWidth(String text) {
        int width=0;
        for(int i=0;i<text.length();i++)width+=advance(text.charAt(i));
        return width;
    }

    private static int advance(char sign) {return sign>='0'&&sign<='9'?5:sign=='×'?4:sign==':'?2:3;}

    /** Scales are powers of two. Each doubling rounds the diagonals instead of leaving large blocks. */
    private static void glyph(Canvas c,String rows,int width,int left,int top,int scale,Paint paint) {
        int key=(rows.hashCode()*31+width)*8+scale;
        Bitmap mask=GLYPHS.get(key);
        if(mask==null) {
            boolean[][] dots=new boolean[GLYPH][width];
            for(int y=0;y<GLYPH;y++)for(int x=0;x<width;x++)dots[y][x]=(Character.digit(rows.charAt(y),32)&(1<<(width-1-x)))!=0;
            for(int k=1;k<scale;k*=2)dots=twice(dots);
            int[] pixels=new int[dots.length*dots[0].length];
            for(int i=0;i<pixels.length;i++)if(dots[i/dots[0].length][i%dots[0].length])pixels[i]=Color.WHITE;
            mask=Bitmap.createBitmap(pixels,dots[0].length,dots.length,Bitmap.Config.ARGB_8888).extractAlpha();
            GLYPHS.put(key,mask);
        }
        c.drawBitmap(mask,left,top,paint);
    }

    /** The Scale2x rule. */
    private static boolean[][] twice(boolean[][] from) {
        int h=from.length,w=from[0].length;
        boolean[][] to=new boolean[2*h][2*w];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++) {
            boolean dot=from[y][x],up=y>0&&from[y-1][x],down=y<h-1&&from[y+1][x],left=x>0&&from[y][x-1],right=x<w-1&&from[y][x+1];
            boolean edge=up!=down&&left!=right;
            to[2*y][2*x]=edge&&left==up?left:dot;
            to[2*y][2*x+1]=edge&&up==right?right:dot;
            to[2*y+1][2*x]=edge&&left==down?left:dot;
            to[2*y+1][2*x+1]=edge&&down==right?right:dot;
        }
        return to;
    }

    static int noise(int a,int b) {
        int n=a*374761393+b*668265263;
        n=(n^(n>>>13))*1274126177;
        return (n^(n>>>16))&0x7fffffff;
    }

    static int mix(int from,int to,float amount) {
        return Color.rgb(Math.round(Color.red(from)+(Color.red(to)-Color.red(from))*amount),
            Math.round(Color.green(from)+(Color.green(to)-Color.green(from))*amount),
            Math.round(Color.blue(from)+(Color.blue(to)-Color.blue(from))*amount));
    }
}
