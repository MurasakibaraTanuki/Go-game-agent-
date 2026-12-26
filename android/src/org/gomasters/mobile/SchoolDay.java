package org.gomasters.mobile;

enum SchoolDay {
    DAWN("Доброе утро",0x3cffa774),
    DAY("Привет",0x00000000),
    DUSK("Добрый вечер",0x5ca43b45),
    NIGHT("Доброй ночи",0x99182258);

    final String greeting;
    final int tint;
    SchoolDay(String greeting,int tint){this.greeting=greeting;this.tint=tint;}

    static SchoolDay at(int hour) {
        if(hour<5||hour>=21)return NIGHT;
        if(hour<9)return DAWN;
        return hour<17?DAY:DUSK;
    }

    // A shared wall clock keeps rain continuous when entering or leaving the classroom.
    static float rain(long millis) {
        float second=Math.floorMod(millis,150000L)/1000f;
        return Math.max(0f,Math.min(1f,Math.min((second-70)/9,(131-second)/12)));
    }

    String welcome(boolean running,boolean played,int solved) {
        if(running)return greeting+"! Я оставила камни на доске. Продолжим?";
        if(played)return greeting+"! Сыграем ещё или разберём прошлую партию?";
        if(solved>0)return greeting+"! Вижу, ты уже решаешь задачи. Сыграем партию?";
        switch(this) {
            case DAWN:return "Доброе утро! Чай уже заварился. Начнём с одной задачи?";
            case DAY:return "Привет! Я Юки. Давай сыграем в тени клёна?";
            case DUSK:return "Добрый вечер! Я зажгла фонари. Сыграем партию?";
            default:return "Ещё не спишь? Давай тихонько решим одну задачу.";
        }
    }
}
