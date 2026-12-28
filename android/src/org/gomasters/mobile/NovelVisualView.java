package org.gomasters.mobile;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Log;
import android.util.LruCache;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.io.InputStream;

/** Native Canvas renderer with independently selectable head and body layers. */
final class NovelVisualView extends View {
    private final NovelVisualCatalog catalog;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private JSONObject frame;
    private final LruCache<String, Bitmap> bitmaps = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
    };

    NovelVisualView(Context context, NovelVisualCatalog catalog) {
        super(context);
        this.catalog = catalog;
        setBackgroundColor(Color.rgb(29, 26, 30));
    }

    void setScene(String id, String variant, int paragraph) {
        setFrame(catalog.frame(id, variant, paragraph));
    }

    /** Also accepts an explicit resolved frame for conditional inserts and live game reactions. */
    void setFrame(JSONObject visualFrame) {
        frame = visualFrame;
        invalidate();
    }

    Bitmap load(String file) {
        if (file == null || file.isEmpty()) return null;
        Bitmap b = bitmaps.get(file);
        if (b != null) return b;
        try (InputStream in = getContext().getAssets().open(NovelVisualCatalog.ROOT + file)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inScaled = false;
            b = BitmapFactory.decodeStream(in, null, opts);
            if (b != null) bitmaps.put(file, b);
            return b;
        } catch (IOException e) {
            Log.w("NovelVisuals", "Missing asset: " + file, e);
            return null;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (frame == null) return;
        RectF stage = new RectF(0, 0, getWidth(), getHeight());
        JSONObject bg = catalog.background(frame.optString("background", ""));
        Bitmap b = bg == null ? null : load(bg.optString("file"));
        if (b != null) {
            float ratio = Math.min(stage.width()/b.getWidth(), stage.height()/b.getHeight());
            float w = b.getWidth()*ratio, h = b.getHeight()*ratio;
            stage.set((getWidth()-w)/2, (getHeight()-h)/2, (getWidth()+w)/2, (getHeight()+h)/2);
            paint.setFilterBitmap(true);
            canvas.drawBitmap(b, null, stage, paint);
        }
        JSONArray cast = frame.optJSONArray("cast");
        if (cast == null || cast.length() == 0) return;
        int count = Math.min(cast.length(), 3);
        canvas.save();
        canvas.clipRect(stage);
        for (int i=0; i<count; ++i) {
            JSONObject actor = cast.optJSONObject(i);
            if (actor != null) drawActor(canvas, stage, actor, i, count);
        }
        canvas.restore();
    }

    private void drawActor(Canvas c, RectF stage, JSONObject actor, int slot, int count) {
        // A scene-specific transparent full pose can replace the modular body/head.
        // Keep art geometry in normalized coordinates so the stage aspect ratio is stable.
        JSONObject poses = catalog.manifest.optJSONObject("poses");
        JSONObject pose = poses == null ? null : poses.optJSONObject(actor.optString("pose", ""));
        if (pose != null && actor.optString("character").equals(pose.optString("character"))) {
            Bitmap sprite = load(pose.optString("file"));
            if (sprite != null) {
                float height = stage.height() * (float) actor.optDouble("stageHeight", .75);
                float width = height * sprite.getWidth() / sprite.getHeight();
                float center = stage.left + stage.width() * (float) actor.optDouble("stageX", .5);
                float bottom = stage.top + stage.height() * (float) actor.optDouble("floorY", .97);
                paint.setFilterBitmap(false);
                c.drawBitmap(sprite, null, new RectF(center-width/2, bottom-height, center+width/2, bottom), paint);
                return;
            }
        }
        JSONObject ch = catalog.character(actor.optString("character"));
        if (ch == null) return;
        JSONObject body = ch.optJSONObject("bodies").optJSONObject(actor.optString("body"));
        JSONObject head = ch.optJSONObject("heads").optJSONObject(actor.optString("head"));
        if (body == null || head == null) return;
        JSONArray dimensions = ch.optJSONArray("canvas");
        if (dimensions == null) return;
        float width = dimensions.optInt(0,512), height = dimensions.optInt(1,800);
        float scale = Math.min(stage.height()*0.92f/height, stage.width()/count/width);
        float x = stage.left+(slot+0.5f)*stage.width()/count-width*scale/2;
        float y = stage.bottom-ch.optInt("floor",780)*scale;
        JSONArray position = body.optJSONArray("position");
        JSONArray neck = body.optJSONArray("headAnchor"), anchor = head.optJSONArray("anchor");
        if (position == null || neck == null || anchor == null) return;
        paint.setFilterBitmap(false);
        drawLayer(c, body, x+position.optInt(0)*scale, y+position.optInt(1)*scale, scale);
        drawLayer(c, head, x+(neck.optInt(0)-anchor.optInt(0))*scale,
                y+(neck.optInt(1)-anchor.optInt(1))*scale, scale);
    }

    private void drawLayer(Canvas c, JSONObject layer, float x, float y, float scale) {
        Bitmap b = load(layer.optString("file"));
        if (b != null) c.drawBitmap(b, null,
                new RectF(x,y,x+b.getWidth()*scale,y+b.getHeight()*scale),paint);
    }
}
