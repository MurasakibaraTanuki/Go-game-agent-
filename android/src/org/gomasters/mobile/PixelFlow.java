package org.gomasters.mobile;

import java.util.Arrays;

/**
 * Animation of a picture by colour cycling. Pixels never move: every cell of a small grid has a place in the cycle,
 * and each tick shifts the colours along it. Raindrops light up the cells of their path one stretch after another.
 * No Android dependencies.
 */
final class PixelFlow {
    static final int WIDTH=256,HEIGHT=384;
    /** Colours change about 15 times per second. Nothing is computed in between. */
    static final int TICK_MS=66;
    private static final int LIGHT=0xd8f3ff,DARK=0x04202f;
    /** Opacity along the cycle. Negative values darken. */
    private static final int[] FALL={150,105,55,10,-35,-50,-15,60};
    private static final int[] GLINT={190,170,120,70,30,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,20,50,95,140,175};
    private static final int[] SWELL={34,30,22,12,0,-10,-20,-28,-34,-36,-34,-30,-24,-16,-8,0,0,0,0,0,0,0,0,0,0,4,8,14,20,26,30,33};
    /** Rows per tick for the far, middle and near drops. */
    private static final int[] SPEED={10,15,21},DROP={78,125,185};
    private static final int[] LEAVES={0xffffdb74,0xffff7547,0xfff59943},PETALS={0xffffd3e2,0xfff7a9c4,0xfffff0f5},GREENS={0xffb9dd5c,0xff7fbf4a,0xffd9ee8a};
    /** Brightness of a firefly along its cycle. */
    private static final int[] GLOW={0,0,0,0,0,0,40,110,190,235,235,190,120,60,20,0};

    /** The current picture: transparent where the art shows through. */
    final int[] pixels=new int[WIDTH*HEIGHT];
    private final boolean[] water=new boolean[WIDTH*HEIGHT];
    // One entry per water cell: its position and its place in the cycle of one of the palettes above.
    private final int[] cells;
    private final byte[] place,palette;
    private final int left,top,right,bottom;

    /**
     * @param art the picture on the grid
     * @param seeds pairs of coordinates inside the water, as parts of the width and the height
     * @param falls everything left of this column and above this row is a waterfall
     * @param area left, top, right and bottom of the open air
     */
    PixelFlow(int[] art,float[] seeds,int fallsColumn,int fallsRow,int[] area) {
        left=area[0];top=area[1];right=area[2];bottom=area[3];
        int[] found=new int[WIDTH*HEIGHT];
        int count=0;
        for(int i=0;i+1<seeds.length;i+=2)count=flood(art,(int)(seeds[i]*WIDTH),(int)(seeds[i+1]*HEIGHT),found,count);
        cells=Arrays.copyOf(found,count);
        place=new byte[count];palette=new byte[count];
        for(int i=0;i<count;i++) {
            int x=cells[i]%WIDTH,y=cells[i]/WIDTH;
            if(x<fallsColumn&&y<fallsRow) {
                // Strands of falling water, two columns wide.
                place[i]=(byte)((y/2+noise(x/2,1)%FALL.length)%FALL.length);
                continue;
            }
            // Slow waves run towards the viewer. Short dashes on their crests glint.
            double wave=3*y+5*Math.sin(x*.09+y*.04)+3*Math.sin(x*.23-y*.07)+noise(y,2)%4;
            place[i]=(byte)Math.floorMod((int)Math.floor(wave),GLINT.length);
            palette[i]=(byte)(noise((x+noise(y,3)%7)/5,y+1000)%4==0?1:2);
        }
    }

    int waterCells() {return cells.length;}

    /**
     * Paints one tick. "rain" goes from 0 to 1. In dry weather petals, leaves or fireflies fill the air.
     * In winter it snows, and rain turns into a heavy snowfall.
     */
    void paint(int tick,float rain,int drops,int leaves,Season season,boolean dark) {
        Arrays.fill(pixels,0);
        for(int i=0;i<cells.length;i++) {
            int[] colours=palette[i]==0?FALL:palette[i]==1?GLINT:SWELL;
            int value=colours[Math.floorMod(tick-place[i],colours.length)];
            if(value!=0)pixels[cells[i]]=value>0?value<<24|LIGHT:-value<<24|DARK;
        }
        if(season==Season.WINTER) {
            int flakes=(int)(drops*(.45f+.9f*rain));
            for(int i=0;i<flakes;i++)flake(i,tick);
            return;
        }
        float dry=1-rain;
        if(season==Season.SUMMER&&dark)for(int i=0;i<leaves*1.4f*dry;i++)firefly(i,tick);
        else {
            int[] colours=season==Season.SPRING?PETALS:season==Season.SUMMER?GREENS:LEAVES;
            float share=season==Season.SPRING?1.7f:season==Season.SUMMER?.3f:1;
            for(int i=0;i<leaves*share*dry;i++)leaf(i,tick,colours[i%colours.length],season!=Season.SPRING||i%3==0);
        }
        for(int i=0;i<drops*rain;i++)drop(i,tick);
    }

    private void flake(int i,int tick) {
        // Near flakes are larger and faster.
        boolean near=i%4==0;
        int height=bottom-top,life=(int)(height/(near?2.6f:i%2==0?1.7f:1.1f)*(1+.25f*random(i,8)));
        int run=tick+noise(i,9)%life,cycle=Math.floorDiv(run,life),age=Math.floorMod(run,life);
        int x=left+(int)(random(i+7000,cycle)*(right-left+20)-10+(near?5:3)*Math.sin(age*.07+i)),y=top+age*height/life;
        int alpha=near?245:i%2==0?190:130;
        for(int k=0;k<(near?4:1);k++)light(x+k%2,y+k/2,alpha);
    }

