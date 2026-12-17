package com.risound.extension.ui.settings.preview;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * The one frame of the live preview cards of the settings: the L1 card surface of a settings card, the eyebrow above
 * and the caption under it, in the theme's colours. A card adds its mock UI to {@link #content}; the palette and the
 * small type are here, so the six previews look like one family.
 */
abstract class PreviewCard extends FrameLayout {
    protected final SettingsUi ui;
    /** The theme's colours, and the dark panel the mocks stand on. */
    protected final int accent, primary, secondary, surface, tile;
    /** What the card says its mock is, and the line under it. */
    protected final LinearLayout header;
    protected final TextView eyebrowView;
    /** Everything the card draws, under the eyebrow. */
    protected final LinearLayout content;

    protected PreviewCard(Context context, SettingsUi ui, String eyebrow, String subtitle) {
        super(context);
        this.ui = ui;
        accent = or(RiSoundTheme.palette(context, "special"), DesignTokens.ACCENT_FALLBACK);
        primary = or(RiSoundTheme.palette(context, "primary"), 0xFFFFFFFF);
        secondary = or(RiSoundTheme.palette(context, "secondary"), 0xFFB0B0B8);
        surface = or(RiSoundTheme.palette(context, "surface"), 0xFF141418);
        // A panel a shade over the card, so the mock reads as something laid on it.
        tile = Colors.blend(surface, primary, .06f);

        int padH = ui.dimen("spacing_m");
        int padV = ui.dp(8);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(padH, padV, padH, padV);
        setLayoutParams(lp);

        GradientDrawable containerBg = new GradientDrawable();
        containerBg.setShape(GradientDrawable.RECTANGLE);
        containerBg.setColor(surface);
        containerBg.setCornerRadius(ui.cardRadius());
        containerBg.setStroke(Math.max(1, ui.dp(1)), Colors.withAlpha(accent, 0x1F));
        setBackground(containerBg);
        setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        eyebrowView = label(eyebrow, 10, accent);
        eyebrowView.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(eyebrowView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(header);

        if (subtitle != null) {
            TextView sub = label(subtitle, 12, Colors.withAlpha(primary, 0x99));
            sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
            content.addView(sub);
        }
        addView(content);
    }

    private static int or(int color, int fallback) {
        return color == 0 ? fallback : color;
    }

    /** A text of the card at a size in sp and a colour. */
    protected TextView label(String value, float sp, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        return view;
    }
}
