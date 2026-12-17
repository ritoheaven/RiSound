package com.risound.extension.ui.theme;

import android.content.Context;
import android.graphics.Paint;
import android.view.View;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import app.revanced.extension.shared.Logger;
import com.risound.extension.system.shared.ui.Colors;

/**
 * The played part of the waveform in the player is drawn in colours that SoundCloud's style writes as plain numbers
 * ({@code #ff5500} and {@code #ffbf99}), not as colour resources, so the theme's colour table cannot reach them: the
 * waveform stayed orange under every theme. The paints are dynamically found and recoloured when the view gets its size.
 */
@SuppressWarnings("unused")
public final class WaveformColours {
    private static final int ORANGE_PRIMARY = 0xFFFF5500;
    private static final int ORANGE_SECONDARY = 0xFFFFBF99;

    private WaveformColours() {
    }

    /**
     * Injection point: the start of {@code WaveformView.onSizeChanged}.
     * Dynamically locates and updates waveform paints without hardcoded obfuscated field names.
     */
    public static void recolour(View waveform) {
        if (waveform == null) return;
        try {
            Context context = waveform.getContext();
            int[] colours = RiSoundTheme.darkColors(context);
            // The original look keeps SoundCloud's own orange.
            if (colours == null) return;
            int accent = colours[1];
            int secondaryAccent = Colors.blend(accent, 0xFFFFFFFF, 0.55f);

            List<Paint> paints = findPaintFields(waveform);
            boolean matched = false;

            for (Paint paint : paints) {
                int c = paint.getColor();
                if (c == ORANGE_PRIMARY) {
                    paint.setColor(accent);
                    matched = true;
                } else if (c == ORANGE_SECONDARY) {
                    paint.setColor(secondaryAccent);
                    matched = true;
                }
            }

            // Fallback: if obfuscated classes don't match initial colors, recolour first two paints
            if (!matched && paints.size() >= 2) {
                paints.get(0).setColor(accent);
                paints.get(1).setColor(secondaryAccent);
            } else if (!matched && paints.size() == 1) {
                paints.get(0).setColor(accent);
            }
        } catch (Throwable ex) {
            Logger.printDebug(() -> "WaveformColours: safely handled exception: " + ex.getMessage());
        }
    }

    private static List<Paint> findPaintFields(View waveform) {
        List<Paint> result = new ArrayList<>();
        Class<?> clazz = waveform.getClass();
        while (clazz != null && clazz != View.class && clazz != Object.class) {
            for (Field field : clazz.getDeclaredFields()) {
                if (Paint.class.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        Paint p = (Paint) field.get(waveform);
                        if (p != null) result.add(p);
                    } catch (Throwable ignored) {
                    }
                }
            }
            clazz = clazz.getSuperclass();
        }
        return result;
    }
}
