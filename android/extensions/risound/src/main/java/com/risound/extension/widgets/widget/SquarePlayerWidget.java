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
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.LruCache;
import android.view.KeyEvent;
import android.view.View;
import android.widget.RemoteViews;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import app.revanced.extension.shared.Logger;
import com.risound.extension.audio.player.PlayModeButton;
import com.risound.extension.audio.player.PlayModeReceiver;
import com.risound.extension.audio.player.PlayQueueApi;
import com.risound.extension.ui.recommendations.DislikeAction;
import com.risound.extension.system.shared.Getters;
import com.risound.extension.system.shared.SerialWork;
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
    private static final AtomicInteger latest = new AtomicInteger();
    private static final AtomicLong lastRefreshMs = new AtomicLong(0L);
    private static final long REFRESH_THROTTLE_MS = 450L;
    private static final int COVER_SIZE = 300;
    private static final LruCache<String, Bitmap> COVER_CACHE = new LruCache<String, Bitmap>(16) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return 1;
        }
    };

    private static final Map<String, Object> FIELDS = new ConcurrentHashMap<>();
    private static final Object MISSING_FIELD = new Object();
    private static volatile Method build;
    private static volatile Snapshot lastSnapshot;

    public static Snapshot getLastSnapshot() {
        return lastSnapshot;
    }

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
            return;
        }
        try {
            ComponentName cn = new ComponentName(context, SquarePlayerWidget.class);
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(cn);
            if (ids != null && ids.length > 0) {
                WORK.execute(() -> send(context, lastSnapshot));
            }
            // Also notify SoundCloud's provider to generate a fresh snapshot if needed
            ComponentName scCn = new ComponentName(context, SOUNDCLOUD_PROVIDER);
            int[] scIds = manager.getAppWidgetIds(scCn);
            Intent scIntent = new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            scIntent.setComponent(scCn);
            if (scIds != null && scIds.length > 0) {
                scIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, scIds);
            }
            context.sendBroadcast(scIntent);
        } catch (Throwable ex) {
            Logger.printException(() -> "SquarePlayerWidget.refreshAll error", ex);
        }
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK));
                } else {
                    v.vibrate(25);
                }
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
            } else if (ACTION_WIDGET_SHUFFLE.equals(action) || ACTION_WIDGET_REPEAT.equals(action)) {
                PlayModeButton.cycle();
                refreshAll(context);
            } else if (ACTION_WIDGET_LIKE.equals(action)) {
                String urn = com.risound.extension.audio.player.PlaybackEvents.playingUrn();
                if (urn == null) urn = com.risound.extension.audio.player.CurrentPlayState.currentUrnString();
                if (urn != null) {
                    final String targetUrn = urn;
                    WORK.execute(() -> {
                        try {
                            com.risound.extension.download.local.SoundCloudLikes.toggle(targetUrn);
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
        manager.updateAppWidget(ids, emptyViews(context));
        try {
            context.sendBroadcast(new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .setComponent(new ComponentName(context, SOUNDCLOUD_PROVIDER))
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not ask SoundCloud for its widget", ex);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int appWidgetId, android.os.Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions);
        WORK.execute(() -> {
            try {
                Snapshot snapshot = lastSnapshot;
                RemoteViews views = snapshot == null ? emptyViews(context) : squareViews(context, snapshot, newOptions);
                manager.updateAppWidget(appWidgetId, views);
            } catch (Throwable ex) {
                Logger.printException(() -> "Square widget: onAppWidgetOptionsChanged error", ex);
            }
        });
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
            int mine = latest.incrementAndGet();
            WORK.execute(() -> {
                if (mine != latest.get()) return;
                send(context, snapshot);
            });
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not update", ex);
        }
    }

    private static void send(Context context, Snapshot snapshot) {
        try {
            ComponentName square = new ComponentName(context, SquarePlayerWidget.class);
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(square);
            if (ids == null || ids.length == 0) return;
            for (int id : ids) {
                android.os.Bundle options = manager.getAppWidgetOptions(id);
                RemoteViews views = snapshot == null ? emptyViews(context) : squareViews(context, snapshot, options);
                manager.updateAppWidget(id, views);
            }
        } catch (Throwable ex) {
            Logger.printException(() -> "Square widget: could not update", ex);
        }
    }

    private static RemoteViews squareViews(Context context, Snapshot snapshot) throws Exception {
        return squareViews(context, snapshot, null);
    }

    private static RemoteViews squareViews(Context context, Snapshot snapshot, android.os.Bundle options) throws Exception {
        Object resources = snapshot.resources;
        Class<?> resourcesType = interfaceEndingWith(resources.getClass(), "WidgetResourceProvider");
        int playerLayout = (int) resourcesType.getMethod("getLayoutId").invoke(resources);
        if (snapshot.layoutId != playerLayout) return emptyViews(context);

        Object builder = snapshot.builderClass.getConstructor().newInstance();
        setEndingWith(builder, "WidgetItem", snapshot.item);
        setOfType(builder, Boolean.class, snapshot.playing);
        Bitmap scaledCover = cut(snapshot.cover);
        setOfType(builder, Bitmap.class, scaledCover);
        Object factory = snapshot.factory;

        int layout = resource(context, "layout", LAYOUT);
        Map<Integer, Integer> swapped = swaps(context);
        boolean[] liked = {false};
        Object squareResources = Proxy.newProxyInstance(resourcesType.getClassLoader(), new Class<?>[]{resourcesType},
                (proxy, method, args) -> {
                    if (method.getName().equals("getLayoutId")) return layout;
                    Object answer = method.invoke(resources, args);
                    if (answer instanceof Integer) {
                        Integer own = swapped.get(answer);
                        if (own != null) {
                            if (own == resource(context, "drawable", "risound_widget_heart_active")) liked[0] = true;
                            return own;
                        }
                    }
                    return answer;
                });
        Method buildMethod = buildMethod(builder.getClass());
        if (buildMethod == null) return emptyViews(context);
        RemoteViews square = (RemoteViews) buildMethod.invoke(builder, context, factory, squareResources);

        int minWidth = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180) : 180;
        int minHeight = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180) : 180;
        if (minWidth <= 0) minWidth = 180;
        if (minHeight <= 0) minHeight = 180;

        float density = context.getResources().getDisplayMetrics().density;
        int widthPx = Math.max(120, Math.round(minWidth * density));
        int heightPx = Math.max(80, Math.round(minHeight * density));

        boolean isHeightCompact = minHeight < 115;
        boolean isCompact = isHeightCompact && minWidth < 230;
        boolean isWide = minWidth >= 230;
        boolean isExtended = minHeight >= 210 || (minWidth >= 270 && minHeight >= 160);

        int accentColor = resolveAccentColor(context, WidgetSettings.colorPreset(), snapshot.cover);

        int mainCoverId = resource(context, "id", "icon");
        int sideCoverId = resource(context, "id", "risound_widget_side_cover");
        int scrimId = resource(context, "id", "risound_widget_scrim");
        boolean isPlaying = Boolean.TRUE.equals(snapshot.playing);

        if (isHeightCompact || isExtended) {
            // 1x2, 1x4, 2x4: compact horizontal player header with rounded side cover
            if (mainCoverId != 0) square.setViewVisibility(mainCoverId, View.GONE);
            if (scrimId != 0) square.setViewVisibility(scrimId, View.GONE);
            if (sideCoverId != 0) {
                square.setViewVisibility(sideCoverId, View.VISIBLE);
                Bitmap sideBmp = createRoundedSideCover(context, snapshot.cover, 12, isExtended ? 56 : 48);
                if (sideBmp != null) square.setImageViewBitmap(sideCoverId, sideBmp);
            }
        } else {
            // 2x2: full-bleed cover with bottom gradient scrim
            if (mainCoverId != 0) {
                square.setViewVisibility(mainCoverId, View.VISIBLE);
                if (scaledCover != null) square.setImageViewBitmap(mainCoverId, scaledCover);
            }
            if (scrimId != 0) {
                square.setViewVisibility(scrimId, WidgetSettings.showTexts() ? View.VISIBLE : View.GONE);
            }
            if (sideCoverId != 0) square.setViewVisibility(sideCoverId, View.GONE);
        }

        // Texts visibility
        int titleId = resource(context, "id", "title_txt");
        if (titleId != 0) {
            square.setViewVisibility(titleId, WidgetSettings.showTexts() ? View.VISIBLE : View.GONE);
            square.setTextViewTextSize(titleId, android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        }
        int userId = resource(context, "id", "user_txt");
        if (userId != 0) {
            square.setViewVisibility(userId, WidgetSettings.showTexts() ? View.VISIBLE : View.GONE);
        }

        // Working SoundCloud like button in top-right corner
        int heart = resource(context, "id", "btn_like");
        if (heart != 0) {
            boolean showLike = !isHeightCompact && WidgetSettings.showLike();
            square.setViewVisibility(heart, showLike ? View.VISIBLE : View.GONE);
            square.setImageViewResource(heart, resource(context, "drawable",
                    liked[0] ? "risound_widget_heart_active" : "risound_widget_heart"));
            square.setInt(heart, "setColorFilter", liked[0] ? 0xFFFF3B5C : Color.TRANSPARENT);
            Intent likeIntent = new Intent(ACTION_WIDGET_LIKE).setClass(context, SquarePlayerWidget.class);
            square.setOnClickPendingIntent(heart, PendingIntent.getBroadcast(context, 0x5210, likeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }

        // Logo "R" badge in top-left
        int logoId = resource(context, "id", "risound_widget_logo_r");
        if (logoId != 0) {
            square.setViewVisibility(logoId, (WidgetSettings.showLogoR() && !isCompact) ? View.VISIBLE : View.GONE);
            square.setInt(logoId, "setColorFilter", accentColor);
        }

        // Content padding on widget_body
        int bodyId = resource(context, "id", "widget_body");
        if (bodyId != 0 && WidgetSettings.paddingDp() > 0) {
            int pad = Math.round(WidgetSettings.paddingDp() * density);
            square.setViewPadding(bodyId, pad, pad, pad, pad);
        }

        // Compact inline controls (1x2, 1x4) vs full bottom row (2x2, 2x4)
        int compactControlsId = resource(context, "id", "risound_widget_compact_controls");
        int buttonRowId = resource(context, "id", "risound_widget_button_row");
        if (isHeightCompact) {
            if (compactControlsId != 0) square.setViewVisibility(compactControlsId, View.VISIBLE);
            if (buttonRowId != 0) square.setViewVisibility(buttonRowId, View.GONE);
            configureCompactControls(context, square, isPlaying, isCompact, accentColor);
        } else {
            if (compactControlsId != 0) square.setViewVisibility(compactControlsId, View.GONE);
            if (buttonRowId != 0) square.setViewVisibility(buttonRowId, View.VISIBLE);
            configureButtonSlots(context, square, isPlaying, false, isWide, accentColor);
        }

        // Next up queue tracks for 2x4 Extended layout (bottom block)
        int nextColId = resource(context, "id", "risound_widget_next_up_col");
        if (nextColId != 0) {
            if (isExtended && WidgetSettings.showNextUp()) {
                square.setViewVisibility(nextColId, View.VISIBLE);
                List<QueueTrackItem> nextTracks = getNextQueueTracks(3);
                for (int slot = 1; slot <= 3; slot++) {
                    int slotTxtId = resource(context, "id", "risound_widget_next_" + slot);
                    if (slotTxtId != 0) {
                        if (slot <= nextTracks.size()) {
                            QueueTrackItem item = nextTracks.get(slot - 1);
                            String text = item.artist != null && !item.artist.isEmpty()
                                    ? item.title + " • " + item.artist : item.title;
                            square.setTextViewText(slotTxtId, text);
                            square.setViewVisibility(slotTxtId, View.VISIBLE);
                        } else {
                            square.setViewVisibility(slotTxtId, View.GONE);
                        }
                    }
                }
            } else {
                square.setViewVisibility(nextColId, View.GONE);
            }
        }

        return square;
    }

    private static void configureCompactControls(Context context, RemoteViews square, boolean isPlaying, boolean isNarrow, int accentColor) {
        int cPrev = resource(context, "id", "risound_widget_c_prev");
        int cPlay = resource(context, "id", "risound_widget_c_play");
        int cNext = resource(context, "id", "risound_widget_c_next");

        if (cPrev != 0) {
            square.setViewVisibility(cPrev, isNarrow ? View.GONE : View.VISIBLE);
            Intent prevIntent = new Intent(ACTION_WIDGET_PREV).setClass(context, SquarePlayerWidget.class);
            square.setOnClickPendingIntent(cPrev, PendingIntent.getBroadcast(context, 0x5211, prevIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        if (cPlay != 0) {
            square.setImageViewResource(cPlay, resource(context, "drawable", isPlaying ? "risound_widget_pause" : "risound_widget_play"));
            square.setInt(cPlay, "setColorFilter", accentColor);
            Intent playIntent = new Intent(ACTION_WIDGET_PLAY_PAUSE).setClass(context, SquarePlayerWidget.class);
            square.setOnClickPendingIntent(cPlay, PendingIntent.getBroadcast(context, 0x5212, playIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        if (cNext != 0) {
            Intent nextIntent = new Intent(ACTION_WIDGET_NEXT).setClass(context, SquarePlayerWidget.class);
            square.setOnClickPendingIntent(cNext, PendingIntent.getBroadcast(context, 0x5213, nextIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
    }

    private static void configureButtonSlots(Context context, RemoteViews square, boolean isPlaying, boolean isCompact, boolean isWide, int accentColor) {
        boolean useCompact = isCompact || WidgetSettings.isCompactButtons();

        // Check active queue shuffle / repeat state for accent illumination
        boolean isShuffled = false;
        boolean isRepeat = false;
        try {
            Object manager = PlayModeButton.queueManager();
            if (manager != null) {
                Object q = PlayQueueApi.queue(manager);
                if (q != null) {
                    isShuffled = PlayQueueApi.isShuffled(q);
                    String rep = PlayQueueApi.repeatName(q);
                    isRepeat = rep != null && !rep.equals(PlayQueueApi.REPEAT_NONE);
                }
            }
        } catch (Throwable ignored) {
        }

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

        if (useCompact) {
            // 3-Button Layout: Prev, Play, Next
            if (slot1 != 0) square.setViewVisibility(slot1, View.GONE);
            if (btn1 != 0) square.setViewVisibility(btn1, View.GONE);
            if (slot5 != 0) square.setViewVisibility(slot5, View.GONE);
            if (btn5 != 0) square.setViewVisibility(btn5, View.GONE);

            // Slot 2: Prev
            if (slot2 != 0 && btn2 != 0) {
                square.setViewVisibility(slot2, View.VISIBLE);
                square.setViewVisibility(btn2, View.VISIBLE);
                square.setImageViewResource(btn2, resource(context, "drawable", "risound_widget_prev"));
                square.setInt(btn2, "setColorFilter", Color.TRANSPARENT);
                Intent prevIntent = new Intent(ACTION_WIDGET_PREV).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn2, PendingIntent.getBroadcast(context, 0x5202, prevIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }

            // Slot 3: Play/Pause (42x42 capsule)
            if (slot3 != 0 && btn3 != 0) {
                square.setViewVisibility(slot3, View.VISIBLE);
                square.setViewVisibility(btn3, View.VISIBLE);
                square.setImageViewResource(btn3, resource(context, "drawable", isPlaying ? "risound_widget_pause" : "risound_widget_play"));
                square.setInt(btn3, "setColorFilter", accentColor);
                Intent playIntent = new Intent(ACTION_WIDGET_PLAY_PAUSE).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn3, PendingIntent.getBroadcast(context, 0x5203, playIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }

            // Slot 4: Next
            if (slot4 != 0 && btn4 != 0) {
                square.setViewVisibility(slot4, View.VISIBLE);
                square.setViewVisibility(btn4, View.VISIBLE);
                square.setImageViewResource(btn4, resource(context, "drawable", "risound_widget_next"));
                square.setInt(btn4, "setColorFilter", Color.TRANSPARENT);
                Intent nextIntent = new Intent(ACTION_WIDGET_NEXT).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn4, PendingIntent.getBroadcast(context, 0x5204, nextIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }
        } else {
            // 5-Button Full Layout: Shuffle, Prev, Play, Next, Repeat
            // Slot 1: Shuffle
            if (slot1 != 0 && btn1 != 0) {
                square.setViewVisibility(slot1, View.VISIBLE);
                square.setViewVisibility(btn1, View.VISIBLE);
                square.setImageViewResource(btn1, resource(context, "drawable", "risound_widget_shuffle"));
                square.setInt(btn1, "setColorFilter", isShuffled ? accentColor : Color.TRANSPARENT);
                Intent shuffleIntent = new Intent(ACTION_WIDGET_SHUFFLE).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn1, PendingIntent.getBroadcast(context, 0x5201, shuffleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }

            // Slot 2: Prev
            if (slot2 != 0 && btn2 != 0) {
                square.setViewVisibility(slot2, View.VISIBLE);
                square.setViewVisibility(btn2, View.VISIBLE);
                square.setImageViewResource(btn2, resource(context, "drawable", "risound_widget_prev"));
                square.setInt(btn2, "setColorFilter", Color.TRANSPARENT);
                Intent prevIntent = new Intent(ACTION_WIDGET_PREV).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn2, PendingIntent.getBroadcast(context, 0x5202, prevIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }

            // Slot 3: Play/Pause
            if (slot3 != 0 && btn3 != 0) {
                square.setViewVisibility(slot3, View.VISIBLE);
                square.setViewVisibility(btn3, View.VISIBLE);
                square.setImageViewResource(btn3, resource(context, "drawable", isPlaying ? "risound_widget_pause" : "risound_widget_play"));
                square.setInt(btn3, "setColorFilter", accentColor);
                Intent playIntent = new Intent(ACTION_WIDGET_PLAY_PAUSE).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn3, PendingIntent.getBroadcast(context, 0x5203, playIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }

            // Slot 4: Next
            if (slot4 != 0 && btn4 != 0) {
                square.setViewVisibility(slot4, View.VISIBLE);
                square.setViewVisibility(btn4, View.VISIBLE);
                square.setImageViewResource(btn4, resource(context, "drawable", "risound_widget_next"));
                square.setInt(btn4, "setColorFilter", Color.TRANSPARENT);
                Intent nextIntent = new Intent(ACTION_WIDGET_NEXT).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn4, PendingIntent.getBroadcast(context, 0x5204, nextIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }

            // Slot 5: Repeat
            if (slot5 != 0 && btn5 != 0) {
                square.setViewVisibility(slot5, View.VISIBLE);
                square.setViewVisibility(btn5, View.VISIBLE);
                square.setImageViewResource(btn5, resource(context, "drawable", "risound_widget_repeat"));
                square.setInt(btn5, "setColorFilter", isRepeat ? accentColor : Color.TRANSPARENT);
                Intent repeatIntent = new Intent(ACTION_WIDGET_REPEAT).setClass(context, SquarePlayerWidget.class);
                square.setOnClickPendingIntent(btn5, PendingIntent.getBroadcast(context, 0x5205, repeatIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }
        }
    }

    private static Bitmap createRoundedSideCover(Context context, Bitmap cover, int radiusDp, int sizeDp) {
        if (cover == null || cover.isRecycled()) return null;
        float density = context.getResources().getDisplayMetrics().density;
        int targetSize = Math.round((sizeDp > 0 ? sizeDp : 52) * density);
        if (targetSize <= 0) targetSize = Math.round(52 * density);

        String key = "side_" + System.identityHashCode(cover) + "_" + targetSize + "_" + radiusDp;
        Bitmap cached = COVER_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) return cached;

        Bitmap output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float r = (radiusDp > 0 ? radiusDp : 12) * density;
        RectF rect = new RectF(0, 0, targetSize, targetSize);
        Path path = new Path();
        path.addRoundRect(rect, r, r, Path.Direction.CW);
        canvas.clipPath(path);

        canvas.drawBitmap(cover, null, rect, paint);
        COVER_CACHE.put(key, output);
        return output;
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

    public static Bitmap renderWaveformBitmap(int widthPx, int heightPx, int accentColor, int inactiveColor, float progress, long seed) {
        if (widthPx <= 0 || heightPx <= 0) return null;
        Bitmap bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        int barCount = Math.max(32, Math.min(64, widthPx / 6));
        float barWidth = Math.max(1.8f, (widthPx / (float) barCount) - 2.6f);
        float gap = (widthPx - (barCount * barWidth)) / (float) (barCount - 1);

        float midY = heightPx / 2f;
        float maxBarH = heightPx * 0.82f;
        java.util.Random rnd = new java.util.Random(seed);

        for (int i = 0; i < barCount; i++) {
            float x = i * (barWidth + gap);
            float share = (float) i / (float) barCount;

            double wave = Math.sin(i * 0.32 + (seed % 13)) * 0.42 + Math.cos(i * 0.17 + (seed % 7)) * 0.33 + rnd.nextFloat() * 0.25;
            float base = Math.max(0.12f, Math.min(1.0f, (float) Math.abs(wave)));
            float barH = Math.max(3f, base * maxBarH);

            paint.setColor(share <= progress ? accentColor : inactiveColor);
            RectF barRect = new RectF(x, midY - barH / 2f, x + barWidth, midY + barH / 2f);
            canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, paint);
        }
        return bitmap;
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
        String lower = s.toLowerCase();
        return lower.startsWith("urn:") || lower.equals("play_next") || lower.equals("auto_play")
                || lower.equals("reco") || lower.equals("recommended") || lower.equals("explicit")
                || lower.equals("system") || lower.equals("none") || lower.startsWith("http://")
                || lower.startsWith("https://");
    }

    public static int extractCoverColor(Bitmap cover, int defaultColor) {
        if (cover == null || cover.isRecycled()) return defaultColor;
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
            if (count > 0) {
                return Color.rgb((int) (r / count), (int) (g / count), (int) (b / count));
            }
        } catch (Throwable ignored) {
        }
        return defaultColor;
    }

    public static Bitmap createBackgroundBitmap(Context context, int style, int opacityPercent, int radiusDp, int surfaceColor, Bitmap cover) {
        return createBackgroundBitmap(context, style, opacityPercent, radiusDp, surfaceColor, cover, 300, 300);
    }

    public static Bitmap createBackgroundBitmap(Context context, int style, int opacityPercent, int radiusDp, int surfaceColor, Bitmap cover, int widthPx, int heightPx) {
        if (widthPx <= 0) widthPx = 300;
        if (heightPx <= 0) heightPx = 300;
        Bitmap bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float density = context.getResources().getDisplayMetrics().density;
        float r = radiusDp * density;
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
                float pillR = Math.min(widthPx, heightPx) / 2f;
                path.reset();
                path.addRoundRect(rect, pillR, pillR, Path.Direction.CW);
                paint.setColor((surfaceColor & 0x00FFFFFF) | (alpha << 24));
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * density);
                paint.setColor(0x35FFFFFF);
                canvas.drawRoundRect(rect, pillR, pillR, paint);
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

    private static Bitmap cut(Bitmap cover) {
        if (cover == null || cover.isRecycled()) return null;
        int side = Math.max(cover.getWidth(), cover.getHeight());
        if (side <= COVER_SIZE) return cover;
        String key = "cut_" + System.identityHashCode(cover) + "_" + cover.getWidth() + "x" + cover.getHeight();
        Bitmap cached = COVER_CACHE.get(key);
        if (cached != null && !cached.isRecycled()) return cached;
        float scale = COVER_SIZE / (float) side;
        Bitmap scaled = Bitmap.createScaledBitmap(cover, Math.max(1, Math.round(cover.getWidth() * scale)),
                Math.max(1, Math.round(cover.getHeight() * scale)), true);
        COVER_CACHE.put(key, scaled);
        return scaled;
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
