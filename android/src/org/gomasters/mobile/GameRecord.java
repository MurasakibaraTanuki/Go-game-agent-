package org.gomasters.mobile;

import java.util.*;

/** Immutable snapshot of an already engine-validated, alternating game. The pass is the number after the last point. */
final class GameRecord {
    static final int SIZE = 19, PASS = SIZE * SIZE;
    private final List<Integer> moves;
    final double komi;
    final GameRules rules;
    /** Lines of the board: 19, or 9 in some games of the novel. */
    final int lines;
    final int pass;
    private final List<char[]> positions = new ArrayList<>();

    GameRecord(List<Integer> history) {
        this(history,7.5);
    }

    GameRecord(List<Integer> history,double komi) {this(history,komi,GameRules.CHINESE);}

    GameRecord(List<Integer> history,double komi,GameRules rules) {this(history,komi,rules,SIZE);}

    GameRecord(List<Integer> history,double komi,GameRules rules,int lines) {
        this.komi=komi;this.rules=rules;this.lines=lines;pass=lines*lines;
        moves = Collections.unmodifiableList(new ArrayList<>(history));
        char[] board = new char[pass];
        Arrays.fill(board, '.');
        positions.add(board.clone());
        for (int ply = 0; ply < moves.size(); ply++) {
            int point = moves.get(ply);
            if (point != pass) {
                char color = (ply & 1) == 0 ? 'X' : 'O';
                applyStone(board,lines,point,color);
            }
            positions.add(board.clone());
        }
    }

    /** Separate hypothetical record; the played game remains immutable. */
    GameRecord variation(int turn,List<Integer> continuation) {
        if(turn<0||turn>size())throw new IllegalArgumentException("Invalid variation root");
        List<Integer> branch=new ArrayList<>(moves.subList(0,turn));
        branch.addAll(continuation);
        return new GameRecord(branch,komi,rules,lines);
    }

    int size() { return moves.size(); }
    int last(int ply) { return ply == 0 ? -1 : moves.get(ply - 1); }
    char[] position(int ply) { return positions.get(ply).clone(); }

    /** Both sets of rules use simple ko; passes are always legal. */
    GameRecord extend(int point) {
        GameRecord next=variation(size(),Collections.singletonList(point));
        if(point!=pass&&size()>0&&Arrays.equals(next.positions.get(next.size()),positions.get(size()-1)))
            throw new IllegalArgumentException("Повтор позиции (ко)");
        return next;
    }

    /** Position after a move, or an exception for an occupied point, suicide or simple ko.
     * "before" is the position one ply earlier. Neither argument is modified. */
    static char[] after(char[] position,char[] before,int point,char color) {
        if(point==position.length)return position;
        char[] next=position.clone();
        applyStone(next,(int)Math.sqrt(position.length),point,color);
        if(before!=null&&Arrays.equals(next,before))throw new IllegalArgumentException("Повтор позиции (ко)");
        return next;
    }

    static void applyStone(char[] board,int size,int point,char color) {
        if(point<0||point>=board.length||board[point]!='.')
            throw new IllegalArgumentException("Invalid move");
        char opponent=color=='X'?'O':'X';
        board[point]=color;
        for(int adjacent:neighbors(point,size)) {
            if(board[adjacent]!=opponent)continue;
            List<Integer> captured=groupWithoutLiberties(board,size,adjacent);
            if(captured!=null) for(int stone:captured) board[stone]='.';
        }
        if(groupWithoutLiberties(board,size,point)!=null) {
            board[point]='.';
            throw new IllegalArgumentException("Suicide");
        }
    }

    static int[] neighbors(int p,int size) {
        int[] result = new int[4];
        int n = 0;
        if (p % size > 0) result[n++] = p - 1;
        if (p % size < size - 1) result[n++] = p + 1;
        if (p >= size) result[n++] = p - size;
        if (p < size*size - size) result[n++] = p + size;
        return Arrays.copyOf(result, n);
    }

    /** Null means a liberty exists. No independent ko/superko validation:
     * only the accepted GTP move history is used, not imported SGF. */
    private static List<Integer> groupWithoutLiberties(char[] board,int size,int start) {
        List<Integer> group = new ArrayList<>();
        boolean[] seen = new boolean[board.length];
        char color = board[start];
        group.add(start);
        seen[start] = true;
        for (int i = 0; i < group.size(); i++) {
            for (int q : neighbors(group.get(i),size)) {
                if (board[q] == '.') return null;
                if (!seen[q] && board[q] == color) {
                    seen[q] = true;
                    group.add(q);
                }
            }
        }
        return group;
    }

    /** FF[4] SGF: origin at top left, passes are empty, no invented result. */
    String sgf() { return sgf(null); }
    String sgf(String result) {
        if(result!=null&&!result.matches("(?:[BW]\\+(?:[RT]|[0-9]+(?:\\.[0-9]+)?)|0)"))
            throw new IllegalArgumentException("Unsupported result");
        StringBuilder out = new StringBuilder("(;GM[1]FF[4]CA[UTF-8]AP[Koyo Go:0.2]SZ[").append(lines).append("]RU[").append(rules.sgf).append("]KM[")
            .append(komi).append(']');
        if(result!=null)out.append("RE[").append(result).append(']');
        for (int i = 0; i < moves.size(); i++) {
            int p = moves.get(i);
            out.append((i & 1) == 0 ? ";B[" : ";W[");
            if (p != pass) out.append((char)('a' + p % lines)).append((char)('a' + p / lines));
            out.append(']');
        }
        return out.append(")\n").toString();
    }
}
