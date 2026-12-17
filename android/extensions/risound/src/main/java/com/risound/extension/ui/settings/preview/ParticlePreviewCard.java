package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.theme.CustomTheme;
import com.risound.extension.ui.theme.ThemeEffect;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.AppearanceScreen;

/**
 * Live animated preview card for particle effects in {@link AppearanceScreen}.
 * Displays floating particles in real time at 30 FPS inside a sleek rounded container.
 */
public final class ParticlePreviewCard extends FrameLayout {
    private final ParticleCanvasView canvasView;
    private final TextView badgeTitle;
    private final TextView badgeHint;
    private final SettingsUi ui;
    private String currentEffect = "default";
    private float currentDensity = 1.0f;

    public ParticlePreviewCard(Context context, SettingsUi ui) {
        super(context);
        this.ui = ui;

        setClickable(true);
        setFocusable(true);

        int padH = ui.dimen("spacing_m");
        int padV = ui.dp(8);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(124));
        lp.setMargins(padH, padV, padH, padV);
        setLayoutParams(lp);

        int radius = Dimens.dp(context, 20);
        int surfaceColor = RiSoundTheme.palette(context, "surface");
        if (surfaceColor == 0 || surfaceColor == Color.TRANSPARENT) surfaceColor = 0xFF18181D;
        int strokeColor = RiSoundTheme.palette(context, "special");
        if (strokeColor == 0) strokeColor = 0x4C7BFE;

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(radius);
        bg.setColor(surfaceColor);
        bg.setStroke(Math.max(1, Math.round(Dimens.dp(context, 1.5f))), (strokeColor & 0x00FFFFFF) | 0x66000000);
        setBackground(bg);
        setElevation(ui.dp(4));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            setClipToOutline(true);
        }

        canvasView = new ParticleCanvasView(context);
        addView(canvasView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Bottom info pill
        LinearLayout badge = new LinearLayout(context);
        badge.setOrientation(LinearLayout.VERTICAL);
        badge.setGravity(Gravity.CENTER);
        int badgePadH = ui.dp(16);
        int badgePadV = ui.dp(6);
        badge.setPadding(badgePadH, badgePadV, badgePadH, badgePadV);

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.RECTANGLE);
        badgeBg.setCornerRadius(ui.dp(14));
        badgeBg.setColor(0xCC101012);
        badgeBg.setStroke(Math.max(1, Dimens.dpTruncated(context, 1)), 0x33FFFFFF);
        badge.setBackground(badgeBg);

        badgeTitle = ui.createText("Body.Primary", "");
        badgeTitle.setTextSize(13f);
        badgeTitle.setGravity(Gravity.CENTER);
        badgeTitle.setTextColor(0xFFFFFFFF);
        badge.addView(badgeTitle);

        badgeHint = ui.createText("Body.Secondary", text("Нажмите для выбора эффекта", "Tap to change effect"));
        badgeHint.setTextSize(10.5f);
        badgeHint.setGravity(Gravity.CENTER);
        badgeHint.setTextColor(0xAAFFFFFF);
        badge.addView(badgeHint);

        LayoutParams badgeLp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        badgeLp.bottomMargin = ui.dp(10);
        addView(badge, badgeLp);
    }

    public void setEffect(String effectId, float density) {
        this.currentEffect = effectId != null ? effectId : "default";
        this.currentDensity = density > 0 ? density : 1.0f;

        String resolved = currentEffect;
        if ("default".equals(resolved) || resolved.isEmpty()) {
            resolved = RiSoundTheme.effect(getContext());
        }

        int accent = RiSoundTheme.palette(getContext(), "special");
        if (accent == 0) accent = 0x4C7BFE;

        ThemeEffect effect;
        if ("none".equals(resolved)) {
            effect = null;
        } else if ("custom".equals(resolved)) {
            effect = ThemeEffect.createCustom(getContext(), CustomTheme.load(), 0.85f, true, accent, ThemeEffect.TILE_FPS);
        } else {
            effect = ThemeEffect.create(getContext(), resolved, 0.85f, currentDensity, true, accent, ThemeEffect.TILE_FPS);
        }

        canvasView.setEffect(effect);
        badgeTitle.setText(text("Предпросмотр: ", "Preview: ") + labelFor(currentEffect));
    }

    private String labelFor(String id) {
        if ("default".equals(id)) return text("По умолчанию для темы", "Default for theme");
        if ("scarlet".equals(id)) return text("Искры (Алый)", "Sparks (Scarlet)");
        if ("cobalt".equals(id)) return text("Звёзды и метеоры (Кобальт)", "Stars (Cobalt)");
        if ("mint".equals(id)) return text("Светлячки (Мята)", "Fireflies (Mint)");
        if ("sakura".equals(id)) return text("Лепестки сакуры (Сакура)", "Petals (Sakura)");
        if ("winter".equals(id)) return text("Снег и иней (Зима)", "Snow (Winter)");
        if ("storm".equals(id)) return text("Буря и молнии (Шторм)", "Storm");
        if ("vinyl".equals(id)) return text("Винил (Пластинка)", "Vinyl");
        if ("lime".equals(id)) return text("Квадраты (Лайм)", "Squares (Lime)");
        if ("custom".equals(id)) return text("Свои частицы", "Custom particles");
        if ("none".equals(id)) return text("Без анимации", "No animation");
        return id;
    }

    /**
     * Inner view dedicated to rendering {@link ThemeEffect} with lifecycle scheduling.
     */
    private static final class ParticleCanvasView extends View {
        private ThemeEffect effect;
        private final Path clipPath = new Path();
        private final RectF boundsF = new RectF();

        ParticleCanvasView(Context context) {
            super(context);
        }

        void setEffect(ThemeEffect effect) {
            if (this.effect != null) {
                this.effect.setCallback(null);
                this.effect.setVisible(false, false);
            }
            this.effect = effect;
            if (effect != null) {
                effect.setCallback(this);
                if (getWidth() > 0 && getHeight() > 0) {
                    effect.setBounds(0, 0, getWidth(), getHeight());
                }
                effect.setVisible(getVisibility() == VISIBLE, true);
            }
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            boundsF.set(0, 0, w, h);
            clipPath.reset();
            clipPath.addRoundRect(boundsF, Dimens.dp(getContext(), 20), Dimens.dp(getContext(), 20), Path.Direction.CW);
            if (effect != null) {
                effect.setBounds(0, 0, w, h);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (effect != null) {
                canvas.save();
                canvas.clipPath(clipPath);
                effect.draw(canvas);
                canvas.restore();
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (effect != null) effect.setVisible(getVisibility() == VISIBLE, false);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (effect != null) effect.setVisible(false, false);
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (effect != null) effect.setVisible(visibility == VISIBLE, false);
        }

        @Override
        protected boolean verifyDrawable(Drawable who) {
            return who == effect || super.verifyDrawable(who);
        }
    }
}
