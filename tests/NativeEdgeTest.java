package io.jieh.wechatback;

import java.util.Arrays;

public final class NativeEdgeTest {
    private static void eq(int[] actual, int... expected) {
        if (!Arrays.equals(actual, expected)) throw new AssertionError(Arrays.toString(actual));
    }
    private static void near(float actual, float expected) {
        if (Math.abs(actual - expected) > .001f) throw new AssertionError(actual);
    }
    public static void main(String[] args) {
        eq(NativeEdge.corridor(400, 800, 1f, 24, 0, 30, 20), 0, 302, 24, 498);
        eq(NativeEdge.corridor(400, 800, 1f, 48, 3, 30, 20), 3, 302, 48, 498);
        eq(NativeEdge.corridor(1200, 2400, 3f, 68, 0, 90, 80), 0, 906, 68, 1494);
        eq(NativeEdge.corridor(400, 800, 1f, 24, 0, 450, 100), 0, 450, 24, 646);
        if (NativeEdge.corridor(400, 800, 1f, 24, 24, 30, 20) != null) throw new AssertionError();
        if (NativeEdge.corridor(400, 800, 1f, 0, 0, 30, 20) != null) throw new AssertionError();
        if (NativeEdge.corridor(150, 800, 1f, 24, 0, 30, 20) != null) throw new AssertionError();
        if (NativeEdge.corridor(400, 700, 1f, 24, 0, 410, 245) != null) throw new AssertionError();
        near(NativeEdge.inwardShift(60, 310, 400, 800, 1, 30, 26), -55);
        near(NativeEdge.inwardShift(10, 310, 400, 800, 1, 30, 26), 0);
        near(NativeEdge.inwardShift(32, 310, 400, 800, 1, 30, 26), 0);
        near(NativeEdge.inwardShift(110, 310, 400, 800, 1, 30, 26), -105);
        near(NativeEdge.inwardShift(128, 310, 400, 800, 1, 30, 26), -123);
        near(NativeEdge.inwardShift(129, 310, 400, 800, 1, 30, 26), -124);
        near(NativeEdge.inwardShift(116, 310, 320, 800, 1, 30, 26), -111);
        near(NativeEdge.inwardShift(240, 310, 400, 800, 1, 30, 26), -235);
        near(NativeEdge.inwardShift(365, 310, 400, 800, 1, 30, 26), -360);
        near(NativeEdge.inwardShift(371, 310, 400, 800, 1, 30, 26), 0);
        near(NativeEdge.inwardShift(395, 310, 400, 800, 1, 30, 0), 0);
        near(NativeEdge.inwardShift(240, 770, 400, 800, 1, 30, 26), 0);
        near(NativeEdge.inwardShift(64, 38, 400, 800, 1, 30, 26), 0);
        float shift = NativeEdge.inwardShift(60, 310, 400, 800, 1, 30, 26);
        near((115 + shift) - (60 + shift), 55);
        if (!NativeEdge.fullWindow(1080, 2380, 1080, 2400, 3f)) throw new AssertionError("full screen");
        if (!NativeEdge.fullWindow(1080, 2220, 1080, 2400, 3f)) throw new AssertionError("system bars");
        if (NativeEdge.fullWindow(850, 1520, 1080, 2400, 3f)) throw new AssertionError("floating");
        if (NativeEdge.fullWindow(1080, 1200, 1080, 2400, 3f)) throw new AssertionError("split");
        if (NativeEdge.fullWindow(0, 2400, 1080, 2400, 3f)) throw new AssertionError("detached");
        System.out.println("PASS 27 corridor, full-screen and inward-start geometry checks");
    }
}
