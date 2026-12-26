package org.gomasters.mobile;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.util.concurrent.CompletableFuture;

/** Texture and lighting assets shared by all boards. No activity references. */
final class GobanMaterials {
    private static CompletableFuture<GobanMaterials> work;
    static synchronized CompletableFuture<GobanMaterials> prepare(Context context) {
        Context app=context.getApplicationContext();
        if(work==null)work=CompletableFuture.supplyAsync(()->new GobanMaterials(app));
        return work;
    }
    static GobanMaterials current(){return work==null?null:work.getNow(null);}

    final Bitmap table,wood,shadow;
    final Bitmap[][] stones=new Bitmap[3][5];
    private GobanMaterials(Context app) {
        wood=load(app,"goban-kaya.png");table=load(app,"goban-table.png");
        shadow=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(48,48,48,new int[]{0xb0201006,0x98170c03,0x40170c03,0x00170c03},
            new float[]{0,.65f,.8f,1},Shader.TileMode.CLAMP));
        new Canvas(shadow).drawCircle(48,48,48,p);
        for(int style=0;style<stones.length;style++){
            for(int index=0;index<5;index++)
                stones[style][index]=index>1&&style!=2?stones[style][1]:stone(index,style);
        }
    }
    private static Bitmap load(Context app,String name) {
        try(InputStream in=app.getAssets().open(name)) {return BitmapFactory.decodeStream(in);}
        catch(IOException failure){return null;}
    }
    private static int channel(double v){return Math.min(255,Math.max(0,(int)v));}

    // Bake a curved, polished surface with a fixed window reflection and directional shell grain.
    private static Bitmap stone(int index,int style) {
        int n=128;
        int[] pixels=new int[n*n];
        boolean dark=index==0;
        double angle=index*1.13,cs=Math.cos(angle),sn=Math.sin(angle);
        for(int j=0;j<n;j++)for(int i=0;i<n;i++){
            double x=(2*i+1.0)/n-1,y=(2*j+1.0)/n-1,r=x*x+y*y;
            if(r>=1)continue;
            double z=Math.sqrt(1-r);
            double light=Math.max(0,-.43*x-.53*y+.73*z);
            double highlight=Math.max(0,-.39*x-.43*y+.814*z);
            double rim=Math.max(0,.65*x+.6*y+.46*z);
            double shine=Math.pow(highlight,style==0?9:style==1?42:19)*(style==0?43:style==1?154:97);
            double value;
            if(dark){
                value=5+light*13+shine+Math.pow(rim,14)*16+Math.pow(highlight,4)*12;
            } else {
                double u=cs*x+sn*y,v=cs*y-sn*x;
                double curve=v+.23*u*u+.06*Math.cos(3*u)+.09*z;
                double grain=style==2?3*Math.sin(91*curve)+1.8*Math.sin(146*curve+u)+2*Math.sin(31*curve):0;
                value=143+54*z+50*light+shine*.30+grain+Math.pow(rim,9)*12;
            }
            int alpha=channel(255*(1-r)*n/3.5);
            pixels[j*n+i]=dark?Color.argb(alpha,channel(value),channel(value+6),channel(value+10+shine*.08)):
                Color.argb(alpha,channel(value+10),channel(value+6),channel(value-(style==2?9:1)));
        }
        return Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888);
    }
}
