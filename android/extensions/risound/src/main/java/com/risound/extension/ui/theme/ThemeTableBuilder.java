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
import java.util.LinkedHashMap;
import java.util.Map;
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

    private final Context context;
    /** True when the dark look is the one drawn now: the Theme mode, or a theme flagged darkOnly. */
    private final boolean night;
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
        this.night = NightMode.isNight(context) || theme.darkOnly;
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

    private int dark(String role) {
        return theme.color(true, role);
    }

    private int light(String role) {
        return theme.color(false, role);
    }

    /**
     * A colour of a role in one of the dark-named tokens ({@code dark_mode_*}, {@code dialog_dark},
     * {@code m3_sys_color_dark_*}, {@code dark_surface}): the dark look in the night configuration. In the light look
     * the default configuration gets the light look too, so the names SoundCloud reads without asking the
     * configuration are light; in the dark look the table is exactly as it was.
     */
    private void darkToken(String name, String role) {
        overrides.color(name, night ? dark(role) : light(role), night ? null : dark(role));
    }

    private void addColorTokens() {
        for (String[] token : TOKENS) {
            darkToken("dark_mode_" + token[1], token[0]);
            overrides.color("light_mode_" + token[1], light(token[0]), null);
        }
        darkToken("dialog_dark", "dialog");
        // The launcher window that follows the start screen, dark like the start screen in both modes.
        overrides.color("risound_launch_background", theme.surface(true), theme.surface(true));
        // The accent is one colour for both modes in SoundCloud; the night value overrides it in dark mode.
        overrides.color("shared_colors_special_action", theme.accent(false), theme.accent(true));
        // Links («Ещё» under a description, links in texts) in the accent, not SoundCloud's blue.
        darkToken("dark_mode_link", "special");
        overrides.color("light_mode_link", theme.accent(false), null);

        // BottomSheetDialog and modal sheet background tokens.
        // SoundCloud's bottom sheets read these tokens for their window background colour.
        overrides.color("design_bottom_sheet_color", light("dialog"), dark("dialog"));
        // Scrim behind bottom sheets and dialogs, slightly darkened surface: the dark surface in the dark look, the
        // dark ink of the light one in the light look.
        int scrimBase = night ? dark("surface") : light("primary");
        int scrimColor = (0xCC << 24)
                | (android.graphics.Color.red(scrimBase) << 16)
                | (android.graphics.Color.green(scrimBase) << 8)
                | android.graphics.Color.blue(scrimBase);
        overrides.color("design_scrim_color", scrimColor, scrimColor);

        // Material3 surface container tokens consumed by Compose BottomSheet and AlertDialog.
        darkToken("m3_sys_color_dark_surface_container", "dialog");
        overrides.color("m3_sys_color_light_surface_container", light("dialog"), null);
        darkToken("m3_sys_color_dark_surface_container_high", "highlight");
        overrides.color("m3_sys_color_light_surface_container_high", light("highlight"), null);
        darkToken("m3_sys_color_dark_surface_container_highest", "highlight");
        overrides.color("m3_sys_color_light_surface_container_highest", light("highlight"), null);
        // Primary container: tonal accent areas in dialogs and chips.
        darkToken("m3_sys_color_dark_primary_container", "special");
        overrides.color("m3_sys_color_light_primary_container", theme.accent(false), null);

        // Material3 primary tokens for Compose screens, buttons, and tab indicators
        darkToken("m3_sys_color_dark_primary", "special");
        overrides.color("m3_sys_color_light_primary", theme.accent(false), null);
        darkToken("m3_sys_color_dark_on_primary", "surface");
        overrides.color("m3_sys_color_light_on_primary", light("surface"), null);

        // Material3 surface and outline tokens for Compose cards, containers, and dividers
        darkToken("m3_sys_color_dark_surface", "surface");
        overrides.color("m3_sys_color_light_surface", light("surface"), null);
        darkToken("m3_sys_color_dark_surface_variant", "dialog");
        overrides.color("m3_sys_color_light_surface_variant", light("dialog"), null);
        darkToken("m3_sys_color_dark_outline", "imageBorders");
        overrides.color("m3_sys_color_light_outline", light("imageBorders"), null);
        darkToken("m3_sys_color_dark_on_surface", "primary");
        overrides.color("m3_sys_color_light_on_surface", light("primary"), null);

        // The surface of SoundCloud's Compose theme, read by this name (docs/BUILDING.md: Colors.j).
        darkToken("dark_surface", "surface");

        // SoundCloud SDUI & extended orange palette tokens replaced with theme accent
        int darkAccent = dark("special");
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
        // The grey scale is a ramp from the background to the text of a look: in the light look it is read from the
        // other end, made from the light palette, while the night configuration keeps the theme's own dark ramp. The
        // other names keep their colour in both looks.
        Map<String, String> lightGreys = night ? null : lightGreys();
        for (Iterator<String> names = colors.keys(); names.hasNext(); ) {
            String name = names.next();
            int color = ThemeColors.parse(colors.optString(name));
            String light = lightGreys == null ? null : lightGreys.get(name);
            overrides.color(name, light == null ? color : ThemeColors.parse(light), color);
        }
    }

    /** SoundCloud's grey scale of the light look, from the theme's light palette. */
    private Map<String, String> lightGreys() {
        Map<String, String> palette = new LinkedHashMap<>();
        palette.put("surface", hex(theme.color(false, "surface")));
        palette.put("primary", hex(theme.color(false, "primary")));
        palette.put("secondary", hex(theme.color(false, "secondary")));
        palette.put("highlight", hex(theme.color(false, "highlight")));
        palette.put("special", hex(theme.color(false, "special")));
        palette.put("dialog", hex(theme.color(false, "dialog")));
        Map<String, String> tokens = PaletteEngine.tokensFromPalette(palette, false);
        return PaletteEngine.lightGreyScale(tokens, palette.get("primary"));
    }

    /** A colour as themes.json writes it, #rrggbb. */
    private static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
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
