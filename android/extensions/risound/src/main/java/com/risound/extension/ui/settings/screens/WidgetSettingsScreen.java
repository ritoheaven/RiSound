package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;


import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.widgets.widget.SquarePlayerWidget;
import com.risound.extension.widgets.widget.WidgetSettings;
import com.risound.extension.ui.settings.framework.ActionRow;
import com.risound.extension.ui.settings.framework.LogoMark;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;

/**
 * Settings screen for desktop player widget:
 * 3 structured blocks (Preview & Size, Colors & Style, Controls & Layout),
 * live 4-way interactive preview (1×2, 1×4, 2×2, 2×4) with 1-to-1 desktop fidelity.
 */
public final class WidgetSettingsScreen extends SectionScreen {
    public static final String ID = "widget_settings";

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

    private WidgetPreviewCard previewCard;
    private FrameLayout previewCardWrapper;

    @Override
    public void fill(LinearLayout list) {
        ui.recordForSearch(text("Виджет рабочего стола", "Desktop widget"),
                text("Стили, Monet, пресеты, обложка, порядок кнопок, отступы, живое обновление, 1x2, 1x4, 2x2, 2x4",
                        "Styles, Monet, presets, artwork, button order, padding, instant update, 1x2, 1x4, 2x2, 2x4"));

        final int chipAccent = RiSoundTheme.palette(activity, "special") != 0
                ? RiSoundTheme.palette(activity, "special") : 0xFF4C7BFE;

        // ==========================================
        // БЛОК 1: Предпросмотр и размер (Preview & Size)
        // ==========================================
        list.addView(ui.createSubHeading(text("1. Предпросмотр и размер", "1. Preview & Size")));

        // 4-Way Size Switcher
        LinearLayout sizeSwitchRow = new LinearLayout(activity);
        sizeSwitchRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeSwitchRow.setGravity(Gravity.CENTER);
        sizeSwitchRow.setPadding(0, ui.dp(8), 0, ui.dp(12));

        String[] sizeNames = {"1×2", "1×4", "2×2", "2×4"};
        TextView[] chips = new TextView[4];

        previewCard = new WidgetPreviewCard(activity, ui);
        previewCardWrapper = new FrameLayout(activity);
        previewCardWrapper.addView(previewCard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout previewContainer = new LinearLayout(activity);
        previewContainer.setGravity(Gravity.CENTER_HORIZONTAL);
        previewContainer.setPadding(0, 0, 0, ui.dp(16));
        previewContainer.addView(previewCardWrapper, new LinearLayout.LayoutParams(ui.dp(170), ui.dp(170)));

        for (int i = 0; i < 4; i++) {
            final int sizeIdx = i;
            TextView chip = new TextView(activity);
            chip.setText(sizeNames[i]);
            chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
            chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(ui.dp(16), ui.dp(6), ui.dp(16), ui.dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = ui.dp(4);
            lp.rightMargin = ui.dp(4);
            chip.setLayoutParams(lp);
            chips[i] = chip;

            chip.setOnClickListener(v -> {
                previewCard.setSizeMode(sizeIdx);
                updateChips(chips, sizeIdx, chipAccent);
                updatePreviewSize(sizeIdx);
            });
            sizeSwitchRow.addView(chip);
        }
        updateChips(chips, 2, chipAccent); // default 2x2
        list.addView(sizeSwitchRow);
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

        ActionRow colorPresetRow = ui.createActionRow(text("Цветовая палитра", "Color palette"), "", v -> {
            int curPreset = WidgetSettings.colorPreset();
            int curPresetIdx = 0;
            for (int i = 0; i < colorPresetValues.length; i++) {
                if (colorPresetValues[i] == curPreset) { curPresetIdx = i; break; }
            }
            new RiSoundDialog(activity)
                    .setTitle(text("Цветовая палитра", "Color palette"))
                    .setSingleChoiceItems(colorPresetLabels, curPresetIdx, (dialog, which) -> {
                        WidgetSettings.setColorPreset(colorPresetValues[which]);
                        dialog.dismiss();
                        onSettingChanged();
                    })
                    .show();
        });
        int cp = WidgetSettings.colorPreset();
        int cpIdx = 0;
        for (int i = 0; i < colorPresetValues.length; i++) {
            if (colorPresetValues[i] == cp) { cpIdx = i; break; }
        }
        colorPresetRow.value(colorPresetLabels[cpIdx]);
        list.addView(colorPresetRow);

        long[] styles = {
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

        ActionRow styleRow = ui.createActionRow(text("Стиль подложки", "Surface style"), "", v -> {
            int current = WidgetSettings.style();
            int curStyleIdx = 0;
            for (int i = 0; i < styles.length; i++) {
                if (styles[i] == current) { curStyleIdx = i; break; }
            }
            new RiSoundDialog(activity)
                    .setTitle(text("Стиль подложки", "Surface style"))
                    .setSingleChoiceItems(styleLabels, curStyleIdx, (dialog, which) -> {
                        WidgetSettings.setStyle((int) styles[which]);
                        dialog.dismiss();
                        onSettingChanged();
                    })
                    .show();
        });
        int curStyle = WidgetSettings.style();
        int curStyleIdx = 0;
        for (int i = 0; i < styles.length; i++) {
            if (styles[i] == curStyle) { curStyleIdx = i; break; }
        }
        styleRow.value(styleLabels[curStyleIdx]);
        list.addView(styleRow);

        // Corner radius slider (default 28dp)
        list.addView(ui.createSliderRow(
                text("Скругление углов виджета", "Widget corner radius"),
                text("Радиус скругления (28 dp — One UI Expressive, 40 dp — капсула).",
                        "Corner radius (28 dp — One UI Expressive, 40 dp — pill)."),
                40, WidgetSettings.radiusDp(), value -> value + " dp", value -> {
                    WidgetSettings.setRadiusDp(value);
                    onSliderChanged();
                }, value -> onSettingChanged(), null
        ));

        // Opacity slider
        list.addView(ui.createSliderRow(
                text("Прозрачность фона", "Background opacity"),
                text("Степень видимости подложки виджета (0–100%).", "Opacity level of the widget surface."),
                100, WidgetSettings.opacity(), value -> value + " %", value -> {
                    WidgetSettings.setOpacity(value);
                    onSliderChanged();
                }, value -> onSettingChanged(), null
        ));

        // Cover corner radius slider
        list.addView(ui.createSliderRow(
                text("Скругление углов обложки", "Cover corner radius"),
                text("Радиус скругления миниатюры обложки (по умолчанию 14 dp).", "Corner radius of artwork (default 14 dp)."),
                36, WidgetSettings.coverRadiusDp(), value -> value + " dp", value -> {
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
                text("Отображать сердечко для быстрого лайка в правом верхнем углу.", "Show single like heart in top-right corner."),
                WidgetSettings.showLike(),
                (button, checked) -> {
                    WidgetSettings.setShowLike(checked);
                    onSettingChanged();
                }
        ));

        list.addView(ui.createToggleRow(
                text("Полоса прогресса и время", "Progress bar & time"),
                text("Показывать положение трека, таймер и длительность в виджете 2×2 и 2×4.",
                        "Show track position, ticking time and duration in the 2×2 and 2×4 widget."),
                WidgetSettings.showWaveform(),
                (button, checked) -> {
                    WidgetSettings.setShowWaveform(checked);
                    onSettingChanged();
                }
        ));

        list.addView(ui.createToggleRow(
                text("Блок «Далее» в формате 2×4", "Next up queue in 2×4"),
                text("Отображать следующие 3 трека из очереди в расширенном виджете 2×4.", "Show next 3 upcoming tracks in 2×4 extended widget."),
                WidgetSettings.showNextUp(),
                (button, checked) -> {
                    WidgetSettings.setShowNextUp(checked);
                    onSettingChanged();
                }
        ));

        list.addView(ui.createToggleRow(
                text("Логотип «R» в верхнем углу", "RiSound logo badge"),
                text("Фирменный значок RiSound в левом верхнем углу виджета.", "RiSound logo badge in top-left corner."),
                WidgetSettings.showLogoR(),
                (button, checked) -> {
                    WidgetSettings.setShowLogoR(checked);
                    onSettingChanged();
                }
        ));

        String[] layoutLabels = {
                text("Полная (5 кнопок: Shuffle, Prev, Play, Next, Repeat)", "Full (5 buttons: Shuffle, Prev, Play, Next, Repeat)"),
                text("Компактная (3 кнопки: Prev, Play, Next)", "Compact (3 buttons: Prev, Play, Next)")
        };

        ActionRow layoutRow = ui.createActionRow(text("Раскладка нижних кнопок", "Button row layout"), "", v -> {
            int curLayout = WidgetSettings.isCompactButtons() ? 1 : 0;
            new RiSoundDialog(activity)
                    .setTitle(text("Раскладка кнопок", "Button row layout"))
                    .setSingleChoiceItems(layoutLabels, curLayout, (dialog, which) -> {
                        WidgetSettings.setCompactButtons(which == 1);
                        dialog.dismiss();
                        onSettingChanged();
                    })
                    .show();
        });
        layoutRow.value(layoutLabels[WidgetSettings.isCompactButtons() ? 1 : 0]);
        list.addView(layoutRow);

        // Bottom Action Buttons
        LinearLayout actionButtonsRow = new LinearLayout(activity);
        actionButtonsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionButtonsRow.setGravity(Gravity.CENTER);
        actionButtonsRow.setPadding(0, ui.dp(16), 0, ui.dp(24));

        TextView resetBtn = new TextView(activity);
        resetBtn.setText(text("Сбросить настройки", "Reset to defaults"));
        resetBtn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        resetBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setPadding(ui.dp(18), ui.dp(11), ui.dp(18), ui.dp(11));
        GradientDrawable resetBg = new GradientDrawable();
        resetBg.setCornerRadius(ui.dp(16));
        resetBg.setColor(0x18FFFFFF);
        resetBtn.setBackground(resetBg);
        resetBtn.setTextColor(0xCCFFFFFF);
        resetBtn.setOnClickListener(v -> {
            WidgetSettings.resetToDefaults();
            onSettingChanged();
            activity.recreate();
        });

        TextView applyBtn = new TextView(activity);
        applyBtn.setText(text("Применить к виджетам", "Apply to widgets"));
        applyBtn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        applyBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        applyBtn.setGravity(Gravity.CENTER);
        applyBtn.setPadding(ui.dp(22), ui.dp(11), ui.dp(22), ui.dp(11));
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        applyLp.leftMargin = ui.dp(12);
        applyBtn.setLayoutParams(applyLp);
        GradientDrawable applyBg = new GradientDrawable();
        applyBg.setCornerRadius(ui.dp(16));
        applyBg.setColor(chipAccent);
        applyBtn.setBackground(applyBg);
        applyBtn.setTextColor(0xFFFFFFFF);
        applyBtn.setOnClickListener(v -> onSettingChanged());

        actionButtonsRow.addView(resetBtn);
        actionButtonsRow.addView(applyBtn);
        list.addView(actionButtonsRow);
    }

    private void updateChips(TextView[] chips, int selected, int accent) {
        for (int i = 0; i < chips.length; i++) {
            boolean active = (i == selected);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(ui.dp(12));
            bg.setColor(active ? accent : 0x18FFFFFF);
            chips[i].setBackground(bg);
            chips[i].setTextColor(active ? 0xFFFFFFFF : 0xAAFFFFFF);
        }
    }

    private void updatePreviewSize(int sizeIdx) {
        if (previewCardWrapper == null) return;
        int w, h;
        if (sizeIdx == 0) { // 1x2
            w = ui.dp(196);
            h = ui.dp(76);
        } else if (sizeIdx == 1) { // 1x4
            w = ui.dp(308);
            h = ui.dp(76);
        } else if (sizeIdx == 2) { // 2x2
            w = ui.dp(180);
            h = ui.dp(180);
        } else { // 2x4
            w = ui.dp(308);
            h = ui.dp(196);
        }
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) previewCardWrapper.getLayoutParams();
        lp.width = w;
        lp.height = h;
        previewCardWrapper.setLayoutParams(lp);
        previewCard.invalidate();
    }

    /** A dragged slider only redraws the preview; the widget is refreshed once, when the finger leaves it. */
    private void onSliderChanged() {
        if (previewCard != null) previewCard.invalidate();
    }

    private void onSettingChanged() {
        if (previewCard != null) previewCard.invalidate();
        // One refresh per change: notifyChanged already asks SquarePlayerWidget to rebuild the widget.
        WidgetSettings.notifyChanged(activity);
    }

    /** Interactive preview card reflecting real-time widget settings with 1:1 desktop geometry */
    private static final class WidgetPreviewCard extends FrameLayout {
        private final SettingsUi ui;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path clipPath = new android.graphics.Path();
        private int sizeMode = 2; // 0=1x2, 1=1x4, 2=2x2, 3=2x4
        /** The card background, made again only when a setting or the size changes: onDraw runs on every invalidate. */
        private Bitmap backgroundBitmap;
        private String backgroundKey;

        WidgetPreviewCard(Context context, SettingsUi ui) {
            super(context);
            this.ui = ui;
            setWillNotDraw(false);
        }

        void setSizeMode(int mode) {
            this.sizeMode = mode;
            invalidate();
        }

        /** The background for the present settings and size; the earlier bitmap is dropped when they change. */
        private Bitmap background(int w, int h, int surface) {
            String key = w + "x" + h + "/" + WidgetSettings.style() + "/" + WidgetSettings.opacity() + "/"
                    + WidgetSettings.radiusDp() + "/" + surface;
            if (backgroundBitmap != null && key.equals(backgroundKey)) return backgroundBitmap;
            if (backgroundBitmap != null) backgroundBitmap.recycle();
            backgroundBitmap = SquarePlayerWidget.createBackgroundBitmap(
                    getContext(), WidgetSettings.style(), WidgetSettings.opacity(),
                    WidgetSettings.radiusDp(), surface, null, w, h);
            backgroundKey = key;
            return backgroundBitmap;
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (backgroundBitmap != null) backgroundBitmap.recycle();
            backgroundBitmap = null;
            backgroundKey = null;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float density = getResources().getDisplayMetrics().density;
            int accent = SquarePlayerWidget.resolveAccentColor(getContext(), WidgetSettings.colorPreset(), null);
            int surface = SquarePlayerWidget.resolveSurfaceColor(getContext(), WidgetSettings.colorPreset(), null);
            float outerR = WidgetSettings.radiusDp() * density;

            int saveRoot = canvas.save();
            clipPath.reset();
            clipPath.addRoundRect(new RectF(0, 0, w, h), outerR, outerR, android.graphics.Path.Direction.CW);
            canvas.clipPath(clipPath);

            Bitmap bg = background(w, h, surface);
            if (bg != null) {
                canvas.drawBitmap(bg, null, new RectF(0, 0, w, h), null);
            } else {
                paint.setColor(surface);
                canvas.drawRect(0, 0, w, h, paint);
            }

            float pad = 12 * density;
            int coverMode = WidgetSettings.coverMode();

            // 1x2 and 1x4 Formats (Compact Horizontal Capsule)
            if (sizeMode == 0 || sizeMode == 1) {
                boolean is1x2 = (sizeMode == 0);
                float coverSize = (is1x2 ? 40 : 46) * density;
                float coverLeft = pad;
                float coverTop = (h - coverSize) / 2f;
                float sideR = Math.min(14 * density, Math.max(4 * density, WidgetSettings.coverRadiusDp() * density));
                drawMockCover(canvas, new RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize), sideR, accent);

                float cy = h / 2f;
                float playD = (is1x2 ? 32 : 34) * density;
                float sideD = (is1x2 ? 24 : 26) * density;
                float gap = (is1x2 ? 4 : 4) * density;
                float nextX = w - pad - sideD / 2f;
                float playX = nextX - sideD / 2f - gap - playD / 2f;
                float prevX = playX - playD / 2f - gap - sideD / 2f;
                int playTint = isLightColor(accent) ? 0xFF101116 : 0xFFFFFFFF;

                if (!is1x2) {
                    drawVectorButton(canvas, prevX, cy, sideD, "risound_widget_prev", 0xEEFFFFFF, 0);
                }
                drawVectorButton(canvas, playX, cy, playD, "risound_widget_play", playTint, accent);
                drawVectorButton(canvas, nextX, cy, sideD, "risound_widget_next", 0xEEFFFFFF, 0);

                float controlsLeft = is1x2 ? (playX - playD / 2f) : (prevX - sideD / 2f);
                float textLeft = coverLeft + coverSize + 8 * density;
                float textRight = controlsLeft - 8 * density;
                if (WidgetSettings.showTexts() && textRight > textLeft) {
                    drawEllipsizedText(canvas, "Midnight City", textLeft, cy - 3 * density, textRight - textLeft,
                            13.5f * density, 0xFFFFFFFF, true);
                    drawEllipsizedText(canvas, "M83", textLeft, cy + 12 * density, textRight - textLeft,
                            11.5f * density, 0xB3FFFFFF, false);
                }
                canvas.restoreToCount(saveRoot);
                return;
            }

            // 2x2 and 2x4 Formats
            float controlsY;
            float nextUpTop = h;
            boolean showNext = (sizeMode == 3 && WidgetSettings.showNextUp());
            if (showNext) {
                nextUpTop = h - 78 * density;
            }

            if (coverMode == WidgetSettings.COVER_MODE_FULL && sizeMode == 2) {
                drawMockCover(canvas, new RectF(0, 0, w, h), outerR, accent);
                paint.setShader(new android.graphics.LinearGradient(0, h * 0.15f, 0, h,
                        new int[]{0x00000000, 0x660B0C10, 0xF00B0C10},
                        new float[]{0f, 0.45f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
            } else {
                float sideSize = 48 * density;
                float sideTop = (showNext ? 12 * density : nextUpTop - 102 * density);
                float sideR = Math.min(14 * density, Math.max(4 * density, WidgetSettings.coverRadiusDp() * density));
                drawMockCover(canvas, new RectF(pad, sideTop, pad + sideSize, sideTop + sideSize), sideR, accent);
            }

            // Single top-right like heart (34dp)
            if (WidgetSettings.showLike()) {
                drawVectorButton(canvas, w - 10 * density - 17 * density, 10 * density + 17 * density,
                        32 * density, "risound_widget_heart_active", 0xFFFF3B5C, 0x44000000);
            }

            // Top-left logo R
            if (WidgetSettings.showLogoR() && (coverMode == WidgetSettings.COVER_MODE_FULL || sizeMode == 2)) {
                com.risound.extension.ui.settings.framework.LogoMark.drawLogo(
                        canvas, 22 * density, 22 * density, 18 * density, 0xCCFFFFFF);
            }

            // Bottom button row
            controlsY = nextUpTop - 26 * density;
            int playIconTint = isLightColor(accent) ? 0xFF101116 : 0xFFFFFFFF;
            boolean isCompact = WidgetSettings.isCompactButtons();
            if (isCompact) {
                float step = (w - 2 * pad) / 3f;
                drawVectorButton(canvas, pad + 0.5f * step, controlsY, 26 * density, "risound_widget_prev", 0xEEFFFFFF, 0);
                drawVectorButton(canvas, pad + 1.5f * step, controlsY, 38 * density, "risound_widget_play", playIconTint, accent);
                drawVectorButton(canvas, pad + 2.5f * step, controlsY, 26 * density, "risound_widget_next", 0xEEFFFFFF, 0);
            } else {
                float step = (w - 2 * pad) / 5f;
                drawVectorButton(canvas, pad + 0.5f * step, controlsY, 22 * density, "risound_widget_shuffle", 0xCCFFFFFF, 0);
                drawVectorButton(canvas, pad + 1.5f * step, controlsY, 24 * density, "risound_widget_prev", 0xEEFFFFFF, 0);
                drawVectorButton(canvas, pad + 2.5f * step, controlsY, 38 * density, "risound_widget_play", playIconTint, accent);
                drawVectorButton(canvas, pad + 3.5f * step, controlsY, 24 * density, "risound_widget_next", 0xEEFFFFFF, 0);
                drawVectorButton(canvas, pad + 4.5f * step, controlsY, 22 * density, "risound_widget_repeat", 0xCCFFFFFF, 0);
            }

            // Track title + artist above button row
            if (WidgetSettings.showTexts()) {
                float textLeft = (coverMode == WidgetSettings.COVER_MODE_FULL && sizeMode == 2)
                        ? pad : (pad + 48 * density + 8 * density);
                float textMaxW = w - textLeft - (WidgetSettings.showLike() && showNext ? 44 * density : pad);
                float textBaseY = showNext ? (12 * density + 20 * density) : (controlsY - 34 * density);
                drawEllipsizedText(canvas, "Midnight City", textLeft, textBaseY, textMaxW, 14 * density, 0xFFFFFFFF, true);
                drawEllipsizedText(canvas, "M83", textLeft, textBaseY + 15 * density, textMaxW, 12 * density, 0xB3FFFFFF, false);
            }

            // 2x4 bottom Next Up block
            if (showNext) {
                paint.setColor(0x22FFFFFF);
                canvas.drawRect(pad, nextUpTop - 4 * density, w - pad, nextUpTop - 3 * density, paint);
                drawEllipsizedText(canvas, text("ДАЛЕЕ", "NEXT UP"), pad, nextUpTop + 10 * density,
                        w - 2 * pad, 10 * density, 0x88FFFFFF, true);
                String[] nextTracks = {"1. Resonance — HOME", "2. Nightcall — Kavinsky", "3. After Dark — Mr.Kitty"};
                int[] nextColors = {0xFFFFFFFF, 0xCCFFFFFF, 0x99FFFFFF};
                for (int t = 0; t < 3; t++) {
                    drawEllipsizedText(canvas, nextTracks[t], pad, nextUpTop + (26 + t * 16) * density,
                            w - 2 * pad, 11.5f * density, nextColors[t], t == 0);
                }
            }

            canvas.restoreToCount(saveRoot);
        }

        private void drawMockCover(Canvas canvas, RectF rect, float radius, int accent) {
            int save = canvas.save();
            android.graphics.Path p = new android.graphics.Path();
            p.addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW);
            canvas.clipPath(p);
            paint.setShader(new android.graphics.LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                    new int[]{0xFF282B42, (accent & 0x00FFFFFF) | 0xCC000000, 0xFF141520},
                    new float[]{0f, 0.55f, 1f}, android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRect(rect, paint);
            paint.setShader(null);
            com.risound.extension.ui.settings.framework.LogoMark.drawLogo(
                    canvas, rect.centerX(), rect.centerY(), Math.min(rect.width(), rect.height()) * 0.45f, 0x66FFFFFF);
            canvas.restoreToCount(save);
        }

        private void drawVectorButton(Canvas canvas, float cx, float cy, float size, String drawableName, int tint, int circleBg) {
            if (circleBg != 0) {
                paint.setColor(circleBg);
                canvas.drawCircle(cx, cy, size / 2f, paint);
            }
            int resId = app.revanced.extension.shared.Utils.getResourceIdentifier(
                    app.revanced.extension.shared.ResourceType.DRAWABLE, drawableName);
            if (resId != 0) {
                android.graphics.drawable.Drawable d = getContext().getDrawable(resId);
                if (d != null) {
                    d = d.mutate();
                    d.setTint(tint);
                    int iconHalf = Math.round(size * (circleBg != 0 ? 0.34f : 0.42f));
                    d.setBounds(Math.round(cx) - iconHalf, Math.round(cy) - iconHalf,
                            Math.round(cx) + iconHalf, Math.round(cy) + iconHalf);
                    d.draw(canvas);
                    return;
                }
            }
            paint.setColor(tint);
            canvas.drawCircle(cx, cy, size * 0.35f, paint);
        }

        private static boolean isLightColor(int color) {
            double lum = (0.299 * ((color >> 16) & 0xFF)
                    + 0.587 * ((color >> 8) & 0xFF)
                    + 0.114 * (color & 0xFF)) / 255.0;
            return lum > 0.62;
        }

        private void drawEllipsizedText(Canvas canvas, String text, float x, float y, float maxWidth,
                                        float textSize, int color, boolean bold) {
            paint.setColor(color);
            paint.setTextSize(textSize);
            paint.setTypeface(bold ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
            android.text.TextPaint tp = new android.text.TextPaint(paint);
            CharSequence ellipsized = android.text.TextUtils.ellipsize(
                    text, tp, Math.max(1f, maxWidth), android.text.TextUtils.TruncateAt.END);
            canvas.drawText(ellipsized, 0, ellipsized.length(), x, y, paint);
        }
    }
}
