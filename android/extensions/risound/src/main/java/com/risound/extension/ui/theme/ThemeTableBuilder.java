package com.risound.extension.ui.theme;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.TypedValue;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import app.revanced.extension.shared.Logger;
import com.risound.extension.system.shared.ui.AppResources;
import com.risound.extension.ui.theme.RiSoundTheme.Theme;

/**
 * Builds the resource table of one theme ({@link ArscWriter}) and the files it names: the colour tokens, the cards'
 * and the mini player's corners, the fonts, the theme's own copies of whole resources, the loading animation and the
 * pictures behind page titles, the last two recoloured into the accent.
 */
final class ThemeTableBuilder {
    /** Palette roles and the SoundCloud colour token each one replaces (dark_mode_X and light_mode_X). */
    private static final String[][] TOKENS = {
            {"surface", "surface"}, {"primary", "primary"}, {"secondary", "secondary"}, {"highlight", "highlight"},
            {"error", "error"}, {"overlay", "overlay"}, {"imageBorders", "image_borders"},
    };
    /** Font slots and SoundCloud's font files. */
    private static final String[][] FONTS = {
            {"regular", "soehne_regular_400"}, {"semibold", "soehne_semi_bold_600"}, {"bold", "soehne_bold_900"},
            {"extrabold", "soehne_extrafett_900"}, {"numbers", "roboto_medium_numbers"},
    };
    /** The part of the themes that is switched on in the settings (the new player). */
    private static final String PLAYER_SKIN_PART = "playerSkin";
    /**
     * Light probe: a developer switch, off in shipped builds (turn it on by setting it to true and building again).
     * While it is on, the dark half of every colour pair this builder writes (dark_mode_*, dialog_dark,
     * dark_mode_link, m3_sys_color_dark_*, and the night value of design_bottom_sheet_color,
     * shared_colors_special_action and the orange palette) gets the theme's light look instead of its dark one. The
     * part of SoundCloud that reads these tokens then turns light while everything with a fixed colour stays dark,
     * which shows how much of the interface follows the tokens.
     * <p>
     * It does not switch the app to day mode: NightMode, ThemeLifecycle and the night configuration are untouched,
     * so the -night resources of the app (and of the theme's own injected files) are still the ones read.
     * <p>
     * The light look of a role is its tokensLight entry when the theme has one under that name (the design tokens
     * and the palette roles only partly share names, "surface" among them), else its light palette, and its dark
     * palette for a role it does not define at all. A theme without tokensLight (risound, scarlet, storm, vinyl)
     * probes with its light palette like the others.
     * <p>
     * Measured on 2026-12-17 on the home screen of the monet theme with the probe on: mean luma 45.1 -> 40.2 and
     * light pixels 8.0% -> 4.9%, so the screen got darker, not lighter: the light palette has almost no SoundCloud
     * roles and most of the interface does not follow the overridden tokens. Do not turn it on without a full light
     * token set and a central Compose hook.
     */
    private static final boolean LIGHT_PROBE = false;

    private final Context context;
    private final Theme theme;
    /** The resources keep SoundCloud's package name although the app is installed under another one. */
    private final String packageName;
    private final Resources resources;
    private final ArscWriter table;
    private final ResourceOverrides overrides;
    private final boolean pristine;

    /**
     * @param pristine True while no loader was added in this process: the resources still show the app's own files,
     *                 which {@link OriginalAssets} then keeps.
     */
    ThemeTableBuilder(Context context, Theme theme, boolean pristine) {
        this.context = context;
        this.theme = theme;
        this.pristine = pristine;
        // Built before any loader is added, so the original loading animation is read, not a recoloured one.
        this.resources = context.getResources();
        String name = context.getPackageName();
        int anyId = resources.getIdentifier("dark_mode_surface", "color", name);
        if (anyId == 0) {
            name = AppResources.SOUNDCLOUD_PACKAGE;
            anyId = resources.getIdentifier("dark_mode_surface", "color", name);
        }
        if (anyId == 0) throw new IllegalStateException("SoundCloud colour tokens not found");
        this.packageName = name;
        this.table = new ArscWriter(anyId >>> 24, resources.getResourcePackageName(anyId));
        this.overrides = new ResourceOverrides(table, resources, name);
    }

