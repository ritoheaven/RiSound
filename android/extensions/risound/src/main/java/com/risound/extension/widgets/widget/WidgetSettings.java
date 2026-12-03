package com.risound.extension.widgets.widget;

import android.content.Context;

import com.risound.extension.ui.settings.Settings;

/**
 * Settings for desktop player widget (1x2, 1x4, 2x2, 2x4 adaptive):
 * Background styles, presets, Monet dynamic colors, waveform, next-up list,
 * opacity, corner radius, cover modes, button ordering, spacing and element visibility.
 */
public final class WidgetSettings {
    public static final int STYLE_TRANSPARENT = 0;
    public static final int STYLE_FROSTED_GLASS = 1;
    public static final int STYLE_COVER_COLOR = 2;
    public static final int STYLE_THEME_COLOR = 3;
    public static final int STYLE_AMOLED = 4;
    public static final int STYLE_EXPRESSIVE_PILL = 5;
    public static final int STYLE_MONET = 6;

    public static final int PRESET_FROSTED_GLASS = 0;
    public static final int PRESET_MINIMAL_TRANSPARENT = 1;
    public static final int PRESET_ALBUM_ADAPTIVE = 2;
    public static final int PRESET_AMOLED_CONTRAST = 3;
    public static final int PRESET_EXPRESSIVE_PILL = 4;
    public static final int PRESET_MONET_EXPRESSIVE = 5;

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

    public static final String KEY_STYLE = "risound_widget_style";
    public static final String KEY_PRESET = "risound_widget_preset";
    public static final String KEY_COLOR_PRESET = "risound_widget_color_preset";
    public static final String KEY_OPACITY = "risound_widget_opacity";
    public static final String KEY_RADIUS = "risound_widget_radius";
    public static final String KEY_PADDING = "risound_widget_padding";

    public static final String KEY_COVER_MODE = "risound_widget_cover_mode";
    public static final String KEY_COVER_SCALE = "risound_widget_cover_scale";
    public static final String KEY_COVER_RADIUS = "risound_widget_cover_radius";

    public static final String KEY_BUTTON_PADDING = "risound_widget_btn_padding";
    public static final String KEY_SHOW_SHUFFLE = "risound_widget_show_shuffle";
    public static final String KEY_SHOW_REPEAT = "risound_widget_show_repeat";
    public static final String KEY_SHOW_LIKE = "risound_widget_show_like";
    public static final String KEY_SHOW_LOGO_R = "risound_widget_show_logo_r";
    public static final String KEY_COMPACT_BUTTONS = "risound_widget_compact_buttons";
    public static final String KEY_SHOW_CONTROLS = "risound_widget_show_controls";
    public static final String KEY_SHOW_TEXTS = "risound_widget_show_texts";
    public static final String KEY_SHOW_COVER = "risound_widget_show_cover";
    public static final String KEY_SHOW_WAVEFORM = "risound_widget_show_waveform";
    public static final String KEY_SHOW_NEXT_UP = "risound_widget_show_next_up";
    public static final String KEY_BUTTON_ORDER = "risound_widget_btn_order";

