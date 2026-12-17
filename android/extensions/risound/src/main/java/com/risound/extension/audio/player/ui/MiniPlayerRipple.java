package com.risound.extension.audio.player.ui;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.OvalShape;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * The press highlight of the buttons in the mini player (follow, like). They are SoundCloud's own buttons with a touch
 * zone 45 x 52 dp, as tall as the plate, and their highlight is the zone's rounded rectangle, an oval that runs to the
 * edges of the plate. Here the first press on such a button swaps it for a round highlight, a circle a little smaller than
 * the zone, centred, with the button's own highlight turned off. Only buttons in the player's own container whose zone is
 * a tall narrow rectangle of that size are touched, once each, and only on a press: nothing is done while nothing is
 * pressed. The screen sees every touch through {@link MotionWindowCallback}.
 */
public final class MiniPlayerRipple {
    /** The buttons already given the round highlight. */
    private static final Map<View, Boolean> DONE = new WeakHashMap<>();
    private static final Map<Activity, Boolean> WATCHED = new WeakHashMap<>();
    /** The zone is a rectangle this much taller than wide (the buttons' 45 x 52). */
    private static final float MIN_RATIO = 1.1f;
    private static final float MAX_RATIO = 1.5f;

    private MiniPlayerRipple() {
    }

    /** Screen hook: a screen came to the front; its window starts to pass the touches on here, once. */
    public static void onActivityResumed(Activity activity) {
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                View decor = window.getDecorView();
                if (decor != null) decor.setSystemGestureExclusionRects(java.util.Collections.emptyList());
            }
            if (WATCHED.containsKey(activity)) return;
            Window.Callback callback = window.getCallback();
            if (callback == null) return;
            window.setCallback(new TouchWindowCallback(activity, callback, event -> onTouch(activity, event)));
            WATCHED.put(activity, Boolean.TRUE);
        } catch (Throwable ex) {
            Logger.printException(() -> "Mini player highlight could not be installed", ex);
        }
    }

    private static final int[] LOC_TEMP = new int[2];
    private static int playerRootId = -1;
    private static void onTouch(Activity activity, MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN) return;
        if (playerRootId == -1) {
            playerRootId = Utils.getResourceIdentifier(ResourceType.ID, "player_root");
        }
        if (playerRootId == 0) return;
        View playerRoot = activity.findViewById(playerRootId);
        if (playerRoot == null || playerRoot.getVisibility() != View.VISIBLE) return;
        playerRoot.getLocationOnScreen(LOC_TEMP);
        float rawX = event.getRawX(), rawY = event.getRawY();
        if (rawX < LOC_TEMP[0] || rawX >= LOC_TEMP[0] + playerRoot.getWidth()
                || rawY < LOC_TEMP[1] || rawY >= LOC_TEMP[1] + playerRoot.getHeight()) {
            return;
        }
        View target = deepestAt(playerRoot, rawX, rawY, LOC_TEMP);
        if (target == null) return;
        for (View view = target; view != null; view = view.getParent() instanceof View ? (View) view.getParent() : null) {
            if (isMiniPlayerButton(view)) {
                tidy(view);
                return;
            }
        }
    }

    /** The deepest visible view under the point, or null. */
    private static View deepestAt(View view, float rawX, float rawY, int[] where) {
        if (view.getVisibility() != View.VISIBLE) return null;
        view.getLocationOnScreen(where);
        if (rawX < where[0] || rawX >= where[0] + view.getWidth() || rawY < where[1] || rawY >= where[1] + view.getHeight()) {
            return null;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View found = deepestAt(group.getChildAt(i), rawX, rawY, where);
                if (found != null) return found;
            }
        }
        // A view the touch falls through (an overlay that takes no touches) is not the target.
        return view.isClickable() ? view : null;
    }

    /** A button of SoundCloud's own kind, with a tall narrow zone, inside the player's container. */
    private static boolean isMiniPlayerButton(View view) {
        if (DONE.containsKey(view) || !view.isClickable()) return false;
        if (!isButton(view.getClass())) return false;
        int width = view.getWidth(), height = view.getHeight();
        if (width <= 0 || height <= 0) return false;
        float ratio = height / (float) width;
        if (ratio < MIN_RATIO || ratio > MAX_RATIO || height > Dimens.dp(view.getContext(), 60)) return false;
        int root = Utils.getResourceIdentifier(ResourceType.ID, "player_root");
        if (root == 0) return false;
        for (Object parent = view.getParent(); parent instanceof View; parent = ((View) parent).getParent()) {
            if (((View) parent).getId() == root) return true;
        }
        return false;
    }

    /** A MaterialButton (what SoundCloud's follow and like buttons are), by name: its class is not on the compile path. */
    private static boolean isButton(Class<?> type) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            if (c.getName().endsWith(".MaterialButton")) return true;
        }
        return false;
    }

    private static void tidy(View button) {
        DONE.put(button, Boolean.TRUE);
        try {
            // The button's own highlight off (its colour is transparent), then a round one over it.
            button.getClass().getMethod("setRippleColor", ColorStateList.class).invoke(button, ColorStateList.valueOf(0));
            int diameter = Math.min(button.getWidth(), button.getHeight()) - Dimens.dp(button.getContext(), 8);
            int insetX = Math.max(0, (button.getWidth() - diameter) / 2);
            int insetY = Math.max(0, (button.getHeight() - diameter) / 2);
            Drawable circle = new InsetDrawable(new ShapeDrawable(new OvalShape()), insetX, insetY, insetX, insetY);
            int ink = RiSoundTheme.palette(button.getContext(), "primary");
            button.setForeground(new RippleDrawable(ColorStateList.valueOf(Colors.withAlpha(ink, 0x30)), null, circle));
            Logger.printInfo(() -> "Mini player: round highlight on " + button.getClass().getSimpleName() + " "
                    + button.getWidth() + "x" + button.getHeight() + " px");
        } catch (Throwable ex) {
            Logger.printException(() -> "Mini player: the round highlight was not set", ex);
        }
    }

    private static final class TouchWindowCallback implements Window.Callback {
        private final Activity activity;
        private final Window.Callback inner;
        private final java.util.function.Consumer<MotionEvent> onTouch;
        private final int touchSlop;
        private boolean startedInEdgeZone;
        private boolean edgeHorizontalSwiping;
        private boolean edgeVerticalScrolling;
        private float downX, downY;

        TouchWindowCallback(Activity activity, Window.Callback inner, java.util.function.Consumer<MotionEvent> onTouch) {
            this.activity = activity;
            this.inner = inner;
            this.onTouch = onTouch;
            this.touchSlop = android.view.ViewConfiguration.get(activity).getScaledTouchSlop();
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                edgeHorizontalSwiping = false;
                edgeVerticalScrolling = false;
                long deadDp = com.risound.extension.settings.Settings.getLong(
                        com.risound.extension.settings.Settings.EDGE_DEAD_ZONE_DP, 24L);
                if (deadDp > 0) {
                    android.util.DisplayMetrics dm = activity.getResources().getDisplayMetrics();
                    float deadZonePx = deadDp * dm.density;
                    downX = event.getRawX();
                    downY = event.getRawY();
                    startedInEdgeZone = downX < deadZonePx || downX > dm.widthPixels - deadZonePx;
                } else {
                    startedInEdgeZone = false;
                }
            } else if (action == MotionEvent.ACTION_MOVE && startedInEdgeZone && !edgeVerticalScrolling) {
                if (edgeHorizontalSwiping) {
                    return true;
                }
                float dx = Math.abs(event.getRawX() - downX);
                float dy = Math.abs(event.getRawY() - downY);
                if (dy > touchSlop && dy > dx) {
                    edgeVerticalScrolling = true;
                } else if (dx > touchSlop && dx > dy) {
                    edgeHorizontalSwiping = true;
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    inner.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    return true;
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                boolean suppress = edgeHorizontalSwiping;
                startedInEdgeZone = false;
                edgeHorizontalSwiping = false;
                edgeVerticalScrolling = false;
                if (suppress) return true;
            }

            try {
                onTouch.accept(event);
            } catch (Throwable ex) {
                Logger.printException(() -> "A touch watcher failed on a touch", ex);
            }
            return inner.dispatchTouchEvent(event);
        }

        @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) { return inner.dispatchKeyEvent(event); }
        @Override public boolean dispatchKeyShortcutEvent(android.view.KeyEvent event) { return inner.dispatchKeyShortcutEvent(event); }
        @Override public boolean dispatchTrackballEvent(MotionEvent event) { return inner.dispatchTrackballEvent(event); }
        @Override public boolean dispatchGenericMotionEvent(MotionEvent event) { return inner.dispatchGenericMotionEvent(event); }
        @Override public boolean dispatchPopulateAccessibilityEvent(android.view.accessibility.AccessibilityEvent event) { return inner.dispatchPopulateAccessibilityEvent(event); }
        @Override public View onCreatePanelView(int featureId) { return inner.onCreatePanelView(featureId); }
        @Override public boolean onCreatePanelMenu(int featureId, android.view.Menu menu) { return inner.onCreatePanelMenu(featureId, menu); }
        @Override public boolean onPreparePanel(int featureId, View view, android.view.Menu menu) { return inner.onPreparePanel(featureId, view, menu); }
        @Override public boolean onMenuOpened(int featureId, android.view.Menu menu) { return inner.onMenuOpened(featureId, menu); }
        @Override public boolean onMenuItemSelected(int featureId, android.view.MenuItem item) { return inner.onMenuItemSelected(featureId, item); }
        @Override public void onWindowAttributesChanged(android.view.WindowManager.LayoutParams attrs) { inner.onWindowAttributesChanged(attrs); }
        @Override public void onContentChanged() { inner.onContentChanged(); }
        @Override public void onWindowFocusChanged(boolean hasFocus) { inner.onWindowFocusChanged(hasFocus); }
        @Override public void onAttachedToWindow() { inner.onAttachedToWindow(); }
        @Override public void onDetachedFromWindow() { inner.onDetachedFromWindow(); }
        @Override public void onPanelClosed(int featureId, android.view.Menu menu) { inner.onPanelClosed(featureId, menu); }
        @Override public boolean onSearchRequested() { return inner.onSearchRequested(); }
        @Override public boolean onSearchRequested(android.view.SearchEvent searchEvent) { return inner.onSearchRequested(searchEvent); }
        @Override public android.view.ActionMode onWindowStartingActionMode(android.view.ActionMode.Callback callback) { return inner.onWindowStartingActionMode(callback); }
        @Override public android.view.ActionMode onWindowStartingActionMode(android.view.ActionMode.Callback callback, int type) { return inner.onWindowStartingActionMode(callback, type); }
        @Override public void onActionModeStarted(android.view.ActionMode mode) { inner.onActionModeStarted(mode); }
        @Override public void onActionModeFinished(android.view.ActionMode mode) { inner.onActionModeFinished(mode); }
    }
}
