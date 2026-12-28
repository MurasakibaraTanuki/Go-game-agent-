package org.gomasters.mobile;

import android.graphics.*;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Colour grading and light in the air. Everything stays on the logical pixel grid: brightness goes in a few flat
 * steps joined by an ordered dither, without smooth gradients.
 */
final class Atmosphere {
    static final String KEY="boardLight";
    static final List<String> CHOICES=Arrays.asList("По времени суток","Утро","День","Вечер","Ночь, лампа","Без эффектов");
    private static final int OFF=5;
    private static final int[] BAYER={0,8,2,10,12,4,14,6,3,11,1,9,15,7,13,5};
    private static final int STEPS=5;
    /** Direction of the light: from the upper left, like every shadow on the board. */
    static final float SLANT=.55f;

    /** Start, end and strength of every shaft. The outer ones land on the sunny strips of the floor. */
    private static final float[][] BANDS={{.17f,.27f,1},{.30f,.33f,.7f},{.42f,.50f,.85f},{.54f,.56f,.6f},{.74f,.83f,.9f},{.86f,.88f,.6f}};

    private Atmosphere() {}

    /** Null switches the effects off. */
    static SchoolDay day(int choice,int hour) {
        return choice==OFF?null:choice==0?SchoolDay.at(hour):SchoolDay.values()[choice-1];
    }

    /** Highlights take the colour of the light, shadows lean to the opposite one. */
    static ColorFilter grade(SchoolDay day) {
        switch(day) {
            case DAWN:return filter(1.05f, 1.04f,1.0f,.95f, 0,-3,6);
            case DAY:return filter(1.08f, 1.05f,1.04f,1.01f, -6,-5,0);
            case DUSK:return filter(1.0f, 1.05f,.95f,.85f, -3,-5,7);
            default:return filter(1f, 1.09f,1.05f,.98f, 0,-2,-4);
        }
    }

    /** Outdoor pictures are painted for daylight. At night they turn blue, but keep their contrast. */
    static ColorFilter outdoors(SchoolDay day) {
        switch(day) {
            case DAWN:return filter(.96f, 1.04f,.97f,.92f, 6,0,6);
            case DAY:return filter(1.04f, 1.03f,1.02f,1f, 0,0,0);
            case DUSK:return filter(.95f, 1.02f,.80f,.74f, 6,0,10);
            default:return filter(.72f, .60f,.70f,.98f, 2,4,16);
        }
    }

    /** The classroom is lit by its lamp after sunset. */
    static ColorFilter indoors(SchoolDay day) {
        return day==SchoolDay.NIGHT?filter(.9f, .90f,.80f,.70f, 0,0,2):
            day==SchoolDay.DUSK?filter(1f, 1.02f,.90f,.80f, 0,0,4):outdoors(day);
    }

    private static ColorFilter filter(float saturation,float r,float g,float b,float dr,float dg,float db) {
        ColorMatrix result=new ColorMatrix();
        result.setSaturation(saturation);
        result.postConcat(new ColorMatrix(new float[]{r,0,0,0,dr, 0,g,0,0,dg, 0,0,b,0,db, 0,0,0,1,0}));
        return new ColorMatrixColorFilter(result);
    }

    /** Position across the slanted light, from 0 to 1. */
    static float across(float x,float y,int w,int h) {return (x+SLANT*(h-y))/(w+SLANT*h);}

    /** Brightness of the shafts, from 0 to 1. They are the brightest at the window and fade on the way down. */
    static float shaft(float x,float y,int w,int h) {
        float s=across(x,y,w,h);
        float band=0;
        for(float[] b:BANDS)band=Math.max(band,b[2]*band(s,b[0],b[1]));
        return band*(1-.62f*y/h);
    }

    private static float band(float s,float from,float to) {
        float soft=.022f;
        return Math.max(0,Math.min(1,Math.min(s-from+soft,to+soft-s)/soft));
    }

    /** Colour of the light in the middle of the board. */
    private static int lamp(SchoolDay day) {return day==SchoolDay.NIGHT?0xfffff5e2:Color.WHITE;}

    /**
     * The dark corners belong to the whole room. They leave as the camera approaches: round shadows that stay
     * over a straight grid make the board look bulging. One is the resting camera, zero is the close one.
     */
    static ColorFilter fading(SchoolDay day,float strength) {
        if(strength>=1)return null;
        int keep=Math.round(255*Math.max(0,strength)),lamp=lamp(day),rest=255-keep;
        return new LightingColorFilter(Color.rgb(keep,keep,keep),
            Color.rgb(Color.red(lamp)*rest/255,Color.green(lamp)*rest/255,Color.blue(lamp)*rest/255));
    }

    /**
     * How much light falls on each place, for multiplying: black stones stay black. The board has the given centre
     * and half extent. All values are logical pixels.
     */
    static Bitmap shade(SchoolDay day,int w,int h,float cx,float cy,float reach) {
        boolean night=day==SchoolDay.NIGHT;
        int edge=day==SchoolDay.DAWN?0xffa9a3bc:day==SchoolDay.DAY?0xffb4b8c4:day==SchoolDay.DUSK?0xff8f7a9c:0xffa07c64;
        int lamp=lamp(day);
        int[] tones=new int[STEPS+2];
        for(int i=0;i<tones.length;i++)tones[i]=PixelBoard.mix(lamp,edge,Math.min(1,i/(float)STEPS));
        float corner=(float)Math.hypot(Math.max(cx,w-cx),Math.max(cy,h-cy));
        // At night a paper lamp hangs over the board. By day only the corners of the room are darker.
        float inner=night?reach*.95f:corner*.55f,outer=night?Math.max(reach*2,corner*1.05f):corner*1.05f;
        return paint(w,h,(x,y)->{
            float far=((float)Math.hypot(x-cx,y-cy)-inner)/(outer-inner);
            return tones[level(Math.max(0,Math.min(1,far)),x,y)];
        });
    }

    /** Sunlight in the air above the board. There is none at night. */
    static Bitmap air(SchoolDay day,int w,int h) {
        int light=day==SchoolDay.DAWN?0xffdcb0:day==SchoolDay.DAY?0xfff3cf:0xffb566;
        float strength=day==SchoolDay.DAY?.9f:1;
        return paint(w,h,(x,y)->level(strength*shaft(x,y,w,h),x,y)*14<<24|light);
    }

    /** Shafts alone, for a picture that has its own shading. */
    static Bitmap shafts(SchoolDay day,int w,int h) {
        int light=day==SchoolDay.DAWN?0xffd9a8:day==SchoolDay.DAY?0xfff0c4:0xffa451;
        return paint(w,h,(x,y)->level(shaft(x,y,w,h)*Math.max(0,1-.9f*y/h),x,y)*22<<24|light);
    }

    /** Round glow of a lantern in dithered rings. */
    static Bitmap glow(int radius) {
        int size=2*radius+1;
        return paint(size,size,(x,y)->{
            float near=1-(float)Math.hypot(x-radius,y-radius)/radius;
            return level(Math.max(0,near),x,y)*22<<24|0xffa02c;
        });
    }

    private interface Pixel {int at(int x,int y);}

    private static Bitmap paint(int w,int h,Pixel pixel) {
        int[] pixels=new int[w*h];
        IntStream.range(0,h).parallel().forEach(y->{for(int x=0;x<w;x++)pixels[y*w+x]=pixel.at(x,y);});
        return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }

    private static int level(float value,int x,int y) {
        return (int)(value*STEPS+(BAYER[(y&3)*4+(x&3)]+.5f)/16*.999f);
    }
}
