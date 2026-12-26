package org.gomasters.mobile;
import java.util.*;
import java.io.*;

public final class ReviewSummaryTest {
    public static void main(String[] args) throws Exception {
        GameRecord game=new GameRecord(Arrays.asList(1,3,2,4));
        PositionAnalysis.TimelinePoint[] points={
            new PositionAnalysis.TimelinePoint(0,.5,0,1),
            new PositionAnalysis.TimelinePoint(1,.5,0,14),
            new PositionAnalysis.TimelinePoint(2,.8,14,2),
            new PositionAnalysis.TimelinePoint(3,.81,14,7),
            new PositionAnalysis.TimelinePoint(4,.86,16,-1)};
        ReviewSummary summary=new ReviewSummary(game,points);
        if(summary.count[0][0]!=2||summary.count[6][1]!=1||!summary.key.contains(2))throw new AssertionError("Grades");
        File dir=java.nio.file.Files.createTempDirectory("yuki-test").toFile();
        File file=Timeline.file(dir,game.sgf());
        if(file.equals(Timeline.file(dir,new GameRecord(Arrays.asList(1,3,2,4),6.5).sgf())))throw new AssertionError("Komi");
        Timeline.save(file,points);
        PositionAnalysis.TimelinePoint[] copy=new PositionAnalysis.TimelinePoint[points.length];
        Timeline.load(file,copy);
        if(copy[2].best!=2||copy[3].winrate!=.81||copy[4].score!=16)throw new AssertionError("Disk cache");
        try(FileOutputStream out=new FileOutputStream(file)){out.write(4);}
        Arrays.fill(copy,null);Timeline.load(file,copy);
        if(copy[0]!=null)throw new AssertionError("Truncated cache");
        file.delete();dir.delete();
        System.out.println("Review summary and persistence tests passed");
    }
}
