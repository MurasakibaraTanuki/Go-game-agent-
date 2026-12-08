package org.gomasters.mobile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Offline review tree for the app's alternating 19x19 Chinese-rules game.
 * The engine-validated original line is immutable; alternate moves are checked locally.
 * Mutate only on the UI thread. Node.record() returns an immutable engine snapshot. */
final class ReviewTree {
    enum KoRule { SIMPLE, POSITIONAL }

    static final class Node {
        final Node parent;
        final int id, point, ply;
        final boolean mainLine;
        private final ReviewTree tree;
        private final char[] board;
        private final int boardHash;
        private final List<Node> children = new ArrayList<>();

        private Node(ReviewTree tree, Node parent, int id, int point, boolean mainLine, char[] board) {
            this.tree = tree;
            this.parent = parent;
            this.id = id;
            this.point = point;
            this.ply = parent == null ? 0 : parent.ply + 1;
            this.mainLine = mainLine;
            this.board = board;
            this.boardHash = Arrays.hashCode(board);
        }

        List<Node> children() { return Collections.unmodifiableList(new ArrayList<>(children)); }
        char[] position() { return board.clone(); }
        GameRecord record() {
            if (mainLine) return tree.original;
            // Assemble only this branch prefix. The engine never sees a later main-line move.
            List<Integer> continuation = new ArrayList<>();
            Node ancestor = this;
            while (!ancestor.mainLine) {
                continuation.add(ancestor.point);
                ancestor = ancestor.parent;
            }
            Collections.reverse(continuation);
            return tree.original.variation(ancestor.ply, continuation);
        }
    }

    private final GameRecord original;
    private final String gameKey;
    private final KoRule koRule;
    private final List<Node> main = new ArrayList<>();
    // Parent nodes are always inserted before their children, including after reload.
    private final Map<Integer, Node> nodes = new LinkedHashMap<>();
    private int nextId;

    ReviewTree(GameRecord original) { this(original, KoRule.SIMPLE); }

    ReviewTree(GameRecord original, KoRule koRule) {
        this.original = Objects.requireNonNull(original);
        this.koRule = Objects.requireNonNull(koRule);
        this.gameKey = keyOf(original, koRule);
        Node parent = null;
        for (int ply = 0; ply <= original.size(); ply++) {
            Node n = new Node(this, parent, ply, original.last(ply), true, original.position(ply));
            nodes.put(ply, n);
            main.add(n);
            if (parent != null) parent.children.add(n);
            parent = n;
        }
        nextId = main.size();
    }

    Node main(int ply) { return main.get(ply); }
    Node root() { return main(0); }
    /** Resolve an identifier persisted by the UI. Deleted and unknown nodes return null. */
    Node node(int id) { return nodes.get(id); }
    String gameKey() { return gameKey; }

    /** A matching child is navigated to without adding a duplicate. Otherwise apply
     * captures and suicide checks and then enforce the selected ko rule.
     * The app's KataGo "chinese" preset uses simple ko. Future records from a
     * positional-superko preset instead check the full selected ancestry.
     * Passes are exempt, and review may continue after two passes. */
    Node play(Node parent, int point) {
        requireAttached(parent);
        Node child = childFor(parent, point);
        return child != null ? child : append(parent, nextId, point);
    }

    private static Node childFor(Node parent, int point) {
        for (Node child : parent.children) if (child.point == point) return child;
        return null;
    }

    private Node append(Node parent, int id, int point) {
        if (id < main.size() || id >= Integer.MAX_VALUE || nodes.containsKey(id))
            throw new IllegalArgumentException("Invalid variation identifier");
        if (point < 0 || point > GameRecord.PASS)
            throw new IllegalArgumentException("Move outside the board");
        char[] board = parent.board;
        if (point != GameRecord.PASS) {
            GameRecord trial = parent.record().variation(parent.ply, Collections.singletonList(point));
            board = trial.position(parent.ply + 1);
            int hash = Arrays.hashCode(board);
            if (koRule == KoRule.SIMPLE) {
                Node beforePreviousMove = parent.parent;
                if (repeats(beforePreviousMove, board, hash))
                    throw new IllegalArgumentException("Ko: move repeats the previous board");
            } else {
                for (Node prev = parent; prev != null; prev = prev.parent) {
                    if (repeats(prev, board, hash))
                        throw new IllegalArgumentException("Superko: move repeats a position");
                }
            }
        }
        Node child = new Node(this, parent, id, point, false, board);
        parent.children.add(child);
        nodes.put(id, child);
        nextId = Math.max(nextId, id + 1);
        return child;
    }

