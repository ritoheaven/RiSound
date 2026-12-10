package com.risound.extension.audio.player;

import static com.risound.extension.system.shared.Lang.text;

import com.risound.extension.system.shared.Reflect;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Toast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.download.local.SavedQueue;
import com.risound.extension.system.shared.Colors;
import com.risound.extension.ui.theme.CardLook;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.theme.ThemeEffect;

/**
 * A swipe to the left on a row of the play queue, with no button on the screen: let go after a short swipe and the
 * track plays next; after a long one the whole queue is saved as a playlist of this phone ({@link SavedQueue}). A hint
 * comes out from under the row as it slides, and changes (with a tick of the phone) where the action changes. The swipe
 * to the right stays SoundCloud's own: it removes the track.
 */
@SuppressWarnings("unused")
public final class QueueSwipe {
    /** How far, as a share of the row, the row has to go: a short swipe and a long one. */
    static final float NEXT_AT = 0.22f, SAVE_AT = 0.55f;
    private static final float MOST = 0.8f;
    private static final long SETTLE_MS = 220;
    /** The start page of the tracks put next from here, as SoundCloud's own "Play next" has one. */
    private static final String CONTEXT = "risound:queue";

    /** Rows to their gesture. The gesture is held only weakly here (it holds its row): the row keeps it as its listener. */
    private static final Map<View, java.lang.ref.WeakReference<Gesture>> GESTURES = new WeakHashMap<>();
    private static volatile java.lang.ref.WeakReference<androidx.recyclerview.widget.RecyclerView> activeRecyclerView;

    private QueueSwipe() {
    }

    /** The action a swipe of this share of the row's width ends in. */
    enum Action {
        NONE,
        PLAY_NEXT,
        SAVE_QUEUE;

        static Action at(float share) {
            if (share >= SAVE_AT) return SAVE_QUEUE;
            if (share >= NEXT_AT) return PLAY_NEXT;
            return NONE;
        }
    }

    /**
     * Injection point: the end of {@code TrackPlayQueueItemViewHolder.bindItem}. Main thread.
     *
     * @param holder The row's holder.
     * @param item   The {@code TrackPlayQueueUIItem} it shows now.
     */
    public static void onBind(Object holder, Object item) {
        try {
            View row = (View) holder.getClass().getField("itemView").get(holder);
            if (row == null) return;

            // Unlock drag and swipe for ALL tracks in the queue (including played items before current)
            unlockQueueItem(item);

            // Hide subscription badges in queue rows
            try {
                int goId = Utils.getResourceIdentifier(ResourceType.ID, "cell_track_go");
                if (goId != 0) {
                    View go = row.findViewById(goId);
                    if (go != null) go.setVisibility(View.GONE);
                }
                int goPlusId = Utils.getResourceIdentifier(ResourceType.ID, "cell_track_go_plus");
                if (goPlusId != 0) {
                    View goPlus = row.findViewById(goPlusId);
                    if (goPlus != null) goPlus.setVisibility(View.GONE);
                }
            } catch (Throwable ignored) {
            }

            squareQueueCovers(row);

            // Capture active RecyclerView for instant real-time updates
            row.post(() -> {
                android.view.ViewParent p = row.getParent();
                while (p != null && !(p instanceof androidx.recyclerview.widget.RecyclerView)) {
                    p = p.getParent();
                }
                if (p instanceof androidx.recyclerview.widget.RecyclerView) {
                    activeRecyclerView = new java.lang.ref.WeakReference<>((androidx.recyclerview.widget.RecyclerView) p);
                }
            });

            java.lang.ref.WeakReference<Gesture> kept = GESTURES.get(row);
            Gesture gesture = kept == null ? null : kept.get();
            if (gesture == null) {
                gesture = new Gesture(row);
                GESTURES.put(row, new java.lang.ref.WeakReference<>(gesture));
                row.setOnTouchListener(gesture);
            }
            gesture.item = item;
            gesture.reset();

            row.setOnLongClickListener(v -> {
                showItemMenu(v.getContext(), item, null);
                return true;
            });
        } catch (Exception ex) {
            Logger.printException(() -> "Queue swipe: could not follow a row", ex);
        }
    }

