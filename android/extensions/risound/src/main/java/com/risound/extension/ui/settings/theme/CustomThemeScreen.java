package com.risound.extension.ui.settings.theme;

import static com.risound.extension.system.shared.text.Lang.text;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.theme.CustomTheme;
import com.risound.extension.ui.theme.PaletteEngine;
import com.risound.extension.ui.theme.RuntimeThemes;
import com.risound.extension.ui.settings.framework.ActionRow;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.framework.SubRows;

/**
 * The editor of the custom theme. The drawing of the app ({@link ThemePreviewPair}) and the bar with "Reset" and "Apply"
 * ({@link ThemeApplyBar}) stay pinned on the screen; between them scroll the mode ({@link ThemeModeChips}), the three
 * colours ({@link ThemeColorTile}, each opens a {@link ColorPickerSheet} that changes the drawing live), the roundness
 * of the corners and the animation ({@link ThemeEffectStrip}).
 * <p>
 * {@link #fill} builds only the scrolling rows, which the settings search reads off screen as well; {@link #create}
 * adds the pinned parts around them.
 */
public final class CustomThemeScreen extends SectionScreen {
    public static final String ID = "custom_theme";

    public CustomThemeScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return text("Своя тема", "Custom theme");
    }

    @Override
    public String description() {
        return text("Свои цвета интерфейса из палитры", "Your own palette of interface colours");
    }

    private static final String STATE_DRAFT = "risound_custom_theme_draft";

    /** The colours being edited; they are kept only when the user applies them. */
    private CustomTheme editing;
    /** What the colours were before the last reset, for "Undo". */
    private CustomTheme beforeReset;
    /** The colour whose picker is open, or null. */
    private ColorRole activeRole;
    private ThemePreviewPair previewPair;
    private ThemeApplyBar applyBar;
    private final List<ThemeColorTile> colourTiles = new ArrayList<>();
    /** Redraw the parts of the editor that depend on {@link #editing}. */
    private final List<java.util.function.Consumer<RiSoundTheme.Theme>> editorViews = new ArrayList<>();

    @Override
    public void onSaveInstanceState(Bundle outState) {
        // Colours that were not applied yet would be gone when the system makes the screen again.
        if (editing != null) outState.putString(STATE_DRAFT, editing.toJson());
    }

    @Override
    public boolean onBackPressed() {
        if (editing == null || !isChanged()) return false;
        new RiSoundDialog(activity)
                .setTitle(text("Выйти без применения?", "Leave without applying?"))
                .setMessage(text("Изменения цветов не сохранятся.", "The changes to the colours will be lost."))
                .setNegativeButton(text("Остаться", "Stay"), null)
                .setPositiveButton(text("Выйти", "Leave"), (dialog, which) -> activity.finish())
                .show();
        return true;
    }

    /** The screen: the toolbar with the title, the pinned drawing, the scrolling rows, the pinned bar. */
    @Override
    public View create() {
        LinearLayout[] holder = new LinearLayout[1];
        LinearLayout root = createScreen(holder);
        addTitleToToolbar((LinearLayout) root.getChildAt(0));
        fill(holder[0]);

        previewPair = new ThemePreviewPair(activity, ui);
        LinearLayout previewCard = new LinearLayout(activity);
        previewCard.setOrientation(LinearLayout.VERTICAL);
        previewCard.setPadding(ui.dimen("spacing_m"), ui.dp(4), ui.dimen("spacing_m"), ui.dp(10));
        previewCard.addView(previewPair, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(previewCard, 1, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        applyBar = new ThemeApplyBar(ui, new ThemeApplyBar.Actions() {
            @Override
            public void reset() {
                beforeReset = editing;
                editing = CustomTheme.defaults();
                refreshEditor();
                applyBar.offerUndo();
            }

            @Override
            public void undoReset() {
                if (beforeReset != null) editing = beforeReset;
                refreshEditor();
            }

            @Override
            public void apply() {
                editing.save();
                RiSoundTheme.setCurrent(activity, RuntimeThemes.CUSTOM);
                com.risound.extension.ui.theme.ThemeBackdrop.reloadImmediate(activity);
                Toast.makeText(activity, text("Тема и частицы применены без перезапуска!", "Theme and particles applied without restart!"), Toast.LENGTH_SHORT).show();
                refreshNow();
            }
        });
        root.addView(applyBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        refreshNow();
        return root;
    }

    private void addTitleToToolbar(LinearLayout toolbar) {
        TextView heading = ui.createText("H3.Primary", title());
        heading.setSingleLine(true);
        toolbar.addView(heading, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    @Override
    public void fill(LinearLayout list) {
        CustomTheme draft = null;
        Bundle restoredState = activity.restoredState();
        if (restoredState != null) {
            String text = restoredState.getString(STATE_DRAFT);
            if (text != null) draft = CustomTheme.fromJson(text);
        }
        editing = draft != null ? draft : CustomTheme.load();
        editorViews.clear();
        colourTiles.clear();

        addModeRows(list);
        addColourRows(list);
        addAnimationRows(list);

        View end = new View(activity);
        list.addView(end, new LinearLayout.LayoutParams(1, ui.dp(24)));
        // Read for the search, the rows need no theme worked out for them.
        if (!ui.search.isIndexing()) refreshNow();
    }

    // region Rows

    private void addModeRows(LinearLayout list) {
        ui.recordForSearch(text("Режим темы", "Theme mode"), text("Тёмная, светлая или как на телефоне", "Dark, light or like the phone"));
        list.addView(ui.createSubHeading(text("Режим", "Mode")));
        ThemeModeChips chips = new ThemeModeChips(ui, editing.mode, mode -> {
            editing = editing.withMode(mode);
            refreshEditor();
        });
        list.addView(chips, paddedParams(4));
        TextView note = ui.createText("Body.Secondary", "");
        note.setPadding(ui.dimen("spacing_m"), ui.dp(8), ui.dimen("spacing_m"), ui.dimen("spacing_s"));
        list.addView(note);
        editorViews.add(theme -> {
            // "Reset" changes the mode without a tap on the chips.
            chips.setMode(editing.mode);
            note.setText(ThemeModeChips.explanation(editing.mode));
        });
    }

    private void addColourRows(LinearLayout list) {
        ui.recordForSearch(text("Акцент", "Accent"), "");
        ui.recordForSearch(text("Фон тёмного вида", "Dark background"), "");
        ui.recordForSearch(text("Фон светлого вида", "Light background"), "");
        list.addView(ui.createSubHeading(text("Цвета", "Colours")));
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(ui.dimen("spacing_m") - ui.dp(4), 0, ui.dimen("spacing_m") - ui.dp(4), 0);
        for (ColorRole role : ColorRole.values()) {
            ThemeColorTile tile = new ThemeColorTile(ui, role.title(), v -> pickColour(role));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.leftMargin = params.rightMargin = ui.dp(4);
            row.addView(tile, params);
            colourTiles.add(tile);
        }
        list.addView(row);
        editorViews.add(theme -> {
            for (ColorRole role : ColorRole.values()) {
                ThemeColorTile tile = colourTiles.get(role.ordinal());
                tile.show(role.get(editing), role == activeRole);
                tile.setVisibility(isShown(role) ? View.VISIBLE : View.GONE);
            }
        });

        TextView adjusted = ui.createText("Body.Secondary", "");
        adjusted.setPadding(ui.dimen("spacing_m"), ui.dp(10), ui.dimen("spacing_m"), ui.dimen("spacing_s"));
        list.addView(adjusted);
        editorViews.add(theme -> {
            String note = adjustmentNote(theme);
            adjusted.setText(note);
            adjusted.setVisibility(note.isEmpty() ? View.GONE : View.VISIBLE);
        });
    }

    /** The background of a look that the mode never shows is not offered. */
    private boolean isShown(ColorRole role) {
        if (role == ColorRole.DARK_BG) return !CustomTheme.MODE_LIGHT.equals(editing.mode);
        if (role == ColorRole.LIGHT_BG) return !CustomTheme.MODE_DARK.equals(editing.mode);
        return true;
    }

    private static int indexOf(String[] array, String value) {
        if (array == null || value == null) return -1;
        for (int i = 0; i < array.length; i++) if (value.equals(array[i])) return i;
        return -1;
    }

    private static int indexOfLong(long[] array, long value) {
        if (array == null) return -1;
        for (int i = 0; i < array.length; i++) if (array[i] == value) return i;
        return -1;
    }

    private static int indexOfFloat(float[] array, float value) {
        if (array == null) return -1;
        for (int i = 0; i < array.length; i++) if (Math.abs(array[i] - value) < 0.05f) return i;
        return -1;
    }

    private void addAnimationRows(LinearLayout list) {
        ui.recordForSearch(text("Анимация фона", "Background animation"), "");
        list.addView(ui.createSubHeading(text("Анимация фона", "Background animation")));
        if (ui.search.isIndexing()) return;
        ThemeEffectStrip strip = new ThemeEffectStrip(ui, effect -> {
            editing = editing.withEffect(effect);
            refreshEditor();
        });
        list.addView(strip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        SubRows particleOptions = ui.createSubRows();

        String[] shapes = {
                CustomTheme.SHAPE_CIRCLES,
                CustomTheme.SHAPE_STARS,
                CustomTheme.SHAPE_SNOW,
                CustomTheme.SHAPE_SPARKS,
                CustomTheme.SHAPE_NOTES,
                CustomTheme.SHAPE_VINYL
        };
        String[] shapeLabels = {
                text("Круги", "Circles"),
                text("Звёздочки", "Stars"),
                text("Снежинки", "Snowflakes"),
                text("Искры", "Sparks"),
                text("Ноты", "Notes"),
                text("Виниловые пластинки", "Vinyl records")
        };
        ActionRow shapeRow = ui.createActionRow(text("Форма частиц", "Particle shape"), "", v -> {
            int currentIdx = indexOf(shapes, editing.particleShape);
            new RiSoundDialog(activity)
                    .setTitle(text("Форма частиц", "Particle shape"))
                    .setSingleChoiceItems(shapeLabels, currentIdx >= 0 ? currentIdx : 3, (dialog, which) -> {
                        editing = editing.withParticleShape(shapes[which]);
                        dialog.dismiss();
                        refreshEditor();
                    })
                    .show();
        });
        particleOptions.addView(shapeRow);

        long[] densityValues = {50, 100, 150, 200};
        String[] densityLabels = {"50 %", "100 %", "150 %", "200 %"};
        ActionRow densityRow = ui.createActionRow(text("Плотность частиц", "Particle density"), "", v -> {
            int currentIdx = indexOfLong(densityValues, editing.particleDensity);
            new RiSoundDialog(activity)
                    .setTitle(text("Плотность частиц", "Particle density"))
                    .setSingleChoiceItems(densityLabels, currentIdx >= 0 ? currentIdx : 1, (dialog, which) -> {
                        editing = editing.withParticleDensity((int) densityValues[which]);
                        dialog.dismiss();
                        refreshEditor();
                    })
                    .show();
        });
        particleOptions.addView(densityRow);

        float[] speedValues = {0.5f, 1.0f, 1.5f, 2.0f, 3.0f};
        String[] speedLabels = {"0.5x", "1.0x", "1.5x", "2.0x", "3.0x"};
        ActionRow speedRow = ui.createActionRow(text("Скорость движения", "Motion speed"), "", v -> {
            int currentIdx = indexOfFloat(speedValues, editing.particleSpeed);
            new RiSoundDialog(activity)
                    .setTitle(text("Скорость движения", "Motion speed"))
                    .setSingleChoiceItems(speedLabels, currentIdx >= 0 ? currentIdx : 1, (dialog, which) -> {
                        editing = editing.withParticleSpeed(speedValues[which]);
                        dialog.dismiss();
                        refreshEditor();
                    })
                    .show();
        });
        particleOptions.addView(speedRow);

        String[] trajectories = {
                CustomTheme.TRAJECTORY_UP,
                CustomTheme.TRAJECTORY_DOWN,
                CustomTheme.TRAJECTORY_CHAOTIC,
                CustomTheme.TRAJECTORY_SPIRAL
        };
        String[] trajectoryLabels = {
                text("Вверх", "Up"),
                text("Вниз", "Down"),
                text("Хаотично", "Chaotic"),
                text("По спирали", "Spiral")
        };
        ActionRow trajectoryRow = ui.createActionRow(text("Траектория движения", "Trajectory"), "", v -> {
            int currentIdx = indexOf(trajectories, editing.particleTrajectory);
            new RiSoundDialog(activity)
                    .setTitle(text("Траектория движения", "Trajectory"))
                    .setSingleChoiceItems(trajectoryLabels, currentIdx >= 0 ? currentIdx : 0, (dialog, which) -> {
                        editing = editing.withParticleTrajectory(trajectories[which]);
                        dialog.dismiss();
                        refreshEditor();
                    })
                    .show();
        });
        particleOptions.addView(trajectoryRow);

        long[] sizeValues = {60, 100, 150, 200};
        String[] sizeLabels = {
                text("Мелкие (60 %)", "Small (60 %)"),
                text("Стандартные (100 %)", "Medium (100 %)"),
                text("Крупные (150 %)", "Large (150 %)"),
                text("Огромные (200 %)", "Huge (200 %)")
        };
        ActionRow sizeRow = ui.createActionRow(text("Размер частиц", "Particle size"), "", v -> {
            int currentIdx = indexOfLong(sizeValues, editing.particleSize);
            new RiSoundDialog(activity)
                    .setTitle(text("Размер частиц", "Particle size"))
                    .setSingleChoiceItems(sizeLabels, currentIdx >= 0 ? currentIdx : 1, (dialog, which) -> {
                        editing = editing.withParticleSize((int) sizeValues[which]);
                        dialog.dismiss();
                        refreshEditor();
                    })
                    .show();
        });
        particleOptions.addView(sizeRow);

        long[] opacityValues = {40, 60, 80, 100};
        String[] opacityLabels = {"40 %", "60 %", "80 %", "100 %"};
        ActionRow opacityRow = ui.createActionRow(text("Прозрачность частиц", "Particle opacity"), "", v -> {
            int currentIdx = indexOfLong(opacityValues, editing.particleOpacity);
            new RiSoundDialog(activity)
                    .setTitle(text("Прозрачность частиц", "Particle opacity"))
                    .setSingleChoiceItems(opacityLabels, currentIdx >= 0 ? currentIdx : 2, (dialog, which) -> {
                        editing = editing.withParticleOpacity((int) opacityValues[which]);
                        dialog.dismiss();
                        refreshEditor();
                    })
                    .show();
        });
        particleOptions.addView(opacityRow);

        list.addView(particleOptions);

        editorViews.add(theme -> {
            strip.show(editing);
            boolean isCustomOrAnimated = !CustomTheme.NO_EFFECT.equals(editing.effect);
            particleOptions.setVisibility(isCustomOrAnimated ? View.VISIBLE : View.GONE);
            int sIdx = indexOf(shapes, editing.particleShape);
            shapeRow.value(sIdx >= 0 ? shapeLabels[sIdx] : editing.particleShape);
            int dIdx = indexOfLong(densityValues, editing.particleDensity);
            densityRow.value(dIdx >= 0 ? densityLabels[dIdx] : editing.particleDensity + " %");
            int spIdx = indexOfFloat(speedValues, editing.particleSpeed);
            speedRow.value(spIdx >= 0 ? speedLabels[spIdx] : editing.particleSpeed + "x");
            int tIdx = indexOf(trajectories, editing.particleTrajectory);
            trajectoryRow.value(tIdx >= 0 ? trajectoryLabels[tIdx] : editing.particleTrajectory);
            int szIdx = indexOfLong(sizeValues, editing.particleSize);
            sizeRow.value(szIdx >= 0 ? sizeLabels[szIdx] : editing.particleSize + " %");
            int oIdx = indexOfLong(opacityValues, editing.particleOpacity);
            opacityRow.value(oIdx >= 0 ? opacityLabels[oIdx] : editing.particleOpacity + " %");
        });
    }

    private LinearLayout.LayoutParams paddedParams(int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = params.rightMargin = ui.dimen("spacing_m");
        params.topMargin = ui.dp(topDp);
        return params;
    }

    // endregion

    // region Editing

    private boolean isChanged() {
        return !editing.equals(CustomTheme.load());
    }

    /**
     * Draws the editor again after a change of {@link #editing}, once per frame: a drag of a slider or of the colour
     * picker changes it on every move of the finger, several times a frame.
     */
    private void refreshEditor() {
        if (refreshPosted) return;
        refreshPosted = true;
        Choreographer.getInstance().postFrameCallback(refreshFrame);
    }

    private boolean refreshPosted;
    private final Choreographer.FrameCallback refreshFrame = frameTimeNanos -> {
        refreshPosted = false;
        if (!activity.isFinishing()) refreshNow();
    };

    /** Draws the editor now. */
    private void refreshNow() {
        RiSoundTheme.Theme theme = RuntimeThemes.custom(activity, editing);
        if (previewPair != null) previewPair.show(theme, editing, editing.mode);
        for (java.util.function.Consumer<RiSoundTheme.Theme> view : editorViews) view.accept(theme);
        if (applyBar != null) {
            boolean applied = CustomTheme.isSaved() && RuntimeThemes.CUSTOM.equals(RiSoundTheme.current());
            applyBar.show(isChanged(), applied);
        }
    }

    /** Opens the sheet of a colour; the drawing on top follows the finger, "Cancel" brings back the colour it had. */
    private void pickColour(ColorRole role) {
        String before = role.get(editing);
        boolean night = role.night(editing);
        activeRole = role;
        refreshEditor();
        ColorPickerSheet.show(ui, role.title(), before, role.presets(activity.getResources()), role.range(),
                new ColorPickerSheet.Listener() {
                    @Override
                    public void onLive(String hex) {
                        editing = role.with(editing, hex);
                        refreshEditor();
                    }

                    @Override
                    public void onDone(String hex) {
                        editing = role.with(editing, hex);
                        activeRole = null;
                        refreshEditor();
                    }

                    @Override
                    public void onCancel() {
                        editing = role.with(editing, before);
                        activeRole = null;
                        refreshEditor();
                    }

                    @Override
                    public String note(String hex) {
                        return role.note(hex, RuntimeThemes.custom(activity, role.with(editing, hex)), night);
                    }
                });
    }

    /** What the theme changed in the user's colours to keep the app readable, or an empty text. */
    private String adjustmentNote(RiSoundTheme.Theme theme) {
        int accent = Color.parseColor(editing.accent) & 0xFFFFFF;
        StringBuilder note = new StringBuilder();
        if (!CustomTheme.MODE_LIGHT.equals(editing.mode)) {
            if ((theme.color(true, "special") & 0xFFFFFF) != accent) {
                note.append(text("В тёмном виде акцент осветлён, чтобы читаться на фоне. ", "In the dark look the accent is lightened to read on the background. "));
            }
            if ((theme.color(true, "surface") & 0xFFFFFF) != (Color.parseColor(editing.darkBg) & 0xFFFFFF)) {
                note.append(text("Тёмный фон приведён к тёмному оттенку, чтобы на нём читались белые значки и текст. ",
                        "The dark background was brought to a dark shade so white icons and text read on it. "));
            } else if (PaletteEngine.darkTextAdjusted(editing.darkBg)) {
                note.append(text("В тёмном виде цвет текста слегка подправлен, чтобы читаться на карточках. ",
                        "In the dark look the text colour is slightly adjusted to read on the cards. "));
            }
        }
        if (!CustomTheme.MODE_DARK.equals(editing.mode)) {
            if ((theme.color(false, "special") & 0xFFFFFF) != accent) {
                note.append(text("В светлом виде акцент затемнён, чтобы читаться на светлом фоне. ", "In the light look the accent is darkened to read on the light background. "));
            }
            if ((theme.color(false, "surface") & 0xFFFFFF) != (Color.parseColor(editing.lightBg) & 0xFFFFFF)) {
                note.append(text("Светлый фон приведён к светлому оттенку. ", "The light background was brought to a light shade. "));
            }
        }
        return note.toString().trim();
    }

    // endregion
}
