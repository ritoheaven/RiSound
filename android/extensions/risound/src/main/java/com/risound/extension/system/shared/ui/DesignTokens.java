package com.risound.extension.system.shared.ui;

import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

/**
 * The design tokens of RiSound's own screens: the spacing, the type scale, the corner radii, the motion and the one
 * accent to fall back on. Pure values and small helpers, so every screen draws the same rhythm. Sizes in dp are
 * converted by the caller with {@link Dimens}; the type is in sp and applied to a text view directly.
 */
public final class DesignTokens {
    private DesignTokens() {
    }

    // region Spacing, dp

    public static final int SPACE_4 = 4;
    public static final int SPACE_8 = 8;
    public static final int SPACE_12 = 12;
    public static final int SPACE_16 = 16;
    public static final int SPACE_20 = 20;
    public static final int SPACE_24 = 24;
    public static final int SPACE_32 = 32;
    public static final int SPACE_48 = 48;

    /** The margin of a page's content. */
    public static final int PAGE_GUTTER = SPACE_16;
    /** The room inside a card, around its rows. */
    public static final int CARD_PADDING = SPACE_16;
    /** The room above and below a row's text. */
    public static final int ROW_VERTICAL = SPACE_12;
    /** The gap between two cards. */
    public static final int CARD_GAP = SPACE_12;
    /** The gap between two sections of a page. */
    public static final int SECTION_GAP = SPACE_24;
    /** The room above a group heading. */
    public static final int HEADING_ABOVE = SPACE_20;
    /** The room below a group heading. */
    public static final int HEADING_BELOW = SPACE_8;
    /** The smallest side of something that takes a tap. */
    public static final int TOUCH_TARGET = SPACE_48;

    // endregion

    // region Type, sp

    public static final float TYPE_SECTION = 22f;
    public static final float TYPE_EYEBROW = 11f;
    public static final float TYPE_ROW_TITLE = 15f;
    public static final float TYPE_ROW_SUMMARY = 13f;
    public static final float TYPE_VALUE = 13f;
    public static final float TYPE_CAPTION = 11f;
    public static final float TYPE_NUMERIC = 32f;

    /** How far apart the letters of an eyebrow are. */
    public static final float EYEBROW_LETTER_SPACING = .08f;
    /** How much of the secondary colour an eyebrow keeps. */
    public static final int EYEBROW_SECONDARY_ALPHA = 0xB3;
    /** How much of the secondary colour a caption keeps. */
    public static final int CAPTION_SECONDARY_ALPHA = 0xCC;

    /** A section title: 22sp, semibold. */
    public static void section(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, TYPE_SECTION);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    /** The small title above a card: 11sp semibold, in the secondary colour at 70%, wide apart. */
    public static void eyebrow(TextView view, int secondaryColor) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, TYPE_EYEBROW);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setTextColor(Colors.withAlpha(secondaryColor, EYEBROW_SECONDARY_ALPHA));
        view.setLetterSpacing(EYEBROW_LETTER_SPACING);
    }

    /** A row's title: 15sp. */
    public static void rowTitle(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, TYPE_ROW_TITLE);
    }

    /** A row's summary: 13sp. */
    public static void rowSummary(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, TYPE_ROW_SUMMARY);
    }

    /** The chosen value at the end of a row: 13sp in the accent. */
    public static void value(TextView view, int accentColor) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, TYPE_VALUE);
        view.setTextColor(accentColor);
    }

    /** A note under something: 11sp in the secondary colour at 80%. */
    public static void caption(TextView view, int secondaryColor) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, TYPE_CAPTION);
        view.setTextColor(Colors.withAlpha(secondaryColor, CAPTION_SECONDARY_ALPHA));
    }

    /** A big number: 32sp. */
    public static void numeric(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, TYPE_NUMERIC);
    }

    // endregion

    // region Radii, dp

    /** A fully rounded end: the corner is cut to half the view's height. */
    public static final float PILL_RADIUS_DP = 999f;

    /** The corner of a card nested in another: a little tighter than the card's. */
    public static float nestedRadiusDp(float cardRadiusDp) {
        return Math.max(12f, cardRadiusDp - 8f);
    }

    /** The corner of a control inside a card: tight, and never rounder than the card. */
    public static float controlRadiusDp(float cardRadiusDp) {
        return Math.max(10f, Math.min(12f, cardRadiusDp / 2f));
    }

    // endregion

    // region Motion

    /** A tap: quick, slowing down. */
    public static final long FEEDBACK_MS = 100;
    /** A change of state. */
    public static final long STANDARD_MS = 200;
    /** A change that carries the eye: opening, revealing. */
    public static final long EMPHASIZED_MS = 300;
    /** Something leaving. */
    public static final long EXIT_MS = 150;
    /** The scale settling back after a tap. */
    public static final long PRESS_RELEASE_MS = 180;
    /** How far a pressed row shrinks. */
    public static final float PRESS_SCALE = .98f;

    public static Interpolator feedbackInterpolator() {
        return new DecelerateInterpolator();
    }

    public static Interpolator standardInterpolator() {
        return new PathInterpolator(.2f, 0f, 0f, 1f);
    }

    public static Interpolator emphasizedInterpolator() {
        return new PathInterpolator(.05f, .7f, .1f, 1f);
    }

    public static Interpolator exitInterpolator() {
        return new DecelerateInterpolator();
    }

    /**
     * The press of a row or a button: it shrinks to {@link #PRESS_SCALE} in {@link #FEEDBACK_MS} and settles back in
     * {@link #PRESS_RELEASE_MS}, without overshoot.
     */
    public static void press(View view) {
        view.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE)
                        .setDuration(FEEDBACK_MS).setInterpolator(feedbackInterpolator()).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(PRESS_RELEASE_MS).setInterpolator(standardInterpolator()).start();
            }
            return false;
        });
    }

    // endregion

    /** The accent used when the theme gives none. */
    public static final int ACCENT_FALLBACK = 0xFF4C7BFE;
}
