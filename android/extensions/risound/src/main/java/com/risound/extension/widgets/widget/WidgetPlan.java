package com.risound.extension.widgets.widget;

/**
 * What one widget size shows, from the size the launcher reports and the widget settings. It is the only place the
 * widget's branches are decided: the home screen widget ({@link SquarePlayerWidget}) and the settings preview both
 * read it, so the preview cannot drift from what the widget really draws.
 *
 * <p>Sizes are in dp. A launcher reports each axis in two orientations (MIN_WIDTH and MAX_HEIGHT in portrait,
 * MAX_WIDTH and MIN_HEIGHT in landscape, so they swap when the phone turns): the smaller of the two is the short bound
 * of that axis, the same whichever way the phone is held, and is what is passed here.
 */
public final class WidgetPlan {
    public final int widthDp;
    public final int heightDp;
    /** One row: the capsule layouts of 1 x 2 and 1 x 4. */
    public final boolean heightCompact;
    /** A one-row layout too narrow for a previous button (1 x 2). */
    public final boolean compact;
    /** Two rows and wide: the 2 x 4 with the queue. */
    public final boolean extended;
    /** The 2 x 2 with the cover over the whole widget. */
    public final boolean fullCover;
    /** A cover thumbnail beside the track (not full-bleed, not hidden). */
    public final boolean sideCover;
    public final boolean showLike;
    public final boolean showLogo;
    public final boolean showProgress;
    public final boolean showNextUp;
    public final boolean showTexts;
    /** The five-button row, or the three-button one. */
    public final boolean fiveButtons;

    private WidgetPlan(int widthDp, int heightDp) {
        this.widthDp = widthDp;
        this.heightDp = heightDp;
        // One row is short, or much wider than tall; two rows of four cells are wide but not short. The ratio says
        // what a single dp threshold cannot, since launchers and tablets size a cell very differently.
        heightCompact = heightDp < 115 || widthDp >= heightDp * 2.5f;
        compact = heightCompact && widthDp < 230;
        extended = !heightCompact && (heightDp >= 210 || widthDp >= heightDp * 1.8f);
        int coverMode = WidgetSettings.coverMode();
        fullCover = !heightCompact && !extended && coverMode == WidgetSettings.COVER_MODE_FULL;
        // At 1 x 2 the text and the two buttons need the width, so the thumbnail is left out; at every other size
        // the cover shows unless it is hidden.
        sideCover = !fullCover && coverMode != WidgetSettings.COVER_MODE_HIDDEN && !compact;
        showLike = !heightCompact && WidgetSettings.showLike();
        showLogo = WidgetSettings.showLogoR() && !compact;
        showNextUp = extended && WidgetSettings.showNextUp();
        // The 2 x 4 with the queue has no height to spare; the queue is the more useful block there.
        showProgress = !heightCompact && WidgetSettings.showWaveform() && !showNextUp;
        showTexts = WidgetSettings.showTexts();
        fiveButtons = !WidgetSettings.isCompactButtons();
    }

    public static WidgetPlan of(int widthDp, int heightDp) {
        return new WidgetPlan(widthDp, heightDp);
    }
}
