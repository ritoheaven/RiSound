package com.risound.extension.widgets.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RemoteViews;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import app.revanced.extension.shared.Logger;
import com.risound.extension.audio.player.PlayMode;
import com.risound.extension.audio.player.PlayModeButton;
import com.risound.extension.audio.player.PlayModeReceiver;
import com.risound.extension.audio.player.PlayQueueApi;
import com.risound.extension.audio.player.PlaybackEvents;
import com.risound.extension.system.shared.text.Lang;
import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.wave.DislikeAction;
import com.risound.extension.system.shared.reflect.Getters;
import com.risound.extension.system.shared.work.SerialWork;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * The RiSound player widget 2 x 2:
 * Dynamic button ordering, smooth cross-fade album transitions, side cover mode,
 * instant on-the-fly updates, and tactile haptic feedback.
 */
public final class SquarePlayerWidget extends AppWidgetProvider {
    private static final String LAYOUT = "risound_widget_square";
    private static final String EMPTY_LAYOUT = "risound_widget_square_empty";
    private static final String SOUNDCLOUD_PROVIDER = "com.soundcloud.android.playback.widget.service.PlayerAppWidgetProvider";

    public static final String ACTION_WIDGET_PLAY_PAUSE = "app.risound.widget.PLAY_PAUSE";
    public static final String ACTION_WIDGET_NEXT = "app.risound.widget.NEXT";
    public static final String ACTION_WIDGET_PREV = "app.risound.widget.PREV";
    public static final String ACTION_WIDGET_LIKE = "app.risound.widget.LIKE";
    public static final String ACTION_WIDGET_SHUFFLE = "app.risound.widget.SHUFFLE";
    public static final String ACTION_WIDGET_REPEAT = "app.risound.widget.REPEAT";

