package org.gomasters.mobile;

import java.util.Random;

public final class GameTimingTest {
    public static void main(String[] args) {
        Random random=new Random(29);
        for(int i=0;i<200;i++) {
            long easy=GameTiming.response(random,false,0,0,0,Long.MAX_VALUE,true,0);
            long hard=GameTiming.response(random,true,0,0,0,Long.MAX_VALUE,true,0);
            check(easy>=1000&&easy<=3000&&hard>3000);
        }
        long budget=30*60_000L,spent=0;
        for(int ply=1;ply<220;ply+=2)
            spent+=GameTiming.response(random,ply>18&&ply%3!=0,ply,budget,spent,budget-spent,true,0);
        check(spent>=budget*4/5&&spent<budget);
        check(GameTiming.response(random,true,150,budget,0,1900,true,0)>=3500);
        long ordinary=GameTiming.response(new Random(8),false,150,budget,0,budget,false,GameTiming.manualDelay(0));
        long slower=GameTiming.response(new Random(8),false,150,budget,0,budget,false,GameTiming.manualDelay(1));
        long slowest=GameTiming.response(new Random(8),false,150,budget,0,budget,false,GameTiming.manualDelay(2));
        check(ordinary>=1000&&ordinary<=3000&&slower==ordinary+2000&&slowest==ordinary+5000);
        check(GameTiming.response(new Random(8),false,150,budget,0,3000,false,5000)==Math.max(ordinary,2600));
        check(GameTiming.remaining(60_000,55_000,5,30_000,35_000)==120_000);
        check(GameTiming.spentPeriods(60_000,55_000,30_000,35_001)==1);
        check(GameTiming.remaining(60_000,60_000,1,30_000,30_000)==0);
        check(GameTiming.remaining(60_000,55_000,3,15_000,21_000)==29_000);
        check(GameTiming.spentPeriods(60_000,55_000,15_000,20_000)==0);
        check(GameTiming.spentPeriods(60_000,55_000,15_000,20_001)==1);
        check(GameTiming.remaining(60_000,55_000,0,15_000,5_000)==0);
        check(GameTiming.remaining(0,0,0,15_000,600_000)==Long.MAX_VALUE);
        check(GameTiming.QUICK_REPLY<1000);
        System.out.println("Game timing tests passed");
    }

    private static void check(boolean pass) {
        if(!pass)throw new AssertionError("Unexpected clock or pacing result");
    }
}
