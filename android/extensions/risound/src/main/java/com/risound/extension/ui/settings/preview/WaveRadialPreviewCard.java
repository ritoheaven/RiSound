package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.ui.recommendations.WaveLines;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.WaveScreen;

/**
 * Live interactive radial audio visualizer preview card for {@link WaveScreen}.
 * Renders miniature pulsating concentric wave splines in the active theme's colors.
 */
public final class WaveRadialPreviewCard extends FrameLayout {
    private final WaveLines visualizer;

    public WaveRadialPreviewCard(Context context, SettingsUi ui) {
        super(context);

        int padH = ui.dimen("spacing_m");
        int padV = ui.dp(6);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(160));
        lp.setMargins(padH, padV, padH, padV);
        setLayoutParams(lp);

        int radius = Dimens.dp(context, 20);
        int surfaceColor = RiSoundTheme.palette(context, "surface");
        if (surfaceColor == 0 || surfaceColor == Color.TRANSPARENT) surfaceColor = 0xFF141418;
        int accent = RiSoundTheme.palette(context, "special");
        int secondary = RiSoundTheme.palette(context, "secondary");

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(radius);
        bg.setColor(surfaceColor);
        bg.setStroke(Dimens.dp(context, 1), accent != 0 ? (accent & 0x44FFFFFF) : 0x33FFFFFF);
        setBackground(bg);
        setClipToOutline(true);

        visualizer = new WaveLines(context, accent, secondary, surfaceColor);
        visualizer.setPlaying(true);
        visualizer.setRunning(true);

        LayoutParams vizLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        vizLp.gravity = Gravity.CENTER;
        addView(visualizer, vizLp);

        TextView badge = new TextView(context);
        badge.setText(text("● ЖИВОЙ РАДИАЛЬНЫЙ ВИЗУАЛИЗАТОР", "● LIVE RADIAL VISUALIZER"));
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
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        visualizer.setRunning(true);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        visualizer.setRunning(false);
    }
}
