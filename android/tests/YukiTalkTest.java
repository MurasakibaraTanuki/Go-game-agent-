package org.gomasters.mobile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.gomasters.mobile.YukiTalk.*;

public final class YukiTalkTest {
    public static void main(String[] args) throws IOException {
        String shipped=new String(Files.readAllBytes(Paths.get("android/assets/yuki-lines.txt")),StandardCharsets.UTF_8);
        YukiTalk talk=talk(shipped,1);
        check(talk.problems.isEmpty(),"yuki-lines.txt: "+talk.problems);
        Set<String> keys=new HashSet<>();
        for(Topic topic:Topic.values()) {
            check(talk.lines(topic).size()>=6,"few lines for "+topic);
            for(String line:talk.lines(topic))check(keys.add(YukiTalk.key(line)),"two lines share a key: "+line);
        }

        Set<Topic> day=EnumSet.noneOf(Topic.class),alone=EnumSet.noneOf(Topic.class);
        for(int i=0;i<200;i++) {
            day.add(talk.training(i%2==0?SchoolDay.DAY:SchoolDay.DAWN,true,true).topic);
            alone.add(talk.training(SchoolDay.DAY,false,false).topic);
            check(talk.training(i%2==0?SchoolDay.DUSK:SchoolDay.NIGHT,true,true).topic==Topic.ADVICE,"evenings are for advice");
        }
        check(day.equals(EnumSet.of(Topic.PLAY,Topic.REVIEW,Topic.PUZZLE)),"all offers by day");
        check(alone.equals(EnumSet.of(Topic.PUZZLE)),"no offers that cannot be taken");

        // Every story is new until all are told, also after a restart of the app.
        int count=talk.lines(Topic.STORY).size();
        Set<String> heard=new HashSet<>();
        long now=1_000_000_000L;
        talk=talk(shipped,2);
        for(int i=0;i<count;i++) {
            Reply reply=talk.about(now+=YukiTalk.REST_MS);
            check(reply.topic==Topic.STORY&&heard.add(reply.words),"a new story");
            talk=new YukiTalk(new Random(i),shipped,talk.told,talk.stories);
        }
        check(heard.contains(talk.about(now+=YukiTalk.REST_MS).words),"then from the beginning");

        talk=talk(shipped,3);
        int stories=0;
        for(int i=0;i<12;i++)if(talk.about(now+=1000).topic==Topic.STORY)stories++;
        check(stories>=2&&stories<=YukiTalk.PATIENCE,"tired after "+stories);
        check(talk.about(now+YukiTalk.REST_MS).topic==Topic.STORY,"rested");
        check(talk.about(5).topic==Topic.STORY,"the clock was set back");

        talk=talk("[STORY]\nx\n[WHAT]\ny\n",1);
        check(talk.problems.equals(Arrays.asList("[WHAT]","y")),"mistakes are reported");
        check(talk.about(1).words.equals("x")&&talk.about(YukiTalk.REST_MS+1).words.equals("x"),"a single line");
        System.out.println("Conversations with Yuki passed");
    }

    private static YukiTalk talk(String text,int seed) {
        return new YukiTalk(new Random(seed),text,Collections.emptySet(),Collections.emptyList());
    }

    private static void check(boolean pass,String what) {if(!pass)throw new AssertionError(what);}
}
