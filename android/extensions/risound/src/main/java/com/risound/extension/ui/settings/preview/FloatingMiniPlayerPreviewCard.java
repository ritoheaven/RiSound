package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.AppearanceScreen;

/**
 * Live interactive preview card for "Floating Pill Mini-Player" in {@link AppearanceScreen}.
 * Demonstrates the visual difference between the classic docked player and the
 * M3 Expressive floating pill capsule with an accent progress line.
 */
public final class FloatingMiniPlayerPreviewCard extends FrameLayout {
    private final SettingsUi ui;
    private final PreviewCanvas canvasView;
    private final TextView badge;

    public FloatingMiniPlayerPreviewCard(Context context, SettingsUi ui) {
        super(context);
        this.ui = ui;

        int padH = ui.dimen("spacing_m");
        int padV = ui.dp(6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(140));
        lp.setMargins(padH, padV, padH, padV);
        setLayoutParams(lp);

        int surface = RiSoundTheme.palette(context, "surface");
        if (surface == 0) surface = 0xFF141418;
        int accent = RiSoundTheme.palette(context, "special");

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setColor(surface);
        bg.setCornerRadius(Dimens.dp(context, 20));
        bg.setStroke(Dimens.dp(context, 1), accent != 0 ? (accent & 0x33FFFFFF) : 0x22FFFFFF);
        setBackground(bg);
        setClipToOutline(true);

        canvasView = new PreviewCanvas(context);
        addView(canvasView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        badge = new TextView(context);
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent != 0 ? accent : 0xFFFFFFFF);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        badge.setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4));

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0xCC101014);
        badgeBg.setCornerRadius(ui.dp(12));
        badge.setBackground(badgeBg);

        LayoutParams badgeLp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.gravity = Gravity.TOP | Gravity.START;
        badgeLp.setMargins(ui.dp(12), ui.dp(10), 0, 0);
        addView(badge, badgeLp);

        setFloating(false);
    }

    public void setFloating(boolean floating) {
        badge.setText(floating
                ? text("● ПАРЯЩАЯ M3 КАПСУЛА", "● FLOATING M3 CAPSULE")
                : text("○ КЛАССИЧЕСКИЙ ПРИСТЫКОВАННЫЙ", "○ CLASSIC DOCKED"));
        canvasView.setFloating(floating);
    }

    private static final class PreviewCanvas extends View {
        private final Paint phoneBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint navBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint miniPlayerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint coverPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final RectF coverRect = new RectF();
        private final android.graphics.Path artClip = new android.graphics.Path();
        private final android.graphics.Path barClip = new android.graphics.Path();
        private final RectF coverShaderBounds = new RectF();
        private android.graphics.LinearGradient coverShader;
        private int coverShaderColor;
        private boolean isFloating;

        PreviewCanvas(Context context) {
            super(context);
            phoneBgPaint.setColor(0xFF0D0D11);
            navBarPaint.setColor(0xFF1B1B20);
            miniPlayerPaint.setColor(0xFF24242B);
            int accent = RiSoundTheme.palette(context, "special");
            if (accent == 0) accent = 0xFF4C7BFE;
            progressPaint.setColor(accent);
            progressPaint.setStrokeWidth(Dimens.dp(context, 3f));
            progressPaint.setStyle(Paint.Style.STROKE);
            progressPaint.setStrokeCap(Paint.Cap.ROUND);

            textPaint.setColor(0xFFFFFFFF);
            textPaint.setTextSize(Dimens.dp(context, 10));
            textPaint.setAntiAlias(true);

            coverPaint.setColor(accent);
        }

        void setFloating(boolean floating) {
            this.isFloating = floating;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float dp = Dimens.dpExact(getContext(), 1);

            // Phone screen backdrop
            canvas.drawRect(0, 0, w, h, phoneBgPaint);

            // Mock bottom navbar
            float navH = 34f * dp;
            float navTop = h - navH;
            canvas.drawRect(0, navTop, w, h, navBarPaint);

            // Mini player positioning
            float playerH = 38f * dp;
            float playerBottom = isFloating ? (navTop - 6f * dp) : navTop;
            float playerTop = playerBottom - playerH;
            float marginH = isFloating ? 18f * dp : 0f;
            float corner = isFloating ? (playerH / 2f) : 0f;

            bounds.set(marginH, playerTop, w - marginH, playerBottom);
            canvas.drawRoundRect(bounds, corner, corner, miniPlayerPaint);

            // Mini cover
            float coverSize = 26f * dp;
            float coverLeft = bounds.left + 8f * dp;
            float coverTop = playerTop + (playerH - coverSize) / 2f;
            coverRect.set(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize);
            
            Bitmap art = com.risound.extension.audio.player.NotificationArtwork.getActiveArtwork();
            if (art != null && !art.isRecycled()) {
                canvas.save();
                artClip.reset();
                artClip.addRoundRect(coverRect, 6f * dp, 6f * dp, android.graphics.Path.Direction.CW);
                canvas.clipPath(artClip);
                canvas.drawBitmap(art, null, coverRect, null);
                canvas.restore();
            } else {
                int shaderColor = progressPaint.getColor();
                if (coverShader == null || shaderColor != coverShaderColor
                        || !coverShaderBounds.equals(coverRect)) {
                    coverShader = new android.graphics.LinearGradient(
                            coverRect.left, coverRect.top, coverRect.right, coverRect.bottom,
                            shaderColor, 0xFF22222A, android.graphics.Shader.TileMode.CLAMP);
                    coverShaderColor = shaderColor;
                    coverShaderBounds.set(coverRect);
                }
                coverPaint.setShader(coverShader);
                canvas.drawRoundRect(coverRect, isFloating ? 6f * dp : 4f * dp, isFloating ? 6f * dp : 4f * dp, coverPaint);
                coverPaint.setShader(null);
            }

            // Text
            canvas.drawText("LAZZY2WICE - тело из стали", coverLeft + coverSize + 8f * dp, playerTop + 16f * dp, textPaint);

            // Accent progress line at bottom of mini player, clipped to player bounds
            canvas.save();
            barClip.reset();
            barClip.addRoundRect(bounds, corner, corner, android.graphics.Path.Direction.CW);
            canvas.clipPath(barClip);
            float lineY = playerBottom - 1.5f * dp;
            canvas.drawLine(bounds.left, lineY, bounds.left + (bounds.width() * 0.45f), lineY, progressPaint);
            canvas.restore();
        }
    }
}
