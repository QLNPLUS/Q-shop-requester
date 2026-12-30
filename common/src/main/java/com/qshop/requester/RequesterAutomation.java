package com.qshop.requester;

/** Side-effect-free order limits and cadence. A platform supplies live authority and settles at most once. */
public final class RequesterAutomation {
    public static final int UNITS_PER_CYCLE = 1;
    private RequesterAutomation() {}

    public static int capUnits(int units, int configuredLimit, int used) {
        if (configuredLimit <= 0) return Math.max(0, units);
        long remaining = (long) configuredLimit - Math.max(0, used);
        return (int) Math.min(Math.max(0, units), Math.max(0L, remaining));
    }

    public record Cycle(long nextTick, boolean due) {}

    /** Negative is an uninitialized legacy schedule. There is no per-tick catch-up loop. */
    public static Cycle cycle(long now, long nextTick, int configuredIntervalTicks) {
        boolean due = nextTick >= 0 && now >= nextTick;
        if (nextTick >= 0 && !due) return new Cycle(nextTick, false);
        int interval = RequesterInterval.clamp(configuredIntervalTicks);
        return new Cycle(now > Long.MAX_VALUE - interval ? Long.MAX_VALUE : now + interval, due);
    }
}
