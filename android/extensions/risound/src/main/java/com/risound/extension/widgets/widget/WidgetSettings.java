package com.risound.extension.widgets.widget;

import android.content.Context;

import com.risound.extension.settings.Settings;

/**
 * Settings for desktop player widget (1x2, 1x4, 2x2, 2x4 adaptive):
 * Background styles, Monet dynamic colors, progress and time, next-up list,
 * opacity, corner radius, cover modes, spacing and element visibility.
 */
public final class WidgetSettings {
    public static final int STYLE_TRANSPARENT = 0;
    public static final int STYLE_FROSTED_GLASS = 1;
    public static final int STYLE_COVER_COLOR = 2;
    public static final int STYLE_THEME_COLOR = 3;
    public static final int STYLE_AMOLED = 4;
    public static final int STYLE_EXPRESSIVE_PILL = 5;
    public static final int STYLE_MONET = 6;

    public static final int COLOR_PRESET_MONET = 0;
    public static final int COLOR_PRESET_THEME = 1;
    public static final int COLOR_PRESET_TURQUOISE = 2;
    public static final int COLOR_PRESET_TANGERINE = 3;
    public static final int COLOR_PRESET_ULTRAMARINE = 4;
    public static final int COLOR_PRESET_AMOLED = 5;
    public static final int COLOR_PRESET_ADAPTIVE = 6;

    public static final int COVER_MODE_FULL = 0;
    public static final int COVER_MODE_SIDE = 1;
    public static final int COVER_MODE_HIDDEN = 2;

    /** The values the sliders open on and "Reset to defaults" writes; the settings screen shows the same numbers. */
    public static final int DEFAULT_OPACITY = 85;
    public static final int DEFAULT_RADIUS_DP = 28;
    public static final int DEFAULT_COVER_RADIUS_DP = 16;
    public static final int DEFAULT_PADDING_DP = 12;

    public static final int MIN_RADIUS_DP = 0;
    public static final int MAX_RADIUS_DP = 40;
    public static final int MIN_COVER_RADIUS_DP = 0;
    public static final int MAX_COVER_RADIUS_DP = 36;
    public static final int MIN_PADDING_DP = 0;
    public static final int MAX_PADDING_DP = 24;

    public static final String KEY_STYLE = "risound_widget_style";
    public static final String KEY_COLOR_PRESET = "risound_widget_color_preset";
    public static final String KEY_OPACITY = "risound_widget_opacity";
    public static final String KEY_RADIUS = "risound_widget_radius";
    public static final String KEY_PADDING = "risound_widget_padding";

    public static final String KEY_COVER_MODE = "risound_widget_cover_mode";
    public static final String KEY_COVER_RADIUS = "risound_widget_cover_radius";

    public static final String KEY_SHOW_LIKE = "risound_widget_show_like";
    public static final String KEY_SHOW_LOGO_R = "risound_widget_show_logo_r";
    public static final String KEY_COMPACT_BUTTONS = "risound_widget_compact_buttons";
    public static final String KEY_SHOW_TEXTS = "risound_widget_show_texts";
    public static final String KEY_SHOW_COVER = "risound_widget_show_cover";
    public static final String KEY_SHOW_WAVEFORM = "risound_widget_show_waveform";
    public static final String KEY_SHOW_NEXT_UP = "risound_widget_show_next_up";

    private WidgetSettings() {
    }

    public static void notifyChanged(Context context) {
        SquarePlayerWidget.refreshAll(context);
    }

    public static int style() {
        return (int) Settings.getLong(KEY_STYLE, STYLE_FROSTED_GLASS);
    }

    public static void setStyle(int style) {
        Settings.putLong(KEY_STYLE, style);
    }

    public static int colorPreset() {
        return (int) Settings.getLong(KEY_COLOR_PRESET, COLOR_PRESET_MONET);
    }

    public static void setColorPreset(int preset) {
        Settings.putLong(KEY_COLOR_PRESET, preset);
    }

    public static int opacity() {
        return (int) Settings.getLong(KEY_OPACITY, DEFAULT_OPACITY);
    }

