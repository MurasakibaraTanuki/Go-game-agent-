package org.gomasters.mobile;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class GameArchive {
    static final class Entry {
        final String id,rank,result,label,opponent;
        final long date;
        final double komi;
        final GameRules rules;
        final List<Integer> moves;

        Entry(String id,String rank,String result,String label,long date,double komi,List<Integer> history) {
            this(id,rank,result,label,date,komi,history,"Сёко",GameRules.CHINESE);
        }

        Entry(String id,String rank,String result,String label,long date,double komi,List<Integer> history,String opponent,GameRules rules) {
            this.rules=rules;
            this.opponent=opponent;
            this.id=id;this.rank=rank;this.result=result;this.label=label;this.date=date;this.komi=komi;
            this.moves=new ArrayList<>(history);
        }

        Entry(JSONObject data) throws JSONException {
            this(data.getString("id"),data.getString("rank"),data.optString("result",null),data.getString("label"),
                data.getLong("date"),data.getDouble("komi"),readMoves(data.getJSONArray("moves")),data.optInt("names")>0?data.getString("opponent"):coach(data.optString("opponent","Сёко")),
                GameRules.find(data.optString("rules")));
        }

        /** Games saved before the coach was renamed carry her old name. Now it belongs to a girl from the novel. */
        private static String coach(String name) {return "Юки".equals(name)?"Сёко":name;}

        JSONObject encode() throws JSONException {
            return new JSONObject().put("id",id).put("rank",rank).put("result",result).put("label",label)
                .put("opponent",opponent).put("names",1).put("date",date).put("komi",komi).put("rules",rules.name()).put("moves",new JSONArray(moves));
        }

        private static List<Integer> readMoves(JSONArray data) throws JSONException {
            List<Integer> result=new ArrayList<>(data.length());
            for(int i=0;i<data.length();i++) result.add(data.getInt(i));
            return result;
        }
    }

    private final SharedPreferences prefs;
    private List<Entry> cached;

    GameArchive(SharedPreferences prefs) {this.prefs=prefs;}

    List<Entry> entries() {
        if(cached!=null)return cached;
        List<Entry> result=new ArrayList<>();
        try {
            JSONArray items=new JSONArray(prefs.getString("entries","[]"));
            for(int i=0;i<items.length();i++) {
                try {result.add(new Entry(items.getJSONObject(i)));}
                catch(JSONException ignored) {}
            }
        } catch(JSONException ignored) {}
        cached=Collections.unmodifiableList(result);
        return cached;
    }

    void save(Entry entry) {
        List<Entry> recent=entries();
        for(Entry saved:recent) if(entry.id.equals(saved.id)) return;
        JSONArray items=new JSONArray();
        try {
            items.put(entry.encode());
            for(Entry saved:recent)items.put(saved.encode());
            prefs.edit().putString("entries",items.toString()).apply();
            List<Entry> updated=new ArrayList<>(recent.size()+1);
            updated.add(entry);
            updated.addAll(recent);
            cached=Collections.unmodifiableList(updated);
        } catch(JSONException ex) {
            android.util.Log.e("GoMasters","Could not save the game record",ex);
        }
    }
}
