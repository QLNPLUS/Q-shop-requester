package com.qshop.requester.client;

/**
 * Inventory uses the menu's unmodified 176-wide slot plane. The settings tab has no
 * active slots. Place its groups side by side only when both fit with a pane gutter.
 * All dimensions are logical GUI coordinates; spacing comes from the live UI Lib.
 */
record RequesterFormPlan(boolean split, int ownerX, int timingX, int ownerH, int timingH,
                         int previewY, int intervalLabelY, int inputY, int actionY, int checkPitch, int top) {
    static final int COL = 176, CONTROL = 16, TARGET_Y = 38;

    static RequesterFormPlan fit(int width, int height, int gutter, int margin, int peer, int section,
                                 int supporting, int tabH) {
        boolean split = width >= COL * 2 + gutter + 2 * margin;
        int ox = split ? -(COL + gutter) / 2 : 0;
        int tx = split ? ox + COL + gutter : 0;
        int preview = TARGET_Y + CONTROL + Math.max(1, supporting);
        int ownerH = preview + 34 + 8;
        int spacing = Math.max(1, section);
        int pitch = 12 + Math.max(1, peer);
        int label = split ? 8 : ownerH - 8 + spacing;
        int field = label + 9 + Math.max(2, peer);
        int action = field + CONTROL + spacing;
        int timingH = action + pitch * 2 + 12 + 8;
        // Minimum window at GUI1: if two section gaps would consume the tab strip,
        // use the library's peer gap for both instead of clipping or scaling controls.
        if (!split && timingH + tabH + 2 > height && spacing > Math.max(1, peer)) {
            int compact = Math.max(1, peer);
            label -= spacing - compact;
            field -= spacing - compact;
            action -= 2 * (spacing - compact);
            timingH -= 2 * (spacing - compact);
        }
        int planH = Math.max(166, Math.max(ownerH, timingH));
        int originY = Math.max(0, Math.min(height - planH, Math.max(tabH + 2, (height - planH) / 2)));
        return new RequesterFormPlan(split, ox, tx, ownerH, timingH, preview, label, field, action, pitch, originY);
    }

    int pageHeight() { return Math.max(ownerH, timingH); }

    int remainingWidth(int x) {
        int edge = split && x >= timingX ? timingX + COL : ownerX + COL;
        return Math.max(1, edge - 8 - x);
    }
}
