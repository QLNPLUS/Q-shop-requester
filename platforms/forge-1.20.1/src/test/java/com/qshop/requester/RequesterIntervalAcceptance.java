package com.qshop.requester;

import static com.qshop.requester.RequesterInterval.*;

public final class RequesterIntervalAcceptance {
    private static int checks;

    public static void main(String[] args) {
        eq(MIN_TICKS, 1);
        eq(TICKS_PER_SECOND, 20);
        eq(clamp(Long.MIN_VALUE), 1);
        eq(clamp(0), 1);
        eq(clamp(1), 1);
        eq(clamp(19), 19);
        eq(clamp(20), 20);
        eq(clamp(21), 21);
        eq(clamp(Long.MAX_VALUE), MAX_TICKS);
        eq(Unit.TICKS.parse("-2"), null);
        eq(Unit.TICKS.parse("0"), 1);
        eq(Unit.TICKS.parse("1"), 1);
        eq(Unit.TICKS.parse("19"), 19);
        eq(Unit.TICKS.parse("20"), 20);
        eq(Unit.TICKS.parse("21"), 21);
        eq(Unit.TICKS.parse("999999999999999999"), MAX_TICKS);
        eq(Unit.TICKS.parse("21.1"), null);
        eq(Unit.TICKS.parse(""), null);
        eq(Unit.SECONDS.parse("."), null);
        eq(Unit.SECONDS.parse("1.024"), 20);
        eq(Unit.SECONDS.parse("1.025"), 21);
        eq(jadeSeconds(Integer.MIN_VALUE), 0);
        eq(jadeSeconds(0), 0);
        eq(jadeSeconds(1), 1);
        eq(jadeSeconds(19), 1);
        eq(jadeSeconds(20), 1);
        eq(jadeSeconds(21), 2);
        eq(jadeSeconds(39), 2);
        eq(jadeSeconds(40), 2);
        eq(jadeSeconds(DEFAULT_TICKS), 60);
        eq(jadeSeconds(Integer.MAX_VALUE), 107374183);
        eq(jadeSubSecond(0), false);
        eq(jadeSubSecond(1), true);
        eq(jadeSubSecond(19), true);
        eq(jadeSubSecond(20), false);
        eq(jadeSubSecond(21), false);
        eq(jadeShowsCountdown(1, 1), false);
        eq(jadeShowsCountdown(19, 21), false);
        eq(jadeShowsCountdown(20, 0), false);
        eq(jadeShowsCountdown(20, 1), true);
        eq(jadeShowsCountdown(21, 21), true);
        eq(Unit.SECONDS.format(21), "1.05");
        eq(Unit.SECONDS.format(1), "0.05");
        eq(Unit.SECONDS.format(20), "1");
        eq(Unit.SECONDS.format(1200), "60");
        eq(Unit.GAME_DAYS.format(21), "0.000875");
        eq(Unit.MINUTES.format(21), "0.0175");
        eq(Unit.HOURS.format(21), "0.00029167");
        var unit = Unit.SECONDS;
        for (int i = 0; i < Unit.values().length; ++i) {
            for (int ticks : new int[] {20, 21, 22, 23, 59, 1199, 1200, 71999, 220001, MAX_TICKS - 1, MAX_TICKS}) {
                eq(unit.parse(unit.format(ticks)), ticks);
            }
            for (int ticks = 1; ticks < 5000; ticks++) {
                eq(unit.parse(unit.format(ticks)), ticks);
            }
            unit = unit.next();
        }
        eq(unit, Unit.SECONDS);
        System.out.println("Requester interval acceptance passed: " + checks + " checks");
    }

    private static void eq(Object actual, Object expected) {
        checks++;
        if (!java.util.Objects.equals(actual, expected)) throw new AssertionError(actual + " != " + expected);
    }
}
