package com.risound.extension.audio.player;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.network.lyrics.LyricsClock;
import com.risound.extension.ui.settings.framework.LogoMark;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.widgets.widget.SquarePlayerWidget;

/**
 * Ensures SoundCloud's image provider authority matches RiSound's actual package name, allowing
 * Android's native MediaStyle notification to load the real, full-resolution album artwork.
 * <p>
 * Additionally caches and transmits track artwork directly to
 * {@code MediaMetadataCompat.METADATA_KEY_ALBUM_ART} and {@code METADATA_KEY_ART} on the active
 * {@code MediaSessionCompat}, ensuring Samsung One UI Now Bar, lockscreen capsules, and
 * Dynamic Island overlays always display full album artwork instead of falling back to the app icon.
 * <p>
 * The metadata is written twice over: synchronously at build time ({@link #remember}/{@link #style},
 * the cover SoundCloud already decoded) and asynchronously from the cache ({@link #publishToMediaSession}).
 */
@SuppressWarnings("unused")
public final class NotificationArtwork {
    // 320px keeps the metadata parcel (~410KB) well under Android's transaction limit.
    private static final int TARGET_ART_SIZE = 320;
    private static final String KEY_ALBUM_ART = "android.media.metadata.ALBUM_ART";
    private static final String KEY_ART = "android.media.metadata.ART";
    private static final String KEY_ALBUM_ART_URI = "android.media.metadata.ALBUM_ART_URI";
    private static final ThreadLocal<Bitmap> REMEMBERED_COVER = new ThreadLocal<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static volatile Bitmap currentArtwork;
    private static volatile String currentArtworkKey;
    private static volatile WeakReference<Bitmap> lastPublished = new WeakReference<>(null);
    /** The fallback cover, drawn once: the settings previews ask for it on every frame of their animation. */
    private static volatile Bitmap fallbackArtwork;

    private NotificationArtwork() {
    }

    /**
     * Bytecode injection point from {@code UriToUrlMapperKt.c}.
     *
     * @param original The package name SoundCloud put into the address ("com.soundcloud.android").
     * @return The package the app is actually installed under ("com.risound.app").
     */
    public static String imageProviderPackage(String original) {
        Context context = Utils.getContext();
        checkAndInjectWidgetCover();
        return context == null ? original : context.getPackageName();
    }

