package org.gomasters.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Converts the original TAR.GZ or the build ZIP of SGF files to the offline APK asset. */
public final class BuildPuzzleCatalog {
    public static void main(String[] args) throws IOException {
        if(args.length!=2)throw new IllegalArgumentException("Expected source archive and target catalog paths");
        Path input=Paths.get(args[0]);
        List<PuzzleLibrary.Puzzle> puzzles;
        try(InputStream source=Files.newInputStream(input)) {
            puzzles=input.toString().endsWith(".zip")?PuzzleLibrary.readBundled(source):
                PuzzleLibrary.read(PuzzleLibrary.bounded(source,PuzzleLibrary.ARCHIVE_LIMIT));
        }
        puzzles.sort(Comparator.comparingInt((PuzzleLibrary.Puzzle p)->PuzzleLibrary.rankOrder(p.rank))
            .thenComparing(p->p.category).thenComparing(p->p.title).thenComparing(p->p.id));
        try(OutputStream out=Files.newOutputStream(Paths.get(args[1]))) {
            PuzzleCatalog.write(out,puzzles);
        }
        System.out.println("Bundled puzzles: "+puzzles.size());
    }
}
