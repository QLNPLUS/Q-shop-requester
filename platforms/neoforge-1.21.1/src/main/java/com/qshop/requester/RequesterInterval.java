package com.qshop.requester;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Authoritative whole game ticks; unit conversions are presentation, never stored state. */
public final class RequesterInterval {
    public static final int TICKS_PER_SECOND = 20;
    public static final int MIN_TICKS = 1;
    public static final int MAX_TICKS = 20 * 60 * 60 * 24 * 7;
    public static final int DEFAULT_TICKS = 1200;

    private RequesterInterval() {}

    public static int clamp(long ticks) {
        return (int) Math.max(MIN_TICKS, Math.min(ticks, MAX_TICKS));
    }

    /** Whole seconds for Jade only, rounded up without overflowing at large tick counts. */
    public static int jadeSeconds(int ticks) {
        return ticks <= 0 ? 0 : 1 + (ticks - 1) / TICKS_PER_SECOND;
    }

    public static boolean jadeSubSecond(int configuredTicks) {
        return configuredTicks > 0 && configuredTicks < TICKS_PER_SECOND;
    }

    public static boolean jadeShowsCountdown(int configuredTicks, int remainingTicks) {
        return remainingTicks > 0 && !jadeSubSecond(configuredTicks);
    }

    public enum Unit {
        SECONDS("qshop_requester.unit.seconds", TICKS_PER_SECOND),
        MINUTES("qshop_requester.unit.minutes", 1200),
        HOURS("qshop_requester.unit.hours", 72000),
        GAME_DAYS("qshop_requester.unit.game_days", 24000),
        TICKS("qshop_requester.unit.ticks", 1);

        private final String labelKey;
        private final BigDecimal factor;

        Unit(String labelKey, int ticksPerUnit) {
            this.labelKey = labelKey;
            this.factor = BigDecimal.valueOf(ticksPerUnit);
        }

        public String labelKey() { return labelKey; }
        public Unit next() { return values()[(ordinal() + 1) % values().length]; }

        public boolean accepts(String input) {
            // Also accept partial positive input while a player is editing.
            return input.length() <= 18 && input.matches(this == TICKS ? "\\d*" : "\\d*(?:\\.\\d{0,8})?");
        }

        /** A fixed 8 decimal places can recover a whole tick even in the largest unit (72000 ticks). */
        public String format(long ticks) {
            return BigDecimal.valueOf(Math.max(0, ticks)).divide(factor, 8, RoundingMode.HALF_UP)
                    .stripTrailingZeros().toPlainString();
        }

        /** Null means incomplete input. Non-tick units settle to the nearest whole tick. */
        public Integer parse(String input) {
            if (input.isEmpty() || input.equals(".") || !accepts(input)) return null;
            BigDecimal ticks = new BigDecimal(input).multiply(factor);
            return ticks.compareTo(BigDecimal.valueOf(MAX_TICKS)) >= 0 ? MAX_TICKS
                    : clamp(ticks.setScale(0, RoundingMode.HALF_UP).longValueExact());
        }
    }
}
