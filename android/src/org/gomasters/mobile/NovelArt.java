package org.gomasters.mobile;

import android.app.Activity;
import android.graphics.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Pictures of the novel. They are decoded off the UI thread, the last ones stay in memory. */
final class NovelArt {
    private final Activity activity;
    private final ExecutorService loader=Executors.newSingleThreadExecutor();
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>((int)Math.min(48<<20,Runtime.getRuntime().maxMemory()/5)) {
        @Override protected int sizeOf(String name,Bitmap image) {return image.getByteCount();}
    };

    NovelArt(Activity activity) {this.activity=activity;}

    private Bitmap load(String name) {
        Bitmap image=cache.get(name);
        if(image!=null)return image;
        try(InputStream in=activity.getAssets().open("novel/art/"+name+".webp")) {image=BitmapFactory.decodeStream(in);}
        catch(IOException ex) {android.util.Log.w("GoMasters","No picture "+name,ex);}
        if(image!=null)cache.put(name,image);
        return image;
    }

    /** All pictures of one moment at once, so that it never appears in parts. A missing one is left out. */
    void load(Collection<String> names,java.util.function.Consumer<Map<String,Bitmap>> ready) {
        Map<String,Bitmap> found=new HashMap<>();
        for(String name:names) {
            Bitmap image=cache.get(name);
            if(image!=null)found.put(name,image);
        }
        if(found.size()==new HashSet<>(names).size()) {ready.accept(found);return;}
        loader.execute(()->{
            for(String name:names) {
                Bitmap image=load(name);
                if(image!=null)found.put(name,image);
            }
            activity.runOnUiThread(()->{if(!activity.isDestroyed())ready.accept(found);});
        });
    }

    void prepare(Collection<String> names) {
        loader.execute(()->{for(String name:names)load(name);});
    }

    ImageView view(String name) {
        ImageView view=new ImageView(activity);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        load(Collections.singletonList(name),images->view.setImageBitmap(images.get(name)));
        return view;
    }

    void close() {loader.shutdownNow();}
}
