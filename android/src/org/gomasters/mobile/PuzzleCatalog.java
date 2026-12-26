package org.gomasters.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Compiled positions and solution lines. SGF rules and identifiers are resolved during import. */
final class PuzzleCatalog {
    static final String ASSET="go-problems.bin";
    private static final int VERSION=0x474f5031, MAX_TASKS=16_000;

    private PuzzleCatalog() {}

    static void write(OutputStream target,List<PuzzleLibrary.Puzzle> puzzles) throws IOException {
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(target));
        out.writeInt(VERSION);
        out.writeInt(puzzles.size());
        for(PuzzleLibrary.Puzzle puzzle:puzzles) {
            writeText(out,puzzle.id);
            writeText(out,puzzle.title);
            writeText(out,puzzle.instruction);
            writeText(out,puzzle.rank);
            writeText(out,puzzle.category);
            out.writeByte(puzzle.size);
            out.writeByte(puzzle.color);
            for(char stone:puzzle.position)out.writeByte(stone);
            out.writeShort(puzzle.solutions.size());
            for(List<PuzzleLibrary.Move> line:puzzle.solutions) {
                out.writeShort(line.size());
                for(PuzzleLibrary.Move move:line)out.writeShort(move.point);
            }
        }
        out.flush();
    }

    static boolean identified(InputStream source) throws IOException {
        source.mark(Integer.BYTES);
        try {
            return new DataInputStream(source).readInt()==VERSION;
        } catch(EOFException truncated) {
            return false;
        } finally {source.reset();}
    }

    static List<PuzzleLibrary.Puzzle> read(InputStream source) throws IOException {
        DataInputStream in=new DataInputStream(new BufferedInputStream(source,64*1024));
        if(in.readInt()!=VERSION)throw new IOException("Неизвестная версия каталога задач");
        int count=bounded(in.readInt(),1,MAX_TASKS);
        List<PuzzleLibrary.Puzzle> puzzles=new ArrayList<>(count);
        byte[] stones=new byte[19*19];
        for(int i=0;i<count;i++) {
            String id=readText(in),title=readText(in),instruction=readText(in),rank=readText(in),category=readText(in);
            int size=bounded(in.readUnsignedByte(),2,19);
            char color=stone(in.readUnsignedByte(),false);
            char[] position=new char[size*size];
            in.readFully(stones,0,position.length);
            for(int point=0;point<position.length;point++)position[point]=stone(stones[point],true);
            int lines=bounded(in.readUnsignedShort(),1,180);
            List<List<PuzzleLibrary.Move>> solutions=new ArrayList<>(lines);
            for(int n=0;n<lines;n++) {
                int length=bounded(in.readUnsignedShort(),1,161);
                List<PuzzleLibrary.Move> line=new ArrayList<>(length);
                for(int ply=0;ply<length;ply++) {
                    int point=bounded(in.readUnsignedShort(),0,position.length);
                    line.add(new PuzzleLibrary.Move(point,(ply&1)==0?color:color=='X'?'O':'X'));
                }
                solutions.add(line);
            }
            puzzles.add(new PuzzleLibrary.Puzzle(title,instruction,rank,category,size,color,position,solutions,id));
        }
        return puzzles;
    }

    private static void writeText(DataOutputStream out,String value) throws IOException {
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readText(DataInputStream in) throws IOException {
        byte[] bytes=new byte[bounded(in.readInt(),0,2*1024*1024)];
        in.readFully(bytes);
        return new String(bytes,StandardCharsets.UTF_8);
    }

    private static int bounded(int value,int min,int max) throws IOException {
        if(value<min||value>max)throw new IOException("Некорректное поле каталога задач");
        return value;
    }

    private static char stone(int value,boolean allowEmpty) throws IOException {
        if(value=='X'||value=='O'||(allowEmpty&&value=='.'))return (char)value;
        throw new IOException("Некорректный камень в каталоге задач");
    }
}
