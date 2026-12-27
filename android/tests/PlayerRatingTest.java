package org.gomasters.mobile;

public final class PlayerRatingTest {
    public static void main(String[] args) {
        check(PlayerRating.after(1200,"5k",2)==1216);
        check(PlayerRating.after(1200,"5k",1)==1200);
        check(PlayerRating.after(1200,"5k",0)==1184);
        check(PlayerRating.after(1200,"1d",2)>1216);
        check(PlayerRating.after(1200,"10k",0)<1184);
        check(PlayerRating.opponent("1d")>PlayerRating.opponent("1k"));
        check(PlayerRating.after(100,"1d",0)==100);
        System.out.println("Player rating tests passed");
    }

    private static void check(boolean condition) {
        if(!condition)throw new AssertionError("Unexpected local rating");
    }
}
