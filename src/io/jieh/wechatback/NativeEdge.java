package io.jieh.wechatback;

/** Keep a single small corridor clear of Android's mandatory gesture areas. */
final class NativeEdge {
    static boolean fullWindow(int width, int height, int maxWidth, int maxHeight, float density) {
        return width > 0 && height > 0 && maxWidth > 0 && maxHeight > 0 && density > 0
                && Math.abs(width - maxWidth) <= Math.round(32 * density)
                && Math.abs(height - maxHeight) <= Math.round(72 * density);
    }

    static float inwardShift(float x, float y, int w, int h, float density, int existingRight, int rightSystem) {
        float min = Math.max(23f * density, existingRight + 3f * density);
        float max = w - Math.max(16f * density, rightSystem + 4f * density);
        if (density <= 0 || w < 200 * density || h < 260 * density
                || x < min || x > max || y < 58f * density || y > h - 52f * density) return 0f;
        return 5f * density - x;
    }

    static int[] corridor(int w, int h, float density, int systemLeft,
                          int mandatoryLeft, int mandatoryTop, int mandatoryBottom) {
        if (density <= 0 || w < 200 * density || h < 260 * density) return null;
        int left = Math.max(0, mandatoryLeft);
        int right = Math.min(Math.min(w, systemLeft), Math.round(52 * density));
        if (right - left < Math.round(4 * density)) return null;
        int minY = Math.max(mandatoryTop, Math.round(60 * density));
        int maxY = Math.min(h - mandatoryBottom, h - Math.round(65 * density));
        int length = Math.min(maxY - minY, Math.round(196 * density));
        if (length < Math.round(80 * density)) return null;
        int top = Math.max(minY, Math.min(h / 2 - length / 2, maxY - length));
        return new int[]{left, top, right, top + length};
    }
}
