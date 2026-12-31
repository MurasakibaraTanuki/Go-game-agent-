package org.gomasters.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Serialized local KataGo GTP session. close() may also be called from the UI. */
final class GoEngine implements AutoCloseable {
    static final int SIZE = 19, PASS = 361;
    static final String COLS = "ABCDEFGHJKLMNOPQRST";
    private final Random random = new Random();
    private final Process process;
    private final BufferedReader input;
    private final BufferedWriter output;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private int serial;
    private double[] cachedPolicy;
    private double tolerance;
    private GameRules rules = GameRules.CHINESE;
    private final int size, pass;

    GoEngine(File executable, File dir, String config, String main, String human) throws IOException {
        this(executable, dir, config, main, human, SIZE);
    }

    /** The networks are loaded for one size of the board, so a session keeps it. */
    GoEngine(File executable, File dir, String config, String main, String human, int size) throws IOException {
        this.size = size; pass = size * size;
        process = new ProcessBuilder(executable.getAbsolutePath(), "gtp", "-config", config,
                "-model", main, "-human-model", human,
                "-override-config", "numEigenThreadsPerModel=" + threads(Runtime.getRuntime().availableProcessors()) +
                (size == SIZE ? "" : ",defaultBoardSize=" + size)).directory(dir)
                .redirectError(new File(dir, "engine.log")).start();
        input = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        output = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.US_ASCII));
    }

    /** Half of the cores: the fast cluster on common phones, two threads on small devices. */
    static int threads(int cores) { return Math.max(1, Math.min(4, cores / 2)); }

    void awaitReady() throws IOException {
        command("protocol_version");
    }

    void initialize(String rank,double komi,GameRules rules) throws IOException {
        command("boardsize " + size);
        command("clear_board");
        cachedPolicy = null;
        this.rules = rules;
        command("kata-set-rules " + rules.engine);
        command("komi " + komi);
        strength(rank);
    }

    private String strength = "";

    /** Players of different ranks take turns in a pair game. */
    void strength(String rank) throws IOException {
        if (rank.equals(strength)) return;
        if (!rank.matches("([1-9]|1[0-9]|20)k|[1-9]d")) throw new IOException("Недопустимый ранг");
        command("kata-set-param humanSLProfile rank_" + rank);
        strength = rank;
        cachedPolicy = null;
        tolerance = tolerance(rank);
    }

    private String command(String cmd) throws IOException {
        int id = ++serial;
        ScheduledFuture<?> timeout;
        try {
            timeout = timer.schedule(process::destroyForcibly, 90, TimeUnit.SECONDS);
        } catch (RejectedExecutionException ex) {
            throw new IOException("Сеанс Сёко закрыт", ex);
        }
        try {
            output.write(id + " " + cmd + "\n");
            output.flush();
            StringBuilder reply = new StringBuilder();
            for (String line; (line = input.readLine()) != null;) {
                if (line.isEmpty()) {
                    if (reply.length() == 0) continue;
                    String msg = reply.toString().trim();
                    String prefix = "=" + id;
                    if (msg.equals(prefix)) return "";
                    if (msg.startsWith(prefix + " ") || msg.startsWith(prefix + "\n"))
                        return msg.substring(prefix.length()).trim();
                    throw new IOException("Сёко: " + msg.substring(0, Math.min(140, msg.length())));
                }
                if (reply.length() + line.length() > 131072) throw new IOException("Слишком большой ответ Сёко");
                reply.append(line).append('\n');
            }
            throw new IOException("Связь с Сёко прервалась");
        } finally {
            timeout.cancel(false);
        }
    }

    static String vertex(int point) {return vertex(point, SIZE);}

    static String vertex(int point, int size) {
        if (point == size * size) return "pass";
        if (point < 0 || point > size * size) throw new IllegalArgumentException("Invalid point");
        return COLS.charAt(point % size) + Integer.toString(size - point / size);
    }

    static int point(String vertex) throws IOException {return point(vertex, SIZE);}

    static int point(String vertex, int size) throws IOException {
        if ("pass".equalsIgnoreCase(vertex)) return size * size;
        if (vertex.matches("[A-HJ-T](?:[1-9]|1[0-9])")) {
            int column = COLS.indexOf(vertex.charAt(0)), row = size - Integer.parseInt(vertex.substring(1));
            if (column < size && row >= 0) return row * size + column;
        }
        throw new IOException("Неизвестная координата Сёко");
    }

    private double[] policy() throws IOException {
        if (cachedPolicy != null) return cachedPolicy;
        List<String> fields = Arrays.asList(command("kata-raw-human-nn 0").split("\\s+"));
        double[] values = policy(fields, pass);
        cachedPolicy = values;
        return values;
    }

    /** All points and the pass. Points that are not allowed are negative. */
    static double[] policy(List<String> fields) throws IOException {return policy(fields, PASS);}

    static double[] policy(List<String> fields, int points) throws IOException {
        int grid = fields.indexOf("policy"), pass = fields.indexOf("policyPass");
        if (grid < 0 || pass < 0 || grid + points >= fields.size() || pass + 1 >= fields.size())
            throw new IOException("Неполный список ходов");
        double[] values = new double[points+1];
        for (int i = 0; i <= points; i++) {
            String field = fields.get(i == points ? pass+1 : grid+1+i);
            values[i] = field.equalsIgnoreCase("nan") ? -1 : Double.parseDouble(field);
            if (Double.isInfinite(values[i])) throw new IOException("Некорректный список ходов");
        }
        return values;
    }

    /** A move less likely than this part of the best one is noise of the network, not a habit of the rank. */
    static final double RARE = .05;
    private static final int TRIES = 4;

    /** Before this move a game is not checked for its end. A smaller board is filled sooner. */
    static final int ENDGAME = 100;

    /**
     * Nothing is left to play: neutral points are filled and no group needs a defence. Moves inside one's own
     * territory cost nothing by the Chinese rules, so the human network goes on filling it. By the Japanese ones
     * they lose a point, therefore the stronger network is always asked by them: a pass becomes its first choice
     * as soon as the last neutral point is taken.
     */
    private boolean settled() throws IOException {
        boolean change = rules != GameRules.JAPANESE;
        if (change) command("kata-set-rules " + GameRules.JAPANESE.engine);
        try { return passIsBest(policy(Arrays.asList(command("kata-raw-nn 0").split("\\s+")), pass)); }
        finally { if (change) command("kata-set-rules " + rules.engine); }
    }

    static boolean passIsBest(double[] policy) {
        for (double other : policy) if (other > policy[policy.length - 1]) return false;
        return true;
    }

    /** Points a player of the rank does not give away with one move. Beginners may lose anything. */
    static double tolerance(String rank) {
        int level = Integer.parseInt(rank.substring(0, rank.length() - 1));
        if (rank.endsWith("d")) return 8;
        return level <= 5 ? 12 : level <= 10 ? 18 : level <= 15 ? 30 : Double.POSITIVE_INFINITY;
    }

    /**
     * A move in the manner of the rank. The human network answers at a glance, without reading: a slip that
     * the stronger network sees at once, such as a group left in atari, is replaced by another likely move.
     */
    int choose(int ply) throws IOException {
        double[] weights = policy().clone();
        double best = 0;
        for (double p : weights) best = Math.max(best, p);
        for (int i = 0; i <= pass; i++) if (weights[i] < best * RARE) weights[i] = 0;
        if ((ply >= ENDGAME * pass / PASS || weights[pass] > 0) && settled()) return pass;
        // An early pass would end a game with open borders.
        weights[pass] = 0;
        double any = 0;
        for (double p : weights) any = Math.max(any, p);
        if (any == 0) return pass;
        int move = sample(weights);
        if (Double.isInfinite(tolerance)) return move;
        double before = evaluate().whiteLead, least = Double.POSITIVE_INFINITY;
        int safest = move;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            if (attempt > 0) {
                double left = 0;
                for (double p : weights) left += Math.max(0, p);
                if (left <= 0) break;
                move = sample(weights);
            }
            double after;
            command("play " + ((ply & 1) == 0 ? "B " : "W ") + vertex(move, size));
            try { after = evaluate().whiteLead; }
            finally { command("undo"); }
            double loss = (ply & 1) == 0 ? after - before : before - after;
            if (loss <= tolerance) return move;
            if (loss < least) { least = loss; safest = move; }
            weights[move] = 0;
        }
        return safest;
    }

    private int sample(double[] weights) throws IOException {
        double total = 0;
        for (double p : weights) if (p > 0) total += p;
        if (!(total > 0)) throw new IOException("Модель не предложила ход");
        double threshold = random.nextDouble() * total;
        int last = pass;
        for (int i = 0; i <= pass; i++) {
            if (weights[i] <= 0) continue;
            last = i;
            threshold -= weights[i];
            if (threshold < 0) return i;
        }
        return last;
    }

    boolean difficultPosition(int ply, char[] position) throws IOException {
        for (boolean liberty : BoardInsights.atari(position).liberties) if (liberty) return true;
        if (ply < 18) return false;
        double total = 0, first = 0, second = 0;
        for (double weight : policy()) {
            if (weight <= 0) continue;
            total += weight;
            if (weight > first) { second = first; first = weight; }
            else if (weight > second) second = weight;
        }
        return total > 0 && first / total < .45 && second >= first * .6;
    }

    void play(int ply, int point) throws IOException {
        command("play " + ((ply & 1) == 0 ? "B " : "W ") + vertex(point, size));
        cachedPolicy = null;
    }

    /** The network only tells which stones are dead, the points are counted exactly. */
    String score(List<Integer> moves, double komi) throws IOException {
        return Counting.result(new GameRecord(moves, komi, rules, size), stones("dead"), stones("seki"));
    }

    private Set<Integer> stones(String status) throws IOException {
        Set<Integer> points = new HashSet<>();
        for (String vertex : command("final_status_list " + status).split("\\s+"))
            if (!vertex.isEmpty()) points.add(point(vertex, size));
        return points;
    }

    Evaluation evaluate() throws IOException {return Evaluation.parse(command("kata-raw-nn 0"));}

    static final class Evaluation {
        final double whiteLead,whiteWin,blackWin;
        Evaluation(double whiteLead,double whiteWin,double blackWin) {
            this.whiteLead=whiteLead;this.whiteWin=whiteWin;this.blackWin=blackWin;
        }
        static Evaluation parse(String response) throws IOException {
            List<String> fields=Arrays.asList(response.split("\\s+"));
            double win=value(fields,"whiteWin"),loss=value(fields,"whiteLoss");
            if(win<0||win>1||loss<0||loss>1||win+loss>1.00001)throw new IOException("Некорректный баланс Сёко");
            return new Evaluation(value(fields,"whiteLead"),win,loss);
        }
        private static double value(List<String> fields,String name) throws IOException {
            int index=fields.indexOf(name);
            if(index<0||index+1>=fields.size())throw new IOException("Неполная оценка Сёко");
            try {
                double parsed=Double.parseDouble(fields.get(index+1));
                if(Double.isFinite(parsed))return parsed;
            } catch(NumberFormatException ignored) {}
            throw new IOException("Некорректная оценка Сёко");
        }
    }

    public void close() {
        process.destroyForcibly();
        timer.shutdownNow();
    }
}
