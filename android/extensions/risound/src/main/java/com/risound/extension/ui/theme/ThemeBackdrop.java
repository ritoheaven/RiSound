package com.risound.extension.ui.theme;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.View;
import android.view.ViewGroup;

import app.revanced.extension.shared.Logger;
import com.risound.extension.audio.player.PlayerSheet;
import com.risound.extension.ui.settings.Settings;

/**
 * Puts the chosen theme's animation ({@link ThemeEffect}) on the main screen and makes it for RiSound's screens.
 * <p>
 * SoundCloud's screens paint opaque backgrounds (all but the ones that show a wallpaper, see WallpaperSurfaces), so on
 * the main screen the effect lies over them, faint and transparent to touches. It is placed right above SoundCloud's
 * own views, under RiSound's pills and icons.
 */
public final class ThemeBackdrop {
    private static final String TAG = "risound_theme_effect";
    /** Over SoundCloud's content the particles are dimmer than on the design's empty background. */
    private static final float MAIN_SCREEN_OPACITY = .55f;

    /** Every effect that is alive (the main screen, the settings, the preview tiles), told when battery saver is switched. */
    private static final java.util.Set<ThemeEffect> live =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private static boolean switchesWatched;
    /** The effect over the main screen, the only one the player sheet's slide has to wait for. */
    private static java.lang.ref.WeakReference<ThemeEffect> mainScreen = new java.lang.ref.WeakReference<>(null);
    /** The view that carries it. */
    private static java.lang.ref.WeakReference<View> mainLayer = new java.lang.ref.WeakReference<>(null);

    private ThemeBackdrop() {
    }

    /**
     * Called when the player sheet starts or stops moving, and when it comes to rest. The effect lies over the sheet and
     * asks for a new frame of its own after every frame, which makes the slide of the player compete with it for the
     * same milliseconds: it stands still while the sheet moves and goes on once it has arrived. Over the open player
     * it is not drawn at all: the player covers the main screen, and the window would be redrawn for nothing.
     */
    public static void onSheet(boolean busy, boolean expanded) {
        View layer = mainLayer.get();
        // First the view: showing it makes its drawable visible again, which the line below may take back.
        if (layer != null) {
            int visibility = expanded ? View.INVISIBLE : View.VISIBLE;
            if (layer.getVisibility() != visibility) layer.setVisibility(visibility);
        }
        ThemeEffect effect = mainScreen.get();
        if (effect != null) effect.setVisible(!busy && !expanded, false);
    }

    /** Particle amount chosen in the settings, 1 as in the design. */
    private static float density() {
        return Settings.getLong(Settings.THEME_EFFECTS_DENSITY, 100) / 100f;
    }

    /** The effect of the chosen theme, or null when it has none or the animations are off. */
    public static ThemeEffect forCurrentTheme(Context context, float sizeScale) {
        if (!Settings.isThemeEffectsEnabled()) return null;
        String effectId = Settings.getString(Settings.GLOBAL_THEME_EFFECT, "default");
        if ("none".equals(effectId)) return null;
        if ("default".equals(effectId) || effectId.isEmpty()) {
            effectId = RiSoundTheme.effect(context);
        }
        return register(context, ThemeEffect.create(context, effectId, sizeScale, density(),
                RiSoundTheme.isNight(context), RiSoundTheme.palette(context, "special"), ThemeEffect.SCREEN_FPS));
    }

    /** The effect of any theme in its dark look, for a preview tile. */
    public static ThemeEffect forTheme(Context context, RiSoundTheme.Theme theme, float sizeScale, float density) {
        return register(context, ThemeEffect.create(context, theme.effect(), sizeScale, density, true, theme.accent(true),
                ThemeEffect.TILE_FPS));
    }

    /** Remembers a new effect, so battery saver and Android's animations reach it wherever it is shown. */
    private static ThemeEffect register(Context context, ThemeEffect effect) {
        if (effect == null) return null;
        synchronized (live) {
            live.add(effect);
        }
        Context application = context.getApplicationContext();
        watchSwitches(application != null ? application : context);
        return effect;
    }