    public static void setOpacity(int opacity) {
        Settings.putLong(KEY_OPACITY, Math.max(0, Math.min(100, opacity)));
    }

    public static int radiusDp() {
        return (int) Settings.getLong(KEY_RADIUS, DEFAULT_RADIUS_DP);
    }

    public static void setRadiusDp(int radius) {
        Settings.putLong(KEY_RADIUS, Math.max(MIN_RADIUS_DP, Math.min(MAX_RADIUS_DP, radius)));
    }

    public static int paddingDp() {
        return (int) Settings.getLong(KEY_PADDING, DEFAULT_PADDING_DP);
    }

    public static void setPaddingDp(int padding) {
        Settings.putLong(KEY_PADDING, Math.max(MIN_PADDING_DP, Math.min(MAX_PADDING_DP, padding)));
    }

    public static int coverMode() {
        if (!showCover()) return COVER_MODE_HIDDEN;
        return (int) Settings.getLong(KEY_COVER_MODE, COVER_MODE_FULL);
    }

    public static void setCoverMode(int mode) {
        Settings.putLong(KEY_COVER_MODE, mode);
        setShowCover(mode != COVER_MODE_HIDDEN);
    }

    public static int coverRadiusDp() {
        return (int) Settings.getLong(KEY_COVER_RADIUS, DEFAULT_COVER_RADIUS_DP);
    }

    public static void setCoverRadiusDp(int radius) {
        Settings.putLong(KEY_COVER_RADIUS, Math.max(MIN_COVER_RADIUS_DP, Math.min(MAX_COVER_RADIUS_DP, radius)));
    }

    public static boolean showCover() {
        return Settings.getBoolean(KEY_SHOW_COVER, true);
    }

    public static void setShowCover(boolean show) {
        Settings.putBoolean(KEY_SHOW_COVER, show);
    }

    public static boolean showTexts() {
        return Settings.getBoolean(KEY_SHOW_TEXTS, true);
    }

    public static void setShowTexts(boolean show) {
        Settings.putBoolean(KEY_SHOW_TEXTS, show);
    }

    /** The waveform switch's old key: the widget now shows a progress bar and a ticking time under it. */
    public static boolean showWaveform() {
        return Settings.getBoolean(KEY_SHOW_WAVEFORM, true);
    }

    public static void setShowWaveform(boolean show) {
        Settings.putBoolean(KEY_SHOW_WAVEFORM, show);
    }

    public static boolean showNextUp() {
        return Settings.getBoolean(KEY_SHOW_NEXT_UP, true);
    }

    public static void setShowNextUp(boolean show) {
        Settings.putBoolean(KEY_SHOW_NEXT_UP, show);
    }

    public static boolean showLike() {
        return Settings.getBoolean(KEY_SHOW_LIKE, true);
    }

    public static void setShowLike(boolean show) {
        Settings.putBoolean(KEY_SHOW_LIKE, show);
    }

    public static boolean showLogoR() {
        return Settings.getBoolean(KEY_SHOW_LOGO_R, true);
    }

    public static void setShowLogoR(boolean show) {
        Settings.putBoolean(KEY_SHOW_LOGO_R, show);
    }

    public static boolean isCompactButtons() {
        return Settings.getBoolean(KEY_COMPACT_BUTTONS, false);
    }

    public static void setCompactButtons(boolean compact) {
        Settings.putBoolean(KEY_COMPACT_BUTTONS, compact);
    }

    public static void resetToDefaults() {
        setStyle(STYLE_FROSTED_GLASS);
        setColorPreset(COLOR_PRESET_MONET);
        setOpacity(DEFAULT_OPACITY);
        setRadiusDp(DEFAULT_RADIUS_DP);
        setPaddingDp(DEFAULT_PADDING_DP);
        setCoverMode(COVER_MODE_FULL);
        setCoverRadiusDp(DEFAULT_COVER_RADIUS_DP);
        setShowCover(true);
        setShowTexts(true);
        setShowWaveform(true);
        setShowNextUp(true);
        setShowLike(true);
        setShowLogoR(true);
        setCompactButtons(false);
    }
}
