package com.risound.extension.ui.theme;

import org.json.JSONObject;

import app.revanced.extension.shared.Logger;
import com.risound.extension.ui.settings.Settings;

/**
 * The colours and effects the user chose for the "Custom theme": one accent, a background for the dark look and one for the
 * light look, mode, corner radius, and detailed particle animation settings.
 */
public final class CustomTheme {
    public static final String MODE_DARK = "dark";
    public static final String MODE_LIGHT = "light";
    public static final String MODE_AUTO = "auto";

    public static final String NO_EFFECT = "none";
    public static final String CUSTOM_EFFECT = "custom";

    public static final String SHAPE_CIRCLES = "circles";
    public static final String SHAPE_STARS = "stars";
    public static final String SHAPE_SNOW = "snow";
    public static final String SHAPE_SPARKS = "sparks";
    public static final String SHAPE_NOTES = "notes";
    public static final String SHAPE_VINYL = "vinyl";

    public static final String TRAJECTORY_UP = "up";
    public static final String TRAJECTORY_DOWN = "down";
    public static final String TRAJECTORY_CHAOTIC = "chaotic";
    public static final String TRAJECTORY_SPIRAL = "spiral";

    public static final int MAX_RADIUS = 36;

    private static final CustomTheme DEFAULTS = new CustomTheme(
            MODE_AUTO, "#4C7BFE", "#121212", "#FFFFFF", 14, NO_EFFECT,
            SHAPE_SPARKS, 100, 1.0f, TRAJECTORY_UP, 100, 80, "");

    public final String mode;
    public final String accent, darkBg, lightBg;
    public final int radius;
    public final String effect;

    // Advanced particle customisation
    public final String particleShape;
    public final int particleDensity; // 50..200 %
    public final float particleSpeed; // 0.5f..3.0f
    public final String particleTrajectory; // up, down, chaotic, spiral
    public final int particleSize; // 50..200 %
    public final int particleOpacity; // 20..100 %
    public final String particleColor; // custom hex or empty to follow accent

    public CustomTheme(String mode, String accent, String darkBg, String lightBg, int radius, String effect,
                       String particleShape, int particleDensity, float particleSpeed, String particleTrajectory,
                       int particleSize, int particleOpacity, String particleColor) {
        this.mode = mode;
        this.accent = accent;
        this.darkBg = darkBg;
        this.lightBg = lightBg;
        this.radius = radius;
        this.effect = effect;
        this.particleShape = particleShape != null ? particleShape : SHAPE_SPARKS;
        this.particleDensity = particleDensity > 0 ? particleDensity : 100;
        this.particleSpeed = particleSpeed > 0 ? particleSpeed : 1.0f;
        this.particleTrajectory = particleTrajectory != null ? particleTrajectory : TRAJECTORY_UP;
        this.particleSize = particleSize > 0 ? particleSize : 100;
        this.particleOpacity = particleOpacity > 0 ? particleOpacity : 80;
        this.particleColor = particleColor != null ? particleColor : "";
    }

    public static CustomTheme defaults() {
        return DEFAULTS;
    }

    public static boolean isSaved() {
        return !Settings.getString(Settings.CUSTOM_THEME, "").isEmpty();
    }

    /** One JSON text and the theme parsed from it, kept together so a racing load cannot mix the two. */
    private static final class Cached {
        final String json;
        final CustomTheme theme;

        Cached(String json, CustomTheme theme) {
            this.json = json;
            this.theme = theme;
        }
    }

    private static volatile Cached cached;

    public static CustomTheme load() {
        String text = Settings.getString(Settings.CUSTOM_THEME, "");
        if (text.isEmpty()) return DEFAULTS;
        Cached cache = cached;
        if (cache != null && text.equals(cache.json)) return cache.theme;
        CustomTheme saved = fromJson(text);
        CustomTheme result = saved == null ? DEFAULTS : saved;
        cached = new Cached(text, result);
        return result;
    }

