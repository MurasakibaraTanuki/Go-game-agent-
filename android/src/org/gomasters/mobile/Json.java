package org.gomasters.mobile;

import java.util.*;

/** Reads the packed novel. Objects are maps, arrays are lists, numbers are doubles. No Android dependencies. */
final class Json {
    private final String text;
    private int at;

    private Json(String text) {this.text=text;}

    static Object parse(String text) {
        Json reader=new Json(text);
        Object result=reader.value();
        reader.space();
        if(reader.at<text.length())throw reader.error("extra text");
        return result;
    }

    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value) {
        return value==null?Collections.<String,Object>emptyMap():(Map<String,Object>)value;
    }

    @SuppressWarnings("unchecked") static <T> List<T> list(Object value) {
        return value==null?Collections.<T>emptyList():(List<T>)value;
    }

    private IllegalArgumentException error(String what) {return new IllegalArgumentException("JSON: "+what+" at "+at);}

    private void space() {while(at<text.length()&&text.charAt(at)<=' ')at++;}

    private char next() {
        if(at>=text.length())throw error("unexpected end");
        return text.charAt(at++);
    }

    private Object value() {
        space();
        char c=next();
        if(c=='"')return string();
        if(c=='{') {
            Map<String,Object> result=new LinkedHashMap<>();
            space();
            if(text.startsWith("}",at)) {at++;return result;}
            do {
                space();
                if(next()!='"')throw error("a key expected");
                String key=string();
                space();
                if(next()!=':')throw error("a colon expected");
                result.put(key,value());
                space();
                c=next();
            } while(c==',');
            if(c!='}')throw error("an object is not closed");
            return result;
        }
        if(c=='[') {
            List<Object> result=new ArrayList<>();
            space();
            if(text.startsWith("]",at)) {at++;return result;}
            do {result.add(value());space();c=next();} while(c==',');
            if(c!=']')throw error("an array is not closed");
            return result;
        }
        int from=at-1;
        while(at<text.length()&&",]} \t\r\n".indexOf(text.charAt(at))<0)at++;
        String word=text.substring(from,at);
        switch(word) {
            case "true":return true;
            case "false":return false;
            case "null":return null;
            default:
                try {return Double.valueOf(word);}
                catch(NumberFormatException ex) {throw error("unknown word "+word);}
        }
    }

    private String string() {
        StringBuilder result=null;
        int from=at;
        for(char c;(c=next())!='"';) {
            if(c!='\\')continue;
            if(result==null)result=new StringBuilder();
            result.append(text,from,at-1);
            c=next();
            switch(c) {
                case 'n':result.append('\n');break;
                case 't':result.append('\t');break;
                case 'r':result.append('\r');break;
                case 'b':result.append('\b');break;
                case 'f':result.append('\f');break;
                case 'u':
                    if(at+4>text.length())throw error("unexpected end");
                    result.append((char)Integer.parseInt(text.substring(at,at+4),16));at+=4;break;
                default:result.append(c);
            }
            from=at;
        }
        return result==null?text.substring(from,at-1):result.append(text,from,at-1).toString();
    }
}
