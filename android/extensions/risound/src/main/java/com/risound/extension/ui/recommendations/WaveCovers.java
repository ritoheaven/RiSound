package com.risound.extension.ui.recommendations;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.network.network.StreamText;

/**
 * The small covers of the tracks the wave played, for {@link WavePage}: SoundCloud's own 100-pixel picture of each, read
 * from its picture server and kept in memory while the app runs. Two at a time, so a long list does not hold the
 * network up. The image view remembers which cover it waits for, so a row given another track does not get the old one.
 */
final class WaveCovers {
    /** SoundCloud's name of its 100 by 100 pixel cover, put in place of {@code {size}} in the address template. */
    private static final String SIZE = "large";
    /** The most a cover answer may be: the 100-pixel picture is a few kilobytes. */
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    private static final LruCache<String, Bitmap> cache = new LruCache<>(48);
    private static final ExecutorService loaders = Executors.newFixedThreadPool(2);

    private WaveCovers() {
    }

    /**
     * The address of a track's small cover from SoundCloud's template (the database's, with {@code {size}} in it) or
     * from a ready address (the API's, already in the small size); null without either.
     */
    static String address(String template) {
        if (template == null || template.isEmpty() || !template.startsWith("https://")) return null;
        return template.replace("{size}", SIZE);
    }

    /** Shows the cover at {@code address} in the view, at once when it was loaded before. */
    static void show(ImageView view, String address) {
        view.setTag(address);
        view.setImageDrawable(null);
        if (address == null) return;
        Bitmap known = cache.get(address);
        if (known != null) {
            view.setImageBitmap(known);
            return;
        }
        loaders.execute(() -> {
            Bitmap bitmap = load(address);
            if (bitmap == null) return;
            cache.put(address, bitmap);
            Utils.runOnMainThread(() -> {
                if (address.equals(view.getTag())) view.setImageBitmap(bitmap);
            });
        });
    }

    private static Bitmap load(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            if (connection.getResponseCode() != 200) return null;
            byte[] bytes;
            try (InputStream in = connection.getInputStream()) {
                bytes = StreamText.readBytes(in, MAX_BYTES);  // an answer past the limit ends in the catch below
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            BitmapFactory.Options decode = new BitmapFactory.Options();
            decode.inSampleSize = Sampling.size(bounds.outWidth, bounds.outHeight);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, decode);
        } catch (Exception ex) {
            Logger.printDebug(() -> "My Wave: cover not loaded: " + ex);
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * The decode sampling: a small compressed picture can still decode to a huge bitmap, so the cover is never
     * decoded larger than needed. In a nested class of its own, because the outer one holds Android objects and
     * this arithmetic is tested on the JVM.
     */
    static final class Sampling {
        /** The cover is 100 pixels; 256 keeps it sharp on the largest density, with a 512-pixel long-side cap. */
        private static final int MAX_DECODE_DIM = 256;

        private Sampling() {
        }

        static int size(int width, int height) {
            int sample = 1;
            while ((width / sample) > MAX_DECODE_DIM * 2 || (height / sample) > MAX_DECODE_DIM * 2) sample *= 2;
            return sample;
        }
    }
}
