package org.gomasters.mobile;

import java.util.Arrays;

public final class PixelFlowTest {
    private static final int W=PixelFlow.WIDTH,H=PixelFlow.HEIGHT;

    public static void main(String[] args) {
        int[] art=new int[W*H];
        Arrays.fill(art,0xff806040);
        // A waterfall that runs into a pond, a red fish in it and a separate teal cushion.
        rect(art,10,100,20,200,0xff108090);
        rect(art,10,200,110,250,0xff108090);
        rect(art,50,220,60,224,0xffd04030);
        rect(art,150,50,170,60,0xff108090);
        PixelFlow flow=new PixelFlow(art,new float[]{15f/W,150f/H},40,200,new int[]{0,0,W,H});
        check(flow.waterCells()==10*100+100*50-10*4,"only the connected water");
        flow.paint(5,0,0,0,Season.AUTUMN,false);
        int[] first=flow.pixels.clone();
        check(first[222*W+55]==0&&first[55*W+160]==0,"fish and cushion are not water");
        // Falling water: the same colours two rows lower at the next tick.
        flow.paint(6,0,0,0,Season.AUTUMN,false);
        for(int y=100;y<198;y++)check(first[y*W+12]==flow.pixels[(y+2)*W+12],"the fall goes down");
        flow.paint(5+32,0,0,0,Season.AUTUMN,false);
        check(Arrays.equals(first,flow.pixels),"the cycle closes");

        // Calm weather: the water runs in every season, by day and by night, and nothing is in the air.
        for(Season season:Season.values())for(int dark=0;dark<2;dark++) {
            flow.paint(40,0,0,0,season,dark==1);
            int[] before=flow.pixels.clone();
            flow.paint(41,0,0,0,season,dark==1);
            int fall=0;
            for(int i=0;i<W*H;i++)if(before[i]!=flow.pixels[i]) {
                check(i%W>=10&&i%W<110&&i/W>=100&&i/W<250,"calm air is empty");
                if(i/W<200)fall++;
            }
            check(fall>500,"the fall runs in calm weather");
        }

        PixelFlow window=new PixelFlow(art,new float[0],0,0,new int[]{50,60,200,130});
        check(window.waterCells()==0,"no water without a seed");
        int lit=0;
        for(int tick=0;tick<400;tick++) {
            window.paint(tick,tick%2,60,9,Season.values()[tick/2%4],tick%3==0);
            for(int i=0;i<W*H;i++)if(window.pixels[i]!=0) {
                lit++;
                check(i%W>=50&&i%W<200&&i/W>=60&&i/W<130,"weather stays behind the window");
            }
        }
        check(lit>0,"there is weather");
        // Long uptimes must not break the sequence.
        flow.paint(Integer.MAX_VALUE/2,1,130,0,Season.AUTUMN,false);
        check(Season.of(0,0)==Season.WINTER&&Season.of(0,2)==Season.SPRING&&Season.of(0,7)==Season.SUMMER
            &&Season.of(0,10)==Season.AUTUMN&&Season.of(0,11)==Season.WINTER&&Season.of(2,0)==Season.SUMMER,"calendar");
        System.out.println("Colour cycling and seasons passed");
    }

    private static void rect(int[] art,int left,int top,int right,int bottom,int color) {
        for(int y=top;y<bottom;y++)Arrays.fill(art,y*W+left,y*W+right,color);
    }

    private static void check(boolean pass,String what) {if(!pass)throw new AssertionError(what);}
}
