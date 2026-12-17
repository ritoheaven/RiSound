package com.risound.extension.audio.player.ui;

import static com.risound.extension.system.shared.ui.Colors.contrast;
import static com.risound.extension.system.shared.ui.Colors.withAlpha;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * What the small windows of the player are made of, in the colours of the theme: a heading, a line of text, and a
 * row of chips of which one is chosen (filled with the accent). Used by {@link VersionsPopup} and
 * {@link TrackSpeedPanel}, so the two look the same.
 */
final class PopupParts {
    final Context context;
    final int accent, primary, secondary;

    PopupParts(Context context) {
        this.context = context;
        accent = RiSoundTheme.palette(context, "special");
        primary = RiSoundTheme.palette(context, "primary");
        secondary = RiSoundTheme.palette(context, "secondary");
    }

    /** A small heading in the accent, in capitals. */
    TextView heading(String value) {
        TextView view = label(value, 13);
        view.setTextColor(accent);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setAllCaps(true);
        view.setPadding(0, dp(14), 0, dp(6));
        return view;
    }

    TextView label(String value, int sp) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(primary);
        return view;
    }

    /** The faint rounded strip a row of chips lies on. */
    LinearLayout chipRow() {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(3), dp(3), dp(3), dp(3));
        row.setBackground(rounded(withAlpha(primary, 0x14), com.risound.extension.system.shared.ui.DesignTokens.PILL_RADIUS_DP));
        return row;
    }

    TextView chip(String label, boolean on) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        paint(view, on);
        return view;
    }

    /** The chosen chip is filled with the accent, the others are plain. */
    void paint(TextView chip, boolean on) {
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        chip.setBackground(on ? rounded(accent, com.risound.extension.system.shared.ui.DesignTokens.PILL_RADIUS_DP) : null);
        chip.setTextColor(on ? contrast(accent) : primary);
    }

    GradientDrawable rounded(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(radius));
        shape.setColor(color);
        return shape;
    }

    int dp(float value) {
        return Dimens.dp(context, value);
    }
}
