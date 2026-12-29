package org.gomasters.mobile;

enum SchoolDay {
    DAWN("Доброе утро"),
    DAY("Привет"),
    DUSK("Добрый вечер"),
    NIGHT("Доброй ночи");

    final String greeting;
    SchoolDay(String greeting){this.greeting=greeting;}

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
        if(running)return greeting+"! Партия не закончена. Продолжим?";
        if(played)return greeting+"! Сыграем ещё или разберём прошлую партию?";
        if(solved>0)return greeting+"! Как задачи? Может, теперь партию?";
        switch(this) {
            case DAWN:return "Доброе утро! Сыграем или начнём с задачи?";
            case DAY:return "Привет! Я Сёко. Сыграем?";
            case DUSK:return "Добрый вечер! Есть время на партию?";
            default:return "Уже поздно. Может, одну задачу перед сном?";
        }
    }
}
