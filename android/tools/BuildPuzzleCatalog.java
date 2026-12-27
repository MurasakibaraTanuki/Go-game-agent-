package org.gomasters.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Converts a directory, TAR.GZ or ZIP of SGF files to the offline APK asset. */
public final class BuildPuzzleCatalog {
    public static void main(String[] args) throws IOException {
        if(args.length!=2)throw new IllegalArgumentException("Expected source archive and target catalog paths");
        Path input=Paths.get(args[0]);
        List<PuzzleLibrary.Puzzle> puzzles;
        if(Files.isDirectory(input)) {
            File[] files=input.toFile().listFiles(f->f.isFile()&&f.getName().endsWith(".sgf"));
            if(files==null)throw new IOException("Cannot read "+input);
            Arrays.sort(files,Comparator.comparing(File::getName));
            Map<String,PuzzleLibrary.Puzzle> unique=new LinkedHashMap<>();
            for(File file:files) {
                try(InputStream in=Files.newInputStream(file.toPath())) {
                    PuzzleLibrary.readEntry(unique,file.getName(),PuzzleLibrary.bounded(in,512*1024),true);
                }
            }
            puzzles=new ArrayList<>(unique.values());
        } else try(InputStream source=Files.newInputStream(input)) {
            puzzles=input.toString().endsWith(".zip")?PuzzleLibrary.readBundled(source):
                PuzzleLibrary.read(PuzzleLibrary.bounded(source,PuzzleLibrary.ARCHIVE_LIMIT));
        }
        int before=puzzles.size();
        puzzles.removeIf(p->!PuzzleLibrary.bundledRank(p.rank));
        if(puzzles.isEmpty())throw new IOException("No eligible puzzles");
        puzzles.sort(Comparator.comparingInt((PuzzleLibrary.Puzzle p)->PuzzleLibrary.rankOrder(p.rank))
            .thenComparing(p->p.category).thenComparing(p->p.title).thenComparing(p->p.id));
        try(OutputStream out=Files.newOutputStream(Paths.get(args[1]))) {
            PuzzleCatalog.write(out,puzzles);
        }
        Path target=Paths.get(args[1]);
        try(InputStream in=Files.newInputStream(target)) {
            List<PuzzleLibrary.Puzzle> check=PuzzleCatalog.read(in);
            if(check.size()!=puzzles.size())throw new IOException("Catalog count mismatch");
            Map<String,Integer> counts=new TreeMap<>();
            for(PuzzleLibrary.Puzzle p:check) {
                if(!PuzzleLibrary.bundledRank(p.rank))throw new IOException("Unexpected rank: "+p.rank);
                counts.merge(p.rank.isEmpty()?"ungraded":p.rank,1,Integer::sum);
            }
            System.out.println("Puzzle ranks: "+counts);
        }
        System.out.println("Bundled puzzles: "+puzzles.size()+" of "+before+", bytes: "+Files.size(target));
    }
}