    /** Builds the table into {@code arsc}, with the fonts and the loading animation it names. */
    void build(File arsc) throws Exception {
        addColorTokens();
        addNamedColors();
        addResourceFiles();
        addRadii();
        addFonts();
        OriginalAssets originals = new OriginalAssets(context, pristine);
        addLoadingAnimation(originals);
        addHeaderPictures(originals);
        ThemeFiles.write(arsc, table.build());
    }

    /**
     * A colour of a role for the dark half of a pair: the dark look, or the light one while {@link #LIGHT_PROBE} is on.
     * The light look is the theme's tokensLight entry when it has one of that name, else its light palette, and its
     * dark palette for a role it does not define at all.
     */
    private int night(String role) {
        if (!LIGHT_PROBE) return theme.color(true, role);
        if (theme.json.optJSONObject("tokensLight") != null) {
            int token = theme.token(false, role);
            if (token != ThemeColors.MISSING) return token;
        }
        int light = theme.color(false, role);
        return light != ThemeColors.MISSING ? light : theme.color(true, role);
    }

    private void addColorTokens() {
        if (LIGHT_PROBE) Logger.printInfo(() -> "Theme: the light probe is on, the dark tokens get the light look");
        for (String[] token : TOKENS) {
            overrides.color("dark_mode_" + token[1], night(token[0]), null);
            overrides.color("light_mode_" + token[1], theme.color(false, token[0]), null);
        }
        overrides.color("dialog_dark", night("dialog"), null);
        // The launcher window that follows the start screen, dark like the start screen in both modes.
        overrides.color("risound_launch_background", theme.surface(true), theme.surface(true));
        // The accent is one colour for both modes in SoundCloud; the night value overrides it in dark mode.
        overrides.color("shared_colors_special_action", theme.accent(false), night("special"));
        // Links («Ещё» under a description, links in texts) in the accent, not SoundCloud's blue.
        overrides.color("dark_mode_link", night("special"), null);
        overrides.color("light_mode_link", theme.accent(false), null);

        // BottomSheetDialog and modal sheet background tokens.
        // SoundCloud's bottom sheets read these tokens for their window background colour.
        overrides.color("design_bottom_sheet_color", theme.color(false, "dialog"), night("dialog"));
        // Scrim behind bottom sheets and dialogs, slightly darkened surface.
        int scrimBase = theme.color(true, "surface");
        int scrimColor = (0xCC << 24)
                | (android.graphics.Color.red(scrimBase) << 16)
                | (android.graphics.Color.green(scrimBase) << 8)
                | android.graphics.Color.blue(scrimBase);
        overrides.color("design_scrim_color", scrimColor, scrimColor);
        // Material3 surface container tokens consumed by Compose BottomSheet and AlertDialog.
        overrides.color("m3_sys_color_dark_surface_container", night("dialog"), null);
        overrides.color("m3_sys_color_light_surface_container", theme.color(false, "dialog"), null);
        overrides.color("m3_sys_color_dark_surface_container_high", night("highlight"), null);
        overrides.color("m3_sys_color_light_surface_container_high", theme.color(false, "highlight"), null);
        overrides.color("m3_sys_color_dark_surface_container_highest", night("highlight"), null);
        overrides.color("m3_sys_color_light_surface_container_highest", theme.color(false, "highlight"), null);
        // Primary container: tonal accent areas in dialogs and chips.
        overrides.color("m3_sys_color_dark_primary_container", night("special"), null);
        overrides.color("m3_sys_color_light_primary_container", theme.accent(false), null);

        // Material3 primary tokens for Compose screens, buttons, and tab indicators
        overrides.color("m3_sys_color_dark_primary", night("special"), null);
        overrides.color("m3_sys_color_light_primary", theme.accent(false), null);
        overrides.color("m3_sys_color_dark_on_primary", night("surface"), null);
        overrides.color("m3_sys_color_light_on_primary", theme.color(false, "surface"), null);

        // Material3 surface and outline tokens for Compose cards, containers, and dividers
        overrides.color("m3_sys_color_dark_surface", night("surface"), null);
        overrides.color("m3_sys_color_light_surface", theme.color(false, "surface"), null);
        overrides.color("m3_sys_color_dark_surface_variant", night("dialog"), null);
        overrides.color("m3_sys_color_light_surface_variant", theme.color(false, "dialog"), null);
        overrides.color("m3_sys_color_dark_outline", night("imageBorders"), null);
        overrides.color("m3_sys_color_light_outline", theme.color(false, "imageBorders"), null);
        overrides.color("m3_sys_color_dark_on_surface", night("primary"), null);
        overrides.color("m3_sys_color_light_on_surface", theme.color(false, "primary"), null);

        // SoundCloud SDUI & extended orange palette tokens replaced with theme accent
        int darkAccent = night("special");
        int lightAccent = theme.accent(false);
        String[] orangeTokens = {
                "extended_palette_orange_200", "extended_palette_orange_300", "extended_palette_orange_400",
                "extended_palette_orange_500", "extended_palette_orange_700", "extended_palette_orange_800",
                "extended_palette_orange_900", "sdui_orange", "community_widget_accent",
        };
        for (String orange : orangeTokens) {
            overrides.color(orange, lightAccent, darkAccent);
        }
    }