    /**
     * Injection point, first instruction of the metadata build: keep the cover SoundCloud already decoded for this
     * track. {@code trackAndBitmap} is overwritten later in the method, so the bitmap is read out up front.
     *
     * @param trackAndBitmap The track with its loaded cover.
     */
    public static void remember(Object trackAndBitmap) {
        REMEMBERED_COVER.remove();
        try {
            if (trackAndBitmap == null) return;
            Class<?> type = trackAndBitmap.getClass();
            java.util.List<Object[]> nested = new java.util.ArrayList<>();
            while (type != null) {
                for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                    field.setAccessible(true);
                    Object value = java.lang.reflect.Modifier.isStatic(field.getModifiers())
                        ? field.get(null) : field.get(trackAndBitmap);
                    if (value instanceof Bitmap) {
                        REMEMBERED_COVER.set((Bitmap) value);
                        return;
                    }
                    if (value != null && !field.getType().isPrimitive()
                        && !value.getClass().getName().startsWith("java.lang.")) {
                        nested.add(new Object[]{field.getName(), value});
                    }
                }
                type = type.getSuperclass();
            }
            for (Object[] entry : nested) {
                Object holder = entry[1];
                Class<?> holderType = holder.getClass();
                while (holderType != null) {
                    for (java.lang.reflect.Field field : holderType.getDeclaredFields()) {
                        if (field.getType() != Bitmap.class) continue;
                        field.setAccessible(true);
                        Object value = field.get(holder);
                        if (value instanceof Bitmap) {
                            REMEMBERED_COVER.set((Bitmap) value);
                            return;
                        }
                    }
                    holderType = holderType.getSuperclass();
                }
            }
        } catch (Throwable t) {
            Logger.printDebug(() -> "NotificationArtwork.remember: " + t.getMessage());
        }
    }

    /**
     * Injection point, just before {@code MediaMetadataCompat.Builder.build()}: the address would win over the
     * bitmap for many readers (islands, capsules, Android Auto), so it is cleared and the bitmap is put in
     * next to it. Synchronous, so every metadata SoundCloud publishes carries the cover.
     *
     * @param builder The {@code MediaMetadataCompat.Builder} with the cover already put in.
     */
    public static void style(Object builder) {
        Bitmap cover = REMEMBERED_COVER.get();
        REMEMBERED_COVER.remove();
        try {
            if (cover == null || cover.isRecycled()) cover = currentArtwork;
            if (cover == null || cover.isRecycled() || builder == null) return;
            Bitmap sized = downscaleForMetadata(cover);
            Class<?> type = builder.getClass();
            Method putString = type.getMethod("putString", String.class, String.class);
            Method putBitmap = type.getMethod("putBitmap", String.class, Bitmap.class);
            putString.invoke(builder, KEY_ALBUM_ART_URI, null);
            putBitmap.invoke(builder, KEY_ALBUM_ART, sized);
            putBitmap.invoke(builder, KEY_ART, sized);
        } catch (Throwable t) {
            Logger.printDebug(() -> "NotificationArtwork.style: " + t.getMessage());
        }
    }

    /** Downscales (never upscales, never recycles the source) to the metadata budget. */
    private static Bitmap downscaleForMetadata(Bitmap source) {
        int w = source.getWidth();
        int h = source.getHeight();
        int longest = Math.max(w, h);
        if (longest <= TARGET_ART_SIZE) return source;
        float scale = (float) TARGET_ART_SIZE / longest;
        return Bitmap.createScaledBitmap(source,
            Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), true);
    }

    /** Returns currently cached 512x512 artwork bitmap, or synthesized fallback with calligraphic "R" logo. */
    public static Bitmap getActiveArtwork() {
        if (currentArtwork != null && !currentArtwork.isRecycled()) {
            return currentArtwork;
        }
        Bitmap widgetCover = SquarePlayerWidget.getLastCover();
        if (widgetCover != null && !widgetCover.isRecycled()) {
            return widgetCover;
        }
        Bitmap fallback = fallbackArtwork;
        if (fallback == null || fallback.isRecycled()) {
            fallback = generateFallbackArtwork(Utils.getContext());
            fallbackArtwork = fallback;
        }
        return fallback;
    }

    /** Synthesizes a clean 512x512 fallback artwork with dark obsidian background and centered calligraphic "R". */
    public static Bitmap generateFallbackArtwork(Context context) {
        Bitmap bitmap = Bitmap.createBitmap(TARGET_ART_SIZE, TARGET_ART_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        int bg = 0xFF14151B;
        if (context != null) {
            int surface = RiSoundTheme.palette(context, "surface");
            if (surface != 0) bg = surface;
        }
        canvas.drawColor(bg);
        int markColor = 0xFFFFFFFF;
        if (context != null) {
            int primary = RiSoundTheme.palette(context, "primary");
            if (primary != 0) markColor = primary;
        }
        LogoMark.drawLogo(canvas, TARGET_ART_SIZE / 2f, TARGET_ART_SIZE / 2f, 220f, markColor);
        return bitmap;
    }

    /** Sets and publishes track artwork bitmap. Scales to 512x512 if necessary. */
    public static void setTrackArtwork(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return;
        WORKER.execute(() -> {
            try {
                Bitmap scaled = scaleArtwork(bitmap);
                if (scaled == null) return;
                currentArtwork = scaled;
                publishToMediaSession(scaled);
            } catch (Throwable t) {
                Logger.printException(() -> "NotificationArtwork.setTrackArtwork error", t);
            }
        });
    }

    /** Asynchronously fetches track artwork from an HTTP URL or local URI, then publishes it. */
    public static void fetchTrackArtwork(String urlString) {
        if (urlString == null || urlString.isEmpty()) return;
        if (urlString.equals(currentArtworkKey) && currentArtwork != null && !currentArtwork.isRecycled()) {
            return;
        }
        WORKER.execute(() -> {
            HttpURLConnection conn = null;
            try {
                Bitmap loaded = null;
                if (urlString.startsWith("http://") || urlString.startsWith("https://")) {
                    URL url = new URL(urlString);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(6000);
                    conn.setInstanceFollowRedirects(true);
                    conn.connect();
                    if (conn.getResponseCode() == 200) {
                        try (InputStream in = conn.getInputStream()) {
                            loaded = BitmapFactory.decodeStream(in);
                        }
                    }
                } else if (urlString.startsWith("content://") || urlString.startsWith("file://")) {
                    Context ctx = Utils.getContext();
                    if (ctx != null) {
                        try (InputStream in = ctx.getContentResolver().openInputStream(Uri.parse(urlString))) {
                            loaded = BitmapFactory.decodeStream(in);
                        }
                    }
                }
                if (loaded != null) {
                    Bitmap scaled = scaleArtwork(loaded);
                    if (scaled != loaded && !loaded.isRecycled()) {
                        loaded.recycle();
                    }
                    currentArtworkKey = urlString;
                    currentArtwork = scaled;
                    publishToMediaSession(scaled);
                }
            } catch (Throwable t) {
                Logger.printDebug(() -> "NotificationArtwork: could not load " + urlString + ": " + t.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static void checkAndInjectWidgetCover() {
        Bitmap cover = SquarePlayerWidget.getLastCover();
        if (cover != null && !cover.isRecycled() && cover != lastPublished.get()) {
            setTrackArtwork(cover);
        }
    }

    private static Bitmap scaleArtwork(Bitmap source) {
        if (source == null || source.isRecycled()) return null;
        int w = source.getWidth();
        int h = source.getHeight();
        if (w == TARGET_ART_SIZE && h == TARGET_ART_SIZE) {
            return source;
        }
        float scale = Math.max((float) TARGET_ART_SIZE / w, (float) TARGET_ART_SIZE / h);
        int targetW = Math.max(1, Math.round(w * scale));
        int targetH = Math.max(1, Math.round(h * scale));
        Bitmap scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true);
        if (targetW == TARGET_ART_SIZE && targetH == TARGET_ART_SIZE) {
            return scaled;
        }
        int x = Math.max(0, (targetW - TARGET_ART_SIZE) / 2);
        int y = Math.max(0, (targetH - TARGET_ART_SIZE) / 2);
        Bitmap cropped = Bitmap.createBitmap(scaled, x, y, TARGET_ART_SIZE, TARGET_ART_SIZE);
        if (cropped != scaled && !scaled.isRecycled()) {
            scaled.recycle();
        }
        return cropped;
    }

    /** Reflectively injects high-resolution bitmap into active MediaSessionCompat. */
    private static void publishToMediaSession(Bitmap bitmap) {
        publishToMediaSession(bitmap, 0);
    }

    private static void publishToMediaSession(Bitmap bitmap, int attempt) {
        if (bitmap == null || bitmap.isRecycled()) return;
        if (attempt == 0 && bitmap == lastPublished.get()) return;

        MAIN_HANDLER.post(() -> {
            try {
                if (bitmap.isRecycled()) return;
                Object session = LyricsClock.getMediaSession();
                if (session == null) {
                    if (attempt < 5) {
                        MAIN_HANDLER.postDelayed(() -> publishToMediaSession(bitmap, attempt + 1), 600);
                    }
                    return;
                }

                Method getControllerMethod = session.getClass().getMethod("getController");
                Object controller = getControllerMethod.invoke(session);
                if (controller == null) {
                    if (attempt < 5) {
                        MAIN_HANDLER.postDelayed(() -> publishToMediaSession(bitmap, attempt + 1), 600);
                    }
                    return;
                }
                lastPublished = new WeakReference<>(bitmap);

                Method getMetadataMethod = controller.getClass().getMethod("getMetadata");
                Object currentMetadata = getMetadataMethod.invoke(controller);

                Class<?> metadataBuilderClass = Class.forName("android.support.v4.media.MediaMetadataCompat$Builder");
                Object builder = currentMetadata != null
                        ? metadataBuilderClass.getConstructor(currentMetadata.getClass()).newInstance(currentMetadata)
                        : metadataBuilderClass.getConstructor().newInstance();

                if (currentMetadata != null) {
                    try {
                        Method getStringMethod = currentMetadata.getClass().getMethod("getString", String.class);
                        Method putStringMethod = metadataBuilderClass.getMethod("putString", String.class, String.class);

                        String title = (String) getStringMethod.invoke(currentMetadata, "android.media.metadata.TITLE");
                        if (title != null && !title.isEmpty()) {
                            String cleanTitle = title.trim();
                            if (!cleanTitle.startsWith(" ")) cleanTitle = " " + cleanTitle;
                            putStringMethod.invoke(builder, "android.media.metadata.TITLE", cleanTitle);
                            putStringMethod.invoke(builder, "android.media.metadata.DISPLAY_TITLE", cleanTitle);
                        }
                        String artist = (String) getStringMethod.invoke(currentMetadata, "android.media.metadata.ARTIST");
                        if (artist != null && !artist.isEmpty()) {
                            String cleanArtist = artist.trim();
                            if (!cleanArtist.startsWith(" ")) cleanArtist = " " + cleanArtist;
                            putStringMethod.invoke(builder, "android.media.metadata.ARTIST", cleanArtist);
                            putStringMethod.invoke(builder, "android.media.metadata.DISPLAY_SUBTITLE", cleanArtist);
                        }
                    } catch (Throwable t) {
                        Logger.printDebug(() -> "NotificationArtwork: sanitize text error: " + t.getMessage());
                    }
                }

                // The copied metadata still holds the address, which wins over the bitmap for many readers.
                try {
                    metadataBuilderClass.getMethod("putString", String.class, String.class)
                        .invoke(builder, KEY_ALBUM_ART_URI, null);
                } catch (Throwable ignored) {
                }
                Method putBitmapMethod = metadataBuilderClass.getMethod("putBitmap", String.class, Bitmap.class);
                putBitmapMethod.invoke(builder, "android.media.metadata.ALBUM_ART", bitmap);
                putBitmapMethod.invoke(builder, "android.media.metadata.ART", bitmap);
                putBitmapMethod.invoke(builder, "android.media.metadata.DISPLAY_ICON", bitmap);

                Method buildMethod = metadataBuilderClass.getMethod("build");
                Object updatedMetadata = buildMethod.invoke(builder);

                Method setMetadataMethod = session.getClass().getMethod("setMetadata", Class.forName("android.support.v4.media.MediaMetadataCompat"));
                setMetadataMethod.invoke(session, updatedMetadata);

                Logger.printInfo(() -> "NotificationArtwork: injected artwork into MediaSessionCompat (attempt " + attempt + ")");
            } catch (Throwable t) {
                Logger.printDebug(() -> "NotificationArtwork.publishToMediaSession: " + t.getMessage());
            }
        });
    }
}
