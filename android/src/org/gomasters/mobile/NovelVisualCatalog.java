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
        if (!s.optString("again").isEmpty()) list.add("again");
        JSONArray eyes = s.optJSONArray("eyes");
        if (eyes != null) for (int i=0; i<eyes.length(); ++i) list.add("eyes:" + i);
        JSONArray inserts = s.optJSONArray("historyInserts");
        if (inserts != null) for (int i=0; i<inserts.length(); ++i) list.add("insert:" + i);
        JSONArray sport = s.optJSONArray("sportReactions");
        if (sport != null) for (int i=0; i<sport.length(); ++i) {
            list.add("sport:" + i + ":invited");
            list.add("sport:" + i + ":notInvited");
        }
        return list;
    }

    String[] paragraphs(String id, String variant) throws JSONException {
        JSONObject s = scene(id);
        String value;
        if (variant.startsWith("eyes:")) value = s.getJSONArray("eyes").getJSONObject(Integer.parseInt(variant.substring(5))).getString("text");
        else if (variant.startsWith("insert:")) value = s.getJSONArray("historyInserts").getJSONObject(Integer.parseInt(variant.substring(7))).getString("text");
        else if (variant.startsWith("sport:")) {
            String[] parts = variant.split(":");
            value = s.getJSONArray("sportReactions").getJSONObject(Integer.parseInt(parts[1])).getString(parts[2]);
        } else value = s.getString(variant);
        // Match exported storyboard paragraph numbering, including trailing empty paragraphs.
        return value.split("\n\n+", -1);
    }

    String variantLabel(String id, String variant) throws JSONException {
        if ("text".equals(variant)) return "Основной текст";
        if ("again".equals(variant)) return "Повторное чтение";
        if (variant.startsWith("eyes:")) return "Другой взгляд " + (Integer.parseInt(variant.substring(5))+1);
        if (variant.startsWith("insert:")) {
            int index = Integer.parseInt(variant.substring(7));
            JSONObject insert = scene(id).getJSONArray("historyInserts").getJSONObject(index);
            return "Вставка " + (index+1) + ": " + insert.optString("when");
        }
        if (variant.startsWith("sport:")) {
            String[] parts = variant.split(":");
            JSONObject reaction = scene(id).getJSONArray("sportReactions").getJSONObject(Integer.parseInt(parts[1]));
            return reaction.optString("person") + (parts[2].equals("invited") ? ": приглашение" : ": без приглашения");
        }
        return variant;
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
