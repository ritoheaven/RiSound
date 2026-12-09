package com.risound.extension.ui.theme;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;

import androidx.compose.ui.Modifier;
import androidx.compose.ui.draw.DrawModifierKt;
import androidx.compose.ui.graphics.AndroidCanvas_androidKt;
import androidx.compose.ui.graphics.drawscope.ContentDrawScope;
import androidx.compose.ui.graphics.drawscope.DrawContext;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.audio.player.MiniPlayerRipple;
import com.risound.extension.system.shared.Colors;
import kotlin.Unit;

import com.risound.extension.system.shared.KotlinUnit;
import kotlin.jvm.functions.Function1;

/**
 * Puts SoundCloud's rows on cards ({@link CardLook}) when "Cards and outlines" is on: the rows of the Library and the
 * cells of lists that are views (playlists, tracks), and the cells that Compose draws (the tracks of the likes and of
 * a playlist, the rows of SoundCloud's own settings and menus). Off, nothing is touched.
 * <p>
 * A row keeps its size and its place: the card is drawn inside it, a little in from its edges, so a list scrolls and
 * lays out as before.
 */
@SuppressWarnings({"unused", "rawtypes"})
public final class CardSurfaces {
    /** How far the card is in from the edges of its row, in dp: rows follow each other with a small gap. */
    private static final float INSET_SIDE_DP = 8f, INSET_ENDS_DP = 3f;
    /** The same for a tile of a carousel, which has its own padding inside its box. */
    private static final float TILE_INSET_SIDE_DP = 3f, TILE_INSET_ENDS_DP = 5f;
    /** The look the main screen was last built with, to build it again when the choices changed in the settings. */
    private static String mainScreenKey;
    /** The screen shown now: the cells of Compose that cannot read their view take their colours from it. */
    private static WeakReference<Activity> top = new WeakReference<>(null);

    private CardSurfaces() {
    }

    /** The settings changed: nothing is kept that was made with the old look. */
    public static void onLookChanged() {
        DRAWS.clear();
    }

    /**
     * Called when a screen comes back. The main screen is built again when the cards were switched or changed while
     * the settings were open: its rows were made with the old choice.
     */
    public static void onActivityResumed(Activity activity) {
        try {
            top = new WeakReference<>(activity);
            if (activity.getWindow() != null && activity.getWindow().getDecorView() instanceof ViewGroup) {
                findAndWatchInnerRecyclerViews((ViewGroup) activity.getWindow().getDecorView());
            }
            if (!activity.getClass().getName().endsWith(".MainActivity") || activity.isFinishing()) return;
            String key = CardLook.of(activity).key();
            String shown = mainScreenKey;
            mainScreenKey = key;
            // Only when cards are or were on: a change of the theme alone is not this class's to follow.
            if (shown != null && !shown.equals(key) && (CardLook.isOn() || shown.startsWith("true"))) activity.recreate();
        } catch (Throwable ex) {
            Logger.printException(() -> "Cards: could not follow the settings", ex);
        }
    }

    // region Views: the rows of the Library

    /**
     * Gives a row of the Library its card. Called when the row is bound ({@code RiSoundTheme.libraryRowIcon}); the
     * row keeps its ripple, cut to the card.
     */
    public static void styleRow(View row) {
        if (row == null || !CardLook.isOn()) return;
        try {
            card(row);
            checkListPadding(row);
            applyArtworkCorners(row, CardLook.of(row.getContext()).radiusDp * row.getContext().getResources().getDisplayMetrics().density);
            // The rows of the Library lie side by side in one layout, and not every one of them comes through this
            // hook as a view (the Downloads row is built again by name): the others are found beside this one.
            if (!(row.getParent() instanceof ViewGroup)) return;
            ViewGroup rows = (ViewGroup) row.getParent();
            for (int i = 0; i < rows.getChildCount(); i++) {
                View other = rows.getChildAt(i);
                if (other != row && isLibraryRow(other)) {
                    card(other);
                    applyArtworkCorners(other, CardLook.of(other.getContext()).radiusDp * other.getContext().getResources().getDisplayMetrics().density);
                }
            }
        } catch (Throwable ex) {
            // A hook where a row is bound: the row without a card is always a good answer.
            Logger.printException(() -> "Cards: could not style a row", ex);
        }
    }

