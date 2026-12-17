package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.ui.settings.framework.ActionRow;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.widgets.widget.SquarePlayerWidget;
import com.risound.extension.widgets.widget.WidgetSettings;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Settings screen for the desktop player widget, in three blocks (Preview &amp; Size, Colors &amp; Style,
 * Controls &amp; Layout). The preview is the widget's real layout filled with mock data through
 * {@link SquarePlayerWidget#previewView}, at the four launcher sizes, so what it shows is what the widget draws.
 */
public final class WidgetSettingsScreen extends SectionScreen {
    public static final String ID = "widget_settings";

    /** The sizes the launcher gives the four layouts, in dp; {@code WidgetPlan} classifies them like the real widget. */
    private static final int[][] PREVIEW_SIZES_DP = {
            {176, 76},   // 1 x 2
            {300, 76},   // 1 x 4
            {176, 176},  // 2 x 2
            {300, 212},  // 2 x 4
    };
    private static final String[] SIZE_NAMES = {"1×2", "1×4", "2×2", "2×4"};

    private FrameLayout previewHost;
    private TextView[] sizeChips;
    private int sizeMode = 2;
    private int chipAccent;
    private final Runnable renderTask = this::renderPreview;

    public WidgetSettingsScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return text("Виджет рабочего стола", "Desktop widget");
    }

    @Override
    public String description() {
        return text("Рабочий стол 1×2..2×4", "Desktop 1×2..2×4");
    }

    @Override
    public String iconKey() {
        return "widget";
    }

    @Override
    public void fill(LinearLayout list) {
        ui.recordForSearch(title(),
                text("Стили, Monet, палитра, обложка, порядок кнопок, отступы, живое обновление, 1x2, 1x4, 2x2, 2x4",
                        "Styles, Monet, palette, artwork, button order, padding, instant update, 1x2, 1x4, 2x2, 2x4"));
        chipAccent = ui.accent() != 0 ? ui.accent() : DesignTokens.ACCENT_FALLBACK;

        // ==========================================
        // БЛОК 1: Предпросмотр и размер (Preview & Size)
        // ==========================================
        list.addView(ui.createSubHeading(text("1. Предпросмотр и размер", "1. Preview & Size")));

        LinearLayout sizeSwitchRow = new LinearLayout(activity);
        sizeSwitchRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeSwitchRow.setGravity(Gravity.CENTER);
        sizeSwitchRow.setPadding(0, ui.dp(DesignTokens.SPACE_8), 0, ui.dp(DesignTokens.SPACE_12));
        sizeChips = new TextView[SIZE_NAMES.length];
        for (int i = 0; i < SIZE_NAMES.length; i++) {
            final int size = i;
            TextView chip = new TextView(activity);
            chip.setText(SIZE_NAMES[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.TYPE_ROW_SUMMARY);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(ui.dp(DesignTokens.SPACE_16), ui.dp(DesignTokens.SPACE_8),
                    ui.dp(DesignTokens.SPACE_16), ui.dp(DesignTokens.SPACE_8));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipParams.leftMargin = ui.dp(DesignTokens.SPACE_4);
            chipParams.rightMargin = ui.dp(DesignTokens.SPACE_4);
            chip.setOnClickListener(v -> {
                sizeMode = size;
                renderPreview();
            });
            sizeChips[i] = chip;
            sizeSwitchRow.addView(chip, chipParams);
        }
        list.addView(sizeSwitchRow);

        previewHost = new FrameLayout(activity);
        LinearLayout previewContainer = new LinearLayout(activity);
        previewContainer.setGravity(Gravity.CENTER_HORIZONTAL);
        previewContainer.setPadding(0, 0, 0, ui.dp(DesignTokens.SPACE_16));
        previewContainer.addView(previewHost, new LinearLayout.LayoutParams(
                ui.dp(PREVIEW_SIZES_DP[sizeMode][0]), ui.dp(PREVIEW_SIZES_DP[sizeMode][1])));
        list.addView(previewContainer);

        // ==========================================
        // БЛОК 2: Цвета и стиль (Colors & Style)
        // ==========================================
        list.addView(ui.createSubHeading(text("2. Цвета и стиль", "2. Colors & Style")));

        String[] colorPresetLabels = {
                text("Monet (Системный Material You)", "Monet (Material You)"),
                text("Цвет темы приложения", "App theme color"),
                text("Адаптивный цвет обложки", "Album cover adaptive"),
                text("Бирюзовый (Turquoise)", "Turquoise"),
                text("Мандариновый (Tangerine)", "Tangerine"),
                text("Ультрамарин (Ultramarine)", "Ultramarine"),
                text("AMOLED Белый (Pitch White)", "AMOLED White")
        };
        int[] colorPresetValues = {
                WidgetSettings.COLOR_PRESET_MONET,
                WidgetSettings.COLOR_PRESET_THEME,
                WidgetSettings.COLOR_PRESET_ADAPTIVE,
                WidgetSettings.COLOR_PRESET_TURQUOISE,
                WidgetSettings.COLOR_PRESET_TANGERINE,
                WidgetSettings.COLOR_PRESET_ULTRAMARINE,
                WidgetSettings.COLOR_PRESET_AMOLED
        };
        list.addView(choiceRow(text("Цветовая палитра", "Color palette"),
                text("Акцент кнопок и цвет подложки.", "Accent of the buttons and the surface."),
                colorPresetLabels, colorPresetValues, WidgetSettings::colorPreset, WidgetSettings::setColorPreset));

        int[] styles = {
                WidgetSettings.STYLE_MONET,
                WidgetSettings.STYLE_FROSTED_GLASS,
                WidgetSettings.STYLE_COVER_COLOR,
                WidgetSettings.STYLE_THEME_COLOR,
                WidgetSettings.STYLE_AMOLED,
                WidgetSettings.STYLE_EXPRESSIVE_PILL,
                WidgetSettings.STYLE_TRANSPARENT
        };
        String[] styleLabels = {
                text("Monet / Dynamic Material You", "Monet / Dynamic Material You"),
                text("Матовое стекло (Frosted Glass)", "Frosted glass dimming"),
                text("Цвет обложки трека (Cover Adaptive)", "Cover color match"),
                text("Цвет темы (Theme Surface)", "Solid theme color"),
                text("AMOLED Глубокий чёрный (Pitch Black)", "AMOLED pitch black"),
                text("Material Expressive Пилюля (Expressive Pill)", "Material Expressive Pill"),
                text("Минималистичный прозрачный (Transparent)", "Transparent")
        };
        list.addView(choiceRow(text("Стиль подложки", "Surface style"),
                text("Форма и фактура карточки виджета.", "Shape and texture of the widget card."),
                styleLabels, styles, WidgetSettings::style, WidgetSettings::setStyle));

        list.addView(ui.createSliderRow(
                text("Скругление углов виджета", "Widget corner radius"),
                text("Радиус карточки (по умолчанию " + WidgetSettings.DEFAULT_RADIUS_DP
                                + " dp, 40 dp — капсула).",
                        "Card radius (default " + WidgetSettings.DEFAULT_RADIUS_DP + " dp, 40 dp — pill)."),
                WidgetSettings.MAX_RADIUS_DP, WidgetSettings.radiusDp(), value -> value + " dp", value -> {
                    WidgetSettings.setRadiusDp(value);
                    onSliderChanged();
                }, value -> onSettingChanged(), null
        ));

        list.addView(ui.createSliderRow(
                text("Прозрачность фона", "Background opacity"),
                text("Степень видимости подложки виджета (0–100%).", "Opacity level of the widget surface."),
                100, WidgetSettings.opacity(), value -> value + " %", value -> {
                    WidgetSettings.setOpacity(value);
                    onSliderChanged();
                }, value -> onSettingChanged(), null
        ));

        list.addView(choiceRow(text("Обложка", "Artwork"),
                text("Где показывать обложку: на весь виджет 2×2, миниатюрой рядом с треком или нигде (в узком 1×2 миниатюра не помещается).",
                        "Where the artwork goes: over the whole 2×2, as a thumbnail beside the track, or nowhere (the narrow 1×2 has no room for the thumbnail)."),
                new String[]{
                        text("Полная (2×2 во весь виджет)", "Full (2×2 over the widget)"),
                        text("Миниатюра рядом с треком", "Thumbnail beside the track"),
                        text("Скрыта", "Hidden")
                },
                new int[]{WidgetSettings.COVER_MODE_FULL, WidgetSettings.COVER_MODE_SIDE, WidgetSettings.COVER_MODE_HIDDEN},
                WidgetSettings::coverMode, WidgetSettings::setCoverMode));

        list.addView(ui.createSliderRow(
                text("Скругление углов обложки", "Artwork corner radius"),
                text("Радиус миниатюры обложки (по умолчанию " + WidgetSettings.DEFAULT_COVER_RADIUS_DP
                                + " dp, не больше радиуса карточки).",
                        "Corner radius of the artwork thumbnail (default " + WidgetSettings.DEFAULT_COVER_RADIUS_DP
                                + " dp, never more than the card's)."),
                WidgetSettings.MAX_COVER_RADIUS_DP, WidgetSettings.coverRadiusDp(), value -> value + " dp", value -> {
                    WidgetSettings.setCoverRadiusDp(value);
                    onSliderChanged();
                }, value -> onSettingChanged(), null
        ));

        // ==========================================
        // БЛОК 3: Элементы управления (Controls & Layout)
        // ==========================================
        list.addView(ui.createSubHeading(text("3. Элементы управления", "3. Controls & Layout")));

        list.addView(ui.createToggleRow(
                text("Кнопка «Нравится»", "Like button"),
                text("Сердечко для быстрого лайка в правом верхнем углу (кроме 1×2 и 1×4).",
                        "Single like heart in the top-right corner (not in 1×2 and 1×4)."),
                WidgetSettings.showLike(),
                (button, checked) -> {
                    WidgetSettings.setShowLike(checked);
                    onSettingChanged();
                }
        ));

        list.addView(ui.createToggleRow(
                text("Название и исполнитель", "Title and artist"),
                text("Показывать текст трека рядом с обложкой.", "Show the track text beside the artwork."),
                WidgetSettings.showTexts(),
                (button, checked) -> {
                    WidgetSettings.setShowTexts(checked);
                    onSettingChanged();
                }
        ));

        list.addView(ui.createToggleRow(
                text("Полоса прогресса и время", "Progress bar & time"),
                text("Показывать положение трека, идущий таймер и длительность в виджете 2×2 и 2×4 (в 2×4 уступает месту блоку «Далее»).",
                        "Show track position, ticking time and duration in the 2×2 and 2×4 widget (in 2×4 it gives way to the queue block)."),
                WidgetSettings.showWaveform(),
                (button, checked) -> {
                    WidgetSettings.setShowWaveform(checked);
                    onSettingChanged();
                }
        ));

        list.addView(ui.createToggleRow(
                text("Блок «Далее» в формате 2×4", "Next up queue in 2×4"),
                text("Показывать следующие 3 трека из очереди в расширенном виджете 2×4.",
                        "Show next 3 upcoming tracks in the 2×4 extended widget."),
                WidgetSettings.showNextUp(),
                (button, checked) -> {
                    WidgetSettings.setShowNextUp(checked);
                    onSettingChanged();
                }
        ));

        list.addView(ui.createToggleRow(
                text("Логотип «R» в верхнем углу", "RiSound logo badge"),
                text("Фирменный значок RiSound в левом верхнем углу виджета (кроме узкого 1×2).",
                        "RiSound logo badge in the top-left corner (not in the narrow 1×2)."),
                WidgetSettings.showLogoR(),
                (button, checked) -> {
                    WidgetSettings.setShowLogoR(checked);
                    onSettingChanged();
                }
        ));

        list.addView(choiceRow(text("Раскладка нижних кнопок", "Button row layout"),
                text("Полная строка или три главные кнопки.", "The full row or the three main buttons."),
                new String[]{
                        text("Полная (5 кнопок: Shuffle, Prev, Play, Next, Repeat)", "Full (5 buttons: Shuffle, Prev, Play, Next, Repeat)"),
                        text("Компактная (3 кнопки: Prev, Play, Next)", "Compact (3 buttons: Prev, Play, Next)")
                },
                new int[]{0, 1},
                () -> WidgetSettings.isCompactButtons() ? 1 : 0,
                value -> WidgetSettings.setCompactButtons(value == 1)));

        list.addView(ui.createSliderRow(
                text("Отступ содержимого", "Content padding"),
                text("Поле между краем карточки и текстом с кнопками (по умолчанию "
                                + WidgetSettings.DEFAULT_PADDING_DP + " dp, 0 — вплотную к краю).",
                        "Room between the card edge and the text and buttons (default "
                                + WidgetSettings.DEFAULT_PADDING_DP + " dp, 0 — edge to edge)."),
                WidgetSettings.MAX_PADDING_DP, WidgetSettings.paddingDp(), value -> value + " dp", value -> {
                    WidgetSettings.setPaddingDp(value);
                    onSliderChanged();
                }, value -> onSettingChanged(), null
        ));

        // Every change is applied to the widgets as it is made, so there is only a way back to the defaults.
        LinearLayout actions = new LinearLayout(activity);
        actions.setGravity(Gravity.CENTER);
        actions.setPadding(0, ui.dp(DesignTokens.SPACE_16), 0, ui.dp(DesignTokens.SPACE_24));
        actions.addView(ui.createPillButton(text("Сбросить настройки", "Reset to defaults"), false, v -> {
            WidgetSettings.resetToDefaults();
            onSettingChanged();
            activity.recreate();
        }));
        list.addView(actions);

        renderPreview();
    }

    /** A row that picks one of several values, showing the current one at its end. */
    private ActionRow choiceRow(String title, String explanation, String[] labels, int[] values,
                                IntSupplier current, IntConsumer pick) {
        ActionRow[] row = new ActionRow[1];
        row[0] = ui.createActionRow(title, explanation, v -> {
            int selected = 0;
            int now = current.getAsInt();
            for (int i = 0; i < values.length; i++) {
                if (values[i] == now) {
                    selected = i;
                    break;
                }
            }
            new RiSoundDialog(activity)
                    .setTitle(title)
                    .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                        pick.accept(values[which]);
                        dialog.dismiss();
                        row[0].value(labels[which]);
                        onSettingChanged();
                    })
                    .show();
        });
        int now = current.getAsInt();
        for (int i = 0; i < values.length; i++) {
            if (values[i] == now) {
                row[0].value(labels[i]);
                break;
            }
        }
        return row[0];
    }

    /** The preview is the widget's own layout at this size, filled with mock data. */
    private void renderPreview() {
        if (previewHost == null || ui.search.isIndexing()) return;
        int[] size = PREVIEW_SIZES_DP[sizeMode];
        ViewGroup.LayoutParams params = previewHost.getLayoutParams();
        params.width = ui.dp(size[0]);
        params.height = ui.dp(size[1]);
        previewHost.setLayoutParams(params);
        previewHost.removeAllViews();
        View preview = SquarePlayerWidget.previewView(activity, size[0], size[1], previewHost);
        if (preview != null) {
            previewHost.addView(preview, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        updateChips();
    }

    private void updateChips() {
        if (sizeChips == null) return;
        for (int i = 0; i < sizeChips.length; i++) {
            boolean active = i == sizeMode;
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(Dimens.dpExact(activity, DesignTokens.PILL_RADIUS_DP));
            background.setColor(active ? chipAccent : Colors.withAlpha(ui.secondary(), 0x1F));
            sizeChips[i].setBackground(background);
            sizeChips[i].setTextColor(active ? Colors.contrast(chipAccent) : ui.secondary());
        }
    }

    /** A dragged slider only redraws the preview; the widget is refreshed once, when the finger leaves it. */
    private void onSliderChanged() {
        if (previewHost == null) return;
        previewHost.removeCallbacks(renderTask);
        previewHost.postDelayed(renderTask, 40);
    }

    private void onSettingChanged() {
        onSliderChanged();
        // One refresh per change: notifyChanged already asks SquarePlayerWidget to rebuild the widget.
        WidgetSettings.notifyChanged(activity);
    }
}
