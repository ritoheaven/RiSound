package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.PlaybackScreen;

/**
 * Live interactive canvas curve graph for crossfade duration in {@link PlaybackScreen}.
 * Renders intersecting S-curves of outgoing track fade-out and incoming track fade-in
 * with real-time transition duration points.
 */
public final class CrossfadeCurveGraph extends FrameLayout {
    private final SettingsUi ui;
    private final CurveCanvas curveView;
    private final TextView durationBadge;

    public CrossfadeCurveGraph(Context context, SettingsUi ui, int initialSeconds) {
        super(context);
        this.ui = ui;

        int padH = ui.dimen("spacing_m");
        int padV = ui.dp(8);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(padH, padV, padH, padV);
        setLayoutParams(lp);

        int surface = RiSoundTheme.palette(context, "surface");
        if (surface == 0) surface = 0xFF141418;
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = 0xFF4C7BFE;

        GradientDrawable containerBg = new GradientDrawable();
        containerBg.setShape(GradientDrawable.RECTANGLE);
        containerBg.setColor(surface);
        containerBg.setCornerRadius(Dimens.dp(context, 20));
        containerBg.setStroke(Dimens.dp(context, 1), accent != 0 ? (accent & 0x33FFFFFF) : 0x22FFFFFF);
        setBackground(containerBg);
        setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16));

        LinearLayout rootCol = new LinearLayout(context);
        rootCol.setOrientation(LinearLayout.VERTICAL);

        // Header row with badge and duration tag
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView badge = new TextView(context);
        badge.setText(text("ГРАФИК ПЛАВНОГО ПЕРЕХОДА (CROSSFADE)", "CROSSFADE CURVE GRAPH"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        headerRow.addView(badge, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        durationBadge = new TextView(context);
        durationBadge.setText(initialSeconds + text(" с", " s"));
        durationBadge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        durationBadge.setTextColor(DesignTokens.ink(context));
        durationBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable tagBg = new GradientDrawable();
        tagBg.setColor(accent != 0 ? (accent & 0x4DFFFFFF) : 0x334C7BFE);
        tagBg.setCornerRadius(ui.dp(8));
        durationBadge.setBackground(tagBg);
        durationBadge.setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2));
        headerRow.addView(durationBadge);

        rootCol.addView(headerRow);

        TextView sub = new TextView(context);
        sub.setText(text("Затухание уходящего трека и нарастание входящего", "Outgoing fade-out & incoming fade-in curves"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(DesignTokens.inkMuted(context, 0x99FFFFFF));
        sub.setPadding(0, ui.dp(2), 0, ui.dp(10));
        rootCol.addView(sub);

        curveView = new CurveCanvas(context);
        LinearLayout.LayoutParams curveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(80));
        rootCol.addView(curveView, curveLp);

        // Labels row below canvas
        LinearLayout labelsRow = new LinearLayout(context);
        labelsRow.setOrientation(LinearLayout.HORIZONTAL);
        labelsRow.setPadding(0, ui.dp(6), 0, 0);

        TextView outLabel = new TextView(context);
        outLabel.setText(text("● Трек 1 (затухание)", "● Track 1 (fade-out)"));
        outLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        outLabel.setTextColor(0xFFFF7043);
        labelsRow.addView(outLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView inLabel = new TextView(context);
        inLabel.setText(text("● Трек 2 (нарастание)", "● Track 2 (fade-in)"));
        inLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        inLabel.setTextColor(accent != 0 ? accent : 0xFF29B6F6);
        inLabel.setGravity(Gravity.END);
        labelsRow.addView(inLabel);

        rootCol.addView(labelsRow);

        addView(rootCol);
    }

    public void setSeconds(int seconds) {
        durationBadge.setText(seconds + text(" с", " s"));
        curveView.setSeconds(seconds);
    }

    private final class CurveCanvas extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outCurvePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint inCurvePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final Path pathOut = new Path();
        private final Path pathIn = new Path();
        private int seconds = 6;

        CurveCanvas(Context context) {
            super(context);
            bgPaint.setColor(0xFF0F1014);

            gridPaint.setColor(0x1FFFFFFF);
            gridPaint.setStyle(Paint.Style.STROKE);
            gridPaint.setStrokeWidth(ui.dp(1));
            gridPaint.setPathEffect(new DashPathEffect(new float[]{ui.dp(4), ui.dp(4)}, 0));

            outCurvePaint.setColor(0xFFFF7043); // Warm orange for fade out
            outCurvePaint.setStyle(Paint.Style.STROKE);
            outCurvePaint.setStrokeWidth(ui.dp(3));
            outCurvePaint.setStrokeCap(Paint.Cap.ROUND);

            int accent = RiSoundTheme.palette(context, "special");
            inCurvePaint.setColor(accent != 0 ? accent : 0xFF29B6F6); // Accent for fade in
            inCurvePaint.setStyle(Paint.Style.STROKE);
            inCurvePaint.setStrokeWidth(ui.dp(3));
            inCurvePaint.setStrokeCap(Paint.Cap.ROUND);

            dotPaint.setColor(0xFFFFFFFF);
            dotPaint.setStyle(Paint.Style.FILL);
        }

        void setSeconds(int s) {
            this.seconds = s;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            bounds.set(0, 0, w, h);
            float corner = ui.dp(12);
            canvas.drawRoundRect(bounds, corner, corner, bgPaint);

            float padL = ui.dp(16);
            float padR = ui.dp(16);
            float padT = ui.dp(12);
            float padB = ui.dp(12);

            float plotW = w - padL - padR;
            float plotH = h - padT - padB;
            float midY = padT + plotH / 2f;
            float midX = padL + plotW / 2f;

            // Draw center reference lines
            canvas.drawLine(padL, midY, padL + plotW, midY, gridPaint);
            canvas.drawLine(midX, padT, midX, padT + plotH, gridPaint);

            // Compute S-curve for Fade-Out (1.0 -> 0.0)
            pathOut.reset();
            int steps = 40;
            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                float x = padL + t * plotW;
                // Smooth cosine / S-curve fade out
                float vol = (float) (0.5 * (1.0 + Math.cos(Math.PI * t)));
                float y = padT + (1f - vol) * plotH;
                if (i == 0) pathOut.moveTo(x, y);
                else pathOut.lineTo(x, y);
            }
            canvas.drawPath(pathOut, outCurvePaint);

            // Compute S-curve for Fade-In (0.0 -> 1.0)
            pathIn.reset();
            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                float x = padL + t * plotW;
                // Smooth cosine / S-curve fade in
                float vol = (float) (0.5 * (1.0 - Math.cos(Math.PI * t)));
                float y = padT + (1f - vol) * plotH;
                if (i == 0) pathIn.moveTo(x, y);
                else pathIn.lineTo(x, y);
            }
            canvas.drawPath(pathIn, inCurvePaint);

            // Center mix intersection point
            canvas.drawCircle(midX, midY, ui.dp(4), dotPaint);
            int accent = RiSoundTheme.palette(getContext(), "special");
            dotPaint.setColor(accent != 0 ? accent : 0xFF4C7BFE);
            canvas.drawCircle(midX, midY, ui.dp(2), dotPaint);
            dotPaint.setColor(0xFFFFFFFF);
        }
    }
}
