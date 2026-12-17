package com.risound.extension.ui.settings.framework;

import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.LinearLayout;

import com.risound.extension.system.shared.ui.DesignTokens;

/**
 * The card that holds a few related rows: a rounded, softly outlined panel with thin dividers between the rows.
 * The dividers start where the text starts, after the icon column. Rows that are hidden take their divider along,
 * because a {@link LinearLayout} skips the divider next to a gone child. Made by {@link SettingsPage}.
 */
public final class SettingsGroup extends LinearLayout {
    private final SettingsUi ui;
    private boolean dividerSet;

    public SettingsGroup(SettingsUi ui) {
        super(ui.activity);
        this.ui = ui;
        setOrientation(VERTICAL);

        setBackground(new CardSurface(ui));
        // The rows' ripple is cut at the rounded corners.
        setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        setClipToOutline(true);
        android.animation.LayoutTransition transition = new android.animation.LayoutTransition();
        transition.enableTransitionType(android.animation.LayoutTransition.CHANGING);
        transition.setDuration(220);
        setLayoutTransition(transition);
        setShowDividers(SHOW_DIVIDER_MIDDLE);
    }

    /** The margins every card has on a page. */
    public static LayoutParams pageParams(SettingsUi ui) {
        LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = params.rightMargin = ui.dp(DesignTokens.PAGE_GUTTER);
        params.bottomMargin = ui.dp(DesignTokens.CARD_GAP);
        return params;
    }

    /** A card whose rows keep apart by their own spacing, with no lines between them. */
    public SettingsGroup withoutDividers() {
        dividerSet = true;
        setShowDividers(SHOW_DIVIDER_NONE);
        return this;
    }

    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        super.addView(child, index, params);
        if (!dividerSet) {
            // Looks at the first row: with an icon the dividers start after it, without one at the usual margin.
            dividerSet = true;
            int inset = child instanceof SettingRow && ((SettingRow) child).hasIcon()
                    ? DesignTokens.CARD_PADDING + 36 + 14 : DesignTokens.CARD_PADDING;
            GradientDrawable line = new GradientDrawable();
            line.setColor(ui.dividerColor());
            line.setSize(1, 1);
            setDividerDrawable(new InsetDrawable(line, ui.dp(inset), 0, 0, 0));
        }
    }
}
