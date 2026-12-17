package com.risound.extension.ui.theme;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;

import com.risound.extension.settings.Settings;

/**
 * The day or night look of the app, chosen in Settings, Appearance ("Theme mode") and kept in
 * {@link Settings#THEME_MODE}: {@link #MODE_DARK} (the default), {@link #MODE_LIGHT}, or {@link #MODE_SYSTEM}, which
 * follows the phone's own dark theme.
 * <p>
 * The mode decides which of SoundCloud's resources are read (its {@code -night} files or the day ones), which palette
 * RiSound's own screens draw with ({@link RiSoundTheme#palette}) and which half of the resource table is the look
 * ({@link ThemeTableBuilder}); the look is part of {@link RiSoundTheme.Theme#key()}, so a table built for another one
 * is never reused.
 * <p>
 * A theme flagged {@code darkOnly} in themes.json keeps its dark look in every mode ({@link RiSoundTheme#isNight}).
 * Always dark, whatever the mode: the player, RiSound's settings and import screens ({@code ReVancedSettingsActivity},
 * {@code LocalActivity}, which force it) and the start screen.
 */
public final class NightMode {
    /** The values of {@link Settings#THEME_MODE}. Dark is the default: the app looks as it always did. */
    public static final long MODE_DARK = 0;
    public static final long MODE_LIGHT = 1;
    public static final long MODE_SYSTEM = 2;

    private NightMode() {
    }

    /** The chosen mode; an unknown stored value counts as dark. */
    public static long getThemeMode() {
        long mode = Settings.getLong(Settings.THEME_MODE, MODE_DARK);
        return mode == MODE_LIGHT || mode == MODE_SYSTEM ? mode : MODE_DARK;
    }

    /** True when these resources are in the phone's night (dark) configuration now. */
    private static boolean systemNight(Resources resources) {
        return (resources.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    /** True when the light look is drawn now: the Light mode, or the System mode on a phone in its day configuration. */
    public static boolean isLightConfig(Context context) {
        long mode = getThemeMode();
        if (mode == MODE_LIGHT) return true;
        if (mode == MODE_DARK) return false;
        return !systemNight(context.getResources());
    }

    /** True when the dark look is drawn now. A {@code darkOnly} theme is not asked here, see {@link RiSoundTheme#isNight}. */
    public static boolean isNight(Context context) {
        return !isLightConfig(context);
    }

    /**
     * Tells the looks apart in a theme's key: the mode and, for System, the look the phone has now; nothing for a
     * theme that is always dark. The same colours drawn in another look are another resource table.
     */
    static String lookKey(Resources resources, boolean darkOnly) {
        if (darkOnly) return "dark";
        long mode = getThemeMode();
        if (mode == MODE_LIGHT) return "light";
        if (mode == MODE_SYSTEM) return "system-" + (systemNight(resources) ? "night" : "day");
        return "dark";
    }

    /**
     * Puts the chosen mode into Android's own per-app dark mode (Android 12+), so the app's resources (SoundCloud's
     * night files, System UI) follow it too. Called once at the start, before the theme is applied.
     */
    public static void apply(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                UiModeManager modes = context.getSystemService(UiModeManager.class);
                if (modes != null) {
                    long mode = getThemeMode();
                    modes.setApplicationNightMode(mode == MODE_LIGHT ? UiModeManager.MODE_NIGHT_NO
                            : mode == MODE_SYSTEM ? UiModeManager.MODE_NIGHT_AUTO : UiModeManager.MODE_NIGHT_YES);
                }
            } catch (Throwable ignored) {}
        }
    }

    /** Gives an activity the dark look; call from {@code attachBaseContext} after the super call. */
    static void forceDark(Activity activity, Context base) {
        override(activity, base, true);
    }

    /** Gives an activity the light look; call from {@code attachBaseContext} after the super call. */
    static void forceLight(Activity activity, Context base) {
        override(activity, base, false);
    }

    private static void override(Activity activity, Context base, boolean night) {
        try {
            // Only the night bit is set: the other fields of the override stay at their defaults and follow the
            // activity's own configuration (a full copy would pin them, the screen's orientation among them).
            Configuration override = new Configuration();
            int mode = base.getResources().getConfiguration().uiMode;
            override.uiMode = (mode & ~Configuration.UI_MODE_NIGHT_MASK)
                    | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
            activity.applyOverrideConfiguration(override);
        } catch (Throwable ignored) {
            // Silently ignore if resources/assets were already accessed by framework
        }
    }
}
