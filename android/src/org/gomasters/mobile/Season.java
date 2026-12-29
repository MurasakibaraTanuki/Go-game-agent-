package org.gomasters.mobile;

/** Colours of the painted garden through the year. The pictures themselves show autumn. No Android dependencies. */
enum Season {
    SPRING("Весна"), SUMMER("Лето"), AUTUMN("Осень"), WINTER("Зима");

    final String label;
    Season(String label) {this.label=label;}

    // Left edge of the maple in the garden: from this height down, from this place to the right.
    // The house beside it has the same reds.
    private static final float[] MAPLE={0,.665f,.076f,.82f,.097f,.77f,.127f,.74f,.146f,.705f,.179f,.765f,.198f,.855f,
        .236f,.835f,.246f,.812f,.273f,.793f,.302f,.90f,.375f,.883f};

    private static float maple(float v) {
        int i=0;
        while(i+2<MAPLE.length&&MAPLE[i+2]<=v)i+=2;
        return MAPLE[i+1];
    }

    /** Zero follows the calendar, other choices name a season. */
    static Season of(int choice,int month) {
        return choice>0?values()[choice-1]:values()[(month+10)%12/3];
    }

    /** Repaints one row of a picture. Positions are parts of its width and height. */
    void repaint(int[] row,int width,float v,boolean room) {
        if(this==AUTUMN)return;
        for(int x=0;x<width;x++) {
            float u=(x+.5f)/width;
            // In the classroom only the view behind the window changes.
            if(room&&(u<.185f||u>.783f||v<.135f||v>.353f))continue;
            row[x]=colour(row[x],u,v,room);
        }
    }

    private int colour(int color,float u,float v,boolean room) {
        int r=color>>16&255,g=color>>8&255,b=color&255;
        int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
        float light=(.3f*r+.55f*g+.15f*b)/255,strong=max==0?0:(max-min)/(float)max;
        boolean green=g>=r-6&&g>b+14&&strong>.28f&&g>=b*1.15f;
        // Yellow-green tips of the leaves belong to the trees, gold lamps and wood do not.
        if(r>g)green=room&&r<=g+20&&strong>.7f;
        // The trunk is a duller brown than the leaves. The stone lantern and the frame are to the right.
        boolean crown=room?v<.27f&&u<.66f&&r>g+20&&r>b+25&&strong>(u>.46f||v>.225f&&u>.30f?.45f:.775f):
            v<.40f&&u>maple(v)&&r>g+60&&r>b+20&&strong>.42f;
        // The pond behind the window mirrors the tree.
        boolean mirrored=room&&v>(u<.38f?.315f:.295f)&&u>.33f&&u<.54f&&r>g+20&&r>b+15&&strong>.3f;
        crown|=mirrored;
        boolean blossom=!room&&u>.78f&&v>.50f&&v<.68f&&r>g+20&&b>g+4;
        switch(this) {
            case SPRING:
                if(crown)return tint(light,room?1.05f:1.25f,0xff6b2f4c,0xffe58fb0,0xffffe0ea);
                return green?mix(color,tint(light,1.08f,0xff14452f,0xff63b04a,0xffd8f28a),.45f):color;
            case SUMMER:
                if(crown)return tint(light,room?.95f:1.15f,0xff0e3a2a,0xff3f8f3c,0xffb4dc4e);
                return green?mix(color,tint(light,1,0xff0c3a2c,0xff2f8a3e,0xffa9d648),.35f):color;
            default:
                if(crown)return tint(light,room?1.1f:1.45f,0xff3b4058,0xffa9bcd4,0xfff6fbff);
                if(green||blossom)return tint(light,1.3f,0xff22384a,0xff8fabc2,0xfff6fbff);
                // Snow lies on the tiles, the stones and the path, brighter where the light falls.
                boolean cold=strong<.42f&&!(r>g+18)||b>r+18&&b>g+12;
                boolean outside=room||v>.42f||v<.225f;
                return cold&&outside&&light>.26f?mix(color,0xfff0f7ff,Math.min(.8f,(light-.26f)*2.3f)):color;
        }
    }

    /** Dark, middle and bright colour of a plant for the painted brightness. */
    private static int tint(float light,float gain,int dark,int middle,int bright) {
        float t=Math.min(1,light*gain);
        return t<.5f?mix(dark,middle,t*2):mix(middle,bright,t*2-1);
    }

    private static int mix(int from,int to,float part) {
        int result=0xff;
        for(int shift=16;shift>=0;shift-=8) {
            int a=from>>shift&255,b=to>>shift&255;
            result=result<<8|Math.round(a+(b-a)*part);
        }
        return result;
    }
}
