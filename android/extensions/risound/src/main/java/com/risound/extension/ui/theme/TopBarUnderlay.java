package com.risound.extension.ui.theme;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;

import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.wallpaper.ClassNames;
import com.risound.extension.ui.wallpaper.TopBarLook;
import com.risound.extension.ui.wallpaper.TopBarStyle;
import com.risound.extension.ui.wallpaper.WallpaperStore;

/**
 * Provides a uniform underlay background, height, and insets for top app bars and toolbars
 * across all 4 root tabs (Home, My Wave, Search, Library) in accordance with the chosen TopBarStyle.
 */
public final class TopBarUnderlay {
    private TopBarUnderlay() {
    }

    public static int statusBarHeight(Context context) {
        int id = context.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? context.getResources().getDimensionPixelSize(id) : Dimens.dp(context, 24);
    }

    public static int toolbarHeight(Context context) {
        return Dimens.dp(context, 56);
    }

    public static int barHeight(Context context) {
        return statusBarHeight(context) + toolbarHeight(context);
    }

    public static Drawable createBackground(Context context, TopBarStyle style, int surface, int accent) {
        if (!WallpaperStore.isActive()) {
            return new ColorDrawable(surface | 0xFF000000);
        }
        if (style == null) style = TopBarStyle.current();
        switch (style) {
            case CLEAR:
                return new ColorDrawable(Color.TRANSPARENT);
            case TINT:
                return new ColorDrawable(Colors.withAlpha(surface, 0x8C));
            case FADE:
                return new GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{
                                Colors.withAlpha(surface, 0xF2),
                                Colors.withAlpha(surface, 0xAA),
                                Colors.withAlpha(surface, 0x40),
                                Colors.withAlpha(surface, 0x00)
                        }
                );
            case GLASS:
                return createGlassDrawable(context, surface, accent);
            case SOUNDCLOUD:
            default:
                return new ColorDrawable(surface | 0xFF000000);
        }
    }

    private static Drawable createGlassDrawable(Context context, int surface, int accent) {
        Bitmap strip = TopBarLook.glassStrip();
        if (strip != null) {
            return new GlassDrawable(context, strip, surface, accent);
        }
        // Fallback frosted look
        GradientDrawable base = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Colors.withAlpha(surface, 0xA0), Colors.withAlpha(surface, 0x80)}
        );
        GradientDrawable sheen = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x25FFFFFF, 0x00FFFFFF}
        );
        ColorDrawable edge = new ColorDrawable(Colors.withAlpha(accent != 0 ? accent : 0xFFFFFF, 0x40));
        LayerDrawable layer = new LayerDrawable(new Drawable[]{base, sheen, edge});
        layer.setLayerInset(2, 0, barHeight(context) - Dimens.dp(context, 1), 0, 0);
        return layer;
    }

    private static final class GlassDrawable extends Drawable {
        private final Context context;
        private final Bitmap strip;
        private final int surface;
        private final int accent;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** Made once per size: the strip's shader and its place on the screen, and the sheen's gradient. */
        private BitmapShader shader;
        private LinearGradient sheen;

        GlassDrawable(Context context, Bitmap strip, int surface, int accent) {
            this.context = context;
            this.strip = strip;
            this.surface = surface;
            this.accent = accent;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            int width = bounds.width();
            int height = bounds.height();
            if (width <= 0 || height <= 0) return;
            shader = new BitmapShader(strip, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix matrix = TopBarLook.stripMatrix(strip, width, context.getResources().getDisplayMetrics().heightPixels);
            shader.setLocalMatrix(matrix);
            sheen = new LinearGradient(0, 0, 0, height * 0.45f, 0x20FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(Canvas canvas) {
            int width = getBounds().width();
            int height = getBounds().height();
            if (width <= 0 || height <= 0 || shader == null) return;

            // Draw blurred wallpaper strip
            paint.setShader(shader);
            canvas.drawRect(getBounds(), paint);

            // Draw tint
            paint.setShader(null);
            paint.setColor(TopBarLook.glassTint(surface));
            canvas.drawRect(getBounds(), paint);

            // Draw top sheen
            paint.setShader(sheen);
            canvas.drawRect(getBounds(), paint);

            // Draw bottom edge divider
            paint.setShader(null);
            paint.setColor(Colors.withAlpha(accent != 0 ? accent : 0xFFFFFF, 0x40));
            int edgeHeight = Math.max(1, Dimens.dp(context, 1));
            canvas.drawRect(0, height - edgeHeight, width, height, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    public interface UnderlayMarker {}

    public static final class ProtectedUnderlayDrawable extends LayerDrawable implements UnderlayMarker {
        public ProtectedUnderlayDrawable(Drawable[] layers) {
            super(layers);
        }
    }

    private static Drawable protect(Drawable d) {
        if (d instanceof UnderlayMarker) return d;
        return new ProtectedUnderlayDrawable(new Drawable[]{d});
    }

    /**
     * Applies the unified underlay background to the given bar (AppBarLayout or Toolbar)
     * and clears any opaque child toolbar backgrounds so the underlay is displayed uniformly.
     * Protects the background from being overwritten by SoundCloud host code after the first frame.
     */
    public static void applyTo(View bar) {
        if (bar == null) return;
        Context context = bar.getContext();
        int surface = RiSoundTheme.palette(context, "surface");
        int accent = RiSoundTheme.palette(context, "special");
        bar.setBackground(protect(createBackground(context, TopBarStyle.current(), surface, accent)));
        bar.setElevation(0f);
        if (bar instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) bar;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (ClassNames.hasParentNamed(child.getClass(), "Toolbar")) {
                    child.setBackgroundColor(Color.TRANSPARENT);
                    child.setElevation(0f);
                }
            }
        }

        // Keep protected against host overwrites on layout / scroll updates
        bar.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            Drawable current = v.getBackground();
            if (!(current instanceof UnderlayMarker)) {
                int s = RiSoundTheme.palette(context, "surface");
                int a = RiSoundTheme.palette(context, "special");
                v.setBackground(protect(createBackground(context, TopBarStyle.current(), s, a)));
                v.setElevation(0f);
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    View child = g.getChildAt(i);
                    if (ClassNames.hasParentNamed(child.getClass(), "Toolbar")) {
                        child.setBackgroundColor(Color.TRANSPARENT);
                        child.setElevation(0f);
                    }
                }
            }
        });
    }
}
