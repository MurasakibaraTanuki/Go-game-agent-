package org.gomasters.mobile;

import java.util.*;

/**
 * What the coach says at home, and what everyone at the school tells about themselves. The words come from
 * assets/*-lines.txt. No Android dependencies.
 */
final class YukiTalk {
    /** The first three come with a button, the rest are only words. */
    enum Topic {PLAY, REVIEW, PUZZLE, ADVICE, STORY, EXCUSE}

    static final class Reply {
        final Topic topic;
        final String words;
        Reply(Topic topic,String words) {this.topic=topic;this.words=words;}
    }

    /** Longest reply that is still pleasant to wait for. */
    static final int LENGTH=230;
    /** Stories told within this time make her tired of questions. */
    static final long REST_MS=10*60_000L;
    static final int PATIENCE=3;

    private final Map<Topic,List<String>> lines=new EnumMap<>(Topic.class);
    final List<String> problems=new ArrayList<>();
    private final Random random;
    /** Everything already said, kept between launches by the caller. */
    final Set<String> told;
    final List<Long> stories;

    YukiTalk(Random random,String text,Collection<String> told,Collection<Long> stories) {
        this.random=random;
        this.told=new HashSet<>(told);
        this.stories=new ArrayList<>(stories);
        for(Topic topic:Topic.values())lines.put(topic,new ArrayList<>());
        Topic topic=null;
        for(String raw:text.split("\r?\n")) {
            String line=raw.replace("\uFEFF","").trim();
            if(line.isEmpty()||line.startsWith("#"))continue;
            if(line.startsWith("[")&&line.endsWith("]")) {
                topic=null;
                for(Topic known:Topic.values())if(line.equals("["+known+"]"))topic=known;
                if(topic==null)problems.add(line);
            } else if(topic==null||line.length()>LENGTH||lines.get(topic).contains(line))problems.add(line);
            else lines.get(topic).add(line);
        }
    }

    List<String> lines(Topic topic) {return lines.get(topic);}

    /** Times of the last stories as one string, the way they are kept between launches. */
    static List<Long> times(String saved) {
        List<Long> times=new ArrayList<>();
        for(String time:saved.split(","))if(!time.isEmpty())times.add(Long.parseLong(time));
        return times;
    }

    String times() {
        StringBuilder times=new StringBuilder();
        for(long time:stories)times.append(time).append(',');
        return times.toString();
    }

    /** By day she offers one thing to do, in the evening she only gives advice. */
    Reply training(SchoolDay day,boolean canPlay,boolean canReview) {
        if(day==SchoolDay.DUSK||day==SchoolDay.NIGHT)return reply(Topic.ADVICE);
        int dice=random.nextInt(4);
        if(dice<2&&canPlay)return reply(Topic.PLAY);
        return reply(dice<3&&canReview?Topic.REVIEW:Topic.PUZZLE);
    }

    /** Something new from her life, or an excuse when she is asked again and again. */
    Reply about(long now) {
        // A clock set back must not silence her for long.
        stories.removeIf(time->time>now||now-time>=REST_MS);
        boolean tired=stories.size()>=PATIENCE||stories.size()==PATIENCE-1&&random.nextInt(3)==0;
        if(tired)return reply(Topic.EXCUSE);
        stories.add(now);
        return reply(Topic.STORY);
    }

    private Reply reply(Topic topic) {
        List<String> all=lines.get(topic),fresh=new ArrayList<>();
        for(String line:all)if(!told.contains(key(line)))fresh.add(line);
        if(fresh.isEmpty()) {
            for(String line:all)told.remove(key(line));
            fresh.addAll(all);
            if(fresh.size()>1)fresh.remove(last.get(topic));
        }
        if(fresh.isEmpty())return new Reply(topic,"…");
        String line=fresh.get(random.nextInt(fresh.size()));
        told.add(key(line));
        last.put(topic,line);
        return new Reply(topic,line);
    }

    private final Map<Topic,String> last=new EnumMap<>(Topic.class);

    static String key(String line) {return Integer.toHexString(line.hashCode());}

    /** Rests after a letter, in milliseconds: speech stops at the end of a phrase. */
    static int pause(char letter) {
        if(".!?…".indexOf(letter)>=0)return 260;
        return ",:;—".indexOf(letter)>=0?120:28;
    }
}
