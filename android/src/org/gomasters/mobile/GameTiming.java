package org.gomasters.mobile;

import java.util.Random;

/** The same clock and response policy are used for new and resumed games. */
final class GameTiming {
    static final int PERIOD_SECONDS = 30;
    static final int PERIODS = 5;
    /** Just enough for the player's own stone to register before the reply. */
    static final long QUICK_REPLY = 450;

    private GameTiming() {}

    static long remaining(long main, long mainUsed, int periods, long periodLength, long turnUsed) {
        if (main == 0) return Long.MAX_VALUE;
        return Math.max(0, main - mainUsed + periods * periodLength - turnUsed);
    }

    static int spentPeriods(long main, long mainUsed, long periodLength, long turnUsed) {
        if (main == 0) return 0;
        long overtime = Math.max(0, turnUsed - Math.max(0, main - mainUsed));
        return overtime == 0 ? 0 : (int) ((overtime - 1) / periodLength);
    }

    static long manualDelay(int pace) {
        return pace==1?2_000:pace==2?5_000:0;
    }

    static long response(Random random, boolean difficult, int played, long budget,
                         long elapsed, long available, boolean adaptive, long extraDelay) {
        long minimum = difficult ? 3_500 + random.nextInt(4_001) : 1_000 + random.nextInt(2_001);
        if(!adaptive) {
            // Honor the pacing floor and let the clock adjudicate if even that cannot fit.
            return Math.max(minimum,Math.min(minimum+extraDelay,Math.max(0,available-400)));
        }
        if (budget == 0) return minimum;
        int remainingTurns = Math.max(1, (220 - played + 1) / 2);
        long outstanding = Math.max(0, budget * 4 / 5 - elapsed);
        double weight = difficult ? 1.9 : 0.65;
        long planned = Math.max(minimum, Math.round(outstanding * weight / remainingTurns));
        // Preserve the response floor in time trouble. The game clock flags an overdue move.
        return Math.max(minimum,Math.min(planned,Math.max(0,available-400)));
    }
}
