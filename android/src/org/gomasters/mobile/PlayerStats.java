package org.gomasters.mobile;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.*;

final class PlayerStats {
    private final SharedPreferences prefs;

    PlayerStats(SharedPreferences prefs) {this.prefs=prefs;}

    void adoptArchive(GameArchive source) {
        if(prefs.contains("games"))return;
        List<GameArchive.Entry> archive=source.entries();
        JSONArray entries=new JSONArray();
        for(int i=archive.size()-1;i>=0;i--) {
            GameArchive.Entry game=archive.get(i);
            int points=game.label.startsWith("Победа")?2:game.label.startsWith("Поражение")?0:
                "0".equals(game.result)?1:-1;
            if(points>=0)append(entries,game.id,game.rank,points);
        }
        prefs.edit().putString("games",entries.toString()).apply();
    }

    void record(String id,String rank,int points) {
        if(points<0||points>2)return;
        JSONArray games=entries();
        for(int i=0;i<games.length();i++) {
            JSONArray entry=games.optJSONArray(i);
            if(entry!=null&&id.equals(entry.optString(0)))return;
        }
        append(games,id,rank,points);
        prefs.edit().putString("games",games.toString()).apply();
    }

    private static void append(JSONArray games,String id,String rank,int points) {
        games.put(new JSONArray().put(id).put(rank).put(points));
    }

    private JSONArray entries() {
        try {return new JSONArray(prefs.getString("games","[]"));}
        catch(JSONException ex){return new JSONArray();}
    }

    Snapshot snapshot() {
        Snapshot result=new Snapshot();
        JSONArray games=entries();
        for(int i=0;i<games.length();i++) {
            JSONArray entry=games.optJSONArray(i);
            if(entry==null)continue;
            int points=entry.optInt(2,-1);
            if(points<0||points>2)continue;
            result.count[points]++;
            result.history.add(PlayerRating.after(result.rating(),entry.optString(1),points));
        }
        return result;
    }

    static final class Snapshot {
        final int[] count=new int[3];
        final List<Integer> history=new ArrayList<>(Collections.singletonList(PlayerRating.INITIAL));
        int games(){return history.size()-1;}
        int rating(){return history.get(history.size()-1);}
    }
}
