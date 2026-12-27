package org.gomasters.mobile;

import android.graphics.*;
import java.util.stream.IntStream;

/** Pixel-art tatami floor. Drawn on the same logical grid as SchoolScene, so it stays crisp at any size and rotation. */
final class Tatami {
    private static final int[] SHADE={0xff66643a,0xff716e40,0xff7a7646,0xff6b683c}, LIT={0xff9f8443,0xffab8f49,0xffb59850,0xffa58946};
    private static final int BORDER=11, RIB=6;

    private Tatami() {}

    /** Mats lie in a pinwheel around the half mat centred at (cx, cy). All arguments are logical pixels. */
    static Bitmap floor(int w,int h,int cx,int cy,int mat) {
        int[] pixels=new int[w*h];
        int period=3*mat,left=cx-period/2,top=cy-period/2;
        IntStream.range(0,h).parallel().forEach(y->{for(int x=0;x<w;x++) {
            int gx=Math.floorMod(x-left,period),gy=Math.floorMod(y-top,period);
            int column=gx/mat,row=gy/mat;
            boolean half=column==1&&row==1;
            boolean upright=!half&&(column==2&&row<2||column==0&&row>0);
            // "along" follows the long side with the cloth border, "across" follows the rush.
            int along,across,index;
            if(half) {along=gx-mat;across=gy-mat;index=0;}
            else if(upright) {along=gy-(column==0?mat:0);across=gx-column*mat;index=column==0?1:2;}
            else {along=gx-(row==2?mat:0);across=gy-row*mat;index=row==0?3:4;}
            pixels[y*w+x]=pixel(x,y,w,h,along,across,index,mat);
        }});
        return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }

    private static int pixel(int x,int y,int w,int h,int along,int across,int index,int mat) {
        boolean lit=sunlight(x,y,w,h);
        int edge=Math.min(across,mat-1-across);
        if(edge<BORDER) {
            if(edge==0||edge==BORDER-1)return 0xff0d2429;
            // A row of small diamonds woven into the cloth.
            int motif=Math.abs(Math.floorMod(along,22)-11)+Math.abs(edge-BORDER/2);
            if(motif==3||motif==0)return lit?0xffb9b06a:0xff6f8a68;
            return lit?(noise(along/2,edge,index)%3==0?0xff3d7a5c:0xff44845f):
                (noise(along/2,edge,index)%3==0?0xff17474a:0xff1b4f50);
        }
        if(along<2)return 0xff2b3024;
        int tone=noise(along/2,across/RIB,index)&3;
        int color=(lit?LIT:SHADE)[tone];
        if(across%RIB==0)color=darken(color,lit?26:20);
        // The warp crosses the rush at wide intervals.
        else if(along%14==0)color=darken(color,lit?14:11);
        else if(noise(along,across,index)%23==0)color=darken(color,12);
        return color;
    }

    /** Slanted light from the shoji, with stepped edges. */
    private static boolean sunlight(int x,int y,int w,int h) {
        int step=y/4;
        float s=(x+.55f*(step*4)+(noise(step,7,3)%5-2))/(w+.55f*h);
        return s>.17f&&s<.27f||s>.30f&&s<.33f||s>.74f&&s<.83f||s>.86f&&s<.88f;
    }

    private static int noise(int a,int b,int c) {
        int n=a*374761393+b*668265263+c*1274126177;
        n=(n^(n>>>13))*1274126177;
        return (n^(n>>>16))&0x7fffffff;
    }

    private static int darken(int color,int by) {
        return Color.rgb(Math.max(0,Color.red(color)-by),Math.max(0,Color.green(color)-by),Math.max(0,Color.blue(color)-by));
    }
}
