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

    GoEngine(File executable, File dir, String config, String main, String human) throws IOException {
        process = new ProcessBuilder(executable.getAbsolutePath(), "gtp", "-config", config,
                "-model", main, "-human-model", human,
                "-override-config", "numEigenThreadsPerModel=" + threads(Runtime.getRuntime().availableProcessors())).directory(dir)
                .redirectError(new File(dir, "engine.log")).start();
        input = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        output = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.US_ASCII));
    }

    /** Half of the cores: the fast cluster on common phones, two threads on small devices. */
    static int threads(int cores) { return Math.max(1, Math.min(4, cores / 2)); }

    void awaitReady() throws IOException {
        command("protocol_version");
    }

    void initialize(String rank,double komi) throws IOException {
        if (!rank.matches("([1-9]|1[0-9]|20)k|[1-9]d")) throw new IOException("Недопустимый ранг");
        command("boardsize 19");
        command("clear_board");
        cachedPolicy=null;
        command("kata-set-rules chinese");
        command("komi " + komi);
        command("kata-set-param humanSLProfile rank_" + rank);
        tolerance = tolerance(rank);
    }

    private String command(String cmd) throws IOException {
        int id = ++serial;
        ScheduledFuture<?> timeout;
        try {
            timeout = timer.schedule(process::destroyForcibly, 90, TimeUnit.SECONDS);
        } catch (RejectedExecutionException ex) {
            throw new IOException("Сеанс Юки закрыт", ex);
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
                    throw new IOException("Юки: " + msg.substring(0, Math.min(140, msg.length())));
                }
                if (reply.length() + line.length() > 131072) throw new IOException("Слишком большой ответ Юки");
                reply.append(line).append('\n');
            }
            throw new IOException("Связь с Юки прервалась");
        } finally {
            timeout.cancel(false);
        }
    }

    static String vertex(int point) {
        if (point == PASS) return "pass";
        if (point < 0 || point >= PASS) throw new IllegalArgumentException("Invalid point");
        return COLS.substring(point % SIZE, point % SIZE + 1) + (SIZE - point / SIZE);
    }

    private double[] policy() throws IOException {
        if (cachedPolicy != null) return cachedPolicy;
        List<String> fields = Arrays.asList(command("kata-raw-human-nn 0").split("\\s+"));
        int grid = fields.indexOf("policy"), pass = fields.indexOf("policyPass");
        if (grid < 0 || pass < 0 || grid + PASS >= fields.size() || pass + 1 >= fields.size())
            throw new IOException("Неполный humanPolicy");
        double[] values = new double[PASS+1];
        for (int i = 0; i <= PASS; i++) {
            String field = fields.get(i == PASS ? pass+1 : grid+1+i);
            values[i] = field.equalsIgnoreCase("nan") ? -1 : Double.parseDouble(field);
            if (Double.isInfinite(values[i])) throw new IOException("Некорректный humanPolicy");
        }
        cachedPolicy = values;
        return values;
    }

    /** A move less likely than this part of the best one is noise of the network, not a habit of the rank. */
    static final double RARE = .05;
    private static final int TRIES = 4;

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
        for (int i = 0; i <= PASS; i++) if (weights[i] < best * RARE) weights[i] = 0;
        int move = sample(weights);
        if (move == PASS || Double.isInfinite(tolerance)) return move;
        double before = evaluate().whiteLead, least = Double.POSITIVE_INFINITY;
        int safest = move;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            if (attempt > 0) {
                double left = 0;
                for (double p : weights) left += Math.max(0, p);
                if (left <= 0) break;
                move = sample(weights);
                if (move == PASS) break;
            }
            double after;
            command("play " + ((ply & 1) == 0 ? "B " : "W ") + vertex(move));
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
        int last = PASS;
        for (int i = 0; i <= PASS; i++) {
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
        command("play " + ((ply & 1) == 0 ? "B " : "W ") + vertex(point));
        cachedPolicy = null;
    }

    String score() throws IOException { return command("final_score"); }

    Evaluation evaluate() throws IOException {return Evaluation.parse(command("kata-raw-nn 0"));}

    static final class Evaluation {
        final double whiteLead,whiteWin,blackWin;
        Evaluation(double whiteLead,double whiteWin,double blackWin) {
            this.whiteLead=whiteLead;this.whiteWin=whiteWin;this.blackWin=blackWin;
        }
        static Evaluation parse(String response) throws IOException {
            List<String> fields=Arrays.asList(response.split("\\s+"));
            double win=value(fields,"whiteWin"),loss=value(fields,"whiteLoss");
            if(win<0||win>1||loss<0||loss>1||win+loss>1.00001)throw new IOException("Некорректный баланс Юки");
            return new Evaluation(value(fields,"whiteLead"),win,loss);
        }
        private static double value(List<String> fields,String name) throws IOException {
            int index=fields.indexOf(name);
            if(index<0||index+1>=fields.size())throw new IOException("Неполная оценка Юки");
            try {
                double parsed=Double.parseDouble(fields.get(index+1));
                if(Double.isFinite(parsed))return parsed;
            } catch(NumberFormatException ignored) {}
            throw new IOException("Некорректная оценка Юки");
        }
    }

    public void close() {
        process.destroyForcibly();
        timer.shutdownNow();
    }
}
