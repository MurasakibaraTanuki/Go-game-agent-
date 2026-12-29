package org.gomasters.mobile;

import java.util.*;

public final class CountingTest {
    private static final int PASS=GameRecord.PASS;

    public static void main(String[] args) {
        // Black's wall on the fourth line, White's on the fifth: 57 empty points on the left, 266 on the right, 19 stones each.
        List<Integer> moves=new ArrayList<>();
        for(int row=0;row<19;row++) {moves.add(row*19+3);moves.add(row*19+4);}
        Set<Integer> none=Collections.emptySet();
        same("W+216.5",moves,7.5,GameRules.CHINESE,none,none);
        same("W+215.5",moves,6.5,GameRules.CHINESE,none,none);
        same("W+215.5",moves,6.5,GameRules.JAPANESE,none,none);

        // A stone inside one's own territory costs a point only by the Japanese rules.
        moves.add(0);moves.add(PASS);
        same("W+216.5",moves,7.5,GameRules.CHINESE,none,none);
        same("W+216.5",moves,6.5,GameRules.JAPANESE,none,none);

        // A dead stone gives its point and a prisoner. White passed for it, nobody else moved.
        moves.add(200);moves.add(PASS);
        same("W+216.5",moves,7.5,GameRules.CHINESE,Collections.singleton(200),none);
        same("W+217.5",moves,6.5,GameRules.JAPANESE,Collections.singleton(200),none);

        // One stone captured in the corner: White 0, Black 1 and 19.
        List<Integer> capture=Arrays.asList(1,0,19,PASS);
        same("B+361",capture,0,GameRules.CHINESE,none,none);
        same("B+360",capture,0,GameRules.JAPANESE,none,none);

        // Eyes of a seki are not territory in Japan, a point between two colours is nobody's.
        same("0",capture,1,GameRules.JAPANESE,none,new HashSet<>(Arrays.asList(1,19)));
        same("0",Arrays.asList(0,360),0,GameRules.CHINESE,none,none);
        System.out.println("Counting of points passed");
    }

    private static void same(String expected,List<Integer> moves,double komi,GameRules rules,Set<Integer> dead,Set<Integer> seki) {
        String result=Counting.result(new GameRecord(moves,komi,rules),dead,seki);
        if(!expected.equals(result))throw new AssertionError(rules+": "+result+" instead of "+expected);
    }
}
