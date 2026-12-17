package com.risound.extension.ui.settings.framework;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

import com.risound.extension.settings.BoolSettings;
import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.ui.theme.CardLook;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.wallpaper.WallpaperStore;

/**
 * The one surface of a settings card: the theme's card fill, a hairline outline and the card's corner. Every card and
 * bento tile draws it, so they look the same; the rows' ripples are cut at its corners by the card's outline clip.
 * Made by {@link SettingsGroup} and the main screen's bento grid, and used outside the settings (the wave's hero) by
 * its context constructor.
 */
public final class CardSurface extends GradientDrawable {
    public CardSurface(SettingsUi ui) {
        this(ui.activity, ui.cardFill(), ui.cardRadius(), ui.cardStroke());
    }

    /** The same surface anywhere else in the app, in the colours of this context's theme. */
    public CardSurface(Context context) {
        this(context, fill(context), RiSoundDialog.cardRadius(context), stroke(context));
    }

    private CardSurface(Context context, int fill, int radiusPx, int strokeColor) {
        super();
        setShape(RECTANGLE);
        setColor(fill);
        setCornerRadius(radiusPx);
        if (strokeColor != 0) setStroke(Math.max(1, Dimens.dp(context, 1)), strokeColor);
    }

    /** The fill of a card: the colour of the search field, a little see-through over a wallpaper. */
    public static int fill(Context context) {
        if (BoolSettings.MATERIAL_EXPRESSIVE.get()) {
            int fill = RiSoundTheme.palette(context, "highlight");
            return WallpaperStore.isActive() ? Colors.withAlpha(fill, 0xE5) : fill;
        }
        // With "Cards and outlines" on, the cards follow the same choices as those of the lists.
        if (CardLook.isOn()) return CardLook.of(context).fill;
        int fill = RiSoundTheme.palette(context, "highlight");
        return WallpaperStore.isActive() ? Colors.withAlpha(fill, 0xD0) : fill;
    }

    /** The thin outline of a card: the accent at 14%, unless the cards follow the app's own look. */
    public static int stroke(Context context) {
        if (!BoolSettings.MATERIAL_EXPRESSIVE.get() && CardLook.isOn()) return CardLook.of(context).outline;
        return Colors.withAlpha(RiSoundTheme.palette(context, "special"), 0x24);
    }
}
