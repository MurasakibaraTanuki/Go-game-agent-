package org.gomasters.mobile;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Offline SGF problems with setup stones and recorded solution variations. */
final class PuzzleLibrary {
    static final int ARCHIVE_LIMIT=24*1024*1024;
    private static final int SGF_LIMIT=512*1024, COUNT_LIMIT=16000, TAR_BLOCK=512;
    private static final int MAX_SGF_NODES=8_192, MAX_SGF_VALUES=24_576;
    private static final Pattern CHARSET=Pattern.compile("CA\\[([A-Za-z0-9_-]+)\\]");

    static final class Move {
        final int point;
        final char color;
        Move(int point,char color) {this.point=point;this.color=color;}
    }

    static final class Puzzle {
        final String id,title,instruction,rank,category;
        final int size;
        final char color;
        final char[] position;
        final List<List<Move>> solutions;
        Puzzle(String title,String instruction,String rank,String category,int size,char color,
               char[] position,List<List<Move>> solutions) {
            this(title,instruction,rank,category,size,color,position,solutions,identifier(size,color,position,solutions));
        }

        Puzzle(String title,String instruction,String rank,String category,int size,char color,
               char[] position,List<List<Move>> solutions,String id) {
            this.title=title;this.instruction=instruction;this.size=size;this.color=color;
            this.rank=rank;this.category=category;
            this.position=position;this.solutions=solutions;
            this.id=id;
        }

        private static String identifier(int size,char color,char[] position,List<List<Move>> solutions) {
            StringBuilder key=new StringBuilder().append(size).append(color).append(position);
            for(List<Move> line:solutions) {
                key.append('/');
                for(Move move:line) key.append(move.color).append(move.point).append(',');
            }
            return hash(key.toString());
        }
    }