    /**
     * Battery saver and Android's animations stop the animation; switching either while the app is open takes effect
     * at once. The effects are told here instead of reading both on every return to the screen and at the end of every
     * slide of the player, which cost two calls into the system on the main thread each time.
     */
    private static void watchSwitches(final Context context) {
        if (switchesWatched) return;
        switchesWatched = true;
        try {
            context.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context receiverContext, Intent intent) {
                    refreshAllStill(receiverContext);
                }
            }, new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        } catch (Exception ex) {
            Logger.printException(() -> "Theme effect: could not watch battery saver", ex);
        }
        try {
            context.getContentResolver().registerContentObserver(
                    android.provider.Settings.Global.getUriFor(android.provider.Settings.Global.ANIMATOR_DURATION_SCALE),
                    false, new ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean selfChange) {
                            refreshAllStill(context);
                        }
                    });
        } catch (Exception ex) {
            Logger.printException(() -> "Theme effect: could not watch Android's animations", ex);
        }
    }

    private static void refreshAllStill(Context context) {
        // A copy: refreshStill redraws, which could add or drop effects while this goes through them.
        java.util.List<ThemeEffect> effects;
        synchronized (live) {
            effects = new java.util.ArrayList<>(live);
        }
        for (ThemeEffect effect : effects) effect.refreshStill(context);
    }

    /** Generates a signature key of all theme, effect, and custom particle settings. */
    public static String makeKey(Context context) {
        return Settings.isThemeEffectsEnabled() + "/" + Settings.getString(Settings.GLOBAL_THEME_EFFECT, "default")
                + "/" + RiSoundTheme.effect(context) + "/" + density()
                + "/" + RiSoundTheme.isNight(context) + "/" + RiSoundTheme.paletteKey(context)
                + "/" + CustomTheme.load().toJson();
    }

    /**
     * Hot-swaps and updates the particle effect immediately across the running app without restart.
     */
    public static void reloadImmediate(Context context) {
        try {
            View layer = mainLayer.get();
            if (layer != null) {
                ThemeEffect effect = forCurrentTheme(context, 1f);
                if (effect != null) {
                    effect.setAlpha(Math.round(255 * MAIN_SCREEN_OPACITY));
                    layer.setBackground(effect);
                    mainScreen = new java.lang.ref.WeakReference<>(effect);
                    onSheet(PlayerSheet.isBusy(), PlayerSheet.isExpanded());
                } else {
                    layer.setBackground(null);
                }
                layer.setTag(TAG.hashCode(), makeKey(context));
            }
            refreshAllStill(context);
            try {
                Class<?> settingsClass = Class.forName("com.risound.extension.ui.settings.ReVancedSettingsActivity");
                java.lang.reflect.Method reload = settingsClass.getMethod("reloadThemeEffect");
                reload.invoke(null);
            } catch (Throwable ignored) {
            }
        } catch (Exception ex) {
            Logger.printException(() -> "ThemeBackdrop: could not reload effect immediately", ex);
        }
    }

    public static final class PassThroughBackdropView extends View {
        public PassThroughBackdropView(Context context) {
            super(context);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent event) {
            return false;
        }

        @Override
        public boolean dispatchTouchEvent(android.view.MotionEvent event) {
            return false;
        }
    }

    /** Called when an activity comes to the screen: adds, renews or removes the effect over the main screen. */
    public static void onActivityResumed(Activity activity) {
        if (!activity.getClass().getName().endsWith(".MainActivity")) return;
        try {
            ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
            if (decor == null) return;

            // Clean up any legacy view from android.R.id.content
            ViewGroup content = activity.findViewById(android.R.id.content);
            if (content != null) {
                View old = content.findViewWithTag(TAG);
                if (old != null) content.removeView(old);
            }

            View existing = decor.findViewWithTag(TAG);
            // The settings may have changed while another screen was open; the key tells whether to rebuild.
            // The palette is part of the key: the effect is drawn in the accent, which a runtime theme can change.
            String key = makeKey(activity);
            if (existing != null) {
                if (key.equals(existing.getTag(TAG.hashCode()))) {
                    if (existing.getBackground() instanceof ThemeEffect) {
                        mainScreen = new java.lang.ref.WeakReference<>((ThemeEffect) existing.getBackground());
                        mainLayer = new java.lang.ref.WeakReference<>(existing);
                        onSheet(PlayerSheet.isBusy(), PlayerSheet.isExpanded());
                    }
                    return;
                }
                decor.removeView(existing);
            }
            ThemeEffect effect = forCurrentTheme(activity, 1f);
            if (effect == null) return;
            mainScreen = new java.lang.ref.WeakReference<>(effect);
            PassThroughBackdropView layer = new PassThroughBackdropView(activity);
            layer.setTag(TAG);
            layer.setTag(TAG.hashCode(), key);
            // The drawable fades itself. A faded view would be drawn into a buffer of the whole screen on every
            // frame of the animation, which made the full player open with a few frames per second on big screens.
            effect.setAlpha(Math.round(255 * MAIN_SCREEN_OPACITY));
            layer.setBackground(effect);
            layer.setClickable(false);
            layer.setFocusable(false);
            layer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            decor.addView(layer, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            mainLayer = new java.lang.ref.WeakReference<>(layer);
            // The screen may come back with the player open.
            onSheet(PlayerSheet.isBusy(), PlayerSheet.isExpanded());
        } catch (Exception ex) {
            Logger.printException(() -> "Theme effect: could not add to the main screen", ex);
        }
    }
}
