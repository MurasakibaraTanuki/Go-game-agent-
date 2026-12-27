package org.gomasters.mobile;

import java.util.*;

/** A move is judged for its own side, using adjacent Black-perspective evaluations. */
final class ReviewSummary {
    static final String[] NAMES={"Лучший ход","Отличный ход","Хороший ход","Неточность","Ошибка","Упущенный шанс","Грубая ошибка"};
    static final int[] COLORS={0xff86dcb1,0xff9ec9e8,0xffcad78a,0xffffcf79,0xffffa270,0xffef8eae,0xffff827a};
    static final String[] SYMBOLS={"★","◎","✓","?!","?","×","??"};
    final int[][] count=new int[NAMES.length][2];
    final int[] grade;
    final List<Integer> key=new ArrayList<>();
    private final double[] sum=new double[2];
    private final int[] moves=new int[2];

    ReviewSummary(GameRecord record,PositionAnalysis.TimelinePoint[] p) {
        grade=new int[p.length];
        double[] changes=new double[p.length];
        for(int i=1;i<p.length;i++) {
            int side=(i-1)%2;
            double before=side==0?p[i-1].winrate:1-p[i-1].winrate;
            double after=side==0?p[i].winrate:1-p[i].winrate;
            double loss=Math.max(0,(before-after)*100);
            double pointsLost=Math.max(0,(p[i-1].score-p[i].score)*(side==0?1:-1));
            boolean best=record.last(i)==p[i-1].best;
            int type=best?0:loss>=20||pointsLost>=10?6:before>=.55&&after<.5?5:
                loss>=10||pointsLost>=5?4:loss>=4||pointsLost>=2?3:loss>=1||pointsLost>=.75?2:1;
            grade[i]=type;count[type][side]++;moves[side]++;
            sum[side]+=best?100:100*Math.exp(-loss/10);
            changes[i]=Math.abs(before-after);
            if(changes[i]>.0001)key.add(i);
        }
        key.sort((a,b)->Double.compare(changes[b],changes[a]));
        if(key.size()>3)key.subList(3,key.size()).clear();
        Collections.sort(key);
    }
    String accuracy(int side) {
        return moves[side]==0?"—":String.format(Locale.getDefault(),"%.1f%%",sum[side]/moves[side]);
    }
}
