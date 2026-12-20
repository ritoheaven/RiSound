package com.risound.extension.ui.settings.framework;

import android.annotation.SuppressLint;
import android.view.Gravity;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.DesignTokens;

/**
 * The small accent title above a card ("ТЕМА", "ОБОИ"). A {@link SettingsPage} starts a new card after it. Made by
 * SettingsUi.createSubHeading.
 */
@SuppressLint("AppCompatCustomView") // Programmatic-only view; never inflated by AppCompat from XML.
final class GroupHeading extends TextView {
    GroupHeading(SettingsUi ui, String label) {
        super(ui.activity);
        DesignTokens.eyebrow(this, ui.secondary());
        // The eyebrow keeps a share of the secondary colour for the dark look; on the light one it is too faint.
        if (DesignTokens.isLight(ui.activity)) setTextColor(DesignTokens.inkMuted(ui.activity));
        setGravity(Gravity.CENTER_VERTICAL);
        setText(label);
        // 20 above, 8 below, in line with the text of the cards (16 for the card's margin + 4).
        setPadding(ui.dp(20), ui.dp(DesignTokens.HEADING_ABOVE),
                ui.dp(20), ui.dp(DesignTokens.HEADING_BELOW));
    }
}
