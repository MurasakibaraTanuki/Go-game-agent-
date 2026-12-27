package org.gomasters.mobile;

import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class PuzzleLibraryTest {
    public static void main(String[] args) throws Exception {
        for(String rank:new String[]{"10k","1k","1d","4d",""})check(PuzzleLibrary.bundledRank(rank));
        for(String rank:new String[]{"11k","30k","5d","9d"})check(!PuzzleLibrary.bundledRank(rank));
        String sgf="(;FF[4]GM[1]SZ[9]N[A\\]B]AB[ba]AW[aa]PL[B](;B[ab]TE[1];W[ee];B[ff])(;B[gg]BM[1]))";
        byte[] bytes=sgf.getBytes(StandardCharsets.UTF_8);
        List<PuzzleLibrary.Puzzle> plain=PuzzleLibrary.read(bytes);
        check(plain.get(0).title.equals("A]B")&&plain.get(0).solutions.size()==1);
        check(plain.get(0).solutions.get(0).size()==3);
        ByteArrayOutputStream catalog=new ByteArrayOutputStream();
        PuzzleCatalog.write(catalog,plain);
        checkSame(plain.get(0),PuzzleCatalog.read(new ByteArrayInputStream(catalog.toByteArray())).get(0));
        PuzzleLibrary.Puzzle capture=plain.get(0);
        char[] position=capture.position.clone();
        PuzzleLibrary.Move move=capture.solutions.get(0).get(0);
        GameRecord.applyStone(position,capture.size,move.point,move.color);
        check(position[0]=='.'&&capture.position[0]=='O');
        ByteArrayOutputStream archive=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(archive)) {
            for(String file:new String[]{"club/problem.sgf","copy.sgf","notes.txt"}) {
                zip.putNextEntry(new ZipEntry(file));zip.write(bytes);zip.closeEntry();
            }
        }
        check(PuzzleLibrary.read(archive.toByteArray()).size()==1);
        List<PuzzleLibrary.Puzzle> tar=PuzzleLibrary.read(tarGzip(bytes));
        check(tar.size()==1&&tar.get(0).id.equals(capture.id));
        String bundled="(;GM[1]SZ[9]GE[tesuji]DI[2k]AB[ba]AW[aa]"+
            "(;B[ab]C[Captures the corner stone.RIGHT])(;B[gg]C[White escapes.]))";
        PuzzleLibrary.Puzzle tagged=PuzzleLibrary.read(bundled.getBytes(StandardCharsets.UTF_8)).get(0);
        check(tagged.rank.equals("2k")&&tagged.category.equals("tesuji"));
        check(tagged.solutions.size()==1&&tagged.solutions.get(0).get(0).point==9);
        check(PuzzleLibrary.rankOrder("2k")<PuzzleLibrary.rankOrder("1k")&&
            PuzzleLibrary.rankOrder("1k")<PuzzleLibrary.rankOrder("1d"));
        try {
            PuzzleLibrary.read("(;GM[1];B[aa];W[ab])".getBytes(StandardCharsets.UTF_8));
            throw new AssertionError("A normal game was imported as a task");
        } catch(java.io.IOException expected) {}
        StringBuilder longRecord=new StringBuilder("(;SZ[9]AB[ba]AW[aa];B[ab]TE[1]");
        for(int i=0;i<8_192;i++)longRecord.append(";C[Учебная позиция]");
        longRecord.append(')');
        try {
            PuzzleLibrary.read(longRecord.toString().getBytes(StandardCharsets.UTF_8));
            throw new AssertionError("SGF node limit was not enforced");
        } catch(java.io.IOException expected) {}
        if(args.length!=0) {
            List<PuzzleLibrary.Puzzle> actual=PuzzleLibrary.read(Files.readAllBytes(Paths.get(args[0])));
            check(!actual.isEmpty());
            if(args.length>1) {
                try(InputStream asset=Files.newInputStream(Paths.get(args[1]))) {
                    List<PuzzleLibrary.Puzzle> packaged=PuzzleCatalog.read(asset);
                    actual.removeIf(p->!PuzzleLibrary.bundledRank(p.rank));
                    check(actual.size()==packaged.size());
                    Map<String,PuzzleLibrary.Puzzle> byId=actual.stream()
                        .collect(Collectors.toMap(p->p.id,p->p));
                    for(PuzzleLibrary.Puzzle entry:packaged)checkSame(byId.remove(entry.id),entry);
                    check(byId.isEmpty());
                }
            }
            System.out.println("Original TAR.GZ loaded "+actual.size()+" archive puzzles");
        }
        System.out.println("Puzzle library tests passed");
    }

    private static void checkSame(PuzzleLibrary.Puzzle original,PuzzleLibrary.Puzzle copy) {
        check(original!=null&&original.id.equals(copy.id)&&original.title.equals(copy.title)&&
            original.instruction.equals(copy.instruction)&&original.rank.equals(copy.rank)&&
            original.category.equals(copy.category)&&original.size==copy.size&&original.color==copy.color&&
            Arrays.equals(original.position,copy.position)&&original.solutions.size()==copy.solutions.size());
        for(int n=0;n<original.solutions.size();n++) {
            List<PuzzleLibrary.Move> line=original.solutions.get(n),other=copy.solutions.get(n);
            check(line.size()==other.size());
            for(int ply=0;ply<line.size();ply++)
                check(line.get(ply).point==other.get(ply).point&&line.get(ply).color==other.get(ply).color);
        }
    }

    private static byte[] tarGzip(byte[] sgf) throws Exception {
        byte[] header=new byte[512];
        put(header,0,"goproblemsSGF/fixture.sgf");
        put(header,124,String.format(Locale.ROOT,"%011o",sgf.length));
        header[156]='0';
        put(header,257,"ustar");
        Arrays.fill(header,148,156,(byte)' ');
        int sum=0;
        for(byte value:header)sum+=value&255;
        put(header,148,String.format(Locale.ROOT,"%06o",sum));
        header[154]=0;
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        try(GZIPOutputStream gzip=new GZIPOutputStream(output)) {
            gzip.write(header);
            gzip.write(sgf);
            gzip.write(new byte[(512-sgf.length%512)%512+1024]);
        }
        return output.toByteArray();
    }

    private static void put(byte[] header,int offset,String value) {
        byte[] bytes=value.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(bytes,0,header,offset,bytes.length);
    }

    private static void check(boolean pass) {
        if(!pass)throw new AssertionError("Unexpected puzzle result");
    }
}
