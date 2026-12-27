package org.gomasters.mobile;

/** Device-local Elo scale calibrated to a 5 kyu bot at 1200. */
final class PlayerRating {
    static final int INITIAL=1200;
    private PlayerRating() {}

    static int opponent(String rank) {
        if(rank==null||!rank.matches("(?:[1-9]|1[0-9]|20)k|[1-9]d"))return INITIAL;
        int grade=Integer.parseInt(rank.substring(0,rank.length()-1));
        return INITIAL+100*(rank.endsWith("d")?4+grade:5-grade);
    }

    static int after(int previous,String rank,int points) {
        double expected=1/(1+Math.pow(10,(opponent(rank)-previous)/400.0));
        return Math.max(100,(int)Math.round(previous+32*(points/2.0-expected)));
    }
}
