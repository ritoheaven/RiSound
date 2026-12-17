package com.risound.extension.ui.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.theme.ThemeBackdrop;
import com.risound.extension.ui.theme.ThemeEffect;
import com.risound.extension.ui.wallpaper.WallpaperStore;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.ui.settings.framework.SettingsScreen;
import com.risound.extension.ui.settings.framework.SettingsScreens;
import com.risound.extension.ui.settings.framework.SettingsUi;

/**
 * Settings screen of the ReVanced SoundCloud patches.
 * <p>
 * Only the shell of the screens: it shows the {@link SettingsScreen} the intent asks for and passes on what happens to
 * it (back, resume, results of other screens). The screens are built of plain Android views by {@link SettingsUi},
 * every visual detail of which (theme colors, fonts, text styles, toggle row layout, icons, spacing) is taken from the
 * SoundCloud resources by name, so the screen follows the app look, including the dark theme.
 */
@SuppressWarnings("unused")
public final class ReVancedSettingsActivity extends Activity {
    /** Which screen to open; none means the main one. */
    public static final String EXTRA_SCREEN = "risound_screen";
    /** The title of a row to scroll to and let glow once the screen is shown (the search sets it). */
    public static final String EXTRA_HIGHLIGHT = "risound_highlight";

    private static java.lang.ref.WeakReference<ReVancedSettingsActivity> currentActivity = new java.lang.ref.WeakReference<>(null);
    private View rootContentView;

    public SettingsScreen screen;
    /** What the system kept of this screen when it made it again (a fold, a split screen, a killed process), or null. */
    private Bundle restoredState;
    /** What the wallpaper looked like when this screen was built; a screen opened before a change is built again. */
    private String wallpaperStamp = WallpaperStore.stamp();

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        // Dark like SoundCloud's own screens, whatever the phone's mode.
        RiSoundTheme.forceDark(this, base);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        restoredState = savedInstanceState;

        try {
            if (BoolSettings.MATERIAL_EXPRESSIVE.get()) {
                int themeId = app.revanced.extension.shared.Utils.getResourceIdentifier(
                        app.revanced.extension.shared.ResourceType.STYLE, "Theme.Material3.DynamicColors.DayNight");
                if (themeId == 0) {
                    themeId = app.revanced.extension.shared.Utils.getResourceIdentifier(
                            app.revanced.extension.shared.ResourceType.STYLE, "Theme_Material3_DynamicColors_DayNight");
                }
                if (themeId == 0) {
                    themeId = app.revanced.extension.shared.Utils.getResourceIdentifier(
                            app.revanced.extension.shared.ResourceType.STYLE, "Theme.Material3.DayNight.NoActionBar");
                }
                if (themeId != 0) {
                    setTheme(themeId);
                }
            }
            screen = SettingsScreens.open(new SettingsUi(this), getIntent().getStringExtra(EXTRA_SCREEN));
            View content = screen.create();
            currentActivity = new java.lang.ref.WeakReference<>(this);
            rootContentView = content;
            addThemeEffect(content);
            setContentView(content);
            String highlight = getIntent().getStringExtra(EXTRA_HIGHLIGHT);
            if (highlight != null) content.postDelayed(() -> screen.revealRow(highlight), 250);
        } catch (Exception ex) {
            Logger.printException(() -> "Failed to create ReVanced settings screen", ex);
            finish();
        }
    }

    public static void reloadThemeEffect() {
        ReVancedSettingsActivity act = currentActivity.get();
        if (act != null && act.rootContentView != null) {
            act.runOnUiThread(() -> act.addThemeEffect(act.rootContentView));
        }
    }

    /** The chosen theme's animation behind the screen, over its background colour and glow. */
    private void addThemeEffect(View root) {
        ThemeEffect effect = ThemeBackdrop.forCurrentTheme(this, 1f);
        Drawable bg = root.getBackground();
        if (bg instanceof LayerDrawable) {
            LayerDrawable layers = (LayerDrawable) bg;
            if (layers.getNumberOfLayers() > 0) bg = layers.getDrawable(0);
        } else if (bg instanceof ThemeEffect) {
            bg = null;
        }
        if (effect == null) {
            root.setBackground(bg);
            return;
        }
        root.setBackground(bg == null ? effect : new LayerDrawable(new Drawable[]{bg, effect}));
    }

    /** What the system kept of this screen the last time, see {@link SettingsScreen#onSaveInstanceState}. */
    public Bundle restoredState() {
        return restoredState;
    }

    /** This screen shows the wallpaper as it is now (it changed the wallpaper itself), so it need not be built again. */
    public void markWallpaperSeen() {
        wallpaperStamp = WallpaperStore.stamp();
    }

    @Override
    public void onBackPressed() {
        if (screen != null && screen.onBackPressed()) return;
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (screen != null) screen.onResume();
        // The wallpaper was chosen, switched off or changed on a screen opened later.
        if (!wallpaperStamp.equals(WallpaperStore.stamp())) recreate();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (screen != null) screen.onRestart();
    }

    @Override
    protected void onDestroy() {
        if (currentActivity.get() == this) currentActivity.clear();
        if (screen != null) screen.onDestroy();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (screen != null) screen.onSaveInstanceState(outState);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (screen != null) screen.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (screen != null) screen.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private static final int RESTART_BUTTON_ID = 0x7F0A9999;

    public static void requestRestart(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        Utils.runOnMainThread(() -> {
            ViewGroup root = activity.findViewById(android.R.id.content);
            if (root == null || root.findViewById(RESTART_BUTTON_ID) != null) return;

            TextView button = new TextView(activity);
            button.setId(RESTART_BUTTON_ID);
            button.setText(com.risound.extension.system.shared.text.Lang.text("↻ Перезапустить", "↻ Restart"));
            int accent = RiSoundTheme.palette(activity, "special");
            if (accent == 0) accent = 0xFF4C7BFE;
            // On the accent pill: white on the dark look, whatever reads on the accent in the light one.
            button.setTextColor(com.risound.extension.system.shared.ui.DesignTokens.isLight(activity)
                    ? com.risound.extension.system.shared.ui.Colors.contrast(accent) : 0xFFFFFFFF);
            button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
            button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            button.setGravity(Gravity.CENTER);

            GradientDrawable shape = new GradientDrawable();
            shape.setColor(com.risound.extension.system.shared.ui.Colors.withAlpha(accent, 0xEE));
            shape.setCornerRadius(1000);
            shape.setStroke(dp(activity, 1), 0x44FFFFFF);

            button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape, null));
            int padH = dp(activity, 18);
            int padV = dp(activity, 10);
            button.setPadding(padH, padV, padH, padV);
            button.setElevation(dp(activity, 8));

            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.gravity = Gravity.BOTTOM | Gravity.START;
            params.leftMargin = dp(activity, 20);
            params.bottomMargin = dp(activity, 24);

            button.setOnClickListener(v -> RiSoundTheme.restartApp(activity));

            button.setAlpha(0f);
            button.setScaleX(0.8f);
            button.setScaleY(0.8f);
            root.addView(button, params);
            button.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        });
    }

    private static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
