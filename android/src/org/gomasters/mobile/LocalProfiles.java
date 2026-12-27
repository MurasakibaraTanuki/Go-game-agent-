package org.gomasters.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.Normalizer;
import java.util.Locale;

/** A device-local login selects a private game, archive, and training record. */
final class LocalProfiles {
    private final Context context;
    private final SharedPreferences selection;
    private final String active;

    LocalProfiles(Context context) {
        this.context=context;
        selection=context.getSharedPreferences("profiles",Context.MODE_PRIVATE);
        active=selection.getString("active","");
    }

    String login() {return selection.getString("login."+active,"");}

    SharedPreferences data(String name) {
        // The first login adopts the records created before profiles existed.
        String first=selection.getString("first","");
        String suffix=active.isEmpty()||active.equals(first)?"":"."+active;
        return context.getSharedPreferences(name+suffix,Context.MODE_PRIVATE);
    }

    boolean select(String text) {
        String login=Normalizer.normalize(text.trim(),Normalizer.Form.NFKC);
        if(!login.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}_.-]{0,23}"))
            throw new IllegalArgumentException("От 1 до 24 символов. Используйте буквы, цифры, точку, дефис или подчёркивание.");
        String key=login.toLowerCase(Locale.ROOT);
        if(!selection.edit().putString("active",key)
            .putString("first",selection.getString("first",key))
            .putString("login."+key,login).commit())
            throw new IllegalStateException("Не удалось сохранить логин");
        return !key.equals(active);
    }
}
