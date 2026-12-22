package io.jieh.wechatback;

import android.app.Activity;
import android.content.Context;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Gives a small piece of the physical edge to WeChat; the app owns all gestures. */
public final class WeChatBackModule implements IXposedHookLoadPackage {
    private static final String WX = "com.tencent.mm";
    private static final String NATIVE = WX + ".ui.widget.SwipeBackLayout";
    private static final WeakHashMap<Activity, Binding> BINDINGS = new WeakHashMap<>();
    private static boolean installed, applied, noEdgeLogged;

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) throws Throwable {
        if (installed || Build.VERSION.SDK_INT < 30 || !WX.equals(p.packageName) || p.processName == null
                || !(WX.equals(p.processName) || p.processName.startsWith(WX + ":"))) return;
        installed = true;
        XposedBridge.hookMethod(Activity.class.getDeclaredMethod("onResume"), new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam m) {
                if (!(m.thisObject instanceof Activity)) return;
                Activity a = (Activity) m.thisObject;
                if (WX.equals(a.getPackageName())) start(a);
            }
        });
        XposedBridge.hookMethod(Activity.class.getDeclaredMethod("onPause"), new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam m) {
                if (m.thisObject instanceof Activity) stop((Activity) m.thisObject);
            }
        });
        NativeStart.install(WeChatBackModule::registeredCorridor);
        log("0.1.16 浮窗切换保护已加载");
    }

    private static Rect registeredCorridor(View decor) {
        for (Binding b : BINDINGS.values()) {
            if (b.decor == decor && b.ours != null && decor.hasWindowFocus()) {
                Activity a = b.owner.get();
                return a != null && b.acceptInput(a) ? b.ours : null;
            }
        }
        return null;
    }

    private static void start(Activity activity) {
        stop(activity);
        Window window = activity.getWindow();
        View decor = window == null ? null : window.getDecorView();
        if (!(decor instanceof ViewGroup)) return;
        Binding b = new Binding(activity, (ViewGroup) decor);
        BINDINGS.put(activity, b);
        b.start();
    }

    private static void stop(Activity a) {
        Binding prior = BINDINGS.remove(a);
        if (prior != null) prior.close();
    }

    private static final class Binding implements ViewTreeObserver.OnGlobalLayoutListener,
            ViewTreeObserver.OnWindowFocusChangeListener, View.OnAttachStateChangeListener {
        final WeakReference<Activity> owner;
        final ViewGroup decor;
        private ViewTreeObserver observer;
        private Rect ours;
        private Window registeredWindow;
        private WeakReference<View> wrapper = new WeakReference<>(null);
        private boolean closed;
        private long settleUntil;
        private int oldX, oldY, oldW, oldH;
        private final int[] location = new int[2];

        Binding(Activity a, ViewGroup root) {
            owner = new WeakReference<>(a);
            decor = root;
        }

        void start() {
            observer = decor.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.addOnGlobalLayoutListener(this);
                observer.addOnWindowFocusChangeListener(this);
            }
            decor.addOnAttachStateChangeListener(this);
            refresh();
        }

        @Override public void onGlobalLayout() { refresh(); }
        @Override public void onWindowFocusChanged(boolean focus) {
            if (focus) {
                invalidateGesture();
                refresh();
            }
            else {
                NativeStart.onWindowClosing(decor);
                removeOurs();
            }
        }
        @Override public void onViewAttachedToWindow(View v) { refresh(); }
        @Override public void onViewDetachedFromWindow(View v) { close(); }

        private void invalidateGesture() {
            NativeStart.onWindowClosing(decor);
            settleUntil = SystemClock.uptimeMillis() + 200;
        }

        private boolean sameGeometry() {
            decor.getLocationOnScreen(location);
            return oldW == decor.getWidth() && oldH == decor.getHeight()
                    && oldX == location[0] && oldY == location[1];
        }

        private boolean acceptInput(Activity a) {
            return !closed && SystemClock.uptimeMillis() >= settleUntil && sameGeometry()
                    && decor.isAttachedToWindow() && decor.hasWindowFocus()
                    && !a.isFinishing() && !a.isDestroyed() && fullWindow(a) && ordinaryWindow(a);
        }

        void refresh() {
            if (closed) return;
            Activity a = owner.get();
            if (a == null || !decor.isAttachedToWindow() || a.isFinishing() || a.isDestroyed()
                    || !fullWindow(a) || !decor.hasWindowFocus() || !ordinaryWindow(a)) {
                invalidateGesture();
                removeOurs();
                return;
            }
            if (!sameGeometry()) {
                invalidateGesture();
                oldX = location[0]; oldY = location[1];
                oldW = decor.getWidth(); oldH = decor.getHeight();
            }
            View currentWrapper = wrapper.get();
            if (!fullWrapper(currentWrapper, decor) && !isArticlePage(a)) {
                currentWrapper = findWrapper(decor);
                wrapper = new WeakReference<>(currentWrapper);
                if (currentWrapper == null) { invalidateGesture(); removeOurs(); return; }
            }
            WindowInsets insets = decor.getRootWindowInsets();
            if (insets == null) { removeOurs(); return; }
            Insets system = insets.getInsets(WindowInsets.Type.systemGestures());
            Insets mandatory = insets.getInsets(WindowInsets.Type.mandatorySystemGestures()
                    | WindowInsets.Type.systemBars());
            float density = decor.getResources().getDisplayMetrics().density;
            // Status and navigation bars constrain vertical bounds. Only the
            // mandatory-gesture inset reserves horizontal pixels in this strip.
            int[] edge = NativeEdge.corridor(decor.getWidth(), decor.getHeight(), density, system.left,
                    insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).left,
                    mandatory.top, mandatory.bottom);
            if (edge == null) {
                removeOurs();
                if (!noEdgeLogged) { noEdgeLogged = true; log("未获得可让行的左侧系统手势区"); }
                return;
            }
            Rect next = new Rect(edge[0], edge[1], edge[2], edge[3]);
            Window window = a.getWindow();
            if (registeredWindow != window) removeOurs();
            // This rectangle is defined in the root window's coordinates.
            // Keep any other exclusion rectangles the host already requested.
            List<Rect> existing = window.getSystemGestureExclusionRects();
            if (next.equals(ours) && existing.contains(ours)) return;
            ArrayList<Rect> merged = new ArrayList<>(existing);
            if (ours != null) merged.remove(ours);
            if (merged.contains(next)) {
                ours = null;
                registeredWindow = null;
                return;
            }
            merged.add(next);
            window.setSystemGestureExclusionRects(merged);
            ours = next;
            registeredWindow = window;
            if (!applied) {
                applied = true;
                int width = Math.round(next.width() / density), height = Math.round(next.height() / density);
                log("已申请左缘中段让行：" + width + " × " + height + " dp（系统最终决定）");
            }
        }

        private void removeOurs() {
            Rect previous = ours;
            Window window = registeredWindow;
            ours = null;
            registeredWindow = null;
            if (previous == null || window == null) return;
            ArrayList<Rect> current = new ArrayList<>(window.getSystemGestureExclusionRects());
            if (current.remove(previous)) window.setSystemGestureExclusionRects(current);
        }

        void close() {
            if (closed) return;
            closed = true;
            NativeStart.onWindowClosing(decor);
            removeOurs();
            decor.removeOnAttachStateChangeListener(this);
            ViewTreeObserver tree = observer != null && observer.isAlive() ? observer : decor.getViewTreeObserver();
            if (tree.isAlive()) {
                tree.removeOnGlobalLayoutListener(this);
                tree.removeOnWindowFocusChangeListener(this);
            }
        }
    }

    private static boolean fullWindow(Activity a) {
        if (a.isInMultiWindowMode() || a.isInPictureInPictureMode()) return false;
        try {
            WindowManager wm = a.getWindowManager();
            Rect cur = wm.getCurrentWindowMetrics().getBounds();
            Rect max = wm.getMaximumWindowMetrics().getBounds();
            float density = a.getResources().getDisplayMetrics().density;
            return NativeEdge.fullWindow(cur.width(), cur.height(), max.width(), max.height(), density);
        } catch (RuntimeException unknown) {
            return false;
        }
    }

    private static boolean ordinaryWindow(Activity a) {
        Window w = a.getWindow();
        if (w == null || (w.getAttributes().type != WindowManager.LayoutParams.TYPE_BASE_APPLICATION
                && w.getAttributes().type != WindowManager.LayoutParams.TYPE_APPLICATION)
                || (w.getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) != 0)
            return false;
        AccessibilityManager manager = (AccessibilityManager) a.getSystemService(Context.ACCESSIBILITY_SERVICE);
        return manager == null || !manager.isTouchExplorationEnabled();
    }

    private static boolean isArticlePage(Activity a) {
        String n = a.getClass().getName();
        if (!n.startsWith(WX + ".plugin.webview.") && !n.startsWith(WX + ".plugin.brandservice."))
            return false;
        return n.endsWith("WebViewUI") || n.endsWith("WebViewMMUI");
    }

    private static boolean fullWrapper(View v, View root) {
        if (v == null || !v.isShown() || !v.isAttachedToWindow() || v.getWidth() < root.getWidth() * .85f
                || v.getHeight() < root.getHeight() * .65f) return false;
        for (Class<?> c = v.getClass(); c != null && c != View.class; c = c.getSuperclass()) {
            if (NATIVE.equals(c.getName())) return true;
        }
        return false;
    }

    private static View findWrapper(ViewGroup root) {
        ArrayDeque<View> q = new ArrayDeque<>();
        q.add(root);
        for (int i = 0; i < 160 && !q.isEmpty(); i++) {
            View v = q.removeFirst();
            if (fullWrapper(v, root)) return v;
            if (v instanceof ViewGroup && v.isShown()) {
                ViewGroup parent = (ViewGroup) v;
                for (int j = 0; j < parent.getChildCount() && q.size() < 160; j++)
                    q.add(parent.getChildAt(j));
            }
        }
        return null;
    }

    private static void log(String text) { XposedBridge.log("[微信右滑返回] " + text); }
}