    /**
     * Gives a cell of a list its card. Injection point, at the end of the {@code n(ViewState)} that binds a view cell
     * (a playlist, a track): the card is set after the cell has set its own background. A cell is bound again and
     * again, and a card that was made with the same look is left as it is.
     */
    public static void styleCell(View cell) {
        if (cell == null || !CardLook.isOn()) return;
        try {
            card(cell);
            checkListPadding(cell);
        } catch (Throwable ex) {
            // A hook where a cell is bound: the cell without a card is always a good answer.
            Logger.printException(() -> "Cards: could not style a cell", ex);
        }
    }

    /**
     * Returns true when this RecyclerView belongs to a SoundCloud Preference/settings screen.
     * We identify such lists by walking up to a window-level ViewGroup and checking the class
     * name of the host Activity or the resource-entry-name of the RecyclerView itself.
     * We also look for the typical "preference" and "settings" class name fragments that
     * SoundCloud uses for its native settings screens.
     */
    private static boolean isNativeSettingsList(androidx.recyclerview.widget.RecyclerView rv) {
        // Check the RecyclerView's own resource name: SoundCloud's preference lists are usually
        // named "recycler_view", "list", or "settings_list" and hosted inside a class whose
        // name contains "Settings", "Preference" or "Account".
        try {
            android.content.Context ctx = rv.getContext();
            if (ctx instanceof android.app.Activity) {
                String activityName = ctx.getClass().getName();
                if (activityName.contains("Settings") || activityName.contains("Preference")
                        || activityName.contains("Account") || activityName.contains("Legal")) {
                    return true;
                }
            }
            // Also check the host Fragment or any parent ViewGroup class name containing
            // "preference" (case-insensitive) up to 6 levels up.
            android.view.ViewParent p = rv.getParent();
            int depth = 0;
            while (p instanceof android.view.View && depth < 6) {
                String cls = p.getClass().getName().toLowerCase();
                if (cls.contains("preference") || cls.contains("settingsfragment")) return true;
                p = ((android.view.View) p).getParent();
                depth++;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void checkListPadding(View view) {
        if (view == null) return;
        android.view.ViewParent parent = view.getParent();
        while (parent != null) {
            if (parent instanceof androidx.recyclerview.widget.RecyclerView) {
                androidx.recyclerview.widget.RecyclerView rv = (androidx.recyclerview.widget.RecyclerView) parent;
                watchRecyclerView(rv);
                break;
            }
            parent = parent.getParent();
        }
    }

    /** The rows of the Library are named library_header_<row>. */
    private static boolean isLibraryRow(View view) {
        if (view.getId() == View.NO_ID) return false;
        try {
            return view.getResources().getResourceEntryName(view.getId()).startsWith("library_header_");
        } catch (Exception ex) {
            return false;
        }
    }

    /** The card a row has, and the look it was made with: a row is bound again and again. */
    private static final class Carded {
        final String key;
        final android.graphics.drawable.Drawable background;

        Carded(String key, android.graphics.drawable.Drawable background) {
            this.key = key;
            this.background = background;
        }
    }

    private static final java.util.Map<View, Carded> CARDED = new java.util.WeakHashMap<>();

    /**
     * A corner radius never longer than half the smaller side: past that (rows are 56dp tall, so past 28dp) the shape
     * turns into a pill and the clip eats the row's ends.
     */
    private static float clampedRadius(float radiusPx, int width, int height) {
        int minSide = Math.min(width, height);
        return minSide > 0 ? Math.min(radiusPx, minSide / 2f) : radiusPx;
    }

    private static void card(View row) {
        Context context = row.getContext();
        CardLook card = CardLook.of(context);
        String key = card.key();
        Carded had = CARDED.get(row);
        // A cell that sets its own background when it is bound has put it back over the card: the card is made again.
        if (had != null && had.key.equals(key) && row.getBackground() == had.background) return;

        float density = context.getResources().getDisplayMetrics().density;
        float radiusPx = card.radiusDp * density;

        // Ensure outline clipping is applied to row and child artwork
        row.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                    clampedRadius(radiusPx, view.getWidth(), view.getHeight()));
            }
        });
        row.setClipToOutline(true);
        applyArtworkCorners(row, radiusPx);
        protectTextSpacing(row, density);
        float shapeRadius = clampedRadius(radiusPx, row.getWidth(), row.getHeight());
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(card.fill);
        shape.setCornerRadius(shapeRadius);
        if (com.risound.extension.ui.settings.BoolSettings.CARDS_ENABLED.get() && card.outline != 0) {
            shape.setStroke(Math.max(1, Math.round(density)), card.outline);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(shapeRadius);
        int ripple = Colors.withAlpha(RiSoundTheme.palette(context, "primary"), 0x22);
        RippleDrawable background = new RippleDrawable(ColorStateList.valueOf(ripple), shape, mask);
        row.setBackground(background);
        CARDED.put(row, new Carded(key, background));

        ViewGroup.LayoutParams params = row.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) params;
            int side = Math.round(INSET_SIDE_DP * density), ends = Math.round(INSET_ENDS_DP * density);
            if (margins.leftMargin != side || margins.rightMargin != side
                    || margins.topMargin != ends || margins.bottomMargin != ends) {
                margins.setMargins(side, ends, side, ends);
                row.setLayoutParams(margins);
            }
        }
    }

    public static void applyArtworkCorners(View view, float cardRadiusPx) {
        if (view == null) return;
        float density = view.getResources().getDisplayMetrics().density;
        float dp64 = 64f * density;
        float dp13 = 13f * density;
        float dp2 = 2f * density;

        if (view instanceof android.widget.ImageView) {
            if (isArtworkCandidate(view)) {
                view.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View v, android.graphics.Outline outline) {
                        float d = v.getResources().getDisplayMetrics().density;
                        int w = v.getWidth();
                        int h = v.getHeight();
                        if (w <= 0 && v.getLayoutParams() != null) w = v.getLayoutParams().width;
                        if (h <= 0 && v.getLayoutParams() != null) h = v.getLayoutParams().height;
                        float minSide = Math.min(w > 0 ? w : 48f * d, h > 0 ? h : 48f * d);

                        float effectiveRadius;
                        if (minSide <= 64f * d) {
                            // Small covers in list rows and queue: clamp to max 13dp
                            effectiveRadius = Math.min(cardRadiusPx, 13f * d);
                            effectiveRadius = Math.min(effectiveRadius, minSide * 0.25f);
                        } else {
                            // Large covers in carousel tiles (e.g. "More of what you like"): full card radius minus 2dp
                            effectiveRadius = Math.max(0f, cardRadiusPx - 2f * d);
                            effectiveRadius = Math.min(effectiveRadius, minSide / 2f);
                        }
                        outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), effectiveRadius);
                    }
                });
                view.setClipToOutline(true);

                // Synchronize CardView if this artwork is wrapped in one
                int w = view.getWidth();
                int h = view.getHeight();
                if (w <= 0 && view.getLayoutParams() != null) w = view.getLayoutParams().width;
                if (h <= 0 && view.getLayoutParams() != null) h = view.getLayoutParams().height;
                float minSide = Math.min(w > 0 ? w : 48f * density, h > 0 ? h : 48f * density);
                if (minSide > dp64) {
                    float largeRadius = Math.max(0f, cardRadiusPx - dp2);
                    checkAndSyncParentCardView(view, largeRadius);
                }
            }
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            checkAndApplyCardView(group, cardRadiusPx);
            for (int i = 0; i < group.getChildCount(); i++) {
                applyArtworkCorners(group.getChildAt(i), cardRadiusPx);
            }
        }
    }

    private static final Object NO_SET_RADIUS_METHOD = new Object();
    private static final ConcurrentHashMap<Class<?>, Object> SET_RADIUS_METHODS = new ConcurrentHashMap<>();

    private static void syncCardViewRadius(View view, float radius) {
        if (view == null) return;
        try {
            Class<?> viewClass = view.getClass();
            Object cached = SET_RADIUS_METHODS.get(viewClass);
            if (cached == null) {
                Object resolved = NO_SET_RADIUS_METHOD;
                Class<?> clazz = viewClass;
                while (clazz != null && !clazz.getName().equals("android.view.View")) {
                    if (clazz.getName().endsWith("CardView")) {
                        resolved = clazz.getMethod("setRadius", float.class);
                        break;
                    }
                    clazz = clazz.getSuperclass();
                }
                SET_RADIUS_METHODS.put(viewClass, resolved);
                cached = resolved;
            }
            if (cached != NO_SET_RADIUS_METHOD) {
                ((Method) cached).invoke(view, radius);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void checkAndSyncParentCardView(View view, float radius) {
        if (view == null) return;
        android.view.ViewParent parent = view.getParent();
        for (int i = 0; i < 4 && parent instanceof View; i++) {
            View parentView = (View) parent;
            syncCardViewRadius(parentView, radius);
            parent = parentView.getParent();
        }
    }

    private static void checkAndApplyCardView(View v, float cardRadiusPx) {
        if (v == null) return;
        float density = v.getResources().getDisplayMetrics().density;
        int w = v.getWidth();
        int h = v.getHeight();
        if (w <= 0 && v.getLayoutParams() != null) w = v.getLayoutParams().width;
        if (h <= 0 && v.getLayoutParams() != null) h = v.getLayoutParams().height;
        float minSide = Math.min(w > 0 ? w : 0, h > 0 ? h : 0);
        float radius;
        if (minSide > 0 && minSide <= 64f * density) {
            radius = Math.min(cardRadiusPx, 13f * density);
        } else {
            radius = Math.max(0f, cardRadiusPx - 2f * density);
            if (minSide > 0) radius = Math.min(radius, minSide / 2f);
        }
        syncCardViewRadius(v, radius);
    }

    private static final int TAG_ATTACH_LISTENER = 0x41534c67;

    public static void watchRecyclerView(androidx.recyclerview.widget.RecyclerView rv) {
        if (rv == null || rv.getTag(TAG_ATTACH_LISTENER) != null) return;
        rv.setTag(TAG_ATTACH_LISTENER, Boolean.TRUE);

        rv.addOnChildAttachStateChangeListener(new androidx.recyclerview.widget.RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(View view) {
                if (!CardLook.isOn()) return;
                float density = view.getResources().getDisplayMetrics().density;
                float cardRadius = CardLook.of(view.getContext()).radiusDp * density;
                applyArtworkCorners(view, cardRadius);

                if (view instanceof ViewGroup) {
                    findAndWatchInnerRecyclerViews((ViewGroup) view);
                }
            }

            @Override
            public void onChildViewDetachedFromWindow(View view) {
            }
        });

        float density = rv.getResources().getDisplayMetrics().density;
        float cardRadius = CardLook.of(rv.getContext()).radiusDp * density;
        for (int i = 0; i < rv.getChildCount(); i++) {
            View child = rv.getChildAt(i);
            applyArtworkCorners(child, cardRadius);
            if (child instanceof ViewGroup) {
                findAndWatchInnerRecyclerViews((ViewGroup) child);
            }
        }
    }

    public static void findAndWatchInnerRecyclerViews(ViewGroup group) {
        if (group == null) return;
        if (group instanceof androidx.recyclerview.widget.RecyclerView) {
            watchRecyclerView((androidx.recyclerview.widget.RecyclerView) group);
            return;
        }
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof androidx.recyclerview.widget.RecyclerView) {
                watchRecyclerView((androidx.recyclerview.widget.RecyclerView) child);
            } else if (child instanceof ViewGroup) {
                findAndWatchInnerRecyclerViews((ViewGroup) child);
            }
        }
    }

    private static void protectTextSpacing(View row, float density) {
        if (!(row instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) row;
        int minSpacing = Math.round(12f * density);
        try {
            int titleId = Utils.getResourceIdentifier(ResourceType.ID, "cell_track_title");
            if (titleId != 0) ensureMinStartMargin(group.findViewById(titleId), minSpacing);
            int metaId = Utils.getResourceIdentifier(ResourceType.ID, "cell_track_metadata_container");
            if (metaId != 0) ensureMinStartMargin(group.findViewById(metaId), minSpacing);
        } catch (Throwable ignored) {
        }
    }

    private static void ensureMinStartMargin(View view, int minMarginPx) {
        if (view == null) return;
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            if (mlp.getMarginStart() < minMarginPx) {
                mlp.setMarginStart(minMarginPx);
                mlp.leftMargin = minMarginPx;
                view.setLayoutParams(mlp);
            }
        }
    }

    private static boolean isArtworkCandidate(View v) {
        if (v.getId() != View.NO_ID) {
            try {
                String entry = v.getResources().getResourceEntryName(v.getId()).toLowerCase();
                if (entry.contains("icon") || entry.contains("drag") || entry.contains("close")
                        || entry.contains("overflow") || entry.contains("badge") || entry.contains("handle")) {
                    return false;
                }
                if (entry.contains("artwork") || entry.contains("cover") || entry.contains("thumb") || entry.contains("image")) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        int w = v.getWidth();
        int h = v.getHeight();
        if (w <= 0 && v.getLayoutParams() != null) {
            w = v.getLayoutParams().width;
            h = v.getLayoutParams().height;
        }
        float density = v.getResources().getDisplayMetrics().density;
        return w > 36 * density && h > 36 * density;
    }

    // endregion

    // region Compose: the tracks of lists

    /** {@code DrawContext.getSize-NH-jbRc()}: the size of what is drawn, two floats packed into a long. */
    private static Method sizeOf;
    private static boolean sizeLookedUp;
    private static boolean drawFailed;

    /**
     * What draws the card of a cell, one object for each look: Compose then sees the same modifier at every pass and
     * draws a cell again only when it must. There are as many as there are looks on screen (the dark and the light
     * one of a theme, at most). Main thread, as all of Compose's composing and drawing.
     */
    private static final java.util.Map<String, Function1> DRAWS = new java.util.HashMap<>();

    /**
     * Injection point, in the composables that have no view at hand (the rows of SoundCloud's settings and menus): the
     * modifier of the row's box as the row has made it, and the card on it in the colours of the screen shown now.
     */
    public static Modifier row(Modifier modifier) {
        Activity screen = top.get();
        if (!CardLook.isOn() || modifier == null || screen == null) return modifier;
        return withCard(modifier, screen, false);
    }

    /**
     * Injection point, in the tiles of carousels (a playlist, a track, a user): the modifier of the tile's fixed-width
     * box. The tile has its own padding inside that box, so the card lies close to the box's edges.
     */
    public static Modifier tile(Modifier modifier) {
        Activity screen = top.get();
        if (!CardLook.isOn() || modifier == null || screen == null) return modifier;
        return withCard(modifier, screen, true);
    }

    /**
     * Injection point, in SoundCloud's swipeable list cell ({@code SwipeCellKt.a}): the modifier of the cell's box,
     * right where the cell makes it, and the view the list is shown in. The card is drawn under the cell's own
     * content, in the colours of the screen the view belongs to: over a wallpaper a main screen keeps its dark look
     * while the rest of the app is light, and a card in the app's colours hid the light text on it.
     * <p>
     * The modifier the cell was called with is left alone: the cell keeps it for the next time it is composed, and a
     * card added there was added once more at every pass.
     */
    public static Modifier cell(Modifier modifier, View host) {
        if (!CardLook.isOn() || modifier == null || host == null) return modifier;
        return withCard(modifier, host.getContext(), false);
    }

    private static Modifier withCard(Modifier modifier, Context context, boolean tile) {
        try {
            CardLook card = CardLook.of(context);
            String key = (tile ? "tile/" : "row/") + card.key();
            Function1 draw = DRAWS.get(key);
            if (draw == null) {
                // The looks of settings left behind are few and small, but they need not pile up.
                if (DRAWS.size() > 8) DRAWS.clear();
                draw = new CardDraw(card, context.getResources().getDisplayMetrics().density, tile);
                DRAWS.put(key, draw);
            }
            return DrawModifierKt.drawWithContent(modifier, draw);
        } catch (Throwable ex) {
            Logger.printException(() -> "Cards: could not wrap a cell", ex);
            return modifier;
        }
    }

    /** Draws one look of the card under the content of a cell. */
    private static final class CardDraw implements Function1 {
        private final CardLook card;
        private final float density;
        /** A tile carries its own padding; a row lies further in from the edges of its box. */
        private final boolean tile;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();

        CardDraw(CardLook card, float density, boolean tile) {
            this.card = card;
            this.density = density;
            this.tile = tile;
            fill.setColor(card.fill);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Math.max(1f, density));
            line.setColor(card.outline);
        }

        @Override
        public Object invoke(Object scope) {
            ContentDrawScope content = (ContentDrawScope) scope;
            try {
                draw(content);
            } catch (Throwable ex) {
                if (!drawFailed) {
                    drawFailed = true;
                    Logger.printException(() -> "Cards: could not draw a card", ex);
                }
            }
            content.drawContent();
            return KotlinUnit.VALUE;
        }

        /** Draws the card on the cell's own canvas. */
        private void draw(ContentDrawScope scope) throws Exception {
            DrawContext drawing = scope.getDrawContext();
            if (!sizeLookedUp) {
                sizeLookedUp = true;
                sizeOf = DrawContext.class.getMethod("getSize-NH-jbRc");
            }
            if (sizeOf == null) return;
            long size = (Long) sizeOf.invoke(drawing);
            float width = Float.intBitsToFloat((int) (size >> 32)), height = Float.intBitsToFloat((int) size);
            if (!(width > 0f) || !(height > 0f)) return;

            // Tiles lie side by side with no gap and carry their own padding: the card is in from the box by a little, which
            // parts two cards and keeps the outline off the edge a list clips at.
            float side = (tile ? TILE_INSET_SIDE_DP : INSET_SIDE_DP) * density, ends = (tile ? TILE_INSET_ENDS_DP : INSET_ENDS_DP) * density;
            // A cell too small for a card (a divider, a spacer) is left as it is.
            if (width <= 32 * density || height <= 18 * density) return;
            float radius = Math.min(card.radiusDp * density, (height - 2 * ends) / 2f);
            Canvas canvas = AndroidCanvas_androidKt.getNativeCanvas(drawing.getCanvas());
            bounds.set(side, ends, width - side, height - ends);
            if ((card.fill >>> 24) != 0) canvas.drawRoundRect(bounds, radius, radius, fill);
            if (com.risound.extension.ui.settings.BoolSettings.CARDS_ENABLED.get() && card.outline != 0) {
                float half = line.getStrokeWidth() / 2f;
                bounds.inset(half, half);
                canvas.drawRoundRect(bounds, Math.max(0f, radius - half), Math.max(0f, radius - half), line);
            }
        }
    }

    // endregion
}
