package org.gomasters.mobile;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Editorial review screen, not a playable narrative controller. */
final class NovelVisualScreen {
    private final Activity host;
    private final Runnable back;
    private NovelVisualCatalog catalog;
    private NovelVisualView visual;
    private TextView prose, status;
    private ScrollView scroll;
    private Spinner variants;
    private Button previous, next;
    private String sceneId, variant = "text";
    private int paragraph;
    private String[] paragraphs = new String[0];
    private List<String> variantIds = new ArrayList<>();

    NovelVisualScreen(Activity host, Runnable back) { this.host = host; this.back = back; }
    private int dp(int n) {return Math.round(n*host.getResources().getDisplayMetrics().density);}
    private TextView label(String text, int size) {
        TextView t=new TextView(host);t.setText(text);t.setTextSize(size);t.setTextColor(0xfff4e7d0);return t;
    }
    private Button button(String text, Runnable action) {
        Button b=new Button(host);b.setText(text);b.setOnClickListener(v->action.run());return b;
    }
    private void fill(Spinner spinner, List<String> labels) {
        ArrayAdapter<String> a=new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,labels);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(a);
    }
    private LinearLayout row() {
        LinearLayout r=new LinearLayout(host);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);return r;
    }
    private void weighted(LinearLayout r, View v) {r.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private AdapterView.OnItemSelectedListener selection(java.util.function.IntConsumer action) {
        return new AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,View view,int position,long id){action.accept(position);}
            @Override public void onNothingSelected(AdapterView<?> parent){}
        };
    }

    void show() {
        LinearLayout root=new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff231f24);
        root.setPadding(dp(10),dp(6),dp(10),dp(6));
        LinearLayout header=row();
        header.addView(button("Назад",back));
        weighted(header,label("Новелла · проверка сцен",18));root.addView(header);
        try {
            catalog=new NovelVisualCatalog(host.getAssets());
            Spinner scenes=new Spinner(host);
            List<String> names=new ArrayList<>();
            for(String id:catalog.sceneIds) names.add(id+" · "+catalog.scene(id).getString("title"));
            names.add("Учебный разбор · тренер Юки");
            fill(scenes,names);root.addView(scenes);
            variants=new Spinner(host);root.addView(variants);
            visual=new NovelVisualView(host,catalog);
            root.addView(visual,new LinearLayout.LayoutParams(-1,0,4));
            LinearLayout identity=row();
            ImageView avatar=new ImageView(host);avatar.setScaleType(ImageView.ScaleType.FIT_CENTER);
            identity.addView(avatar,new LinearLayout.LayoutParams(dp(48),dp(48)));
            Spinner avatars=new Spinner(host);
            JSONArray options=catalog.avatars();
            SharedPreferences prefs=host.getSharedPreferences("novel_visuals",Activity.MODE_PRIVATE);
            if(options!=null&&options.length()>0){
                List<String> labels=new ArrayList<>();int selected=0;
                for(int i=0;i<options.length();i++){
                    JSONObject item=options.getJSONObject(i);labels.add(item.getString("name"));
                    if(item.getString("id").equals(prefs.getString("avatar","jacket")))selected=i;
                }
                fill(avatars,labels);
                avatars.setSelection(selected);
                avatars.setOnItemSelectedListener(selection(i->{
                    JSONObject item=options.optJSONObject(i);
                    if(item!=null){
                        avatar.setImageBitmap(visual.load(item.optString("file")));
                        avatar.setContentDescription(item.optString("name"));
                        prefs.edit().putString("avatar",item.optString("id")).apply();
                    }
                }));
            }
            weighted(identity,avatars);root.addView(identity);
            status=label("",13);root.addView(status);
            scroll=new ScrollView(host);prose=label("",18);prose.setPadding(dp(8),dp(6),dp(8),dp(12));
            scroll.addView(prose);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,3));
            LinearLayout controls=row();
            previous=button("‹ Абзац",()->move(-1));next=button("Абзац ›",()->move(1));
            weighted(controls,previous);weighted(controls,next);root.addView(controls);
            variants.setOnItemSelectedListener(selection(i->{
                if(i<variantIds.size()){
                    variant=variantIds.get(i);paragraph=0;refresh();
                }
            }));
            scenes.setOnItemSelectedListener(selection(i->{
                if(i==catalog.sceneIds.size()) showTeachingPreview();
                else if(i<catalog.sceneIds.size()) selectScene(catalog.sceneIds.get(i));
            }));
            if(!catalog.sceneIds.isEmpty())selectScene(catalog.sceneIds.get(0));
        }catch(Exception e){root.addView(label("Не удалось открыть набор сцен: "+e.getMessage(),16));}
        host.setContentView(root);
    }

    private void selectScene(String id) {
        sceneId=id;paragraph=0;variant="text";
        try {
            variantIds=catalog.variants(id);
            List<String> labels=new ArrayList<>();
            for(String v:variantIds) labels.add(catalog.variantLabel(id,v));
            fill(variants,labels);variants.setSelection(0);refresh();
        }catch(Exception e){prose.setText(e.getMessage());}
    }

    // This is an illustration and a factual Go diagram, not a fabricated story scene.
    private void showTeachingPreview() {
        sceneId=null;
        paragraph=0;
        variantIds=new ArrayList<>();
        List<String> labels=new ArrayList<>();
        labels.add("Демонстрационная доска");
        fill(variants,labels);
        try {
            JSONObject frame=new JSONObject();
            frame.put("background","school_yuki_lecture");
            JSONObject teacher=new JSONObject();
            teacher.put("character","yuki");
            teacher.put("head","focused");
            teacher.put("body","default-wave");
            teacher.put("pose","yuki_pointing");
            teacher.put("stageX",.66);
            teacher.put("stageHeight",.55);
            teacher.put("floorY",.87);
            frame.put("cast",new JSONArray().put(teacher));
            visual.setFrame(frame);
            prose.setText("Юки разбирает четвёртую партию AlphaGo против Ли Седоля, 13 марта 2016 года. Позиция после 78-го хода белых, L11.");
            status.setText("Учебный разбор · позиция по записи партии");
            previous.setEnabled(false);
            next.setEnabled(false);
            scroll.scrollTo(0,0);
        } catch(Exception e) {prose.setText(e.getMessage());}
    }

    private void move(int d) {
        paragraph=Math.max(0,Math.min(paragraph+d,paragraphs.length-1));
        refresh();
    }

    private void refresh() {
        if(sceneId==null)return;
        try {
            paragraphs=catalog.paragraphs(sceneId,variant);
            if(paragraphs.length==0)return;
            paragraph=Math.min(paragraph,paragraphs.length-1);
            visual.setScene(sceneId,variant,paragraph);
            prose.setText(paragraphs[paragraph]);
            JSONObject cue=catalog.frame(sceneId,variant,paragraph);
            boolean inherited=cue!=null && "conditional_inherited".equals(cue.optString("reviewStatus"));
            status.setText(sceneId+" · "+(paragraph+1)+" / "+paragraphs.length+
                    (inherited?" · Условный фрагмент, фон унаследован":" · Ручная постановка"));
            previous.setEnabled(paragraph>0);next.setEnabled(paragraph+1<paragraphs.length);
            scroll.scrollTo(0,0);
        }catch(Exception e){prose.setText(e.getMessage());}
    }
}
