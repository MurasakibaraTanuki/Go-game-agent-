package org.gomasters.mobile;

import org.gomasters.mobile.SchoolStory.Person;
import org.gomasters.mobile.SchoolStory.Stage;

public final class SchoolStoryTest {
    public static void main(String[] args) {
        for(Person p:Person.values())for(int result=0;result<=2;result++) {
            SchoolStory s=new SchoolStory();
            require(Person.find(p.name())==p);
            require(s.stage==Stage.INTRO&&!s.line(p).isEmpty());
            s.choose(false);
            require(s.stage==Stage.PRACTICE);
            require(s.finish("first",result)&&s.stage==Stage.REPLY);
            if(result==0)require(s.line(p).equals(p.loss));
            if(result==2)require(s.line(p).equals(p.win));
            s.choose(false);
            require(s.stage==(result==2?Stage.INVITE:Stage.WALK));
            if(s.stage==Stage.WALK)s.choose(true);
            s.choose(false);
            require(s.stage==Stage.FRIENDS);
            s.choose(true);
            require(s.stage==Stage.DATE);
            s.choose(true);
            require(s.stage==Stage.FINAL&&!s.finish("first",result));
            require(s.games==1&&s.finish("final",result)&&s.stage==Stage.CONFESSION);
            s.choose(true);
            require(s.stage==Stage.COUPLE&&s.games==2&&s.wins==(result==2?2:0));
            require(!s.finish("final",result));
            s.choose(false);
            require(s.stage==Stage.FRIENDS);
        }
        require(Person.find("")==null);
        System.out.println("Five school routes, outcomes and replay protection passed");
    }
    private static void require(boolean ok) {if(!ok)throw new AssertionError();}
}