    public static final String DEFAULT_BUTTON_ORDER = "shuffle,prev,play,next,repeat";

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
        return (int) Settings.getLong(KEY_OPACITY, 85);
    }

    public static void setOpacity(int opacity) {
        Settings.putLong(KEY_OPACITY, Math.max(0, Math.min(100, opacity)));
    }

    public static int radiusDp() {
        return (int) Settings.getLong(KEY_RADIUS, 28);
    }

    public static void setRadiusDp(int radius) {
        Settings.putLong(KEY_RADIUS, Math.max(0, Math.min(40, radius)));
    }

    public static int paddingDp() {
        return (int) Settings.getLong(KEY_PADDING, 0);
    }

    public static void setPaddingDp(int padding) {
        Settings.putLong(KEY_PADDING, Math.max(0, Math.min(24, padding)));
    }

    public static int buttonPaddingDp() {
        return (int) Settings.getLong(KEY_BUTTON_PADDING, 4);
    }

    public static void setButtonPaddingDp(int padding) {
        Settings.putLong(KEY_BUTTON_PADDING, Math.max(0, Math.min(20, padding)));
    }

    public static int coverMode() {
        if (!showCover()) return COVER_MODE_HIDDEN;
        return (int) Settings.getLong(KEY_COVER_MODE, COVER_MODE_FULL);
    }

    public static void setCoverMode(int mode) {
        Settings.putLong(KEY_COVER_MODE, mode);
        setShowCover(mode != COVER_MODE_HIDDEN);
    }

    public static int coverScale() {
        return (int) Settings.getLong(KEY_COVER_SCALE, 100);
    }

    public static void setCoverScale(int scale) {
        Settings.putLong(KEY_COVER_SCALE, Math.max(50, Math.min(150, scale)));
    }

    public static int coverRadiusDp() {
        return (int) Settings.getLong(KEY_COVER_RADIUS, 16);
    }

    public static void setCoverRadiusDp(int radius) {
        Settings.putLong(KEY_COVER_RADIUS, Math.max(0, Math.min(36, radius)));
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

    public static boolean showControls() {
        return Settings.getBoolean(KEY_SHOW_CONTROLS, true);
    }

    public static void setShowControls(boolean show) {
        Settings.putBoolean(KEY_SHOW_CONTROLS, show);
    }

    public static boolean showShuffle() {
        return Settings.getBoolean(KEY_SHOW_SHUFFLE, true);
    }

    public static void setShowShuffle(boolean show) {
        Settings.putBoolean(KEY_SHOW_SHUFFLE, show);
    }

    public static boolean showRepeat() {
        return Settings.getBoolean(KEY_SHOW_REPEAT, true);
    }

    public static void setShowRepeat(boolean show) {
        Settings.putBoolean(KEY_SHOW_REPEAT, show);
    }

    public static String buttonOrder() {
        return Settings.getString(KEY_BUTTON_ORDER, DEFAULT_BUTTON_ORDER);
    }

    public static void setButtonOrder(String order) {
        Settings.putString(KEY_BUTTON_ORDER, order);
    }

    public static void resetToDefaults() {
        setStyle(STYLE_MONET);
        setColorPreset(COLOR_PRESET_MONET);
        setOpacity(85);
        setRadiusDp(28);
        setPaddingDp(0);
        setButtonPaddingDp(4);
        setCoverMode(COVER_MODE_SIDE);
        setCoverRadiusDp(14);
        setCoverScale(100);
        setShowCover(true);
        setShowTexts(true);
        setShowWaveform(true);
        setShowNextUp(true);
        setShowLike(true);
        setShowLogoR(true);
        setCompactButtons(false);
        setShowControls(true);
        setShowShuffle(true);
        setShowRepeat(true);
        setButtonOrder(DEFAULT_BUTTON_ORDER);
    }

    public static void applyPreset(int presetId) {
        switch (presetId) {
            case PRESET_MINIMAL_TRANSPARENT:
                setStyle(STYLE_TRANSPARENT);
                setColorPreset(COLOR_PRESET_MONET);
                setOpacity(0);
                setRadiusDp(20);
                setCoverMode(COVER_MODE_SIDE);
                setCoverRadiusDp(12);
                setButtonPaddingDp(4);
                setButtonOrder("prev,play,next");
                break;
            case PRESET_ALBUM_ADAPTIVE:
                setStyle(STYLE_COVER_COLOR);
                setColorPreset(COLOR_PRESET_ADAPTIVE);
                setOpacity(90);
                setRadiusDp(28);
                setCoverMode(COVER_MODE_FULL);
                setCoverRadiusDp(16);
                setButtonPaddingDp(4);
                setButtonOrder("shuffle,prev,play,next,repeat");
                break;
            case PRESET_AMOLED_CONTRAST:
                setStyle(STYLE_AMOLED);
                setColorPreset(COLOR_PRESET_AMOLED);
                setOpacity(100);
                setRadiusDp(20);
                setCoverMode(COVER_MODE_SIDE);
                setCoverRadiusDp(12);
                setButtonPaddingDp(4);
                setButtonOrder("shuffle,prev,play,next,repeat");
                break;
            case PRESET_EXPRESSIVE_PILL:
                setStyle(STYLE_EXPRESSIVE_PILL);
                setColorPreset(COLOR_PRESET_MONET);
                setOpacity(85);
                setRadiusDp(36);
                setCoverMode(COVER_MODE_SIDE);
                setCoverRadiusDp(24);
                setButtonPaddingDp(4);
                setButtonOrder("shuffle,prev,play,next,repeat");
                break;
            case PRESET_MONET_EXPRESSIVE:
                setStyle(STYLE_MONET);
                setColorPreset(COLOR_PRESET_MONET);
                setOpacity(90);
                setRadiusDp(28);
                setCoverMode(COVER_MODE_SIDE);
                setCoverRadiusDp(14);
                setButtonPaddingDp(4);
                setButtonOrder("shuffle,prev,play,next,repeat");
                break;
            case PRESET_FROSTED_GLASS:
            default:
                setStyle(STYLE_FROSTED_GLASS);
                setColorPreset(COLOR_PRESET_MONET);
                setOpacity(85);
                setRadiusDp(28);
                setCoverMode(COVER_MODE_FULL);
                setCoverRadiusDp(16);
                setButtonPaddingDp(4);
                setButtonOrder("shuffle,prev,play,next,repeat");
                break;
        }
    }
}
