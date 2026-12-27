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
    private static final int[] WOOD={0xff2a1a17,0xff412821,0xff5a372a,0xff774a32,0xff96623d,0xffb67f4d,0xffd6a266};
    private static final HashMap<Integer,Bitmap> STONES=new HashMap<>(),GLYPHS=new HashMap<>();
    static final int BOWL_WIDTH=116,BOWL_HEIGHT=96;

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

    /** Wooden bowl with stones, lit from the upper left like everything else on the floor. */
    static Bitmap bowl(boolean black) {
        int w=BOWL_WIDTH,h=BOWL_HEIGHT;
        float middle=w/2f,mouth=27;
        int[] pixels=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++) {
            if(!bowlShape(x,y))continue;
            float dx=x+.5f-middle,dy=y+.5f-mouth;
            float rim=dx*dx/(52f*52)+dy*dy/(25f*25),hole=dx*dx/(45f*45)+dy*dy/(19f*19);
            int color;
            if(!bowlShape(x-1,y)||!bowlShape(x+1,y)||!bowlShape(x,y-1)||!bowlShape(x,y+1))color=0xff140d10;
            else if(hole<1)color=dy<-9+dx*.06f?0xff2a1a17:0xff1a1114;
            else if(rim<1) {
                float light=.62f-dx/110-dy/90;
                color=WOOD[Math.max(2,Math.min(6,(int)(light*7)+(noise(x/3,y)%7==0?-1:0)))];
            } else {
                float t=(y-mouth)/(h-mouth),nx=dx/half(y);
                float light=.34f-.40f*nx+.42f*(float)Math.sqrt(Math.max(0,1-nx*nx))-.42f*t;
                // Turned wood: rings follow the round side.
                int ring=noise(Math.round(y+6*nx*nx),5)%6;
                light+=ring==0?-.10f:ring==1?.05f:0;
                // An ordered dither softens the steps between tones.
                light+=((x+y)%2==0?.022f:-.022f);
                color=WOOD[Math.max(0,Math.min(5,(int)(light*7)))];
                if(rim<1.13f)color=WOOD[1];
            }
            pixels[y*w+x]=color;
        }
        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        image.setPixels(pixels,0,w,0,0,w,h);
        Canvas c=new Canvas(image);
        Paint paint=new Paint();
        Path inside=new Path();
        inside.addOval(middle-44,mouth-18,middle+44,mouth+18,Path.Direction.CW);
        c.clipPath(inside);
        int[] places={30,17, 52,14, 74,16, 20,25, 42,23, 64,22, 88,24, 31,33, 54,32, 77,32, 43,41, 66,41};
        for(int i=0;i<places.length;i+=2)
            c.drawBitmap(stone(26,17,black,BoardAppearance.Stones.GLOSS,i),places[i]-9,places[i+1]-7,paint);
        return image;
    }

    /** Half the width of the bowl at the given height. */
    private static float half(int y) {
        float t=(y+.5f-27)/(BOWL_HEIGHT-27);
        float bulge=(t-.3f)/.94f;
        return 56*(float)Math.sqrt(Math.max(0,1-bulge*bulge));
    }

    private static boolean bowlShape(int x,int y) {
        if(x<0||y<0||x>=BOWL_WIDTH||y>=BOWL_HEIGHT)return false;
        float dx=x+.5f-BOWL_WIDTH/2f,dy=y+.5f-27;
        if(dx*dx/(53f*53)+dy*dy/(26f*26)<1)return true;
        return dy>0&&Math.abs(dx)<half(y)&&y<BOWL_HEIGHT-1-9*(dx/40)*(dx/40);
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
