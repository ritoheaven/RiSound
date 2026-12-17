package com.risound.extension.ui.theme;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

/** The dark look of the app: it is kept for every theme, and every screen is given it. */
public final class NightMode {
    public static final long MODE_DARK = 1;

    public static long getThemeMode() {
        return MODE_DARK;
    }

    public static boolean isLightConfig(Context context) {
        return false;
    }

    private NightMode() {
    }

    /** True when the app draws its dark look now. Strictly dark mode only. */
    public static boolean isNight(Context context) {
        return true;
    }

    /**
     * Keeps the app permanently in dark mode through Android's own per-app dark mode (Android 12+).
     * SoundCloud night resources and System UI always follow dark mode.
     */
    public static void apply(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                UiModeManager modes = context.getSystemService(UiModeManager.class);
                if (modes != null) {
                    modes.setApplicationNightMode(UiModeManager.MODE_NIGHT_YES);
                }
            } catch (Throwable ignored) {}
        }
    }

    /** Gives an activity the dark look; call from {@code attachBaseContext} after the super call. */
    static void forceDark(Activity activity, Context base) {
        try {
            Configuration override = new Configuration();
            int mode = base.getResources().getConfiguration().uiMode;
            override.uiMode = (mode & ~Configuration.UI_MODE_NIGHT_MASK) | Configuration.UI_MODE_NIGHT_YES;
            activity.applyOverrideConfiguration(override);
        } catch (Throwable ignored) {
            // Silently ignore if resources/assets were already accessed by framework
        }
    }

    /** Dark only: forceLight always keeps dark mode. */
    static void forceLight(Activity activity, Context base) {
        forceDark(activity, base);
    }
}
