package org.gomasters.mobile;

import java.util.*;

public final class ReviewTreeTest {
    private static final int PASS = GameRecord.PASS;
    private static int p(int x, int y) { return y * GameRecord.SIZE + x; }
    private static void check(boolean value, String error) {
        if (!value) throw new AssertionError(error);
    }
    private static void rejects(Runnable action, String error) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError(error);
    }

    public static void main(String[] args) {
        GameRecord original = new GameRecord(Arrays.asList(p(0,0), p(1,1), p(2,2), PASS));
        ReviewTree t = new ReviewTree(original);
        check(t.sgf("W+R").equals(original.sgf("W+R")), "unchanged SGF without variations");
        check(t.play(t.root(), p(0,0)) == t.main(1), "reuse original child");
        ReviewTree.Node alt = t.play(t.main(1), p(2,1));
        ReviewTree.Node branch2 = t.play(t.main(1), p(3,1));
        ReviewTree.Node nested1 = t.play(alt, p(4,2));
        ReviewTree.Node nested2 = t.play(alt, PASS);
        check(t.play(t.main(1), alt.point) == alt, "deduplicate user move");
        check(alt.record().size() == 2 && alt.record().last(2) == alt.point, "exact branch prefix");
        check(t.main(2).record() == original && original.last(2) == p(1,1), "original unchanged");
        check(nested1.position()[p(4,2)] == 'X' && nested1.position()[p(2,1)] == 'O', "turn color");
        check(Arrays.equals(alt.position(), nested2.position()), "pass retains board");
        char[] copied = nested1.position(); copied[p(4,2)] = '.';
        check(nested1.position()[p(4,2)] == 'X', "node board not exposed");
        check(t.sgf("W+R").endsWith("RE[W+R];B[aa](;W[bb];B[cc];W[])(;W[cb](;B[ec])(;B[]))(;W[db]))\n"),
            "main-first nested FF[4] output with empty pass");
        ReviewTree restored = ReviewTree.restore(original, t.serialize());
        check(restored.sgf().equals(t.sgf()), "SGF round-trip through stored model");
        check(restored.node(nested2.id).parent.id == alt.id, "stable restored node ids");
        check(!restored.delete(restored.main(1)), "cannot delete original line");
        ReviewTree.Node a = restored.node(alt.id);
        check(restored.delete(a) && restored.node(nested1.id) == null, "delete entire user subtree");
        rejects(() -> restored.play(a, p(4,4)), "deleted node cannot accept moves");
        check(restored.node(branch2.id) != null, "deletion leaves a sibling");
        ReviewTree afterDelete = ReviewTree.restore(original, restored.serialize());
        check(afterDelete.play(afterDelete.main(1), p(5,1)).id > nested2.id, "deleted ids not reused");
        rejects(() -> ReviewTree.restore(new GameRecord(Collections.emptyList()), t.serialize()), "wrong game rejected");
        rejects(() -> ReviewTree.restore(original, t.serialize() + "999,998,9\n"), "unknown parent rejected");
        rejects(() -> t.play(t.root(), PASS + 1), "outside the board rejected");
        rejects(() -> t.play(alt, p(0,0)), "occupied intersection rejected");

        ReviewTree suicide = new ReviewTree(new GameRecord(Arrays.asList(PASS, p(1,0), PASS, p(0,1))));
        rejects(() -> suicide.play(suicide.main(4),p(0,0)), "suicide rejected");

        GameRecord beforeKo = new GameRecord(Arrays.asList(p(0,1),p(1,1),p(1,0),p(0,2),
            p(2,1),p(2,2),p(18,18),p(1,3)));
        ReviewTree ko = new ReviewTree(beforeKo);
        ReviewTree.Node capture = ko.play(ko.main(8),p(1,2));
        check(capture.position()[p(1,1)] == '.', "captured stone was removed");
        rejects(() -> ko.play(capture,p(1,1)), "immediate recapture blocked");
        ReviewTree.Node passes = ko.play(ko.play(capture,PASS),PASS);
        check(ko.play(passes,p(1,1)).position()[p(1,2)] == '.', "simple ko no longer applies after passes");
        ReviewTree.Node threat = ko.play(capture,p(17,18));
        ReviewTree.Node recapture = ko.play(ko.play(threat,PASS),p(1,1));
        check(recapture.position()[p(1,2)] == '.', "recapture allowed after board changed");
        check(ReviewTree.restore(beforeKo,ko.serialize()).sgf().equals(ko.sgf()), "ko branches round-trip");

        ReviewTree positional = new ReviewTree(beforeKo, ReviewTree.KoRule.POSITIONAL);
        ReviewTree.Node pc = positional.play(positional.main(8),p(1,2));
        ReviewTree.Node pp = positional.play(positional.play(pc,PASS),PASS);
        rejects(() -> positional.play(pp,p(1,1)), "optional positional superko persists after passes");
        check(positional.sgf().contains("RU[Chinese-OGS]"), "optional positional preset in SGF");
        rejects(() -> ReviewTree.restore(beforeKo,positional.serialize()), "wrong ko rule rejected on restore");
        check(ReviewTree.restore(beforeKo,positional.serialize(),ReviewTree.KoRule.POSITIONAL)
            .sgf().equals(positional.sgf()), "positional tree restores under matching rule");
        System.out.println("ReviewTreeTest passed");
    }
}
