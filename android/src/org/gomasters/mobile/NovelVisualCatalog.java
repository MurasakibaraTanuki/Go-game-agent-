package org.gomasters.mobile;

import android.content.res.AssetManager;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/** Offline visual data. The future narrative controller supplies scene, variant and paragraph. */
final class NovelVisualCatalog {
    static final String ROOT = "novel/";
    final JSONObject manifest, story, cues;
    final List<String> sceneIds = new ArrayList<>();

    NovelVisualCatalog(AssetManager assets) throws IOException, JSONException {
        manifest = read(assets, "manifest.json");
        story = read(assets, "story.json");
        cues = read(assets, "cues.json");
        if (!story.getString("version").equals(cues.getString("storyVersion")))
            throw new JSONException("Novel cue version mismatch");
        Iterator<String> ids = story.getJSONObject("scenes").keys();
        while (ids.hasNext()) sceneIds.add(ids.next());
    }

    private static JSONObject read(AssetManager assets, String name) throws IOException, JSONException {
        try (InputStream in = assets.open(ROOT + name);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) bytes.write(buffer, 0, read);
            return new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    JSONObject scene(String id) throws JSONException { return story.getJSONObject("scenes").getJSONObject(id); }
    List<String> variants(String id) throws JSONException {
        List<String> list = new ArrayList<>();
        list.add("text");
        JSONObject s = scene(id);
        if (s.has("again")) list.add("again");
        JSONArray eyes = s.optJSONArray("eyes");
        if (eyes != null) for (int i=0; i<eyes.length(); ++i) list.add("eyes:" + i);
        return list;
    }

    String[] paragraphs(String id, String variant) throws JSONException {
        JSONObject s = scene(id);
        String value;
        if (variant.startsWith("eyes:")) value = s.getJSONArray("eyes").getJSONObject(Integer.parseInt(variant.substring(5))).getString("text");
        else value = s.getString(variant);
        // Match exported storyboard paragraph numbering, including trailing empty paragraphs.
        return value.split("\n\n+", -1);
    }

    JSONObject frame(String id, String variant, int paragraph) {
        JSONObject byScene = cues.optJSONObject("scenes").optJSONObject(id);
        JSONArray frames = byScene == null ? null : byScene.optJSONArray(variant);
        return frames == null ? null : frames.optJSONObject(paragraph);
    }

    JSONObject character(String id) { return manifest.optJSONObject("characters").optJSONObject(id); }
    JSONObject background(String id) { return manifest.optJSONObject("backgrounds").optJSONObject(id); }
    JSONArray avatars() { return manifest.optJSONArray("avatars"); }
}
