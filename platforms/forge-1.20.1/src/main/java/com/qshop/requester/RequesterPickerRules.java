package com.qshop.requester;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;

final class RequesterPickerRules {
    private RequesterPickerRules() {}

    static boolean stableId(String id) {
        return id != null && id.equals(canonicalStoredId(id));
    }

    static String canonicalStoredId(String id) {
        if (id == null || id.length() != 36) return null;
        try {
            String canonical = UUID.fromString(id).toString();
            return canonical.equals(id.toLowerCase(Locale.ROOT)) ? canonical : null;
        } catch (IllegalArgumentException ignored) { return null; }
    }

    static <T> int uniqueIndex(List<T> entries, Function<T, String> identity, String wanted) {
        if (!stableId(wanted)) return -1;
        int selected = -1;
        for (int i = 0; i < entries.size(); i++) {
            if (wanted.equals(canonicalStoredId(identity.apply(entries.get(i))))) {
                if (selected >= 0) return -1;
                selected = i;
            }
        }
        return selected;
    }

    static boolean sessionMatches(UUID expected, UUID supplied, UUID ownerAtStart, UUID currentOwner,
                                  long now, long deadline) {
        return expected != null && expected.equals(supplied) && ownerAtStart != null
                && ownerAtStart.equals(currentOwner) && now <= deadline;
    }

    static boolean matchingMenu(int requestedId, int actualId, boolean samePosition, boolean sameBlock,
                                boolean openAndNear, boolean editor) {
        return requestedId == actualId && samePosition && sameBlock && openAndNear && editor;
    }
}
