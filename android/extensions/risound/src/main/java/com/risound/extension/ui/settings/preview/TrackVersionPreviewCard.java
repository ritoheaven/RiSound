package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.audio.player.TrackVersions;
import com.risound.extension.audio.player.VersionSpeed;
import com.risound.extension.audio.player.VersionStrength;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.rows.VersionRows;

/**
 * Live interactive DSP preview card for {@link VersionRows}.
 * Displays current speed multiplier (0.85x / 1.0x / 1.25x), bass boost and reverb meters,
 * and a responsive waveform modulated in real time by the active effects.
 */
public final class TrackVersionPreviewCard extends FrameLayout {
    private final SettingsUi ui;
    private final TextView speedValView;
    private final TextView bassValView;
    private final TextView reverbValView;
    private final WaveformCanvas waveView;

    public TrackVersionPreviewCard(Context context, SettingsUi ui) {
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

        // Header badge
        TextView badge = new TextView(context);
        badge.setText(text("ПРЕДПРОСМОТР ЭФФЕКТОВ ТРЕКА", "TRACK EFFECTS PREVIEW"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        rootCol.addView(badge);

        TextView sub = new TextView(context);
        sub.setText(text("Модификация скорости, высоты тона, баса и реверберации", "Real-time DSP speed, pitch, bass boost and reverb"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(0x99FFFFFF);
        sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
        rootCol.addView(sub);

        // 3 effect status pills
        LinearLayout statsRow = new LinearLayout(context);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout speedTile = createStatusTile(context, text("СКОРОСТЬ", "SPEED"), accent);
        speedValView = (TextView) speedTile.getChildAt(1);
        statsRow.addView(speedTile, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout bassTile = createStatusTile(context, "BASS BOOST", 0xFF29B6F6);
        bassValView = (TextView) bassTile.getChildAt(1);
        LinearLayout.LayoutParams bassLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bassLp.leftMargin = ui.dp(8);
        bassLp.rightMargin = ui.dp(8);
        statsRow.addView(bassTile, bassLp);

        LinearLayout reverbTile = createStatusTile(context, "REVERB", 0xFFAB47BC);
        reverbValView = (TextView) reverbTile.getChildAt(1);
        statsRow.addView(reverbTile, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        rootCol.addView(statsRow);

        // Responsive waveform canvas
        waveView = new WaveformCanvas(context);
        LinearLayout.LayoutParams waveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(56));
        waveLp.topMargin = ui.dp(12);
        rootCol.addView(waveView, waveLp);

        addView(rootCol);

        refresh();
    }

    private LinearLayout createStatusTile(Context context, String label, int color) {
        LinearLayout tile = new LinearLayout(context);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0F1014);
        bg.setCornerRadius(ui.dp(12));
        bg.setStroke(ui.dp(1), 0x22FFFFFF);
        tile.setBackground(bg);
        tile.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));

        TextView lbl = new TextView(context);
        lbl.setText(label);
        lbl.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
        lbl.setTextColor(0x77FFFFFF);
        lbl.setGravity(Gravity.CENTER);
        tile.addView(lbl);

        TextView val = new TextView(context);
        val.setText("1.0×");
        val.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        val.setTextColor(color);
        val.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        val.setGravity(Gravity.CENTER);
        val.setPadding(0, ui.dp(2), 0, 0);
        tile.addView(val);

        return tile;
    }

    public void refresh() {
        VersionSpeed speed = TrackVersions.speed();
        float speedMultiplier = TrackVersions.factorOf(speed);
        String speedText = String.format(java.util.Locale.US, "%.2f×", speedMultiplier);
        speedValView.setText(speedText);

        VersionStrength bass = TrackVersions.bass();
        bassValView.setText(bass.label());

        VersionStrength reverb = TrackVersions.reverb();
        reverbValView.setText(reverb.label());

        int bassLevel = bass.ordinal();
        waveView.updateEffectParameters(speedMultiplier, bassLevel);
    }

    private final class WaveformCanvas extends View {
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private float speedMultiplier = 1.0f;
        private int bassLevel = 0;

        WaveformCanvas(Context context) {
            super(context);
            bgPaint.setColor(0xFF0F1014);
            int accent = RiSoundTheme.palette(context, "special");
            barPaint.setColor(accent != 0 ? accent : 0xFF4C7BFE);
            barPaint.setStyle(Paint.Style.FILL);
        }

        void updateEffectParameters(float speed, int bass) {
            this.speedMultiplier = speed;
            this.bassLevel = bass;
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

            int barCount = 36;
            float totalPad = ui.dp(24);
            float usableW = w - totalPad;
            float barW = usableW / (barCount * 1.5f);
            float gap = barW * 0.5f;
            float startX = ui.dp(12);
            float centerY = h / 2f;

            // Generate representative waveform modified by bass & speed
            for (int i = 0; i < barCount; i++) {
                float normX = (float) i / barCount;
                // Bass boost lifts first 30% of bars (low frequencies)
                float bassBoost = (normX < 0.35f) ? (bassLevel * 0.25f) : 0f;
                // Modulation
                double freq = (1.5 + Math.sin(normX * Math.PI * 3 * speedMultiplier));
                float amp = (float) Math.max(0.15, Math.min(0.95, (0.3 + 0.4 * freq + bassBoost)));

                float barH = (h * 0.75f) * amp;
                float left = startX + i * (barW + gap);
                float top = centerY - barH / 2f;
                float right = left + barW;
                float bottom = centerY + barH / 2f;

                float radius = barW / 2f;
                canvas.drawRoundRect(left, top, right, bottom, radius, radius, barPaint);
            }
        }
    }
}
