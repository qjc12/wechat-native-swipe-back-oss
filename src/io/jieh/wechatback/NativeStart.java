package io.jieh.wechatback;

import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.WeakHashMap;
import java.util.function.Function;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** Decide intent before remapping any coordinates delivered to WeChat. */
final class NativeStart {
    private static final String NAV = "com.tencent.mm.ui.widget.SwipeBackLayout";
    private static final String CONTEXT = "io.jieh.wechatback.windowScope";
    private static final String PREVIOUS = "io.jieh.wechatback.previousScope";
    private static final String ADJUST = "io.jieh.wechatback.adjust";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final WeakHashMap<View, Trial> TRIALS = new WeakHashMap<>();
    private static final ThreadLocal<Trial> ACTIVE = new ThreadLocal<>();
    private static final ThreadLocal<MotionEvent> REPLAY = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> INSIDE_GETTER = new ThreadLocal<>();
    private static boolean changed;

    private static final class Trial {
        final WeakReference<View> view;
        final long down;
        final Function<View, Rect> corridor;
        final float shift, x, y, slop, threshold;
        MotionEvent pending;
        boolean right;
        final Runnable timeout = this::expire;

        Trial(View v, MotionEvent e, float shift, float slop, float threshold,
              Function<View, Rect> corridor) {
            view = new WeakReference<>(v); down = e.getDownTime(); pending = MotionEvent.obtain(e);
            this.shift = shift; this.x = e.getX(); this.y = e.getY(); this.slop = slop;
            this.threshold = threshold; this.corridor = corridor;
        }

        void expire() {
            View v = view.get();
            if (v != null && TRIALS.get(v) == this && v.hasWindowFocus() && v.isAttachedToWindow()
                    && corridor.apply(v) != null) {
                flush(v, false);
                TRIALS.remove(v);
            } else {
                if (v != null && TRIALS.get(v) == this) TRIALS.remove(v);
                discard();
            }
        }

        void discard() {
            MAIN.removeCallbacks(timeout);
            if (pending != null) pending.recycle();
            pending = null;
        }

        void flush(View v, boolean accepted) {
            MAIN.removeCallbacks(timeout);
            MotionEvent original = pending;
            pending = null;
            if (original == null) return;
            Trial previous = ACTIVE.get();
            REPLAY.set(original);
            if (accepted) ACTIVE.set(this);
            else ACTIVE.remove();
            try {
                // Dispatch the actual down once. Taps, scroll and hold keep
                // their original event and coordinates.
                v.dispatchTouchEvent(original);
            } finally {
                REPLAY.remove();
                if (previous == null) ACTIVE.remove();
                else ACTIVE.set(previous);
                original.recycle();
            }
        }
    }

    static void onWindowClosing(View v) {
        Trial t = TRIALS.remove(v);
        if (t != null) t.discard();
    }