    /** Any other SoundCloud colour by name, such as the grey scale behind cards and the mini player's gradient. */
    private void addNamedColors() {
        JSONObject colors = theme.json.optJSONObject("colors");
        if (colors == null) return;
        for (Iterator<String> names = colors.keys(); names.hasNext(); ) {
            String name = names.next();
            int color = ThemeColors.parse(colors.optString(name));
            overrides.color(name, color, color);
        }
    }

    /**
     * Whole resources (drawables, colour lists, layouts): the theme's own copy, put into the app by the
     * theme patch as risound_&lt;theme&gt;__&lt;name&gt; and listed in theme-resources.json, stands in for SoundCloud's.
     * Files whose name starts with "risound_" are the theme's additions, used by its other files.
     */
    private void addResourceFiles() {
        JSONArray replaced = null;
        JSONArray runtimeColors = null;
        Set<String> switchedOff = new HashSet<>();
        try {
            JSONObject index = new JSONObject(ThemeFiles.readAsset(context, ThemeFiles.ASSET_ROOT + "theme-resources.json"));
            replaced = index.optJSONArray(theme.id);
            runtimeColors = index.optJSONArray("_runtimeColors");
            // Parts switched on in the settings ("_optional": part -> its resources) stay out while off.
            JSONObject optional = index.optJSONObject("_optional");
            JSONArray playerSkin = optional == null ? null : optional.optJSONArray(PLAYER_SKIN_PART);
            if (playerSkin != null && !RiSoundTheme.isPlayerSkinEnabled()) {
                for (int i = 0; i < playerSkin.length(); i++) switchedOff.add(playerSkin.optString(i));
            }
        } catch (Exception ex) {
            Logger.printException(() -> "Theme: could not read the theme resources", ex);
        }
        // The files of a runtime theme name colour resources of the app (risound_rt_*) instead of holding colours; they
        // get the theme's tokens here, in the day and the night value.
        if (theme.isRuntime() && runtimeColors != null) addRuntimeColors(runtimeColors);
        if (replaced != null) addReplacements(replaced, switchedOff);
    }

    private void addRuntimeColors(JSONArray runtimeColors) {
        for (int i = 0; i < runtimeColors.length(); i++) {
            JSONArray entry = runtimeColors.optJSONArray(i);
            if (entry == null) continue;
            String token = entry.optString(1);
            int percent = entry.optInt(2, -1);
            boolean dark = entry.optBoolean(3);
            overrides.color(entry.optString(0), theme.runtimeColor(false, token, percent, dark),
                    theme.runtimeColor(true, token, percent, dark));
        }
    }

    private void addReplacements(JSONArray replaced, Set<String> switchedOff) {
        for (int i = 0; i < replaced.length(); i++) {
            if (switchedOff.contains(replaced.optString(i))) continue;
            String[] typeAndName = replaced.optString(i).split("/", 2);
            if (typeAndName.length != 2 || typeAndName[1].startsWith("risound_")) continue;
            overrides.alias(typeAndName[0], typeAndName[1], "risound_" + theme.id + "__" + typeAndName[1]);
        }
    }

    private void addRadii() {
        JSONObject radii = theme.json.optJSONObject("radii");
        if (radii == null) return;
        int card = radii.optInt("card", 6);
        overrides.dimen("artwork_corner_radius_default", card);
        overrides.dimen("artwork_corner_radius_large", card + 4);
        overrides.dimen("artwork_corner_radius_medium", Math.max(2, card - 2));
        overrides.dimen("mini_player_corner", radii.optInt("miniPlayer", 36));
    }