    private static boolean repeats(Node n, char[] board, int hash) {
        return n != null && n.boardHash == hash && Arrays.equals(n.board, board);
    }

    boolean delete(Node branch) {
        requireAttached(branch);
        if (branch.mainLine) return false;
        branch.parent.children.remove(branch);
        Deque<Node> pending = new ArrayDeque<>();
        pending.push(branch);
        while (!pending.isEmpty()) {
            Node n = pending.pop();
            nodes.remove(n.id);
            pending.addAll(n.children);
        }
        return true;
    }

    private void requireAttached(Node n) {
        if (n == null || n.tree != this || nodes.get(n.id) != n)
            throw new IllegalArgumentException("Detached review position");
    }

    /** Stores only additional nodes, in parent-before-child order. */
    String serialize() {
        StringBuilder out = new StringBuilder("RT1 ").append(gameKey).append(' ')
            .append(nextId).append('\n');
        for (Node n : nodes.values()) if (!n.mainLine) {
            out.append(n.id).append(',').append(n.parent.id).append(',').append(n.point).append('\n');
        }
        return out.toString();
    }

    /** Rebuilds the exact original, rejecting data for another game or malformed branches. */
    static ReviewTree restore(GameRecord original, String saved) {
        return restore(original, saved, KoRule.SIMPLE);
    }

    static ReviewTree restore(GameRecord original, String saved, KoRule koRule) {
        ReviewTree tree = new ReviewTree(original, koRule);
        if (saved == null || saved.isEmpty()) return tree;
        String[] lines = saved.split("\n");
        if (lines.length == 0) throw new IllegalArgumentException("Missing review tree header");
        String[] header = lines[0].split(" ");
        if (header.length != 3 || !header[0].equals("RT1") || !header[1].equals(tree.gameKey))
            throw new IllegalArgumentException("Review tree does not match the original game");
        int savedNext = Integer.parseInt(header[2]);
        for (int i = 1; i < lines.length; i++) {
            String[] row = lines[i].split(",", -1);
            if (row.length != 3) throw new IllegalArgumentException("Invalid review tree row");
            int id = Integer.parseInt(row[0]);
            Node parent = tree.node(Integer.parseInt(row[1]));
            int point = Integer.parseInt(row[2]);
            if (parent == null || childFor(parent, point) != null)
                throw new IllegalArgumentException("Invalid or duplicate review continuation");
            tree.append(parent, id, point);
        }
        if (savedNext < tree.nextId)
            throw new IllegalArgumentException("Invalid review tree next identifier");
        tree.nextId = savedNext;
        return tree;
    }

    String sgf() { return sgf(null); }
    String sgf(String result) {
        // Reuse canonical SGF game metadata, including original resignation result.
        String source = original.sgf(result);
        if (koRule == KoRule.POSITIONAL) source = source.replace("RU[Chinese]", "RU[Chinese-OGS]");
        int cut = source.indexOf(';', 2);
        if (cut < 0) cut = source.lastIndexOf(')');
        StringBuilder out = new StringBuilder(source.substring(0, cut));
        // Iterative traversal keeps large games and deeply nested reviews stack-safe.
        Deque<Object> pending = new ArrayDeque<>();
        pending.push(")\n");
        pushChildren(root(), pending);
        while (!pending.isEmpty()) {
            Object event = pending.pop();
            if (event instanceof String) {
                out.append((String) event);
                continue;
            }
            Node n = (Node) event;
            out.append((n.ply & 1) != 0 ? ";B[" : ";W[");
            if (n.point != GameRecord.PASS)
                out.append((char) ('a' + n.point % GameRecord.SIZE))
                    .append((char) ('a' + n.point / GameRecord.SIZE));
            out.append(']');
            pushChildren(n, pending);
        }
        return out.toString();
    }

    private static void pushChildren(Node n, Deque<Object> pending) {
        int count = n.children.size();
        if (count == 1) pending.push(n.children.get(0));
        if (count > 1) for (int i = count - 1; i >= 0; i--) {
            pending.push(")");
            pending.push(n.children.get(i));
            pending.push("(");
        }
    }

    private static String keyOf(GameRecord original, KoRule koRule) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                .digest((koRule.name() + ":" + original.sgf()).getBytes(StandardCharsets.UTF_8));
            char[] digits = "0123456789abcdef".toCharArray();
            StringBuilder out = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) out.append(digits[(b & 255) >>> 4]).append(digits[b & 15]);
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
