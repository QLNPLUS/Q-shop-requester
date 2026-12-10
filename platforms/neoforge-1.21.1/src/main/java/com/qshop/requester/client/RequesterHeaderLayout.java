package com.qshop.requester.client;

/** Positions are calculated once in Minecraft's logical GUI coordinates; rendering and hits use the same boxes. */
record RequesterHeaderLayout(Box avatar, Box owner, Box claim) {
    static final int AVATAR_SIZE = 20;
    private static final int PANEL_WIDTH = 176;
    private static final int INSET = 8;
    private static final int CLAIM_HEIGHT = 16;
    private static final int HEADER_BOTTOM = 32;
    private static final int OWNER_MIN_WIDTH = 32;
    private static final int OWNER_GAP = 5;
    private static final int CLAIM_GAP = 6;

    record Box(int x, int y, int w, int h) {}

    static RequesterHeaderLayout place(int left, int top, int requestedClaimWidth, int lineHeight,
                                      int avatarDx, int avatarDy, int ownerDx, int ownerDy,
                                      int claimDx, int claimDy) {
        int claimWidth = clamp(requestedClaimWidth, 28, 62);
        int ownerHeight = clamp(lineHeight, 1, 12) + 11;
        int avatarX = clamp(INSET + avatarDx, INSET, 24);
        int avatarY = clamp(INSET + avatarDy, INSET, HEADER_BOTTOM - AVATAR_SIZE);
        int ownerMinX = avatarX + AVATAR_SIZE + OWNER_GAP;
        int claimEndX = PANEL_WIDTH - INSET - claimWidth;
        int claimMinX = ownerMinX + OWNER_MIN_WIDTH + CLAIM_GAP;
        int claimX = clamp(claimEndX + claimDx, claimMinX, claimEndX);
        int claimY = clamp(10 + claimDy, INSET, HEADER_BOTTOM - CLAIM_HEIGHT);
        int ownerX = clamp(INSET + AVATAR_SIZE + OWNER_GAP + ownerDx, ownerMinX,
                claimX - CLAIM_GAP - OWNER_MIN_WIDTH);
        int ownerY = clamp(INSET + ownerDy, INSET, HEADER_BOTTOM - ownerHeight);
        return new RequesterHeaderLayout(
                new Box(left + avatarX, top + avatarY, AVATAR_SIZE, AVATAR_SIZE),
                new Box(left + ownerX, top + ownerY, claimX - CLAIM_GAP - ownerX, ownerHeight),
                new Box(left + claimX, top + claimY, claimWidth, CLAIM_HEIGHT));
    }

    private static int clamp(int v, int low, int high) {
        return Math.max(low, Math.min(v, high));
    }
}