    public static CustomTheme fromJson(String text) {
        try {
            JSONObject json = new JSONObject(text);
            return new CustomTheme(
                    mode(json.optString("mode", MODE_AUTO)),
                    hex(json.optString("accent"), DEFAULTS.accent),
                    hex(json.optString("darkBg"), DEFAULTS.darkBg),
                    hex(json.optString("lightBg"), DEFAULTS.lightBg),
                    Math.max(0, Math.min(MAX_RADIUS, json.optInt("radius", DEFAULTS.radius))),
                    json.optString("effect", NO_EFFECT),
                    json.optString("pShape", SHAPE_SPARKS),
                    json.optInt("pDensity", 100),
                    (float) json.optDouble("pSpeed", 1.0),
                    json.optString("pTraj", TRAJECTORY_UP),
                    json.optInt("pSize", 100),
                    json.optInt("pOpacity", 80),
                    json.optString("pColor", ""));
        } catch (Exception ex) {
            Logger.printException(() -> "Custom theme: the colours are damaged, using the defaults", ex);
            return null;
        }
    }

    public void save() {
        Settings.putString(Settings.CUSTOM_THEME, toJson());
    }

    public String toJson() {
        try {
            return new JSONObject()
                    .put("v", 2)
                    .put("mode", mode)
                    .put("accent", accent)
                    .put("darkBg", darkBg)
                    .put("lightBg", lightBg)
                    .put("radius", radius)
                    .put("effect", effect)
                    .put("pShape", particleShape)
                    .put("pDensity", particleDensity)
                    .put("pSpeed", (double) particleSpeed)
                    .put("pTraj", particleTrajectory)
                    .put("pSize", particleSize)
                    .put("pOpacity", particleOpacity)
                    .put("pColor", particleColor)
                    .toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public CustomTheme withMode(String mode) {
        return new CustomTheme(mode(mode), accent, darkBg, lightBg, radius, effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withAccent(String accent) {
        return new CustomTheme(mode, hex(accent, this.accent), darkBg, lightBg, radius, effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withDarkBg(String darkBg) {
        return new CustomTheme(mode, accent, hex(darkBg, this.darkBg), lightBg, radius, effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withLightBg(String lightBg) {
        return new CustomTheme(mode, accent, darkBg, hex(lightBg, this.lightBg), radius, effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withRadius(int radius) {
        return new CustomTheme(mode, accent, darkBg, lightBg, Math.max(0, Math.min(MAX_RADIUS, radius)), effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withEffect(String effect) {
        return new CustomTheme(mode, accent, darkBg, lightBg, radius, effect == null ? NO_EFFECT : effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withParticleShape(String shape) {
        return new CustomTheme(mode, accent, darkBg, lightBg, radius, effect,
                shape, particleDensity, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withParticleDensity(int density) {
        return new CustomTheme(mode, accent, darkBg, lightBg, radius, effect,
                particleShape, density, particleSpeed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withParticleSpeed(float speed) {
        return new CustomTheme(mode, accent, darkBg, lightBg, radius, effect,
                particleShape, particleDensity, speed, particleTrajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withParticleTrajectory(String trajectory) {
        return new CustomTheme(mode, accent, darkBg, lightBg, radius, effect,
                particleShape, particleDensity, particleSpeed, trajectory, particleSize, particleOpacity, particleColor);
    }

    public CustomTheme withParticleSize(int size) {
        return new CustomTheme(mode, accent, darkBg, lightBg, radius, effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, size, particleOpacity, particleColor);
    }

    public CustomTheme withParticleOpacity(int opacity) {
        return new CustomTheme(mode, accent, darkBg, lightBg, radius, effect,
                particleShape, particleDensity, particleSpeed, particleTrajectory, particleSize, opacity, particleColor);
    }

    private static String mode(String mode) {
        return MODE_DARK.equals(mode) || MODE_LIGHT.equals(mode) ? mode : MODE_AUTO;
    }

    public static String hex(String value, String fallback) {
        if (value == null) return fallback;
        String text = value.trim();
        if (text.startsWith("#")) text = text.substring(1);
        if (text.length() == 3) text = "" + text.charAt(0) + text.charAt(0) + text.charAt(1) + text.charAt(1) + text.charAt(2) + text.charAt(2);
        if (text.length() != 6) return fallback;
        for (int i = 0; i < 6; i++) if (!isHexDigit(text.charAt(i))) return fallback;
        return "#" + text.toUpperCase(java.util.Locale.ROOT);
    }

    public static boolean isHexDigit(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CustomTheme && toJson().equals(((CustomTheme) other).toJson());
    }

    @Override
    public int hashCode() {
        return toJson().hashCode();
    }
}