    static void install(Function<View, Rect> corridor) {
        try {
            Class<?> decor = Class.forName("com.android.internal.policy.DecorView", false, null);
            Method dispatch = decor.getDeclaredMethod("dispatchTouchEvent", MotionEvent.class);
            XposedBridge.hookMethod(dispatch, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam m) {
                    if (Looper.myLooper() != Looper.getMainLooper()
                            || !(m.thisObject instanceof View) || !(m.args[0] instanceof MotionEvent)) return;
                    View v = (View) m.thisObject;
                    MotionEvent e = (MotionEvent) m.args[0];
                    if (REPLAY.get() == e) return;
                    int action = e.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) {
                        onWindowClosing(v);
                        Rect edge = corridor.apply(v);
                        if (edge == null || e.getPointerCount() != 1
                                || e.getToolType(0) != MotionEvent.TOOL_TYPE_FINGER) return;
                        float density = v.getResources().getDisplayMetrics().density;
                        WindowInsets insets = v.getRootWindowInsets();
                        int rightSystem = insets == null ? 0
                                : insets.getInsets(WindowInsets.Type.systemGestures()).right;
                        float dx = NativeEdge.inwardShift(e.getX(), e.getY(), v.getWidth(), v.getHeight(),
                                density, edge.right, rightSystem);
                        if (dx == 0f) return;
                        float slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
                        Trial t = new Trial(v, e, dx, slop, Math.max(12f * density, 1.4f * slop), corridor);
                        if (!MAIN.postAtTime(t.timeout, Math.max(SystemClock.uptimeMillis(),
                                e.getDownTime() + DragIntent.WAIT_MS))) {
                            t.discard();
                            return;
                        }
                        TRIALS.put(v, t);
                        m.setResult(true);
                        return;
                    }
                    Trial t = TRIALS.get(v);
                    if (t == null || t.down != e.getDownTime()) return;
                    if (corridor.apply(v) == null) {
                        boolean waiting = t.pending != null;
                        onWindowClosing(v);
                        if (waiting) m.setResult(true);
                        return;
                    }
                    if (t.pending != null) {
                        if (action == MotionEvent.ACTION_CANCEL) {
                            onWindowClosing(v);
                            m.setResult(true);
                            return;
                        }
                        int intent = action == MotionEvent.ACTION_MOVE && e.getPointerCount() == 1
                                ? DragIntent.move(e.getX() - t.x, e.getY() - t.y, t.slop, t.threshold,
                                        e.getEventTime() - t.down)
                                : DragIntent.NATIVE;
                        if (intent == DragIntent.HOLD) {
                            m.setResult(true);
                            return;
                        }
                        t.right = intent == DragIntent.RIGHT;
                        if (!t.right) TRIALS.remove(v);
                        t.flush(v, t.right);
                        if (!t.right) return;
                    }
                    if (!t.right) return;
                    m.setObjectExtra(CONTEXT, Boolean.TRUE);
                    m.setObjectExtra(PREVIOUS, ACTIVE.get());
                    ACTIVE.set(t);
                }
                @Override protected void afterHookedMethod(MethodHookParam m) {
                    if (m.getObjectExtra(CONTEXT) != Boolean.TRUE) return;
                    Trial prior = (Trial) m.getObjectExtra(PREVIOUS);
                    if (prior == null) ACTIVE.remove();
                    else ACTIVE.set(prior);
                    MotionEvent e = (MotionEvent) m.args[0];
                    int action = e.getActionMasked();
                    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
                        onWindowClosing((View) m.thisObject);
                }
            });
            getter("getX");
            getter("getX", int.class);
            getter("getRawX");
            getter("getRawX", int.class);
            getter("getHistoricalX", int.class);
            getter("getHistoricalX", int.class, int.class);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            log("当前系统未提供兼容的窗口入口");
        }
    }

    private static void getter(String name, Class<?>... sig) {
        try {
            XposedBridge.hookMethod(MotionEvent.class.getDeclaredMethod(name, sig), new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam m) {
                    Trial t = ACTIVE.get();
                    if (t == null || INSIDE_GETTER.get() != null || !(m.thisObject instanceof MotionEvent)
                            || ((MotionEvent) m.thisObject).getDownTime() != t.down) return;
                    for (StackTraceElement f : Thread.currentThread().getStackTrace()) {
                        String caller = f.getClassName();
                        if (!caller.startsWith("com.tencent.mm.")) continue;
                        if (!NAV.equals(caller)) return;
                        INSIDE_GETTER.set(Boolean.TRUE);
                        m.setObjectExtra(ADJUST, t.shift);
                        return;
                    }
                }

                @Override protected void afterHookedMethod(MethodHookParam m) {
                    Object offset = m.getObjectExtra(ADJUST);
                    if (!(offset instanceof Float)) return;
                    INSIDE_GETTER.remove();
                    if (m.getResult() instanceof Float) {
                        m.setResult((Float) m.getResult() + (Float) offset);
                        if (!changed) { changed = true; log("确认向右拖后，原生侧滑接收扩宽起点"); }
                    }
                }
            });
        } catch (ReflectiveOperationException | RuntimeException ignored) {}
    }

    private static void log(String message) { XposedBridge.log("[微信右滑返回] " + message); }
}
