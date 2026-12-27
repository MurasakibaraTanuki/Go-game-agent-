package org.gomasters.mobile;

import android.content.SharedPreferences;

/** The player's club application: avatar, name and rank. Stored in the active local profile. */
final class ClubMember {
    static final int AVATARS=8, NAME_LENGTH=16;
    private final SharedPreferences prefs;
    private final String login;

    ClubMember(SharedPreferences prefs,String login) {this.prefs=prefs;this.login=login;}

    /** False until the application has been filled in or put off once. */
    boolean asked() {return prefs.getBoolean("asked",false);}
    void postpone() {prefs.edit().putBoolean("asked",true).apply();}
    boolean joined() {return prefs.contains("name");}

    String name() {
        String name=prefs.getString("name",login);
        return name.isEmpty()?"Вы":name.length()>NAME_LENGTH?name.substring(0,NAME_LENGTH):name;
    }
    String rank() {return prefs.getString("rank","");}
    int avatar() {return Math.floorMod(prefs.getInt("avatar",0),AVATARS);}
    String title() {return rank().isEmpty()?name():name()+" · "+rank();}

    void join(String name,int avatar,String rank) {
        String clean=name.trim().replaceAll("\\s+"," ");
        if(clean.isEmpty())throw new IllegalArgumentException("Напишите, как вас зовут");
        prefs.edit().putBoolean("asked",true).putString("name",clean)
            .putInt("avatar",avatar).putString("rank",rank).apply();
    }
}
