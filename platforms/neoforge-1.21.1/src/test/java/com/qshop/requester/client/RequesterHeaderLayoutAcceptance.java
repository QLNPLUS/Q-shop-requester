package com.qshop.requester.client;

public final class RequesterHeaderLayoutAcceptance {
    private static int checks;

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Requester settings header invariant " + (checks + 1));
        checks++;
    }

    public static void main(String[] args) {
        int[][] windows = {{320, 240}, {640, 360}, {1920, 1080}};
        int[] edits = {-512, 0, 512};
        for (int[] size : windows) {
            int left = (size[0] - 176) / 2, top = (size[1] - 180) / 2;
            for (int width : new int[]{28, 40, 62}) {
                var normal = RequesterHeaderLayout.place(left, top, width, 9, 0, 0, 0, 0, 0, 0);
                check(normal.avatar().x() - left == 8 && normal.avatar().y() - top == 8);
                check(normal.claim().x() + normal.claim().w() == left + 168);
                check(normal.claim().y() + 8 == normal.avatar().y() + 10);
                check(normal.owner().x() - left == 33 && normal.owner().y() - top == 8);
                for (int a : edits) for (int o : edits) for (int c : edits) {
                    var layout = RequesterHeaderLayout.place(left, top, width, 9, a, -a, o, -o, c, -c);
                    check(layout.avatar().x() >= left + 8);
                    check(layout.owner().x() >= layout.avatar().x() + layout.avatar().w() + 5);
                    check(layout.owner().w() >= 32);
                    check(layout.owner().x() + layout.owner().w() + 6 == layout.claim().x());
                    check(layout.claim().x() + layout.claim().w() <= left + 168);
                    for (var box : new RequesterHeaderLayout.Box[]{layout.avatar(), layout.owner(), layout.claim()})
                        check(box.y() >= top + 8 && box.y() + box.h() <= top + 32);
                }
            }
        }
        System.out.println("Requester settings header acceptance passed: " + checks + " checks");
    }
}