    /** Fonts: files from the app's assets, given to Android through the provider of the loader. */
    private void addFonts() {
        JSONObject fonts = theme.json.optJSONObject("fonts");
        if (fonts == null) return;
        for (String[] slot : FONTS) {
            String file = fonts.optString(slot[0], "");
            if (file.isEmpty()) continue;
            String asset = ThemeFiles.ASSET_ROOT + "fonts/" + file + ".ttf";
            String path = ThemeFiles.ROOT + "fonts/" + file + ".ttf";
            // Android loads a font resource only from a path under res/.
            if (ThemeFiles.copyAsset(context, asset, new File(context.getFilesDir(), path))) {
                overrides.file("font", slot[1], "res/" + path);
            }
        }
    }

    /** The loading animation: the А9 mark drawing itself, the letter line in the theme's text colour. */
    private void addLoadingAnimation(OriginalAssets originals) throws Exception {
        int animation = resources.getIdentifier("loading_animation", "raw", packageName);
        if (animation == 0) return;
        byte[] original = originals.loadingAnimation(resources, animation);
        String day = ThemeFiles.ROOT + "theme/" + theme.id + "-loading.json";
        String night = ThemeFiles.ROOT + "theme/" + theme.id + "-loading-night.json";
        byte[][] looks = LoadingAnimation.recolor(original, new int[]{theme.color(false, "primary"), theme.color(true, "primary")},
                new int[]{LoadingAnimation.AZURE_DEEP, LoadingAnimation.AZURE});
        ThemeFiles.write(new File(context.getFilesDir(), day), looks[0]);
        ThemeFiles.write(new File(context.getFilesDir(), night), looks[1]);
        table.put(animation, "raw", "loading_animation", ArscWriter.Value.file(day), false);
        table.put(animation, "raw", "loading_animation", ArscWriter.Value.file(night), true);
    }

    /**
     * The pictures behind page titles (the hearts of "Your likes"), recoloured into the accent. Two of them have
     * their own picture for wide screens (tablets, a phone on its side), which would win over a default-only
     * copy: each is read at a narrow and a wide width, whatever the screen is now.
     */
    private void addHeaderPictures(OriginalAssets originals) {
        Resources narrow = resourcesAtWidth(320);
        Resources wide = resourcesAtWidth(ArscWriter.WIDE_DP);
        for (String name : HeaderArtwork.NAMES) {
            int picture = resources.getIdentifier(name, "drawable", packageName);
            if (picture == 0) {
                Logger.printInfo(() -> "Theme: no drawable " + name);
                continue;
            }
            try {
                addHeaderPicture(originals, narrow, picture, name, false);
                if (!sameFile(narrow, wide, picture)) addHeaderPicture(originals, wide, picture, name, true);
            } catch (Exception ex) {
                Logger.printException(() -> "Theme: could not recolour " + name, ex);
            }
        }
    }

    /** One picture behind a page title in the accent of day and night, for a narrow or a wide screen. */
    private void addHeaderPicture(OriginalAssets originals, Resources source, int picture, String name, boolean wide)
            throws Exception {
        byte[] original = originals.picture(source, picture, name, wide);
        if (original == null) return;
        byte[][] looks = HeaderArtwork.tint(original, new int[]{theme.accent(false), theme.accent(true)}, name);
        if (looks == null) return;
        byte[] day = looks[0];
        byte[] night = looks[1];
        // A path under res/, as for the fonts; the provider of the loader reads it from the files folder.
        String base = ThemeFiles.ROOT + "theme/" + theme.id + "-" + name + (wide ? "-wide" : "");
        String dayPath = base + ".png";
        String nightPath = base + "-night.png";
        ThemeFiles.write(new File(context.getFilesDir(), dayPath), day);
        ThemeFiles.write(new File(context.getFilesDir(), nightPath), night);
        table.put(picture, "drawable", name, ArscWriter.Value.file("res/" + dayPath), false, wide);
        table.put(picture, "drawable", name, ArscWriter.Value.file("res/" + nightPath), true, wide);
    }

    /** The app's resources as on a screen this many dp wide. */
    private Resources resourcesAtWidth(int widthDp) {
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        configuration.screenWidthDp = widthDp;
        return context.createConfigurationContext(configuration).getResources();
    }

    /** True if the resource is the same file on both resources: the app has no picture of its own for one of them. */
    private static boolean sameFile(Resources first, Resources second, int resource) {
        TypedValue a = new TypedValue();
        TypedValue b = new TypedValue();
        first.getValue(resource, a, true);
        second.getValue(resource, b, true);
        return String.valueOf(a.string).equals(String.valueOf(b.string));
    }
}
