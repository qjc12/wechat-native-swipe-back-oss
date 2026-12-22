package io.jieh.wechatback;

/** A short direction gate; ordinary actions must never receive remapped coordinates. */
final class DragIntent {
    static final int HOLD = 0, NATIVE = 1, RIGHT = 2;
    static final int WAIT_MS = 112;

    static int move(float dx, float dy, float slop, float rightThreshold, long elapsedMs) {
        if (elapsedMs >= WAIT_MS || elapsedMs < 0) return NATIVE;
        float y = Math.abs(dy);
        if (dx <= -slop || (y >= slop && y > .68f * Math.max(0, dx))) return NATIVE;
        if (dx >= rightThreshold && y <= .50f * dx) return RIGHT;
        return HOLD;
    }
}