    static byte[] bounded(InputStream source,int limit) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        for(int n;(n=source.read(buffer))!=-1;) {
            if(out.size()+n>limit) throw new IOException("Файл задач слишком большой");
            out.write(buffer,0,n);
        }
        return out.toByteArray();
    }

    static List<Puzzle> read(byte[] data) throws IOException {
        Map<String,Puzzle> result=new LinkedHashMap<>();
        ByteArrayInputStream input=new ByteArrayInputStream(data);
        if(data.length>=2&&data[0]=='P'&&data[1]=='K') readZip(input,result,false);
        else if(data.length>=2&&(data[0]&255)==0x1f&&(data[1]&255)==0x8b) {
            try(GZIPInputStream gzip=new GZIPInputStream(input)) {
                readTar(gzip,result);
            } catch(EOFException ex) {throw new IOException("Архив TAR.GZ обрывается",ex);}
        } else {
            if(data.length>SGF_LIMIT)throw new IOException("Файл SGF слишком большой");
            add(result,parse(decode(data),"Задача",false));
        }
        return collection(result);
    }

    static List<Puzzle> readBundled(InputStream input) throws IOException {
        Map<String,Puzzle> result=new LinkedHashMap<>();
        readZip(input,result,true);
        return collection(result);
    }

    private static List<Puzzle> collection(Map<String,Puzzle> result) throws IOException {
        if(result.isEmpty()) throw new IOException("В файле нет задач SGF с позицией и решением");
        return new ArrayList<>(result.values());
    }

    private static void readZip(InputStream input,Map<String,Puzzle> result,boolean bundled) throws IOException {
        try(ZipInputStream zip=new ZipInputStream(input)) {
            int bytes=0,entries=0;
            for(ZipEntry entry;(entry=zip.getNextEntry())!=null;) {
                if(++entries>COUNT_LIMIT*2)throw new IOException("Слишком много файлов в архиве");
                byte[] content=bounded(zip,Math.min(SGF_LIMIT,ARCHIVE_LIMIT-bytes));
                bytes+=content.length;
                if(!entry.isDirectory())readEntry(result,entry.getName(),content,bundled);
            }
        }
    }

    private static void readTar(InputStream input,Map<String,Puzzle> result) throws IOException {
        DataInputStream tar=new DataInputStream(input);
        byte[] header=new byte[TAR_BLOCK];
        int bytes=0;
        for(int entries=0;;entries++) {
            tar.readFully(header);
            if(header[0]==0) {
                int padding=0;
                for(int value;(value=tar.read())!=-1;)
                    if(value!=0||++padding>32*1024)throw new IOException("Повреждён конец архива TAR");
                return;
            }
            if(entries>=COUNT_LIMIT*2)throw new IOException("Слишком много файлов в архиве");
            int checksum=0;
            for(int i=0;i<header.length;i++)checksum+=i>=148&&i<156?32:header[i]&255;
            if(!tarField(header,257,6).equals("ustar")||tarNumber(header,148,8)!=checksum)
                throw new IOException("Повреждён заголовок TAR");
            long length=tarNumber(header,124,12);
            if(length>Math.min(SGF_LIMIT,ARCHIVE_LIMIT-bytes))throw new IOException("Файл задач слишком большой");
            int size=(int)length;
            byte[] content=new byte[size];
            tar.readFully(content);
            bytes+=size;
            if(header[156]==0||header[156]=='0') {
                String prefix=tarField(header,345,155);
                String name=tarField(header,0,100);
                readEntry(result,prefix.isEmpty()?name:prefix+"/"+name,content,false);
            }
            tar.readFully(header,0,(TAR_BLOCK-size%TAR_BLOCK)%TAR_BLOCK);
        }
    }

    private static String tarField(byte[] header,int start,int length) {
        int end=start;
        while(end<start+length&&header[end]!=0)end++;
        return new String(header,start,end-start,StandardCharsets.UTF_8).trim();
    }

    private static long tarNumber(byte[] header,int start,int length) throws IOException {
        String value=tarField(header,start,length);
        if(!value.matches("[0-7]+"))throw new IOException("Неверное число в заголовке TAR");
        return Long.parseLong(value,8);
    }

    static void readEntry(Map<String,Puzzle> result,String name,byte[] content,boolean bundled) throws IOException {
        if(!name.toLowerCase(Locale.ROOT).endsWith(".sgf"))return;
        String title=name.substring(name.lastIndexOf('/')+1,name.length()-4);
        boolean fromArchive=bundled||name.startsWith("goproblemsSGF/");
        add(result,parse(decode(content),fromArchive?"Задача №"+title:title,fromArchive));
    }

    private static void add(Map<String,Puzzle> result,List<Puzzle> puzzles) throws IOException {
        for(Puzzle puzzle:puzzles) result.putIfAbsent(puzzle.id,puzzle);
        if(result.size()>COUNT_LIMIT) throw new IOException("Слишком много задач в архиве");
    }

    private static String decode(byte[] bytes) {
        Matcher match=CHARSET.matcher(new String(bytes,StandardCharsets.ISO_8859_1));
        Charset encoding=StandardCharsets.UTF_8;
        if(match.find()) {
            try {encoding=Charset.forName(match.group(1));}
            catch(IllegalArgumentException ignored) {}
        }
        return new String(bytes,encoding).replace("\uFEFF","");
    }

    private static String hash(String value) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch(NoSuchAlgorithmException ex) {throw new AssertionError(ex);}
    }

    private static List<Puzzle> parse(String sgf,String defaultTitle,boolean requireMarkedSolution) {
        List<Puzzle> puzzles=new ArrayList<>();
        Parser parser=new Parser(sgf);
        try {
            while(parser.peek('(')) {
                Node game=parser.tree(0);
                try {puzzles.add(problem(game,defaultTitle,requireMarkedSolution));}
                catch(IllegalArgumentException ignored) {}
                if(puzzles.size()>COUNT_LIMIT) break;
            }
        } catch(IllegalArgumentException ignored) {}
        return puzzles;
    }

    private static Puzzle problem(Node root,String title,boolean requireMarkedSolution) {
        int size=Integer.parseInt(root.first("SZ","19"));
        if(size<2||size>19||!root.first("GM","1").equals("1")) throw new IllegalArgumentException();
        char[] position=new char[size*size];
        Arrays.fill(position,'.');
        Node current=root;
        while(current.first("B",null)==null&&current.first("W",null)==null) {
            setup(position,size,current.properties.getOrDefault("AB",Collections.emptyList()),'X');
            setup(position,size,current.properties.getOrDefault("AW",Collections.emptyList()),'O');
            setup(position,size,current.properties.getOrDefault("AE",Collections.emptyList()),'.');
            if(current.children.size()!=1) break;
            current=current.children.get(0);
        }
        boolean hasStones=false;
        for(char stone:position) if(stone!='.') {hasStones=true;break;}
        if(!hasStones) throw new IllegalArgumentException();

        char player=root.first("PL","").equals("W")?'O':root.first("PL","").equals("B")?'X':
            current.first("W",null)!=null?'O':current.first("B",null)!=null?'X':'?';
        List<List<Move>> possible=new ArrayList<>(), marked=new ArrayList<>();
        lines(current,position,size,player,new ArrayList<>(),possible,marked,false,0);
        if(requireMarkedSolution&&marked.isEmpty())throw new IllegalArgumentException();
        List<List<Move>> solutions=marked.isEmpty()?possible:marked;
        if(solutions.isEmpty()) throw new IllegalArgumentException();
        char side=solutions.get(0).get(0).color;
        solutions.removeIf(line->line.get(0).color!=side||line.get(0).point==size*size);
        if(solutions.isEmpty()) throw new IllegalArgumentException();
        String rank=root.first("DI","").trim().toLowerCase(Locale.ROOT);
        if(!rank.matches("[1-9][0-9]?[kd]"))rank="";
        String category=root.first("GE","").trim().toLowerCase(Locale.ROOT);
        return new Puzzle(root.first("N",title),root.first("C","Найдите лучший ход."),rank,category,
            size,side,position,solutions);
    }

    // Applies only to the APK. Personal imports retain all difficulties.
    static boolean bundledRank(String rank) {
        if(rank.isEmpty())return true; // no evidence that an ungraded puzzle is outside the range
        int order=rankOrder(rank);
        return order>=-10&&order<=4;
    }

    static int rankOrder(String rank) {
        if(rank.isEmpty())return Integer.MAX_VALUE;
        int number=Integer.parseInt(rank.substring(0,rank.length()-1));
        return rank.endsWith("k")?-number:number;
    }

    private static void setup(char[] position,int size,List<String> values,char color) {
        for(String value:values) {
            if(value.length()!=2&&(value.length()!=5||value.charAt(2)!=':'))
                throw new IllegalArgumentException();
            int first=point(value.substring(0,Math.min(value.length(),2)),size);
            int last=value.length()==5&&value.charAt(2)==':'?point(value.substring(3),size):first;
            if(first==size*size||last==size*size||first/size>last/size||first%size>last%size)
                throw new IllegalArgumentException();
            for(int y=first/size;y<=last/size;y++)
                for(int x=first%size;x<=last%size;x++) position[y*size+x]=color;
        }
    }

    private static int point(String value,int size) {
        if(value.isEmpty()||(size<=19&&value.equals("tt"))) return size*size;
        if(value.length()!=2) throw new IllegalArgumentException();
        int x=value.charAt(0)-'a',y=value.charAt(1)-'a';
        if(x<0||x>=size||y<0||y>=size) throw new IllegalArgumentException();
        return y*size+x;
    }

    private static void lines(Node node,char[] board,int size,char turn,List<Move> path,
                              List<List<Move>> possible,List<List<Move>> marked,boolean right,int depth) {
        if(depth>160||possible.size()>=180) return;
        String comment=node.first("C","").trim();
        String normalized=comment.toUpperCase(Locale.ROOT);
        if(node.properties.containsKey("BM")||node.properties.containsKey("DO")||
            normalized.equals("WRONG")||normalized.equals("INCORRECT")) return;
        // The supplied goproblems.com SGFs append RIGHT directly to explanatory text.
        right=right||node.properties.containsKey("TE")||comment.endsWith("RIGHT")||
            normalized.equals("RIGHT")||normalized.equals("CORRECT");
        char color=node.properties.containsKey("B")?'X':node.properties.containsKey("W")?'O':'.';
        if(color!='.') {
            if(turn!='?'&&turn!=color) return;
            int move;
            try {
                move=point(node.first(color=='X'?"B":"W",""),size);
                if(move!=size*size) {
                    board=board.clone();
                    GameRecord.applyStone(board,size,move,color);
                }
            } catch(IllegalArgumentException ex) {return;}
            path.add(new Move(move,color));
            turn=color=='X'?'O':'X';
        }
        if(node.children.isEmpty()&&!path.isEmpty()) {
            List<Move> solution=new ArrayList<>(path);
            possible.add(solution);
            if(right) marked.add(solution);
        }
        for(Node child:node.children) lines(child,board,size,turn,path,possible,marked,right,depth+1);
        if(color!='.')path.remove(path.size()-1);
    }

    private static final class Node {
        final Map<String,List<String>> properties=new HashMap<>();
        final List<Node> children=new ArrayList<>();
        String first(String key,String fallback) {
            List<String> values=properties.get(key);
            return values==null?fallback:values.get(0);
        }
    }

    private static final class Parser {
        final String content;
        int at,nodes,valuesRead;
        Parser(String content) {this.content=content;}
        void space() {while(at<content.length()&&Character.isWhitespace(content.charAt(at)))at++;}
        boolean peek(char value) {space();return at<content.length()&&content.charAt(at)==value;}
        void expect(char value) {if(!peek(value))throw new IllegalArgumentException("Invalid SGF");at++;}
        Node tree(int depth) {
            if(depth>60)throw new IllegalArgumentException("SGF tree too deep");
            expect('(');
            Node root=node(),tail=root;
            while(peek(';')) {
                Node next=node();tail.children.add(next);tail=next;
            }
            while(peek('('))tail.children.add(tree(depth+1));
            expect(')');
            return root;
        }
        Node node() {
            expect(';');
            if(++nodes>MAX_SGF_NODES)throw new IllegalArgumentException("Too many SGF nodes");
            Node node=new Node();
            while(true) {
                space();
                int start=at;
                while(at<content.length()&&content.charAt(at)>='A'&&content.charAt(at)<='Z')at++;
                if(start==at)return node;
                String key=content.substring(start,at);
                List<String> values=node.properties.computeIfAbsent(key,k->new ArrayList<>());
                do {values.add(value());} while(peek('['));
            }
        }
        String value() {
            expect('[');
            if(++valuesRead>MAX_SGF_VALUES)throw new IllegalArgumentException("Too many SGF values");
            StringBuilder value=new StringBuilder();
            while(at<content.length()) {
                char c=content.charAt(at++);
                if(c==']')return value.toString();
                if(c=='\\'&&at<content.length()) {
                    c=content.charAt(at++);
                    if(c=='\r'&&at<content.length()&&content.charAt(at)=='\n')at++;
                    if(c=='\r'||c=='\n')continue;
                }
                value.append(c);
            }
            throw new IllegalArgumentException("Unclosed SGF value");
        }
    }
}
