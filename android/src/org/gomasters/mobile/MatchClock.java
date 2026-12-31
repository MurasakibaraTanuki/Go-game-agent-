package org.gomasters.mobile;

/** Main time and byo-yomi of two sides. The time comes from outside, a stopped clock can be saved. No Android dependencies. */
final class MatchClock {
    /** Zero means a game without a clock. */
    final long main,period;
    private final long[] used=new long[2];
    private final int[] periods=new int[2];
    /** Time used by the side to move before this turn, and the turn that it belongs to. */
    private long base;
    private int ply=-1;
    private int running=-1,expired=-1;
    private long since;

    MatchClock(long main,long period,int periods) {
        this.main=main;this.period=period;
        this.periods[0]=this.periods[1]=periods;
    }

    /** Starts the turn or goes on with the interrupted one. */
    void start(int ply,long now) {
        stop(now);
        int side=ply&1;
        if(this.ply!=ply) {this.ply=ply;base=used[side];}
        running=side;since=now;
    }

    void stop(long now) {
        if(running>=0) {
            if(available(now)==0)expired=running;
            used[running]+=now-since;
        }
        running=-1;
    }

    /** The turn is over. Periods spent as a whole do not come back. */
    void press(long now) {
        int side=running;
        stop(now);
        if(side>=0)periods[side]-=GameTiming.spentPeriods(main,Math.min(main,base),period,used[side]-base);
    }

    int side() {return running;}
    int left(int side) {return periods[side];}
    long used(int side,long now) {return used[side]+(running==side?now-since:0);}
    /** Time of this turn. */
    long turn(long now) {return running<0?0:used(running,now)-base;}
    long base() {return base;}

    /** What the side to move may still spend on this turn. */
    long available(long now) {
        if(running<0)return Long.MAX_VALUE;
        return GameTiming.remaining(main,Math.min(main,base),periods[running],period,turn(now));
    }

    String text(int side,long now) {
        if(expired==side||running==side&&available(now)==0)return "00:00";
        long spent=used(side,now);
        if(main==0)return format(spent);
        if(spent<main)return format(main-spent+999);
        long turn=running==side?turn(now):0;
        long before=running==side?Math.min(main,base):main;
        long overtime=Math.max(0,turn-(main-before));
        int left=Math.max(0,periods[side]-GameTiming.spentPeriods(main,before,period,turn));
        return format(period-overtime%period+999)+" ×"+left;
    }

    static String format(long ms) {
        long minutes=ms/60_000,seconds=ms/1000%60;
        return (minutes<10?"0":"")+minutes+(seconds<10?":0":":")+seconds;
    }

    String encode() {return used[0]+","+used[1]+","+periods[0]+","+periods[1]+","+base+","+ply;}

    void decode(String text) {
        String[] part=text.split(",");
        used[0]=Long.parseLong(part[0]);used[1]=Long.parseLong(part[1]);
        periods[0]=Integer.parseInt(part[2]);periods[1]=Integer.parseInt(part[3]);
        base=Long.parseLong(part[4]);ply=Integer.parseInt(part[5]);
        running=-1;
    }
}
