package com.risound.extension.ui.settings.framework;

import android.graphics.drawable.GradientDrawable;

/**
 * The one surface of a settings card: the theme's card fill, a hairline outline and the card's corner. Every card and
 * bento tile draws it, so they look the same; the rows' ripples are cut at its corners by the card's outline clip.
 * Made by {@link SettingsGroup} and the main screen's bento grid.
 */
public final class CardSurface extends GradientDrawable {
    public CardSurface(SettingsUi ui) {
        super();
        setShape(RECTANGLE);
        setColor(ui.cardFill());
        setCornerRadius(ui.cardRadius());
        int outline = ui.cardStroke();
        if (outline != 0) setStroke(Math.max(1, ui.dp(1)), outline);
    }
}
