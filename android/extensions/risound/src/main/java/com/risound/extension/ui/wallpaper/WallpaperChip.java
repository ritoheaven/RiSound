package com.risound.extension.ui.wallpaper;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * Makes the chips of the wallpaper screens: a pill with a word, filled with the accent when chosen and with the card
 * colour when not. A chip is at least 44 dp tall. Used by {@link WallhavenScreen} and {@link WallhavenFilterSheet}.
 */
final class WallpaperChip {
    static final int HEIGHT_DP = 44;

    private WallpaperChip() {
    }

    static TextView create(SettingsUi ui, String label, boolean selected, View.OnClickListener onClick) {
        TextView chip = ui.createText("H4.Primary", label);
        chip.setGravity(Gravity.CENTER);
        chip.setSingleLine(true);
        chip.setMinHeight(ui.dp(HEIGHT_DP));
        chip.setPadding(ui.dp(16), 0, ui.dp(16), 0);
        chip.setOnClickListener(onClick);
        style(ui, chip, selected);
        return chip;
    }

    /** Paints the chip as chosen or not. */
    static void style(SettingsUi ui, TextView chip, boolean selected) {
        int accent = RiSoundTheme.palette(ui.activity, "special");
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(ui.dp(100));
        pill.setColor(selected ? accent : RiSoundTheme.palette(ui.activity, "highlight"));
        chip.setBackground(new RippleDrawable(ColorStateList.valueOf((accent & 0x00FFFFFF) | 0x33000000), pill, null));
        chip.setTextColor(selected ? Colors.contrast(accent) : RiSoundTheme.palette(ui.activity, "primary"));
        chip.setSelected(selected);
    }
}
