package org.gomasters.mobile;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** UI-thread state survives dialog changes. Disk I/O is confined to the analysis executor. */
final class Timeline {
    final PositionAnalysis.TimelinePoint[] points;
    final GameChart.Layer win=new GameChart.Layer(), lead=new GameChart.Layer();
    int count, swing;
    double difference;
    PositionAnalysis task;
    Runnable listener;
    boolean failed;

    Timeline(int size) {points=new PositionAnalysis.TimelinePoint[size+1];}
    boolean ready() {return count==points.length;}
    void add(PositionAnalysis.TimelinePoint p) {
        if(points[p.turn]==null)count++;
        points[p.turn]=p;
        if(ready()) {
            for(int i=1;i<points.length;i++) {
                double delta=points[i].winrate-points[i-1].winrate;
                if(Math.abs(delta)>Math.abs(difference)){difference=delta;swing=i;}
            }
        }
        notifyView();
    }
    void notifyView(){if(listener!=null)listener.run();}

    static File file(File dir,String sgf) {
        try {
            byte[] id=MessageDigest.getInstance("SHA-256").digest(sgf.getBytes(StandardCharsets.UTF_8));
            String name=Base64.getUrlEncoder().withoutPadding().encodeToString(id);
            return new File(dir,"review-v1-"+name);
        } catch(NoSuchAlgorithmException ex) {throw new AssertionError(ex);}
    }
    static void load(File file,PositionAnalysis.TimelinePoint[] target) {
        if(file.length()!=target.length*20L)return;
        PositionAnalysis.TimelinePoint[] restored=new PositionAnalysis.TimelinePoint[target.length];
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            for(int i=0;i<target.length;i++) {
                double win=in.readDouble(),score=in.readDouble();
                if(!(win>=0&&win<=1)||!Double.isFinite(score)||Math.abs(score)>1000)return;
                restored[i]=new PositionAnalysis.TimelinePoint(i,win,score,in.readInt());
            }
            System.arraycopy(restored,0,target,0,target.length);
        } catch(IOException|IllegalArgumentException ignored) {}
    }
    static void save(File file,PositionAnalysis.TimelinePoint[] values) {
        File tmp=null;
        try {
            tmp=File.createTempFile("review-",".tmp",file.getParentFile());
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
                for(PositionAnalysis.TimelinePoint p:values){out.writeDouble(p.winrate);out.writeDouble(p.score);out.writeInt(p.best);}
            }
            Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);
        } catch(IOException ignored) {
            // A full cache must not interrupt a review.
        } finally {if(tmp!=null)tmp.delete();}
    }
}