    private static final String[][] SWAPS = {
            {"drawable", "ic_playback_play_widget", "risound_widget_play"},
            {"drawable", "ic_playback_pause_widget", "risound_widget_pause"},
            {"drawable", "ic_actions_heart_widget", "risound_widget_heart"},
            {"drawable", "ic_actions_heart_active_widget", "risound_widget_heart_active"},
    };
    private static volatile Map<Integer, Integer> swaps;

    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "risound-square-widget");
        t.setDaemon(true);
        return t;
    });
    /** Runs the one trailing refresh of a throttled burst; apart from {@link #WORK} so it never delays a send. */
    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "risound-square-widget-timer");
        t.setDaemon(true);
        return t;
    });
    private static final WidgetRenderRequests RENDERS = new WidgetRenderRequests();
    private static final AtomicLong lastRefreshMs = new AtomicLong(0L);
    private static final AtomicBoolean trailingRefresh = new AtomicBoolean();
    private static final long REFRESH_THROTTLE_MS = 450L;
    /** A cover is never made bigger than this on a side: a 2 x 4 widget needs no more, and memory stays bounded. */

    // The widget's own metrics, in dp: the thumbnail beside the track, and the thin progress bar.
    private static final int SIDE_COVER_DP = 48;
    private static final int SIDE_COVER_EXTENDED_DP = 56;
    private static final int PROGRESS_HEIGHT_DP = 3;

    // One ink rule: the accent marks the primary action and the active toggles, everything else is text ink.
    private static final int INK_LIGHT = 0xFFFFFFFF;
    private static final int INK_LIGHT_SECONDARY = 0xB3FFFFFF;
    private static final int INK_LIGHT_IDLE = 0xE6FFFFFF;
    private static final int INK_DARK = 0xFF101116;
    private static final int INK_DARK_SECONDARY = 0x99101116;
    private static final int INK_DARK_IDLE = 0xE6101116;
    private static final int PROGRESS_TRACK_LIGHT = 0x33FFFFFF;
    private static final int PROGRESS_TRACK_DARK = 0x1F101116;
    private static final LruCache<String, Bitmap> COVER_CACHE = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getAllocationByteCount();
        }
    };
    /** The card behind the widget, per size and style; sends run one after another, so a few entries are enough. */
    private static final LruCache<String, Bitmap> BACKGROUND_CACHE = new LruCache<String, Bitmap>(4 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getAllocationByteCount();
        }
    };

    /** The size of each placed widget, as its last options said: a resize must reach the widget already built. */
    private static final Map<Integer, Bundle> ID_OPTIONS = new ConcurrentHashMap<>();
    /** The last views of each placed widget, kept for a resize or an update with no player snapshot to build from. */
    private static final Map<Integer, RemoteViews> LAST_VIEWS = new ConcurrentHashMap<>();
    /** A like toggled by the widget itself, until SoundCloud's next build confirms it. */
    private static final Map<String, Boolean> LIKE_OVERRIDES = new ConcurrentHashMap<>();

    private static final Map<String, Object> FIELDS = new ConcurrentHashMap<>();
    private static final Object MISSING_FIELD = new Object();
    private static volatile Method build;
    private static volatile Snapshot lastSnapshot;

    public static Bitmap getLastCover() {
        Snapshot s = lastSnapshot;
        return s != null ? s.cover : null;
    }

    /** Instantly pushes an update to all desktop widgets on the home screen. */
    public static void refresh(Context context) {
        refreshAll(context);
    }

    public static void refreshAll(Context context) {
        if (context == null) return;
        long now = SystemClock.elapsedRealtime();
        long prev = lastRefreshMs.get();
        if (now - prev < REFRESH_THROTTLE_MS || !lastRefreshMs.compareAndSet(prev, now)) {
            // A quick pause + next used to lose its last update here: run once more when the throttle ends.
            scheduleTrailingRefresh(context);
            return;
        }
        doRefresh(context);
    }

    /** One refresh after the throttle, for the last update of a burst that was dropped. */
    private static void scheduleTrailingRefresh(Context context) {
        if (!trailingRefresh.compareAndSet(false, true)) return;
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        TIMER.schedule(() -> {
            trailingRefresh.set(false);
            lastRefreshMs.set(0L);
            refreshAll(app);
        }, REFRESH_THROTTLE_MS, TimeUnit.MILLISECONDS);
    }

    private static void doRefresh(Context context) {
        try {
            ComponentName cn = new ComponentName(context, SquarePlayerWidget.class);
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(cn);
            if (ids != null && ids.length > 0) {
                scheduleRender(context);
            }
            // Also notify SoundCloud's provider to generate a fresh snapshot if needed
            requestProviderRebuild(context, manager);
        } catch (Throwable ex) {
            Logger.printException(() -> "SquarePlayerWidget.refreshAll error", ex);
        }
    }

    /** Asks SoundCloud's provider to build its player widget again; its update carries a fresh snapshot to ours. */
    private static void requestProviderRebuild(Context context, AppWidgetManager manager) {
        ComponentName scCn = new ComponentName(context, SOUNDCLOUD_PROVIDER);
        Intent scIntent = new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setComponent(scCn);
        int[] scIds = manager.getAppWidgetIds(scCn);
        if (scIds != null && scIds.length > 0) {
            scIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, scIds);
        }
        context.sendBroadcast(scIntent);
    }

    public static final class Snapshot {
        final Class<?> builderClass;
        final Object item, playing, factory, resources;
        final Bitmap cover;
        final int layoutId;

        Snapshot(Object builder, Object factory, Object resources, int layoutId) throws IllegalAccessException {
            builderClass = builder.getClass();
            item = valueEndingWith(builder, "WidgetItem");
            playing = valueOfType(builder, Boolean.class);
            cover = (Bitmap) valueOfType(builder, Bitmap.class);
            this.factory = factory;
            this.resources = resources;
            this.layoutId = layoutId;
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && intent.getAction() != null) {
            String act = intent.getAction();
            if (act.startsWith("app.risound.widget.")) {
                triggerHaptic(context);
                handleWidgetAction(context, act);
                return;
            }
        }
        super.onReceive(context, intent);
    }

    private static void triggerHaptic(Context context) {
        try {
            Vibrator v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void handleWidgetAction(Context context, String action) {
        try {
            if (ACTION_WIDGET_PLAY_PAUSE.equals(action)) {
                sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            } else if (ACTION_WIDGET_NEXT.equals(action)) {
                sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT);
            } else if (ACTION_WIDGET_PREV.equals(action)) {
                sendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS);
            } else if (ACTION_WIDGET_SHUFFLE.equals(action)) {
                toggleShuffle(context);
            } else if (ACTION_WIDGET_REPEAT.equals(action)) {
                cycleRepeat(context);
            } else if (ACTION_WIDGET_LIKE.equals(action)) {
                String urn = PlaybackEvents.playingUrn();
                if (urn == null) urn = com.risound.extension.audio.player.CurrentPlayState.currentUrnString();
                if (urn != null) {
                    final String targetUrn = urn;
                    WORK.execute(() -> {
                        try {
                            boolean liked = com.risound.extension.download.local.likes.SoundCloudLikes.toggle(targetUrn);
                            if (LIKE_OVERRIDES.size() >= 16) LIKE_OVERRIDES.clear();
                            LIKE_OVERRIDES.put(targetUrn, liked);
                            lastRefreshMs.set(0L);
                            refreshAll(context);
                        } catch (Throwable ex) {
                            Logger.printException(() -> "Square widget: like toggle failed", ex);
                        }
                    });
                }
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: action execution failed", ex);
        }
    }

    /** The shuffle button: turns the shuffle on the way SoundCloud's own does, or back off. Main thread. */
    private static void toggleShuffle(Context context) {
        Object manager = PlayModeButton.queueManager();
        if (manager == null) return;
        try {
            Object queue = PlayQueueApi.queue(manager);
            if (queue != null && PlayQueueApi.isShuffled(queue)) {
                PlayQueueApi.keepAddedItems(queue);
                PlayQueueApi.unshuffle(manager);
            } else {
                PlayMode.SHUFFLE.applyTo(manager);
            }
            lastRefreshMs.set(0L);
            refreshAll(context);
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: shuffle failed", ex);
        }
    }

    /** The repeat button: off, the whole queue, the one track, off again. Main thread. */
    private static void cycleRepeat(Context context) {
        Object manager = PlayModeButton.queueManager();
        if (manager == null) return;
        try {
            Object queue = PlayQueueApi.queue(manager);
            String repeat = queue == null ? PlayQueueApi.REPEAT_NONE : PlayQueueApi.repeatName(queue);
            String next = PlayQueueApi.REPEAT_ALL.equals(repeat) ? PlayQueueApi.REPEAT_ONE
                    : PlayQueueApi.REPEAT_ONE.equals(repeat) ? PlayQueueApi.REPEAT_NONE : PlayQueueApi.REPEAT_ALL;
            PlayQueueApi.setRepeat(manager, next);
            lastRefreshMs.set(0L);
            refreshAll(context);
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: repeat failed", ex);
        }
    }

    private static void sendMediaKey(Context context, int keyCode) {
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                long now = SystemClock.uptimeMillis();
                am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
                am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: dispatchMediaKey error", ex);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        try {
            // SoundCloud's ids, not ours: both providers run in this app, so its provider would rebuild our widget.
            requestProviderRebuild(context, manager);
            scheduleRender(context);
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not update", ex);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions);
        synchronized (RENDERS) {
            if (newOptions == null) ID_OPTIONS.remove(appWidgetId);
            else ID_OPTIONS.put(appWidgetId, new Bundle(newOptions));
            scheduleRender(context);
        }
        try {
            requestProviderRebuild(context, manager);
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not ask SoundCloud for its widget", ex);
        }
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        super.onDeleted(context, appWidgetIds);
        synchronized (RENDERS) {
            if (appWidgetIds != null) {
                for (int id : appWidgetIds) {
                    ID_OPTIONS.remove(id);
                    LAST_VIEWS.remove(id);
                    forgetFlips(id);
                }
            }
            scheduleRender(context);
        }
    }

    public static void onPlayerWidget(Object presenter, RemoteViews views) {
        try {
            Context context = (Context) valueOfType(presenter, Context.class);
            if (context == null) return;
            Object builder = valueEndingWith(presenter, "PlayerWidgetRemoteViewsBuilder");
            Object factory = valueEndingWith(presenter, "WidgetIntentFactory");
            Object resources = valueEndingWith(presenter, "WidgetResourceProvider");
            Snapshot snapshot = builder == null || factory == null || resources == null
                    ? null : new Snapshot(builder, factory, resources, views.getLayoutId());
            if (snapshot != null) {
                lastSnapshot = snapshot;
                if (snapshot.cover != null) {
                    com.risound.extension.audio.player.NotificationArtwork.setTrackArtwork(snapshot.cover);
                }
            }
            scheduleRender(context);
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not update", ex);
        }
    }

    private static void scheduleRender(Context context) {
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        if (RENDERS.request()) enqueueRender(app);
    }

    private static void enqueueRender(Context app) {
        try {
            WORK.execute(() -> {
                long revision = RENDERS.revision();
                try {
                    send(app, lastSnapshot, revision);
                } finally {
                    if (RENDERS.finish(revision)) enqueueRender(app);
                }
            });
        } catch (RuntimeException ex) {
            RENDERS.rejected();
            Logger.printException(() -> "Square widget: render scheduling failed", ex);
        }
    }

    private static void send(Context context, Snapshot snapshot, long revision) {
        try {
            ComponentName square = new ComponentName(context, SquarePlayerWidget.class);
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(square);
            if (ids == null || ids.length == 0 || !RENDERS.current(revision)) return;
            for (int id : ids) {
                if (!RENDERS.current(revision)) return;
                try {
                    Bundle options = ID_OPTIONS.get(id);
                    if (options == null) options = manager.getAppWidgetOptions(id);
                    RemoteViews views;
                    if (snapshot == null) {
                        views = LAST_VIEWS.get(id);
                        if (views == null) views = emptyViews(context);
                    } else {
                        views = squareViews(context, snapshot, options, id);
                    }
                    if (views == null) continue;
                    if (!RENDERS.current(revision)) {
                        forgetFlips(id);
                        return;
                    }
                    android.appwidget.AppWidgetProviderInfo registered = manager.getAppWidgetInfo(id);
                    if (registered == null || !square.equals(registered.provider)) {
                        forgetFlips(id);
                        continue;
                    }
                    WidgetViewDelivery.update(id, views, (widgetId, frame) -> {
                        synchronized (RENDERS) {
                            if (RENDERS.current(revision)) LAST_VIEWS.put(widgetId, frame);
                            else forgetFlips(widgetId);
                        }
                    }, (widgetId, frame) -> manager.updateAppWidget(widgetId, frame), ex -> {
                        forgetFlips(id);
                        Logger.printException(() -> "Square widget: update rejected for " + id, ex);
                    });
                } catch (Throwable ex) {
                    forgetFlips(id);
                    Logger.printException(() -> "Square widget: could not build/send " + id, ex);
                }
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not update", ex);
        }
    }

    private static RemoteViews squareViews(Context context, Snapshot snapshot, Bundle options, int widgetId) throws Exception {
        Object resources = snapshot.resources;
        Class<?> resourcesType = interfaceEndingWith(resources.getClass(), "WidgetResourceProvider");
        int playerLayout = (int) resourcesType.getMethod("getLayoutId").invoke(resources);
        if (snapshot.layoutId != playerLayout) return emptyViews(context);

        int[] size = widgetSize(options);
        WidgetPlan plan = WidgetPlan.of(size[0], size[1]);

        Bitmap cover = snapshot.cover;
        Object builder = snapshot.builderClass.getConstructor().newInstance();
        setEndingWith(builder, "WidgetItem", snapshot.item);
        setOfType(builder, Boolean.class, snapshot.playing);
        // WidgetHeart can still sample the same artwork; the hidden builder image need not be full resolution.
        setOfType(builder, Bitmap.class, boundedBuilderCover(cover));
        Object factory = snapshot.factory;

        int layout = resource(context, "layout", LAYOUT);
        Map<Integer, Integer> swapped = swaps(context);
        boolean[] builderLiked = {false};
        Object squareResources = Proxy.newProxyInstance(resourcesType.getClassLoader(), new Class<?>[]{resourcesType},
                (proxy, method, args) -> {
                    if (method.getName().equals("getLayoutId")) return layout;
                    Object answer = method.invoke(resources, args);
                    if (answer instanceof Integer) {
                        Integer own = swapped.get(answer);
                        if (own != null) {
                            if (own == resource(context, "drawable", "risound_widget_heart_active")) builderLiked[0] = true;
                            return own;
                        }
                    }
                    return answer;
                });
        Method buildMethod = buildMethod(builder.getClass());
        if (buildMethod == null) return emptyViews(context);
        RemoteViews square = (RemoteViews) buildMethod.invoke(builder, context, factory, squareResources);
        if (square == null) return emptyViews(context);

        Now now = new Now();
        now.cover = cover;
        now.playing = Boolean.TRUE.equals(snapshot.playing);
        now.liked = likedState(builderLiked[0]);
        readQueueState(now);
        now.positionMs = playbackPositionMs();
        now.durationMs = trackDurationMs(snapshot.item);
        now.nextTracks = getNextQueueTracks(3);

        decorate(context, square, plan, now, widgetId, true);
        return square;
    }

    /** The state one build of the widget shows: from the player for the widget, mock values for the preview. */
    private static final class Now {
        Bitmap cover;
        boolean playing;
        boolean liked;
        boolean shuffled;
        boolean repeating;
        long positionMs = -1;
        long durationMs = -1;
        List<QueueTrackItem> nextTracks = new ArrayList<>();
    }

    /**
     * The like state to show: SoundCloud's own, or the one the widget itself toggled since that build.
     */
    private static boolean likedState(boolean builderSaysLiked) {
        String urn = PlaybackEvents.playingUrn();
        if (urn == null) urn = com.risound.extension.audio.player.CurrentPlayState.currentUrnString();
        Boolean toggled = urn == null ? null : LIKE_OVERRIDES.get(urn);
        if (toggled != null && toggled == builderSaysLiked) {
            // SoundCloud's own build now says the same: the override has done its work.
            LIKE_OVERRIDES.remove(urn);
            toggled = null;
        }
        return toggled != null ? toggled : builderSaysLiked;
    }

    /** The shuffle and repeat state, for the accent of their buttons. */
    private static void readQueueState(Now now) {
        try {
            Object manager = PlayModeButton.queueManager();
            if (manager == null) return;
            Object queue = PlayQueueApi.queue(manager);
            if (queue == null) return;
            now.shuffled = PlayQueueApi.isShuffled(queue);
            now.repeating = !PlayQueueApi.REPEAT_NONE.equals(PlayQueueApi.repeatName(queue));
        } catch (Throwable ignored) {
        }
    }

    /**
     * Fills a RemoteViews of the widget's layout from one state. The widget and the settings preview
     * ({@link #previewView}) both call it, so the preview can only show what the widget itself draws.
     *
     * @param widgetId    The widget this build is for; -1 for the preview.
     * @param interactive Whether taps are wired to the player and covers cross-fade; the preview does neither.
     */
    private static void decorate(Context context, RemoteViews views, WidgetPlan plan, Now now,
                                 int widgetId, boolean interactive) {
        float density = context.getResources().getDisplayMetrics().density;
        int widthPx = Math.max(1, Math.round(plan.widthDp * density));
        int heightPx = Math.max(1, Math.round(plan.heightDp * density));
        int requestedWidth = widthPx, requestedHeight = heightPx;
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int[] render = WidgetRenderBudget.fit(widthPx, heightPx, WidgetRenderBudget.MAX_SIDE,
                WidgetRenderBudget.budgetForDisplay(dm.widthPixels, dm.heightPixels));
        widthPx = render[0];
        heightPx = render[1];
        float renderScale = Math.min(widthPx / (float) requestedWidth, heightPx / (float) requestedHeight);
        int surface = resolveSurfaceColor(context, WidgetSettings.colorPreset(), now.cover);
        int accent = resolveAccentColor(context, WidgetSettings.colorPreset(), now.cover);
        // Dark text on a light card, light text on a dark one or over a cover.
        boolean lightText = plan.fullCover || !isLightColor(surface);
        int titleColor = lightText ? INK_LIGHT : INK_DARK;
        int secondaryColor = lightText ? INK_LIGHT_SECONDARY : INK_DARK_SECONDARY;
        int idleInk = lightText ? INK_LIGHT_IDLE : INK_DARK_IDLE;

        // The card is drawn as a bitmap in the chosen style, opacity and radius; the layout's own dark shape would
        // show through its rounder corners, so it is cleared here (the empty layout keeps it).
        int bodyId = resource(context, "id", "widget_body");
        int backgroundId = resource(context, "id", "risound_widget_background");
        if (bodyId != 0) views.setInt(bodyId, "setBackgroundColor", Color.TRANSPARENT);
        if (backgroundId != 0) {
            Bitmap background = backgroundBitmap(context, widthPx, heightPx, surface, now.cover, renderScale);
            if (background != null) views.setImageViewBitmap(backgroundId, background);
        }

        int pad = Math.round(WidgetSettings.paddingDp() * density);
        int contentId = resource(context, "id", "risound_widget_main_col");
        if (contentId != 0) views.setViewPadding(contentId, pad, pad, pad, pad);

        decorateCover(context, views, plan, now, widthPx, heightPx, widgetId, interactive, density, renderScale);
        decorateTexts(context, views, plan, titleColor, secondaryColor);
        decorateHeart(context, views, plan, now.liked, accent, interactive, lightText);
        decorateLogo(context, views, plan, accent);
        decorateProgress(context, views, plan, now, widthPx, Math.round(pad * renderScale), accent, secondaryColor, lightText, interactive);
        decorateControls(context, views, plan, now, accent, idleInk, interactive);
        decorateNextUp(context, views, plan, now.nextTracks);
    }

    /** The cover: full-bleed for the 2 x 2, a rounded thumbnail beside the track, or none. */
    private static void decorateCover(Context context, RemoteViews views, WidgetPlan plan, Now now,
                                      int widthPx, int heightPx, int widgetId, boolean interactive, float density, float renderScale) {
        int coverFlip = resource(context, "id", "risound_widget_cover_flip");
        int coverA = resource(context, "id", "risound_widget_cover_a");
        int coverB = resource(context, "id", "risound_widget_cover_b");
        int sideFlip = resource(context, "id", "risound_widget_side_cover");
        int sideA = resource(context, "id", "risound_widget_side_a");
        int sideB = resource(context, "id", "risound_widget_side_b");
        // SoundCloud's builder sets its own cover view every build; the flippers above draw the covers instead.
        int iconId = resource(context, "id", "icon");
        if (iconId != 0) views.setViewVisibility(iconId, View.GONE);

        if (plan.fullCover) {
            if (coverFlip != 0) {
                views.setViewVisibility(coverFlip, View.VISIBLE);
                if (interactive) wireOpen(context, views, coverFlip);
                Bitmap cover = createCoverBitmap(now.cover, widthPx, heightPx,
                        Math.min(cardRadiusPx(context, widthPx, heightPx),
                                WidgetSettings.style() == WidgetSettings.STYLE_EXPRESSIVE_PILL ? Float.MAX_VALUE
                                        : WidgetSettings.radiusDp() * density * renderScale), plan.showTexts);
                setCover(views, coverFlip, coverA, coverB, cover, coverKey(now.cover, widthPx, heightPx),
                        "full", widgetId, interactive);
            }
            if (sideFlip != 0) views.setViewVisibility(sideFlip, View.GONE);
            return;
        }

        if (coverFlip != 0) views.setViewVisibility(coverFlip, View.GONE);
        if (sideFlip == 0) return;
        if (!plan.sideCover) {
            views.setViewVisibility(sideFlip, View.GONE);
            return;
        }
        views.setViewVisibility(sideFlip, View.VISIBLE);
        if (interactive) wireOpen(context, views, sideFlip);
        int sizeDp = plan.extended ? SIDE_COVER_EXTENDED_DP : SIDE_COVER_DP;
        int sidePx = Math.round(sizeDp * density);
        // Never rounder than the card it sits in.
        float radius = Math.min(WidgetSettings.coverRadiusDp(), WidgetSettings.radiusDp()) * density;
        Bitmap side = createCoverBitmap(now.cover, sidePx, sidePx, radius, false);
        setCover(views, sideFlip, sideA, sideB, side, coverKey(now.cover, sidePx, sidePx),
                "side", widgetId, interactive);
    }

    private static void decorateTexts(Context context, RemoteViews views, WidgetPlan plan,
                                      int titleColor, int secondaryColor) {
        int titleId = resource(context, "id", "title_txt");
        if (titleId != 0) {
            views.setViewVisibility(titleId, plan.showTexts ? View.VISIBLE : View.GONE);
            views.setTextViewTextSize(titleId, TypedValue.COMPLEX_UNIT_SP, DesignTokens.TYPE_ROW_TITLE);
            views.setTextColor(titleId, titleColor);
        }
        int userId = resource(context, "id", "user_txt");
        if (userId != 0) {
            views.setViewVisibility(userId, plan.showTexts ? View.VISIBLE : View.GONE);
            views.setTextViewTextSize(userId, TypedValue.COMPLEX_UNIT_SP, DesignTokens.TYPE_CAPTION);
            views.setTextColor(userId, secondaryColor);
        }
    }

    private static void decorateHeart(Context context, RemoteViews views, WidgetPlan plan, boolean liked,
                                      int accent, boolean interactive, boolean lightText) {
        int heart = resource(context, "id", "btn_like");
        if (heart == 0) return;
        views.setViewVisibility(heart, plan.showLike ? View.VISIBLE : View.GONE);
        views.setImageViewResource(heart, resource(context, "drawable",
                liked ? "risound_widget_heart_active" : "risound_widget_heart"));
        // The badge behind the heart is glass of the opposite shade: dark under a light heart on a dark card,
        // light under a dark one on a light card.
        int badge = resource(context, "drawable",
                lightText ? "risound_widget_badge_circle" : "risound_widget_pill_circle");
        if (badge != 0) views.setInt(heart, "setBackgroundResource", badge);
        if (!interactive) {
            // The widget's own heart takes the cover colour in WidgetHeart; the preview has no player, so it takes
            // the accent.
            views.setInt(heart, "setColorFilter", accent);
        } else {
            views.setOnClickPendingIntent(heart, pending(context, 0x5210, ACTION_WIDGET_LIKE));
        }
    }

    private static void decorateLogo(Context context, RemoteViews views, WidgetPlan plan, int accent) {
        int logoId = resource(context, "id", "risound_widget_logo_r");
        if (logoId == 0) return;
        views.setViewVisibility(logoId, plan.showLogo ? View.VISIBLE : View.GONE);
        views.setInt(logoId, "setColorFilter", accent);
    }

    /** The progress bar is a bitmap (a widget cannot tint a ProgressBar per accent) and the time a real Chronometer. */
    private static void decorateProgress(Context context, RemoteViews views, WidgetPlan plan, Now now,
                                         int widthPx, int pad, int accent, int secondaryColor, boolean lightText,
                                         boolean interactive) {
        int rowId = resource(context, "id", "risound_widget_progress_row");
        if (rowId == 0) return;
        views.setViewVisibility(rowId, plan.showProgress ? View.VISIBLE : View.GONE);
        if (!plan.showProgress) return;
        int progressId = resource(context, "id", "risound_widget_progress");
        int timeId = resource(context, "id", "risound_widget_time");
        int durationId = resource(context, "id", "risound_widget_duration");
        if (progressId != 0) {
            if (now.positionMs >= 0 && now.durationMs > 0) {
                float density = context.getResources().getDisplayMetrics().density;
                int barWidth = Math.max(1, widthPx - 2 * pad);
                int barHeight = Math.max(2, Math.round(PROGRESS_HEIGHT_DP * density));
                int fraction = (int) Math.min(1000, Math.max(0, now.positionMs * 1000 / now.durationMs));
                int track = lightText ? PROGRESS_TRACK_LIGHT : PROGRESS_TRACK_DARK;
                views.setViewVisibility(progressId, View.VISIBLE);
                views.setImageViewBitmap(progressId, progressBitmap(barWidth, barHeight, fraction, accent, track));
            } else {
                views.setViewVisibility(progressId, View.GONE);
            }
        }
        if (timeId != 0) {
            if (now.positionMs >= 0) {
                views.setViewVisibility(timeId, View.VISIBLE);
                // In the widget the chronometer ticks by itself; the preview shows the same time, standing still.
                views.setChronometer(timeId, SystemClock.elapsedRealtime() - now.positionMs, "%s", now.playing && interactive);
                views.setTextColor(timeId, secondaryColor);
            } else {
                views.setViewVisibility(timeId, View.GONE);
            }
        }
        if (durationId != 0) {
            views.setViewVisibility(durationId, now.durationMs > 0 ? View.VISIBLE : View.GONE);
            if (now.durationMs > 0) views.setTextViewText(durationId, elapsed(now.durationMs));
            views.setTextColor(durationId, secondaryColor);
        }
    }

    private static void decorateControls(Context context, RemoteViews views, WidgetPlan plan, Now now,
                                         int accent, int idleInk, boolean interactive) {
        int compactId = resource(context, "id", "risound_widget_compact_controls");
        int rowId = resource(context, "id", "risound_widget_button_row");
        if (plan.heightCompact) {
            if (compactId != 0) views.setViewVisibility(compactId, View.VISIBLE);
            if (rowId != 0) views.setViewVisibility(rowId, View.GONE);
            configureCompactControls(context, views, now, plan, accent, idleInk, interactive);
        } else {
            if (compactId != 0) views.setViewVisibility(compactId, View.GONE);
            if (rowId != 0) views.setViewVisibility(rowId, View.VISIBLE);
            configureButtonSlots(context, views, now, accent, idleInk, interactive, plan);
        }
    }

    private static void decorateNextUp(Context context, RemoteViews views, WidgetPlan plan,
                                       List<QueueTrackItem> nextTracks) {
        int colId = resource(context, "id", "risound_widget_next_up_col");
        if (colId == 0) return;
        views.setViewVisibility(colId, plan.showNextUp ? View.VISIBLE : View.GONE);
        if (!plan.showNextUp) return;
        int headerId = resource(context, "id", "risound_widget_next_up_header");
        if (headerId != 0) views.setTextViewText(headerId, Lang.text("ДАЛЕЕ", "NEXT UP"));
        for (int slot = 1; slot <= 3; slot++) {
            int slotId = resource(context, "id", "risound_widget_next_" + slot);
            if (slotId == 0) continue;
            if (slot <= nextTracks.size()) {
                QueueTrackItem item = nextTracks.get(slot - 1);
                views.setTextViewText(slotId, item.artist != null && !item.artist.isEmpty()
                        ? item.title + " • " + item.artist : item.title);
                views.setViewVisibility(slotId, View.VISIBLE);
            } else {
                views.setViewVisibility(slotId, View.GONE);
            }
        }
    }

    /**
     * The widget's real layout at this size, filled with mock values: the settings screen shows exactly what the
     * home screen would, from the same layout and the same branches ({@link WidgetPlan}).
     *
     * @param parent The view the RemoteViews are applied into (they need one for its layout params).
     * @return The filled view, or null if the layout is missing.
     */
    public static View previewView(Context context, int widthDp, int heightDp, ViewGroup parent) {
        try {
            int layout = resource(context, "layout", LAYOUT);
            if (layout == 0) return null;
            RemoteViews views = new RemoteViews(context.getPackageName(), layout);
            Now now = new Now();
            now.cover = mockCover(context);
            now.playing = true;
            now.positionMs = 62_000;
            now.durationMs = 204_000;
            now.nextTracks.add(new QueueTrackItem("Resonance", "HOME"));
            now.nextTracks.add(new QueueTrackItem("Nightcall", "Kavinsky"));
            now.nextTracks.add(new QueueTrackItem("After Dark", "Mr.Kitty"));
            decorate(context, views, WidgetPlan.of(widthDp, heightDp), now, -1, false);
            return views.apply(context, parent);
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not draw the preview", ex);
            return null;
        }
    }

    /** A stand-in artwork: a duotone sweep in the widget's colours, so the preview goes through the real cover path. */
    private static Bitmap mockCover(Context context) {
        int surface = resolveSurfaceColor(context, WidgetSettings.colorPreset(), null);
        int accent = resolveAccentColor(context, WidgetSettings.colorPreset(), null);
        String key = surface + "/" + accent;
        if (mockCoverBitmap != null && key.equals(mockCoverKey)) return mockCoverBitmap;
        int size = 256;
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, size, size,
                new int[]{Colors.blend(surface, accent, .55f), accent, Colors.blend(accent, 0xFF000000, .45f)},
                new float[]{0f, .55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, size, size, paint);
        paint.setShader(new android.graphics.RadialGradient(size * .72f, size * .28f, size * .55f,
                0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, size, size, paint);
        mockCoverBitmap = bitmap;
        mockCoverKey = key;
        return bitmap;
    }

    /** The preview's stand-in cover, made again only when the palette changes. */
    private static Bitmap mockCoverBitmap;
    private static String mockCoverKey;

    /** The card's corner radius in pixels: the chosen radius, the pill's half height for the pill style, never past half. */
    private static float cardRadiusPx(Context context, int widthPx, int heightPx) {
        float density = context.getResources().getDisplayMetrics().density;
        float radius = WidgetSettings.style() == WidgetSettings.STYLE_EXPRESSIVE_PILL
                ? Math.min(widthPx, heightPx) / 2f
                : WidgetSettings.radiusDp() * density;
        return Math.min(radius, Math.min(widthPx, heightPx) / 2f);
    }

    private static String coverKey(Bitmap cover, int widthPx, int heightPx) {
        return (cover == null ? "none" : cover.getGenerationId() + "/" + cover.getWidth() + "x" + cover.getHeight())
                + "@" + widthPx + "x" + heightPx;
    }

    /**
     * The child of each cover flipper last sent, and the cover in it: the next update sets the other child and flips,
     * so the launcher animates the change of cover with the layout's fade in and out. The launcher replays the
     * actions of the last RemoteViews on a restart, so the two stay in step; if this process restarts the first
     * update only skips the fade.
     */
    private static final Map<String, Integer> FLIP_CHILD = new ConcurrentHashMap<>();
    private static final Map<String, String> FLIP_COVER = new ConcurrentHashMap<>();

    /**
     * Puts a cover in a two-child ViewFlipper: the same cover is only set again, a new one goes into the hidden child
     * and the flipper turns to it, with the layout's fade in and out.
     */
    private static void setCover(RemoteViews views, int flipperId, int childA, int childB, Bitmap cover,
                                 String coverKey, String target, int widgetId, boolean interactive) {
        if (flipperId == 0 || childA == 0 || childB == 0) return;
        if (cover == null) {
            views.setImageViewResource(childA, 0);
            views.setImageViewResource(childB, 0);
            views.setInt(flipperId, "setDisplayedChild", 0);
            if (interactive && widgetId >= 0) forgetFlips(widgetId);
            return;
        }
        if (!interactive || widgetId < 0) {
            views.setImageViewBitmap(childA, cover);
            views.setInt(flipperId, "setDisplayedChild", 0);
            return;
        }
        String state = widgetId + "/" + target;
        Integer shownBoxed = FLIP_CHILD.get(state);
        int shown = shownBoxed == null ? 0 : shownBoxed;
        if (coverKey.equals(FLIP_COVER.get(state))) {
            // Every RemoteViews must draw alone after the launcher re-inflates it: the shown child gets its cover.
            views.setImageViewBitmap(shown == 0 ? childA : childB, cover);
            views.setInt(flipperId, "setDisplayedChild", shown);
            return;
        }
        int next = 1 - shown;
        views.setImageViewBitmap(next == 0 ? childA : childB, cover);
        views.setInt(flipperId, "setDisplayedChild", next);
        FLIP_CHILD.put(state, next);
        FLIP_COVER.put(state, coverKey);
    }

    /** Forgets the flipper state of a widget that was removed. */
    private static void forgetFlips(int widgetId) {
        String prefix = widgetId + "/";
        FLIP_CHILD.keySet().removeIf(key -> key.startsWith(prefix));
        FLIP_COVER.keySet().removeIf(key -> key.startsWith(prefix));
    }

    private static final LruCache<String, Bitmap> PROGRESS_CACHE = new LruCache<String, Bitmap>(256 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
    };

    /** A thin rounded progress track with the accent fill, drawn because a widget cannot tint its ProgressBar. */
    private static Bitmap progressBitmap(int width, int height, int fraction, int accent, int track) {
        int[] render = WidgetRenderBudget.fit(width, height, WidgetRenderBudget.MAX_SIDE, 32 * 1024);
        width = render[0];
        height = render[1];
        String key = width + "x" + height + "/" + fraction + "/" + accent + "/" + track;
        Bitmap cached = PROGRESS_CACHE.get(key);
        if (cached != null) return cached;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float radius = height / 2f;
        paint.setColor(track);
        canvas.drawRoundRect(new RectF(0, 0, width, height), radius, radius, paint);
        if (fraction > 0) {
            paint.setColor(accent);
            float filled = Math.max(height, width * Math.min(1000, fraction) / 1000f);
            canvas.drawRoundRect(new RectF(0, 0, Math.min(width, filled), height), radius, radius, paint);
        }
        PROGRESS_CACHE.put(key, bitmap);
        return bitmap;
    }

    private static PendingIntent pending(Context context, int code, String action) {
        Intent intent = new Intent(action).setClass(context, SquarePlayerWidget.class);
        return PendingIntent.getBroadcast(context, code, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Opens the app from a part of the widget, as the cover did before it was drawn by the flipper. */
    private static void wireOpen(Context context, RemoteViews views, int viewId) {
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launch == null) return;
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        views.setOnClickPendingIntent(viewId, PendingIntent.getActivity(context, 0x5A2, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static void configureCompactControls(Context context, RemoteViews views, Now now, WidgetPlan plan,
                                                 int accent, int idleInk, boolean interactive) {
        int cPrev = resource(context, "id", "risound_widget_c_prev");
        int cPlay = resource(context, "id", "risound_widget_c_play");
        int cNext = resource(context, "id", "risound_widget_c_next");

        if (cPrev != 0) {
            views.setViewVisibility(cPrev, plan.compact ? View.GONE : View.VISIBLE);
            views.setInt(cPrev, "setColorFilter", idleInk);
            if (interactive) views.setOnClickPendingIntent(cPrev, pending(context, 0x5211, ACTION_WIDGET_PREV));
        }
        if (cPlay != 0) {
            views.setImageViewResource(cPlay, resource(context, "drawable", now.playing ? "risound_widget_pause" : "risound_widget_play"));
            views.setInt(cPlay, "setColorFilter", accent);
            if (interactive) views.setOnClickPendingIntent(cPlay, pending(context, 0x5212, ACTION_WIDGET_PLAY_PAUSE));
        }
        if (cNext != 0) {
            views.setInt(cNext, "setColorFilter", idleInk);
            if (interactive) views.setOnClickPendingIntent(cNext, pending(context, 0x5213, ACTION_WIDGET_NEXT));
        }
    }

    private static void configureButtonSlots(Context context, RemoteViews views, Now now,
                                             int accent, int idleInk, boolean interactive, WidgetPlan plan) {
        int slot1 = resource(context, "id", "risound_widget_slot_1");
        int btn1 = resource(context, "id", "risound_widget_btn_1");
        int slot2 = resource(context, "id", "risound_widget_slot_2");
        int btn2 = resource(context, "id", "risound_widget_btn_2");
        int slot3 = resource(context, "id", "risound_widget_slot_3");
        int btn3 = resource(context, "id", "risound_widget_btn_3");
        int slot4 = resource(context, "id", "risound_widget_slot_4");
        int btn4 = resource(context, "id", "risound_widget_btn_4");
        int slot5 = resource(context, "id", "risound_widget_slot_5");
        int btn5 = resource(context, "id", "risound_widget_btn_5");

        if (plan.fiveButtons) {
            // 5-Button Full Layout: Shuffle, Prev, Play, Next, Repeat
            if (slot1 != 0 && btn1 != 0) {
                views.setViewVisibility(slot1, View.VISIBLE);
                views.setViewVisibility(btn1, View.VISIBLE);
                views.setImageViewResource(btn1, resource(context, "drawable", "risound_widget_shuffle"));
                views.setInt(btn1, "setColorFilter", now.shuffled ? accent : idleInk);
                if (interactive) views.setOnClickPendingIntent(btn1, pending(context, 0x5201, ACTION_WIDGET_SHUFFLE));
            }
            if (slot5 != 0 && btn5 != 0) {
                views.setViewVisibility(slot5, View.VISIBLE);
                views.setViewVisibility(btn5, View.VISIBLE);
                views.setImageViewResource(btn5, resource(context, "drawable", "risound_widget_repeat"));
                views.setInt(btn5, "setColorFilter", now.repeating ? accent : idleInk);
                if (interactive) views.setOnClickPendingIntent(btn5, pending(context, 0x5205, ACTION_WIDGET_REPEAT));
            }
        } else {
            // 3-Button Layout: Prev, Play, Next
            if (slot1 != 0) views.setViewVisibility(slot1, View.GONE);
            if (btn1 != 0) views.setViewVisibility(btn1, View.GONE);
            if (slot5 != 0) views.setViewVisibility(slot5, View.GONE);
            if (btn5 != 0) views.setViewVisibility(btn5, View.GONE);
        }

        if (slot2 != 0 && btn2 != 0) {
            views.setViewVisibility(slot2, View.VISIBLE);
            views.setViewVisibility(btn2, View.VISIBLE);
            views.setImageViewResource(btn2, resource(context, "drawable", "risound_widget_prev"));
            views.setInt(btn2, "setColorFilter", idleInk);
            if (interactive) views.setOnClickPendingIntent(btn2, pending(context, 0x5202, ACTION_WIDGET_PREV));
        }
        if (slot3 != 0 && btn3 != 0) {
            views.setViewVisibility(slot3, View.VISIBLE);
            views.setViewVisibility(btn3, View.VISIBLE);
            views.setImageViewResource(btn3, resource(context, "drawable", now.playing ? "risound_widget_pause" : "risound_widget_play"));
            views.setInt(btn3, "setColorFilter", accent);
            if (interactive) views.setOnClickPendingIntent(btn3, pending(context, 0x5203, ACTION_WIDGET_PLAY_PAUSE));
        }
        if (slot4 != 0 && btn4 != 0) {
            views.setViewVisibility(slot4, View.VISIBLE);
            views.setViewVisibility(btn4, View.VISIBLE);
            views.setImageViewResource(btn4, resource(context, "drawable", "risound_widget_next"));
            views.setInt(btn4, "setColorFilter", idleInk);
            if (interactive) views.setOnClickPendingIntent(btn4, pending(context, 0x5204, ACTION_WIDGET_NEXT));
        }
    }

    /**
     * The cover as the widget shows it: filled to exactly {@code width x height} by cropping the middle of the
     * source (never stretched), the corners rounded, and with the bottom gradient for the texts over it.
     */
    private static Bitmap boundedBuilderCover(Bitmap cover) {
        if (cover == null || cover.isRecycled()) return null;
        try {
            int[] fitted = WidgetRenderBudget.fit(cover.getWidth(), cover.getHeight(), 512, WidgetRenderBudget.SOURCE_PIXELS);
            if (fitted[0] == cover.getWidth() && fitted[1] == cover.getHeight()
                    && cover.getAllocationByteCount() <= WidgetRenderBudget.SOURCE_PIXELS * 4L) return cover;
            String key = "builder_" + cover.getGenerationId() + "_" + cover.getWidth() + "x" + cover.getHeight();
            Bitmap cached = COVER_CACHE.get(key);
            if (cached != null && !cached.isRecycled()) return cached;
            Bitmap out = Bitmap.createBitmap(fitted[0], fitted[1], Bitmap.Config.ARGB_8888);
            new Canvas(out).drawBitmap(cover, null, new RectF(0, 0, fitted[0], fitted[1]), new Paint(Paint.FILTER_BITMAP_FLAG));
            COVER_CACHE.put(key, out);
            return out;
        } catch (RuntimeException | OutOfMemoryError ex) {
            Logger.printException(() -> "Square widget: could not scale builder artwork", ex);
            return null;
        }
    }

    private static Bitmap createCoverBitmap(Bitmap cover, int width, int height, float radiusPx, boolean gradient) {
        if (cover == null || cover.isRecycled() || width <= 0 || height <= 0) return null;
        int[] fitted = WidgetRenderBudget.fit(width, height, WidgetRenderBudget.MAX_SIDE, WidgetRenderBudget.MAX_PIXELS);
        radiusPx *= Math.min(fitted[0] / (float) width, fitted[1] / (float) height);
        width = fitted[0];
        height = fitted[1];
        int radius = Math.round(radiusPx);
        String key = "cover_" + cover.getGenerationId() + "_" + cover.getWidth() + "x" + cover.getHeight()
                + "_" + width + "x" + height + "_" + radius + "_" + gradient;
        synchronized (COVER_CACHE) {
            Bitmap cached = COVER_CACHE.get(key);
            if (cached != null && !cached.isRecycled()) return cached;
        }

        // The source rectangle that fills the target without changing the aspect ratio.
        float scale = Math.max(width / (float) cover.getWidth(), height / (float) cover.getHeight());
        int srcW = Math.min(cover.getWidth(), Math.max(1, Math.round(width / scale)));
        int srcH = Math.min(cover.getHeight(), Math.max(1, Math.round(height / scale)));
        int srcX = (cover.getWidth() - srcW) / 2;
        int srcY = (cover.getHeight() - srcH) / 2;

        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF rect = new RectF(0, 0, width, height);
        float r = Math.min(Math.max(0, radiusPx), Math.min(width, height) / 2f);
        Path path = new Path();
        path.addRoundRect(rect, r, r, Path.Direction.CW);
        canvas.clipPath(path);

        canvas.drawBitmap(cover, new android.graphics.Rect(srcX, srcY, srcX + srcW, srcY + srcH), rect, paint);
        if (gradient) {
            paint.setShader(new LinearGradient(0, height * 0.15f, 0, height,
                    new int[]{0x00000000, 0x660B0C10, 0xF00B0C10},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(rect, paint);
            paint.setShader(null);
        }
        synchronized (COVER_CACHE) {
            COVER_CACHE.put(key, output);
        }
        return output;
    }

    /**
     * The widget's size in dp. The launcher reports each axis in two orientations (MIN_WIDTH and MAX_HEIGHT in
     * portrait, MAX_WIDTH and MIN_HEIGHT in landscape, so they swap when the phone turns): the smaller of the two is
     * the short bound of that axis, the same whichever way the phone is held, and is what the layout is chosen by.
     */
    private static int[] widgetSize(Bundle options) {
        int minWidth = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) : 0;
        int maxWidth = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) : 0;
        int minHeight = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) : 0;
        int maxHeight = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) : 0;
        int width = shortBound(minWidth, maxWidth);
        int height = shortBound(minHeight, maxHeight);
        return new int[]{width > 0 ? width : 180, height > 0 ? height : 180};
    }

    private static int shortBound(int first, int second) {
        if (first <= 0) return second;
        if (second <= 0) return first;
        return Math.min(first, second);
    }

    /** The card bitmap of this size and style, kept for the next sends that want the same. */
    private static Bitmap backgroundBitmap(Context context, int widthPx, int heightPx, int surfaceColor, Bitmap cover, float renderScale) {
        String key = widthPx + "x" + heightPx + "/" + renderScale + "/" + WidgetSettings.style() + "/" + WidgetSettings.opacity()
                + "/" + WidgetSettings.radiusDp() + "/" + surfaceColor + "/" + WidgetLook.isNight()
                + "/" + (cover == null ? 0 : cover.getGenerationId());
        synchronized (BACKGROUND_CACHE) {
            Bitmap cached = BACKGROUND_CACHE.get(key);
            if (cached != null && !cached.isRecycled()) return cached;
        }
        Bitmap made = createBackgroundBitmap(context, WidgetSettings.style(), WidgetSettings.opacity(),
                WidgetSettings.radiusDp(), surfaceColor, cover, widthPx, heightPx, renderScale);
        synchronized (BACKGROUND_CACHE) {
            BACKGROUND_CACHE.put(key, made);
        }
        return made;
    }

    private static volatile Field positionField;

    /** Where the track is, from the player's last progress report; -1 when none came yet. */
    private static long playbackPositionMs() {
        try {
            Field field = positionField;
            if (field == null) {
                field = PlaybackEvents.class.getDeclaredField("lastPosition");
                field.setAccessible(true);
                positionField = field;
            }
            long position = field.getLong(null);
            return position < 0 ? -1 : position;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /** The length of the track the widget item holds, or -1 when it cannot be read. */
    private static long trackDurationMs(Object item) {
        if (item == null) return -1;
        Object track = item;
        for (String name : new String[]{"getTrack", "getPlayable", "getPlayQueueItem"}) {
            try {
                Object next = Getters.get(track, name);
                if (next != null) {
                    track = next;
                    break;
                }
            } catch (Throwable ignored) {
            }
        }
        for (Object candidate : new Object[]{track, item}) {
            for (String name : new String[]{"getDuration", "duration"}) {
                try {
                    Object value = Getters.get(candidate, name);
                    if (value instanceof Number) {
                        long ms = ((Number) value).longValue();
                        if (ms > 0) return ms;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return -1;
    }

    private static String elapsed(long ms) {
        long seconds = Math.max(0, ms) / 1000;
        return String.format(java.util.Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** True for a colour light enough that dark text reads on it. */
    private static boolean isLightColor(int color) {
        double luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return luminance > 0.6;
    }

    public static int resolveAccentColor(Context context, int colorPreset, Bitmap cover) {
        switch (colorPreset) {
            case WidgetSettings.COLOR_PRESET_TURQUOISE:
                return 0xFF00E5C0;
            case WidgetSettings.COLOR_PRESET_TANGERINE:
                return 0xFFFF7700;
            case WidgetSettings.COLOR_PRESET_ULTRAMARINE:
                return 0xFF4C7BFE;
            case WidgetSettings.COLOR_PRESET_AMOLED:
                return 0xFFFFFFFF;
            case WidgetSettings.COLOR_PRESET_ADAPTIVE:
                return extractCoverColor(cover, 0xFF4C7BFE);
            case WidgetSettings.COLOR_PRESET_THEME:
                int special = RiSoundTheme.palette(context, "special");
                return special != 0 ? special : 0xFF4C7BFE;
            case WidgetSettings.COLOR_PRESET_MONET:
            default:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        boolean isDark = (context.getResources().getConfiguration().uiMode
                                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
                        return context.getColor(isDark
                                ? android.R.color.system_accent1_200
                                : android.R.color.system_accent1_600);
                    } catch (Throwable ignored) {
                    }
                }
                int s = RiSoundTheme.palette(context, "special");
                return s != 0 ? s : 0xFF4C7BFE;
        }
    }

    public static int resolveSurfaceColor(Context context, int colorPreset, Bitmap cover) {
        switch (colorPreset) {
            case WidgetSettings.COLOR_PRESET_TURQUOISE:
                return 0xFF0D1E1B;
            case WidgetSettings.COLOR_PRESET_TANGERINE:
                return 0xFF22160F;
            case WidgetSettings.COLOR_PRESET_ULTRAMARINE:
                return 0xFF0F1426;
            case WidgetSettings.COLOR_PRESET_AMOLED:
                return 0xFF000000;
            case WidgetSettings.COLOR_PRESET_ADAPTIVE:
                return extractCoverColor(cover, 0xFF14141C);
            case WidgetSettings.COLOR_PRESET_THEME:
                int surf = RiSoundTheme.palette(context, "surface");
                return surf != 0 ? surf : 0xFF16161E;
            case WidgetSettings.COLOR_PRESET_MONET:
            default:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        boolean isDark = (context.getResources().getConfiguration().uiMode
                                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
                        return context.getColor(isDark
                                ? android.R.color.system_neutral1_900
                                : android.R.color.system_neutral1_100);
                    } catch (Throwable ignored) {
                    }
                }
                int sf = RiSoundTheme.palette(context, "surface");
                return sf != 0 ? sf : 0xFF16161E;
        }
    }

    public static final class QueueTrackItem {
        public final String title;
        public final String artist;

        public QueueTrackItem(String title, String artist) {
            this.title = title;
            this.artist = artist;
        }
    }

    public static List<QueueTrackItem> getNextQueueTracks(int maxCount) {
        List<QueueTrackItem> result = new ArrayList<>();
        try {
            Object manager = PlayModeButton.queueManager();
            if (manager == null) return result;
            Object queue = PlayQueueApi.queue(manager);
            if (queue == null) return result;
            int pos = PlayQueueApi.position(manager);
            List<?> items = null;
            try {
                items = (List<?>) queue.getClass().getMethod("items").invoke(queue);
            } catch (Throwable ignored) {
            }
            if (items == null) {
                try {
                    items = (List<?>) queue.getClass().getMethod("getEntries").invoke(queue);
                } catch (Throwable ignored) {
                }
            }
            if (items == null) return result;

            for (int i = pos + 1; i < items.size() && result.size() < maxCount; i++) {
                Object item = items.get(i);
                if (item == null) continue;
                String title = null;
                String artist = null;

                // 1. Check nested track / playable
                Object track = Getters.get(item, "getTrack");
                if (track == null) track = Getters.get(item, "getPlayable");
                if (track == null) track = Getters.get(item, "getPlayQueueItem");
                if (track != null) {
                    Object t = Getters.get(track, "getTrack");
                    if (t != null) track = t;
                }
                if (track == null) track = item;

                Object titleObj = Getters.get(track, "getTitle");
                if (titleObj instanceof CharSequence) title = titleObj.toString().trim();

                Object artistObj = Getters.get(track, "getCreatorName");
                if (artistObj == null) artistObj = Getters.get(track, "getArtist");
                if (artistObj == null) artistObj = Getters.get(track, "getUsername");
                if (artistObj instanceof CharSequence) artist = artistObj.toString().trim();

                // 2. Reflection fallback across fields
                if (title == null || title.isEmpty() || isTechnicalString(title)) {
                    for (Field f : track.getClass().getDeclaredFields()) {
                        f.setAccessible(true);
                        Object val = f.get(track);
                        if (val instanceof String) {
                            String s = (String) val;
                            if (!isTechnicalString(s)) {
                                if (title == null || isTechnicalString(title)) title = s;
                                else if (artist == null) { artist = s; break; }
                            }
                        }
                    }
                }

                if (title != null && !title.isEmpty() && !isTechnicalString(title)) {
                    result.add(new QueueTrackItem(title, (artist != null && !isTechnicalString(artist)) ? artist : ""));
                }
            }
        } catch (Throwable ignored) {
        }
        return result;
    }

    private static boolean isTechnicalString(String s) {
        if (s == null || s.isEmpty()) return true;
        String lower = s.toLowerCase(Locale.ROOT);
        return lower.startsWith("urn:") || lower.equals("play_next") || lower.equals("auto_play")
                || lower.equals("reco") || lower.equals("recommended") || lower.equals("explicit")
                || lower.equals("system") || lower.equals("none") || lower.startsWith("http://")
                || lower.startsWith("https://");
    }

    /** The colour a cover gives the widget, kept with the cover: an update reads the same pixels again and again. */
    private static final Object COLOR_MEMO = new Object();
    private static WeakReference<Bitmap> colorMemoCover = new WeakReference<>(null);
    private static int colorMemoGeneration;
    /** 0 when the cover had no colour (the caller's default is used then). */
    private static int colorMemoColor;

    public static int extractCoverColor(Bitmap cover, int defaultColor) {
        if (cover == null || cover.isRecycled()) return defaultColor;
        synchronized (COLOR_MEMO) {
            if (colorMemoCover.get() == cover && colorMemoGeneration == cover.getGenerationId()) {
                return colorMemoColor != 0 ? colorMemoColor : defaultColor;
            }
        }
        int found = 0;
        try {
            int w = cover.getWidth();
            int h = cover.getHeight();
            long r = 0, g = 0, b = 0;
            int count = 0;
            for (int y = h / 2; y < h; y += Math.max(1, h / 8)) {
                for (int x = w / 4; x < 3 * w / 4; x += Math.max(1, w / 8)) {
                    int pixel = cover.getPixel(x, y);
                    if (Color.alpha(pixel) > 100) {
                        r += Color.red(pixel);
                        g += Color.green(pixel);
                        b += Color.blue(pixel);
                        count++;
                    }
                }
            }
            if (count > 0) found = Color.rgb((int) (r / count), (int) (g / count), (int) (b / count));
        } catch (Throwable ignored) {
        }
        synchronized (COLOR_MEMO) {
            colorMemoCover = new WeakReference<>(cover);
            colorMemoGeneration = cover.getGenerationId();
            colorMemoColor = found;
        }
        return found != 0 ? found : defaultColor;
    }

    public static Bitmap createBackgroundBitmap(Context context, int style, int opacityPercent, int radiusDp, int surfaceColor, Bitmap cover) {
        return createBackgroundBitmap(context, style, opacityPercent, radiusDp, surfaceColor, cover, 300, 300);
    }

    public static Bitmap createBackgroundBitmap(Context context, int style, int opacityPercent, int radiusDp, int surfaceColor, Bitmap cover, int widthPx, int heightPx) {
        return createBackgroundBitmap(context, style, opacityPercent, radiusDp, surfaceColor, cover, widthPx, heightPx, 1f);
    }

    private static Bitmap createBackgroundBitmap(Context context, int style, int opacityPercent, int radiusDp, int surfaceColor, Bitmap cover, int widthPx, int heightPx, float renderScale) {
        if (widthPx <= 0) widthPx = 300;
        if (heightPx <= 0) heightPx = 300;
        int[] fitted = WidgetRenderBudget.fit(widthPx, heightPx, WidgetRenderBudget.MAX_SIDE, WidgetRenderBudget.MAX_PIXELS);
        renderScale *= Math.min(fitted[0] / (float) widthPx, fitted[1] / (float) heightPx);
        widthPx = fitted[0];
        heightPx = fitted[1];
        Bitmap bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float density = context.getResources().getDisplayMetrics().density * renderScale;
        // One radius for the card and everything drawn in it: the pill is cut to half its short side, and no radius
        // is ever past half of it.
        float r = style == WidgetSettings.STYLE_EXPRESSIVE_PILL
                ? Math.min(widthPx, heightPx) / 2f
                : radiusDp * density;
        r = Math.min(r, Math.min(widthPx, heightPx) / 2f);

        int alpha = Math.round(255 * (opacityPercent / 100f));
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        RectF rect = new RectF(0, 0, widthPx, heightPx);
        Path path = new Path();
        path.addRoundRect(rect, r, r, Path.Direction.CW);
        canvas.clipPath(path);

        switch (style) {
            case WidgetSettings.STYLE_TRANSPARENT:
                break;
            case WidgetSettings.STYLE_MONET:
                int monetSurf = resolveSurfaceColor(context, WidgetSettings.COLOR_PRESET_MONET, cover);
                int monetAcc = resolveAccentColor(context, WidgetSettings.COLOR_PRESET_MONET, cover);
                paint.setColor((monetSurf & 0x00FFFFFF) | (alpha << 24));
                canvas.drawRect(rect, paint);
                paint.setShader(new LinearGradient(0, 0, widthPx, heightPx, (monetAcc & 0x00FFFFFF) | (0x28 << 24), 0x00000000, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * density);
                paint.setColor((monetAcc & 0x00FFFFFF) | (0x40 << 24));
                canvas.drawRoundRect(rect, r, r, paint);
                break;
            case WidgetSettings.STYLE_COVER_COLOR:
                int coverColor = extractCoverColor(cover, surfaceColor);
                paint.setColor((coverColor & 0x00FFFFFF) | (alpha << 24));
                canvas.drawRect(rect, paint);
                paint.setShader(new LinearGradient(0, heightPx * 0.35f, 0, heightPx, 0x00000000, 0x85000000, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);
                paint.setShader(null);
                break;
            case WidgetSettings.STYLE_THEME_COLOR:
                paint.setColor((surfaceColor & 0x00FFFFFF) | (alpha << 24));
                canvas.drawRect(rect, paint);
                paint.setShader(new LinearGradient(0, heightPx * 0.35f, 0, heightPx, 0x00000000, 0x80000000, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);
                paint.setShader(null);
                break;
            case WidgetSettings.STYLE_AMOLED:
                paint.setColor(0xFF000000);
                if (alpha < 255) paint.setAlpha(alpha);
                canvas.drawRect(rect, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.2f * density);
                paint.setColor(0x22FFFFFF);
                canvas.drawRoundRect(rect, r, r, paint);
                break;
            case WidgetSettings.STYLE_EXPRESSIVE_PILL:
                paint.setColor((surfaceColor & 0x00FFFFFF) | (alpha << 24));
                canvas.drawRect(rect, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * density);
                paint.setColor(0x35FFFFFF);
                canvas.drawRoundRect(rect, r, r, paint);
                break;
            case WidgetSettings.STYLE_FROSTED_GLASS:
            default:
                paint.setColor((surfaceColor & 0x00FFFFFF) | (alpha << 24));
                canvas.drawRect(rect, paint);
                paint.setShader(new LinearGradient(0, 0, 0, heightPx * 0.45f, 0x28FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * density);
                paint.setColor(0x30FFFFFF);
                canvas.drawRoundRect(rect, r, r, paint);
                break;
        }
        return bitmap;
    }

    static RemoteViews emptyViews(Context context) {
        int layoutId = resource(context, "layout", EMPTY_LAYOUT);
        if (layoutId == 0) return null;
        RemoteViews views = new RemoteViews(context.getPackageName(), layoutId);
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pending = PendingIntent.getActivity(context, 0x5A2, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            int body = resource(context, "id", "widget_body");
            if (body != 0) {
                views.setOnClickPendingIntent(body, pending);
            }
        }
        return views;
    }

    private static Map<Integer, Integer> swaps(Context context) {
        Map<Integer, Integer> map = swaps;
        if (map != null) return map;
        map = new HashMap<>();
        for (String[] swap : SWAPS) {
            int theirs = resource(context, swap[0], swap[1]);
            int ours = resource(context, swap[0], swap[2]);
            if (theirs != 0 && ours != 0) map.put(theirs, ours);
        }
        swaps = map;
        return map;
    }

    private static int resource(Context context, String type, String name) {
        return context.getResources().getIdentifier(name, type, context.getPackageName());
    }

    private static Method buildMethod(Class<?> builderClass) {
        Method known = build;
        if (known != null && known.getDeclaringClass().isAssignableFrom(builderClass)) return known;
        for (Method method : builderClass.getMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length == 3 && parameters[0] == Context.class && RemoteViews.class.isAssignableFrom(method.getReturnType())) {
                build = method;
                return method;
            }
        }
        return null;
    }

    private static Field field(Class<?> owner, Class<?> type, String typeName) {
        String key = owner.getName() + "/" + (type != null ? type.getName() : "*" + typeName);
        Object known = FIELDS.get(key);
        if (known != null) return known == MISSING_FIELD ? null : (Field) known;
        Object found = MISSING_FIELD;
        for (Field f : owner.getDeclaredFields()) {
            boolean matches = type != null ? type.isAssignableFrom(f.getType()) : f.getType().getName().endsWith(typeName);
            if (matches) {
                f.setAccessible(true);
                found = f;
                break;
            }
        }
        FIELDS.put(key, found);
        return found == MISSING_FIELD ? null : (Field) found;
    }

    private static Object valueOfType(Object owner, Class<?> type) throws IllegalAccessException {
        Field f = field(owner.getClass(), type, null);
        return f == null ? null : f.get(owner);
    }

    private static Object valueEndingWith(Object owner, String typeName) throws IllegalAccessException {
        Field f = field(owner.getClass(), null, typeName);
        return f == null ? null : f.get(owner);
    }

    private static void setOfType(Object owner, Class<?> type, Object value) throws IllegalAccessException {
        Field f = field(owner.getClass(), type, null);
        if (f != null) f.set(owner, value);
    }

    private static void setEndingWith(Object owner, String typeName, Object value) throws IllegalAccessException {
        Field f = field(owner.getClass(), null, typeName);
        if (f != null) f.set(owner, value);
    }

    private static Class<?> interfaceEndingWith(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Class<?> candidate : current.getInterfaces()) if (candidate.getName().endsWith(name)) return candidate;
        }
        throw new IllegalStateException("No " + name + " in " + type);
    }
}
