package com.qshop.requester;

import static com.qshop.requester.RequesterAutomation.*;

public final class RequesterAutomationAcceptance {
    public static void main(String[] args) {
        eq(cycle(300, -1, 21), new Cycle(321, false));
        eq(cycle(320, 321, 21), new Cycle(321, false));
        eq(cycle(321, 321, 21), new Cycle(342, true));
        eq(cycle(400, 342, 21), new Cycle(421, true));
        eq(cycle(421, 421, 1), new Cycle(422, true));
        eq(cycle(421, 421, 0), new Cycle(422, true));
        eq(cycle(Long.MAX_VALUE, Long.MAX_VALUE, 21), new Cycle(Long.MAX_VALUE, true));
        eq(capUnits(1, 0, 10), 1);
        eq(capUnits(1, -1, 10), 1);
        eq(capUnits(2, 4, 3), 1);
        eq(capUnits(1, 4, 4), 0);
        eq(capUnits(1, 4, Integer.MAX_VALUE), 0);
        eq(capUnits(1, 4, Integer.MIN_VALUE), 1);
        System.out.println("Requester automation contract passed: 13 checks");
    }

    private static void eq(Object actual, Object expected) {
        if (!actual.equals(expected)) throw new AssertionError(actual + " != " + expected);
    }
}