    private static void unlockQueueItem(Object item) {
        if (item == null) return;
        try {
            for (Class<?> c = item.getClass(); c != null; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField("c");
                    f.setAccessible(true);
                    f.setBoolean(item, true);
                    break;
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** The touch of one row. Rows are reused for other tracks: the item is set again at every bind. */
    private static final class Gesture implements View.OnTouchListener {
        private final View row;
        private final int slop;
        private Object item;
        private float downX, downY;
        private boolean swiping;
        private boolean edgeBlocked;
        private Action shown = Action.NONE;
        private Hint hint;
        private ValueAnimator settle;

        Gesture(View row) {
            this.row = row;
            slop = ViewConfiguration.get(row.getContext()).getScaledTouchSlop();
        }

        void reset() {
            if (settle != null) settle.cancel();
            swiping = false;
            row.setTranslationX(0);
            removeHint();
        }

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    downX = event.getRawX();
                    downY = event.getRawY();
                    swiping = false;
                    long deadDp = com.risound.extension.ui.settings.Settings.getLong(
                            com.risound.extension.ui.settings.Settings.EDGE_DEAD_ZONE_DP, 24L);
                    if (deadDp > 0) {
                        android.util.DisplayMetrics dm = row.getResources().getDisplayMetrics();
                        float deadPx = deadDp * dm.density;
                        edgeBlocked = downX < deadPx || downX > dm.widthPixels - deadPx;
                    } else {
                        edgeBlocked = false;
                    }
                    return false;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (edgeBlocked) return false;
                    float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
                    if (!swiping) {
                        if (dx > -slop || Math.abs(dx) < Math.abs(dy) * 1.5f || row.getWidth() == 0) return false;
                        start();
                    }
                    float width = row.getWidth();
                    float x = Math.max(dx, -width * MOST);
                    move(x);
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (!swiping) return false;
                    swiping = false;
                    Action action = event.getActionMasked() == MotionEvent.ACTION_UP
                            ? Action.at(-row.getTranslationX() / row.getWidth()) : Action.NONE;
                    // The row forgets the press: no tap after a swipe.
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    row.onTouchEvent(cancel);
                    cancel.recycle();
                    settleBack();
                    run(action);
                    return true;
                }
                default:
                    return swiping;
            }
        }

        private void start() {
            swiping = true;
            if (settle != null) settle.cancel();
            if (row.getParent() != null) row.getParent().requestDisallowInterceptTouchEvent(true);
            row.setPressed(false);
            row.cancelLongPress();
            shown = Action.NONE;
            if (hint == null && row.getParent() instanceof ViewGroup) {
                hint = new Hint(row.getContext());
                ((ViewGroup) row.getParent()).getOverlay().add(hint);
            }
        }

        private void move(float x) {
            row.setTranslationX(x);
            float share = -x / row.getWidth();
            Action action = Action.at(share);
            if (action != shown && action != Action.NONE) {
                row.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
            shown = action;
            if (hint != null) {
                hint.update(row.getRight() + x, row.getTop(), row.getRight(), row.getBottom(), share, action);
            }
        }

        private void settleBack() {
            float from = row.getTranslationX();
            if (ThemeEffect.isStill(row.getContext()) || from == 0) {
                row.setTranslationX(0);
                removeHint();
                return;
            }
            settle = ValueAnimator.ofFloat(from, 0f);
            settle.setDuration(SETTLE_MS);
            settle.setInterpolator(new DecelerateInterpolator(1.6f));
            settle.addUpdateListener(a -> {
                float x = (float) a.getAnimatedValue();
                row.setTranslationX(x);
                if (hint != null) {
                    hint.update(row.getRight() + x, row.getTop(), row.getRight(), row.getBottom(), -x / row.getWidth(), shown);
                }
            });
            settle.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    removeHint();
                }
            });
            settle.start();
        }

        private void removeHint() {
            if (hint == null) return;
            if (row.getParent() instanceof ViewGroup) ((ViewGroup) row.getParent()).getOverlay().remove(hint);
            hint = null;
        }

        private void run(Action action) {
            if (action == Action.NONE || item == null) return;
            Context context = row.getContext();
            try {
                if (action == Action.PLAY_NEXT) {
                    if (com.risound.extension.ui.settings.Settings.getLong(
                            com.risound.extension.ui.settings.Settings.QUEUE_SWIPE_LEFT, 0L) == 1L) {
                        removeFromQueue(context, item);
                    } else {
                        playNext(context, item);
                    }
                } else {
                    // A long swipe: the swiped track goes next as a copy first, then the whole queue is saved.
                    playNext(context, item, true);
                    saveQueue(context);
                }
            } catch (Exception ex) {
                Logger.printException(() -> "Queue swipe: " + action + " failed", ex);
                Toast.makeText(context, text("Не получилось", "That did not work"), Toast.LENGTH_SHORT).show();
            }
        }

        private static void removeFromQueue(Context context, Object uiItem) throws Exception {
            Object target = playQueueItemOf(uiItem);
            Object manager = PlayModeButton.queueManager();
            if (manager == null || target == null) return;
            Object queue = Reflect.findMethod(manager.getClass(), "k", candidate -> candidate.getParameterCount() == 0 && candidate.getReturnType().getSimpleName().equals("PlayQueue")).invoke(manager);
            @SuppressWarnings("unchecked")
            List<Object> entries = (List<Object>) Reflect.findMethod(queue.getClass(), "getEntries", candidate -> candidate.getParameterCount() == 0 && List.class.isAssignableFrom(candidate.getReturnType())).invoke(queue);
            boolean removed = false;
            synchronized (entries) {
                for (int i = entries.size() - 1; i >= 0; i--) {
                    Object entry = entries.get(i);
                    Object qItem = com.risound.extension.system.shared.Getters.get(entry, "getPlayQueueItem");
                    if (target.equals(qItem)) {
                        entries.remove(i);
                        removed = true;
                        break;
                    }
                }
            }
            if (removed) {
                androidx.recyclerview.widget.RecyclerView rv = activeRecyclerView == null ? null : activeRecyclerView.get();
                if (rv != null && rv.getAdapter() != null) rv.getAdapter().notifyDataSetChanged();
                Toast.makeText(context, text("Удалено из очереди", "Removed from queue"), Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** The {@code PlayQueueItem} a queue row shows: a field of the row's item, found by its type. */
    private static Object playQueueItemOf(Object uiItem) throws Exception {
        Class<?> itemClass = Class.forName("com.soundcloud.android.foundation.playqueue.PlayQueueItem", false,
                uiItem.getClass().getClassLoader());
        for (Class<?> type = uiItem.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!itemClass.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                Object value = field.get(uiItem);
                if (value != null) return value;
            }
        }
        return null;
    }

    /**
     * The track of the row plays next, after the tracks put next before it, as the "Play next" of the menus does
     * ({@link PlayNext}). The track is put there as a copy: its own row stays in the queue where it was, so swiping a row of
     * the queue screen duplicates the track instead of moving it. A track already put next is put there once more.
     */
    private static void playNext(Context context, Object uiItem) throws Exception {
        playNext(context, uiItem, false);
    }

    private static void playNext(Context context, Object uiItem, boolean silent) throws Exception {
        Object manager = PlayModeButton.queueManager();
        Object playItem = playQueueItemOf(uiItem);
        if (manager == null || playItem == null) return;
        Object queue = PlayQueueApi.queue(manager);
        if (queue == null) return;
        ClassLoader loader = manager.getClass().getClassLoader();
        Object urn = Reflect.findMethod(playItem.getClass(), "getUrn", candidate -> candidate.getParameterCount() == 0 && candidate.getReturnType().getName().endsWith("Urn")).invoke(playItem);
        Class<?> trackUrn = Class.forName("com.soundcloud.android.foundation.domain.TrackUrn", false, loader);
        if (!trackUrn.isInstance(urn)) return;
        Object array = java.lang.reflect.Array.newInstance(trackUrn, 1);
        java.lang.reflect.Array.set(array, 0, urn);
        // The copy carries its track's stable ID: with stable IDs on, the queue list throws as soon as both rows are laid
        // out. Off before the insert, so the layout that follows the insert never checks.
        disableStableIds();
        // Through the manager's own "Play next": the patched place, an item that counts as put next, the queue event.
        // The copy goes in front; the row the track came from stays, so the queue holds the track twice from now on.
        Reflect.findMethod(manager.getClass(), "p", candidate -> candidate.getParameterCount() == 2 && candidate.getParameterTypes()[0] == String.class && candidate.getParameterTypes()[1].isArray(), String.class, array.getClass()).invoke(manager, CONTEXT, array);
        publishReordered(manager);
        refreshQueueUi(context);
        if (!silent) {
            Toast.makeText(context, text("Сыграет следующим", "Plays next"), Toast.LENGTH_SHORT).show();
        }
    }

    /** The queue screen and the player read the new order from this event, as after a drag of a row. */
    private static void publishReordered(Object manager) throws Exception {
        publishEvent(manager, "com.soundcloud.android.foundation.playqueue.PlayQueueEvent$QueueReordered");
    }

    private static void publishRemoved(Object manager) throws Exception {
        publishEvent(manager, "com.soundcloud.android.foundation.playqueue.PlayQueueEvent$TrackRemoved");
    }

    /**
     * Posts a queue event singleton to the manager. The singleton field is found by its type, not its name: the
     * obfuscator renames {@code INSTANCE} fields (as it did for {@code kotlin.Unit}). Null — nothing posted.
     */
    private static void publishEvent(Object manager, String className) throws Exception {
        ClassLoader loader = manager.getClass().getClassLoader();
        Class<?> event = Class.forName("com.soundcloud.android.foundation.playqueue.PlayQueueEvent", false, loader);
        Class<?> singleton = Class.forName(className, true, loader);
        Object instance = null;
        for (Field field : singleton.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) && singleton.isAssignableFrom(field.getType())) {
                field.setAccessible(true);
                instance = field.get(null);
                if (instance != null) break;
            }
        }
        if (instance != null) {
            Reflect.findMethod(manager.getClass(), "z", candidate -> candidate.getParameterCount() == 1 && candidate.getParameterTypes()[0].isAssignableFrom(event), event).invoke(manager, instance);
        }
    }

    public static void moveToEnd(Context context, Object uiItem) throws Exception {
        Object manager = PlayModeButton.queueManager();
        Object playItem = playQueueItemOf(uiItem);
        if (manager == null || playItem == null) return;
        Object queue = PlayQueueApi.queue(manager);
        ClassLoader loader = manager.getClass().getClassLoader();
        Class<?> itemClass = Class.forName("com.soundcloud.android.foundation.playqueue.PlayQueueItem", false, loader);
        int from = (int) Reflect.findMethod(queue.getClass(), "indexOfPlayQueueItem", candidate -> candidate.getParameterCount() == 1 && candidate.getReturnType() == int.class, itemClass).invoke(queue, playItem);
        List<?> entries = (List<?>) Reflect.findMethod(queue.getClass(), "getEntries", candidate -> candidate.getParameterCount() == 0 && List.class.isAssignableFrom(candidate.getReturnType())).invoke(queue);
        int to = entries.size() - 1;
        if (from >= 0 && from != to) {
            Reflect.findMethod(queue.getClass(), "moveItem", candidate -> candidate.getParameterCount() == 2 && candidate.getParameterTypes()[0] == int.class && candidate.getParameterTypes()[1] == int.class && candidate.getReturnType() == void.class, int.class, int.class).invoke(queue, from, to);
            publishReordered(manager);
            refreshQueueUi(context);
            Toast.makeText(context, text("Перемещено в конец очереди", "Moved to end of queue"), Toast.LENGTH_SHORT).show();
        }
    }

    public static void removeFromQueue(Context context, Object uiItem) throws Exception {
        Object manager = PlayModeButton.queueManager();
        Object playItem = playQueueItemOf(uiItem);
        if (manager == null || playItem == null) return;
        Object queue = PlayQueueApi.queue(manager);
        ClassLoader loader = manager.getClass().getClassLoader();
        Class<?> itemClass = Class.forName("com.soundcloud.android.foundation.playqueue.PlayQueueItem", false, loader);
        int from = (int) Reflect.findMethod(queue.getClass(), "indexOfPlayQueueItem", candidate -> candidate.getParameterCount() == 1 && candidate.getReturnType() == int.class, itemClass).invoke(queue, playItem);
        if (from >= 0) {
            Reflect.findMethod(queue.getClass(), "removeItem", candidate -> candidate.getParameterCount() == 1 && candidate.getParameterTypes()[0].isAssignableFrom(itemClass), itemClass).invoke(queue, playItem);
            publishRemoved(manager);
            refreshQueueUi(context);
            showUndoSnackbar(context, manager, playItem, from);
        }
    }

    private static void showUndoSnackbar(Context context, Object manager, Object playItem, int index) {
        if (!(context instanceof android.app.Activity)) {
            Toast.makeText(context, text("Трек удалён из очереди", "Track removed from queue"), Toast.LENGTH_SHORT).show();
            return;
        }
        android.app.Activity activity = (android.app.Activity) context;
        View root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        com.google.android.material.snackbar.Snackbar snackbar =
                com.google.android.material.snackbar.Snackbar.make(root, text("Трек удалён из очереди", "Track removed from queue"), com.google.android.material.snackbar.Snackbar.LENGTH_LONG);
        snackbar.setAction(text("ОТМЕНИТЬ", "UNDO"), v -> {
            try {
                Object queue = PlayQueueApi.queue(manager);
                List<Object> entries = (List<Object>) Reflect.findMethod(queue.getClass(), "getEntries", candidate -> candidate.getParameterCount() == 0 && List.class.isAssignableFrom(candidate.getReturnType())).invoke(queue);
                synchronized (entries) {
                    if (index <= entries.size()) {
                        entries.add(index, playItem);
                    } else {
                        entries.add(playItem);
                    }
                }
                publishReordered(manager);
                refreshQueueUi(context);
            } catch (Throwable ex) {
                Logger.printException(() -> "Could not undo queue item removal", ex);
            }
        });
        snackbar.show();
    }

    /** Stable IDs off on the queue list's adapter: a duplicated track shares its source's stable ID (see playNext). */
    private static void disableStableIds() {
        try {
            if (activeRecyclerView == null) return;
            androidx.recyclerview.widget.RecyclerView rv = activeRecyclerView.get();
            if (rv == null) return;
            androidx.recyclerview.widget.RecyclerView.Adapter<?> adapter = rv.getAdapter();
            if (adapter != null && adapter.hasStableIds()) adapter.setHasStableIds(false);
        } catch (Throwable ignored) {
        }
    }

    public static void refreshQueueUi(Context context) {
        if (activeRecyclerView != null) {
            androidx.recyclerview.widget.RecyclerView rv = activeRecyclerView.get();
            if (rv != null) {
                rv.post(() -> {
                    try {
                        androidx.recyclerview.widget.RecyclerView.Adapter<?> adapter = rv.getAdapter();
                        if (adapter != null) {
                            if (adapter.hasStableIds()) adapter.setHasStableIds(false);
                            adapter.notifyDataSetChanged();
                        }
                    } catch (Throwable ignored) {
                    }
                });
                return;
            }
        }
        if (context instanceof android.app.Activity) {
            android.app.Activity act = (android.app.Activity) context;
            View root = act.findViewById(android.R.id.content);
            if (root instanceof ViewGroup) {
                findAndNotifyRecycler((ViewGroup) root);
            }
        }
    }

    private static void findAndNotifyRecycler(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof androidx.recyclerview.widget.RecyclerView) {
                androidx.recyclerview.widget.RecyclerView rv = (androidx.recyclerview.widget.RecyclerView) child;
                rv.post(() -> {
                    try {
                        if (rv.getAdapter() != null) rv.getAdapter().notifyDataSetChanged();
                    } catch (Throwable ignored) {
                    }
                });
            } else if (child instanceof ViewGroup) {
                findAndNotifyRecycler((ViewGroup) child);
            }
        }
    }

    public static void showItemMenu(Context context, Object uiItem, View.OnClickListener originalOverflow) {
        String[] options = new String[]{
                text("Включить следующим", "Play next"),
                text("В конец очереди", "Move to end of queue"),
                text("Удалить из очереди", "Remove from queue"),
                text("О треке", "About track")
        };
        new com.risound.extension.system.shared.RiSoundDialog(context)
                .setTitle(text("Действия с треком", "Track actions"))
                .setItems(options, (dialog, which) -> {
                    try {
                        switch (which) {
                            case 0:
                                playNext(context, uiItem);
                                break;
                            case 1:
                                moveToEnd(context, uiItem);
                                break;
                            case 2:
                                removeFromQueue(context, uiItem);
                                break;
                            case 3:
                                if (originalOverflow != null) originalOverflow.onClick(null);
                                break;
                        }
                    } catch (Throwable t) {
                        Logger.printException(() -> "Queue action failed", t);
                    }
                })
                .show();
    }

    private static void saveQueue(Context context) throws Exception {
        Object manager = PlayModeButton.queueManager();
        if (manager == null) return;
        Object queue = PlayQueueApi.queue(manager);
        if (queue == null) return;
        List<Object> urns = new ArrayList<>();
        for (Object playItem : (List<?>) Reflect.findMethod(queue.getClass(), "items", candidate -> candidate.getParameterCount() == 0 && List.class.isAssignableFrom(candidate.getReturnType())).invoke(queue)) {
            urns.add(Reflect.findMethod(playItem.getClass(), "getUrn", candidate -> candidate.getParameterCount() == 0 && candidate.getReturnType().getName().endsWith("Urn")).invoke(playItem));
        }
        SavedQueue.save(context, urns);
    }

    /** What comes out from under the row: a band in the accent with the icon and the name of the action. */
    private static final class Hint extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float density;
        private final int accent, ink;
        private final Drawable nextIcon, saveIcon;
        private float share;
        private Action action = Action.NONE;

        Hint(Context context) {
            density = context.getResources().getDisplayMetrics().density;
            accent = RiSoundTheme.palette(context, "special");
            ink = Colors.contrast(accent);
            label.setColor(ink);
            label.setTextSize(13 * context.getResources().getDisplayMetrics().scaledDensity);
            label.setFakeBoldText(true);
            nextIcon = icon(context, "ic_actions_playlist_queue");
            saveIcon = icon(context, "ic_actions_playlist_add_to_playlist");
        }

        private Drawable icon(Context context, String name) {
            int id = Utils.getResourceIdentifier(ResourceType.DRAWABLE, name);
            if (id == 0) return null;
            Drawable drawable = context.getDrawable(id);
            if (drawable == null) return null;
            drawable = drawable.mutate();
            drawable.setColorFilter(new PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN));
            return drawable;
        }

        void update(float left, float top, float right, float bottom, float share, Action action) {
            setBounds(Math.round(left), Math.round(top), Math.round(right), Math.round(bottom));
            this.share = share;
            this.action = action;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            if (getBounds().width() <= 0) return;
            // Faint until the swipe means something, full past the first mark; the long swipe a shade darker.
            float strength = action == Action.NONE ? Math.min(1f, share / NEXT_AT) * 0.35f : 1f;
            int colour = action == Action.SAVE_QUEUE ? darker(accent, 0.25f) : accent;
            fill.setColor(Colors.withAlpha(colour, Math.round(0xFF * strength)));
            rect.set(getBounds());
            rect.inset(4 * density, 3 * density);
            float radius = 12 * density;
            canvas.drawRoundRect(rect, radius, radius, fill);

            Drawable icon = action == Action.SAVE_QUEUE ? saveIcon : nextIcon;
            String text = action == Action.SAVE_QUEUE ? text("Сохранить очередь", "Save the queue")
                    : text("Играть следующим", "Play next");
            int size = Math.round(22 * density);
            float iconLeft = rect.left + 14 * density;
            int iconTop = Math.round(rect.centerY() - size / 2f);
            label.setAlpha(Math.round(0xFF * Math.max(0.35f, strength)));
            if (icon != null && rect.width() > size + 28 * density) {
                icon.setBounds(Math.round(iconLeft), iconTop, Math.round(iconLeft) + size, iconTop + size);
                icon.setAlpha(Math.round(0xFF * Math.max(0.35f, strength)));
                icon.draw(canvas);
            }
            float textLeft = iconLeft + size + 10 * density;
            if (rect.right - textLeft > label.measureText(text) + 12 * density) {
                canvas.drawText(text, textLeft, rect.centerY() - (label.descent() + label.ascent()) / 2, label);
            }
        }

        /** The colour moved a share of the way to black. */
        private static int darker(int colour, float share) {
            int r = Math.round(((colour >> 16) & 0xFF) * (1 - share));
            int g = Math.round(((colour >> 8) & 0xFF) * (1 - share));
            int b = Math.round((colour & 0xFF) * (1 - share));
            return (colour & 0xFF000000) | (r << 16) | (g << 8) | b;
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** The fixed corner of a queue cover, in raw pixels: independent of the global corner-radius setting. */
    private static final float QUEUE_COVER_RADIUS_PX = 15f;
    private static volatile Object squareShapeModel;
    private static volatile boolean squareShapeTried;
    private static volatile Method setShapeMethod;

    /**
     * Queue covers are square: SoundCloud inflates TrackArtwork (a ShapeableImageView) with a circular shape
     * appearance, and nothing re-sets the model after the bind (Picasso only swaps the drawable), so putting a
     * fixed 15px rounded-square model on it here sticks — recycled rows included.
     */
    private static void squareQueueCovers(View row) {
        try {
            List<View> pending = new ArrayList<>();
            pending.add(row);
            while (!pending.isEmpty()) {
                View view = pending.remove(pending.size() - 1);
                if (view instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) view;
                    for (int i = 0; i < group.getChildCount(); i++) pending.add(group.getChildAt(i));
                }
                if ("TrackArtwork".equals(view.getClass().getSimpleName())) applySquareModel(view);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void applySquareModel(View view) {
        try {
            Object model = squareModel();
            if (model == null) return;
            Method setter = setShapeMethod;
            if (setter == null) {
                // By signature, not by name: the bundled Material renames its methods per release.
                Class<?> modelType = Class.forName("com.google.android.material.shape.ShapeAppearanceModel");
                for (Class<?> c = view.getClass(); c != null && setter == null; c = c.getSuperclass()) {
                    for (Method m : c.getDeclaredMethods()) {
                        if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == modelType
                                && !java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
                            m.setAccessible(true);
                            setter = m;
                            break;
                        }
                    }
                }
                if (setter == null) return;
                setShapeMethod = setter;
            }
            setter.invoke(view, model);
        } catch (Throwable ignored) {
        }
    }

    /** The shared rounded-square model, built once purely by signature: the bundled Material class and method names are obfuscated. */
    private static Object squareModel() {
        if (squareShapeTried) return squareShapeModel;
        squareShapeTried = true;
        try {
            Class<?> modelType = Class.forName("com.google.android.material.shape.ShapeAppearanceModel");
            Class<?> builderType = Class.forName("com.google.android.material.shape.ShapeAppearanceModel$Builder");
            Class<?> cornerType = Class.forName("com.google.android.material.shape.AbsoluteCornerSize");
            Object corner = cornerType.getConstructor(float.class).newInstance(QUEUE_COVER_RADIUS_PX);
            Object builder = builderType.getConstructor().newInstance();
            int setters = 0;
            for (Method m : builderType.getDeclaredMethods()) {
                if (java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                m.setAccessible(true);
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == float.class
                        && m.getReturnType() == void.class) {
                    // This Material version sets corner sizes as floats.
                    m.invoke(builder, QUEUE_COVER_RADIUS_PX);
                    setters++;
                } else if (m.getParameterCount() == 1 && m.getParameterTypes()[0].isAssignableFrom(cornerType)
                        && m.getReturnType() == builderType) {
                    m.invoke(builder, corner);
                    setters++;
                }
            }
            Method build = null;
            for (Method m : builderType.getDeclaredMethods()) {
                if (m.getParameterCount() == 0 && m.getReturnType() == modelType
                        && !java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    build = m;
                    break;
                }
            }
            if (build == null || setters == 0) return null;
            squareShapeModel = build.invoke(builder);
        } catch (Throwable ignored) {
            squareShapeModel = null;
        }
        return squareShapeModel;
    }
}