    private void firefly(int i,int tick) {
        int height=bottom-top,cycle=Math.floorDiv(tick+noise(i,10)%300,300);
        // They wander over the bushes and the water, below the roof.
        int x=left+(int)(random(i+3000,cycle)*(right-left)+10*Math.sin(tick*.021+i*2)+4*Math.sin(tick*.05+i));
        int y=top+(int)(height*(.42f+.5f*random(i+4000,cycle))+6*Math.sin(tick*.027+i*3));
        int glow=GLOW[Math.floorMod(tick/2+i*5,GLOW.length)];
        if(glow==0)return;
        for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++)
            if(inside(x+dx,y+dy)&&dx*dy==0)pixels[(y+dy)*WIDTH+x+dx]=(dx==0&&dy==0?glow:glow/3)<<24|0xe9ff7a;
    }

    private void drop(int i,int tick) {
        int depth=i%5==0?2:i%2==0?1:0,speed=SPEED[depth],height=bottom-top;
        // Far drops land higher in the picture.
        int life=height/speed+6,run=tick+noise(i,4)%life,cycle=Math.floorDiv(run,life),age=Math.floorMod(run,life);
        int ground=(int)(height*Math.min(1,.42f+.2f*depth+.42f*random(i,cycle)));
        int start=left-height/7+(int)(random(i+5000,cycle)*(right-left+height/7));
        int from=age*speed;
        if(from<ground) {
            // The lit stretch follows the one of the previous tick, so the eye joins them into a falling drop.
            for(int step=-speed/2;step<speed;step++) {
                int y=from+step;
                if(y<0||y>=ground)continue;
                int alpha=DROP[depth]*(step+speed/2+1)/(speed+speed/2);
                light(start+y/7,top+y,alpha);
            }
            return;
        }
        int after=age-(ground+speed-1)/speed,x=start+ground/7,y=top+ground;
        if(after>3||x<left||x>=right||y>=bottom)return;
        if(water[y*WIDTH+x]) {
            // A ring opens on the water.
            int radius=1+after*(1+depth)/2+after/2;
            for(int k=0;k<16;k++) {
                int px=x+(int)Math.round(radius*Math.cos(k*Math.PI/8)),py=y+(int)Math.round(radius*.45*Math.sin(k*Math.PI/8));
                if(inside(px,py)&&water[py*WIDTH+px])light(px,py,170-40*after);
            }
        } else if(after<2) {
            light(x-1-after,y-1-after,130-50*after);
            light(x+1+after,y-1-after,130-50*after);
            if(after==0)light(x,y-2,110);
        }
    }

    private void leaf(int i,int tick,int color,boolean large) {
        int height=bottom-top,life=(int)((right-left>150?210:110)*(1+.5f*random(i,5)));
        int run=tick+noise(i,6)%life,cycle=Math.floorDiv(run,life),age=Math.floorMod(run,life);
        // Slower at the end of each swing, faster in between.
        double swing=age*(.075+.03*random(i,7))+i;
        int x=left+(int)(random(i+9000,cycle)*(right-left)*1.1f-age*(right-left)*.12f/life+9*Math.sin(swing));
        int y=top+(int)(age*(float)height/life-2*Math.cos(2*swing));
        int turn=(int)Math.round(Math.cos(swing));
        for(int k=0;k<2;k++) {
            if(inside(x+k,y))pixels[y*WIDTH+x+k]=color;
            if(large&&inside(x+k+turn,y+1))pixels[(y+1)*WIDTH+x+k+turn]=color;
        }
    }

    private boolean inside(int x,int y) {return x>=left&&x<right&&y>=top&&y<bottom;}

    private void light(int x,int y,int alpha) {
        if(inside(x,y)&&pixels[y*WIDTH+x]>>>24<alpha)pixels[y*WIDTH+x]=alpha<<24|LIGHT;
    }

    /** Spreads over the colour of water from the nearest matching cell. Fish, stones and bridges stay out. */
    private int flood(int[] art,int sx,int sy,int[] found,int count) {
        int seed=-1,best=Integer.MAX_VALUE;
        for(int y=Math.max(0,sy-8);y<=Math.min(HEIGHT-1,sy+8);y++)for(int x=Math.max(0,sx-8);x<=Math.min(WIDTH-1,sx+8);x++) {
            int distance=(x-sx)*(x-sx)+(y-sy)*(y-sy);
            if(distance<best&&wet(art[y*WIDTH+x])) {best=distance;seed=y*WIDTH+x;}
        }
        if(seed<0||water[seed])return count;
        int next=count;
        water[seed]=true;found[count++]=seed;
        while(next<count) {
            int cell=found[next++],x=cell%WIDTH,y=cell/WIDTH;
            for(int py=Math.max(0,y-1);py<=Math.min(HEIGHT-1,y+1);py++)for(int px=Math.max(0,x-1);px<=Math.min(WIDTH-1,x+1);px++) {
                int other=py*WIDTH+px;
                if(!water[other]&&wet(art[other])) {water[other]=true;found[count++]=other;}
            }
        }
        return count;
    }

    /** Teal by day, violet at the festival. */
    private static boolean wet(int color) {
        int r=color>>16&255,g=color>>8&255,b=color&255;
        return b>r+28&&g>r+22&&b>=g-14||b>r+25&&b>g+40;
    }

    private static float random(int a,int b) {return (noise(a,b)&0xffff)/65536f;}

    private static int noise(int a,int b) {
        int n=a*374761393+b*668265263;
        n=(n^(n>>>13))*1274126177;
        return (n^(n>>>16))&0x7fffffff;
    }
}
