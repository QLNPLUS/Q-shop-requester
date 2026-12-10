package com.qshop.requester;

import java.util.List;
import java.util.UUID;

public final class RequesterPickerRulesAcceptance {
    private static int count;

    private static void test(boolean condition) {
        if (!condition) throw new AssertionError("Requester picker case " + (count + 1));
        count++;
    }

    public static void main(String[] ignored) {
        String a = "0dba3482-1d66-48f3-a16d-010100000001";
        String b = "0dba3482-1d66-48f3-a16d-010100000002";
        test(RequesterPickerRules.uniqueIndex(List.of(a, b), x -> x, a) == 0);
        test(RequesterPickerRules.uniqueIndex(List.of(b, a), x -> x, a) == 1);
        test(RequesterPickerRules.uniqueIndex(List.of(b), x -> x, a) == -1);
        test(RequesterPickerRules.uniqueIndex(List.of(a, a), x -> x, a) == -1);
        test(RequesterPickerRules.uniqueIndex(List.of(a), x -> x, "invalid") == -1);
        String upper = a.toUpperCase(java.util.Locale.ROOT);
        test(!RequesterPickerRules.stableId(upper));
        test(a.equals(RequesterPickerRules.canonicalStoredId(upper)));
        test(RequesterPickerRules.uniqueIndex(List.of(b, upper), x -> x, a) == 1);
        test(RequesterPickerRules.uniqueIndex(List.of(a, upper), x -> x, a) == -1);
        test(RequesterPickerRules.uniqueIndex(List.of(upper), x -> x, upper) == -1);
        test(RequesterPickerRules.canonicalStoredId("1-1-1-1-1") == null);
        test(RequesterPickerRules.canonicalStoredId("x" + a.substring(1)) == null);
        test(RequesterPickerRules.canonicalStoredId(null) == null);
        UUID token = UUID.fromString(a), owner = UUID.fromString(b);
        test(RequesterPickerRules.sessionMatches(token, token, owner, owner, 40, 40));
        test(!RequesterPickerRules.sessionMatches(token, owner, owner, owner, 40, 40));
        test(!RequesterPickerRules.sessionMatches(token, token, owner, token, 40, 40));
        test(!RequesterPickerRules.sessionMatches(token, token, owner, owner, 41, 40));
        test(!RequesterPickerRules.sessionMatches(token, token, null, null, 0, 1));
        test(RequesterPickerRules.matchingMenu(1, 1, true, true, true, true));
        test(!RequesterPickerRules.matchingMenu(1, 2, true, true, true, true));
        test(!RequesterPickerRules.matchingMenu(1, 1, false, true, true, true));
        test(!RequesterPickerRules.matchingMenu(1, 1, true, false, true, true));
        test(!RequesterPickerRules.matchingMenu(1, 1, true, true, false, true));
        test(!RequesterPickerRules.matchingMenu(1, 1, true, true, true, false));
        System.out.println("Requester picker rule acceptance passed: " + count + " checks");
    }
}
