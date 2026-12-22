package io.jieh.wechatback;

public final class DragIntentTest {
    private static void e(int actual, int expected) {
        if (actual != expected) throw new AssertionError(actual + " != " + expected);
    }
    public static void main(String[] args) {
        e(DragIntent.move(0, 0, 8, 12, 0), DragIntent.HOLD);
        e(DragIntent.move(2, -1, 8, 12, 55), DragIntent.HOLD);
        e(DragIntent.move(4, 35, 8, 12, 65), DragIntent.NATIVE);
        e(DragIntent.move(-21, 2, 8, 12, 65), DragIntent.NATIVE);
        e(DragIntent.move(25, 48, 8, 12, 65), DragIntent.NATIVE);
        e(DragIntent.move(12, 2, 8, 12, 85), DragIntent.RIGHT);
        e(DragIntent.move(11, 2, 8, 12, 85), DragIntent.HOLD);
        e(DragIntent.move(22, -10, 8, 12, 111), DragIntent.RIGHT);
        e(DragIntent.move(22, 13, 8, 12, 80), DragIntent.HOLD);
        e(DragIntent.move(30, 1, 8, 12, 112), DragIntent.NATIVE);
        e(DragIntent.move(0, 0, 8, 12, 700), DragIntent.NATIVE);
        e(DragIntent.move(30, 0, 8, 12, -1), DragIntent.NATIVE);
        System.out.println("PASS 12 direction, tap-jitter and timeout checks");
    }
}
