package org.gomasters.mobile;

import java.util.*;

/** Counts a finished game when the dead stones are known. No Android dependencies. */
final class Counting {
    private Counting() {}

    /** "B+3.5", "W+12.5" or "0". Seki matters only for Japanese rules: its eyes are not points. */
    static String result(GameRecord game,Set<Integer> dead,Set<Integer> seki) {
        double lead=lead(game,dead,seki);
        if(lead==0)return "0";
        String points=Double.toString(Math.abs(lead));
        return (lead>0?"W+":"B+")+(points.endsWith(".0")?points.substring(0,points.length()-2):points);
    }

    /** White's points minus Black's, with the compensation. */
    static double lead(GameRecord game,Set<Integer> dead,Set<Integer> seki) {
        boolean area=game.rules==GameRules.CHINESE;
        char[] board=game.position(game.size());
        int[] points=new int[2];
        for(int p:dead) {
            if(board[p]=='.')continue;
            // A dead stone is a prisoner of the other side.
            if(!area)points[board[p]=='X'?1:0]++;
            board[p]='.';
        }
        if(area) {for(char stone:board)if(stone!='.')points[stone=='X'?0:1]++;}
        else {
            int[] taken=prisoners(game);
            points[0]+=taken[0];points[1]+=taken[1];
        }
        boolean[] seen=new boolean[board.length];
        for(int start=0;start<board.length;start++) {
            if(board[start]!='.'||seen[start])continue;
            List<Integer> region=new ArrayList<>();
            boolean[] touches=new boolean[2];
            boolean shared=false;
            region.add(start);seen[start]=true;
            for(int i=0;i<region.size();i++)for(int q:GameRecord.neighbors(region.get(i),GameRecord.SIZE)) {
                if(board[q]=='.') {if(!seen[q]) {seen[q]=true;region.add(q);}}
                else {touches[board[q]=='X'?0:1]=true;shared|=seki.contains(q);}
            }
            if(touches[0]!=touches[1]&&(area||!shared))points[touches[0]?0:1]+=region.size();
        }
        return points[1]+game.komi-points[0];
    }

    /** Stones taken during the game: by Black, by White. */
    private static int[] prisoners(GameRecord game) {
        int[] taken=new int[2];
        for(int ply=1;ply<=game.size();ply++) {
            char mover=(ply&1)==1?'X':'O';
            if(game.last(ply)!=GameRecord.PASS)taken[(ply+1)&1]+=RivalTalk.captured(game.position(ply-1),game.position(ply),mover);
        }
        return taken;
    }
}
