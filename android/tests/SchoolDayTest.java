package org.gomasters.mobile;

public final class SchoolDayTest {
    public static void main(String[] args) {
        for(int h=0;h<24;h++) {
            SchoolDay expected=h<5?SchoolDay.NIGHT:h<9?SchoolDay.DAWN:h<17?SchoolDay.DAY:
                h<21?SchoolDay.DUSK:SchoolDay.NIGHT;
            if(SchoolDay.at(h)!=expected)throw new AssertionError("Light at "+h);
        }
        if(SchoolDay.rain(0)!=0||SchoolDay.rain(95000)!=1||SchoolDay.rain(140000)!=0)
            throw new AssertionError("Missing weather state");
        for(int i=0;i<150000;i+=50) {
            float value=SchoolDay.rain(i);
            if(value<0||value>1||Math.abs(SchoolDay.rain(i+50)-value)>.006||
                    value!=SchoolDay.rain(i+150000))
                throw new AssertionError("Weather transition at "+i);
        }
        System.out.println("School lighting and weather tests passed");
    }
}
