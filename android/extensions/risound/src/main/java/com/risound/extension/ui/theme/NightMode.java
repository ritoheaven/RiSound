package com.risound.extension.ui.theme;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

import com.risound.extension.ui.settings.Settings;
import com.risound.extension.ui.theme.RiSoundTheme.Theme;

/** The dark and the light look of the app: which one is drawn, and keeping one of them for a theme that has only that. */
public final class NightMode {
    /** Set while the app's dark mode is forced on by a dark-only theme. */
    private static final String FORCED_NIGHT_KEY = "risound_theme_forced_night";

    /** How a theme wants the app to follow the phone's dark mode. */
    enum Policy {
        /** The app is dark or light as the phone is. */
        FOLLOW_PHONE("", UiModeManager.MODE_NIGHT_AUTO),
        /** The design has no light version: the app stays dark. */
        ALWAYS_DARK("yes", UiModeManager.MODE_NIGHT_YES),
        /** The user chose a light custom theme: the app stays light. */
        ALWAYS_LIGHT("no", UiModeManager.MODE_NIGHT_NO);

        /** What is kept in the settings for the policy that was given to Android last. */
        final String stored;
        /** The mode of Android's per-app dark mode that carries the policy out. */
        final int uiMode;

        Policy(String stored, int uiMode) {
            this.stored = stored;
            this.uiMode = uiMode;
        }

        static Policy of(Theme theme) {
            if (theme == null) return FOLLOW_PHONE;
            return theme.darkOnly ? ALWAYS_DARK : theme.lightOnly ? ALWAYS_LIGHT : FOLLOW_PHONE;
        }
    }

    public static final long MODE_SYSTEM = 0;
    public static final long MODE_DARK = 1;
    public static final long MODE_LIGHT = 2;
    public static final String THEME_MODE_KEY = "risound_theme_mode";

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
    public static void apply(Context context, Theme theme) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                UiModeManager modes = context.getSystemService(UiModeManager.class);
                if (modes != null) {
                    modes.setApplicationNightMode(UiModeManager.MODE_NIGHT_YES);
                }
            } catch (Throwable ignored) {}
        }
        Settings.putString(FORCED_NIGHT_KEY, "yes");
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
