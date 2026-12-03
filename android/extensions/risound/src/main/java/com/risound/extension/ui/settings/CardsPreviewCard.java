package com.risound.extension.ui.settings;

import static com.risound.extension.system.shared.Lang.text;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.audio.player.NotificationArtwork;
import com.risound.extension.system.shared.Colors;
import com.risound.extension.system.shared.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.theme.CardLook;

/**
 * Live interactive preview card for "Cards and outlines" in {@link CardRows}.
 * Displays an active mini-track card reacting in real time to radius, outline,
 * and opacity adjustments without requiring activity recreation.
 */
public final class CardsPreviewCard extends FrameLayout {
    private final SettingsUi ui;
    private final MiniTrackCard cardView;
    private final TextView badge;

    private int radiusDp;
    private int outlineChoice;
    private int opacityPercent;

    public CardsPreviewCard(Context context, SettingsUi ui) {
        super(context);
        this.ui = ui;

        int padH = ui.dimen("spacing_m");
        int padV = ui.dp(8);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(padH, padV, padH, padV);
        setLayoutParams(lp);

        int surface = RiSoundTheme.palette(context, "surface");
        if (surface == 0) surface = 0xFF141418;
        int accent = RiSoundTheme.palette(context, "special");

        GradientDrawable containerBg = new GradientDrawable();
        containerBg.setShape(GradientDrawable.RECTANGLE);
        containerBg.setColor(surface);
        containerBg.setCornerRadius(Dimens.dp(context, 20));
        containerBg.setStroke(Dimens.dp(context, 1), accent != 0 ? (accent & 0x33FFFFFF) : 0x22FFFFFF);
        setBackground(containerBg);
        setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));

        LinearLayout contentCol = new LinearLayout(context);
        contentCol.setOrientation(LinearLayout.VERTICAL);

        badge = new TextView(context);
        badge.setText(text("ПРЕДПРОСМОТР КАРТОЧКИ", "CARD LIVE PREVIEW"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent != 0 ? accent : 0xFFFFFFFF);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        contentCol.addView(badge);

        cardView = new MiniTrackCard(context);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(72));
        cardLp.topMargin = ui.dp(10);
        contentCol.addView(cardView, cardLp);

        addView(contentCol);

        boolean expressive = BoolSettings.MATERIAL_EXPRESSIVE.get();
        int defRadius = expressive ? 28 : CardLook.DEFAULT_RADIUS_DP;
        radiusDp = (int) Settings.getLong(Settings.CARDS_RADIUS, defRadius);
        outlineChoice = (int) Settings.getLong(Settings.CARDS_OUTLINE, CardLook.OUTLINE_ACCENT);
        opacityPercent = (int) Settings.getLong(Settings.CARDS_OPACITY, CardLook.DEFAULT_OPACITY);

        update(radiusDp, outlineChoice, opacityPercent);
    }

    public void update(int radiusDp, int outlineChoice, int opacityPercent) {
        this.radiusDp = radiusDp;
        this.outlineChoice = outlineChoice;
        this.opacityPercent = opacityPercent;
        cardView.applyLook(radiusDp, outlineChoice, opacityPercent);
    }

    private static final class MiniTrackCard extends FrameLayout {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final ImageView coverView;
        private final TextView titleView;
        private final TextView artistView;
        private final ImageView playIcon;
        private float cornerRadiusPx;
        private boolean hasStroke;

        MiniTrackCard(Context context) {
            super(context);
            setWillNotDraw(false);

            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(Dimens.dp(context, 1.2f));

            int pad = Dimens.dp(context, 10);
            setPadding(pad, pad, pad, pad);

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            coverView = new ImageView(context);
            android.graphics.Bitmap cached = NotificationArtwork.getActiveArtwork();
            if (cached != null && !cached.isRecycled()) {
                coverView.setImageBitmap(cached);
            } else {
                int special = RiSoundTheme.palette(context, "special");
                int primary = RiSoundTheme.palette(context, "primary");
                GradientDrawable coverBg = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{primary != 0 ? primary : 0xFF2B3A4A, special != 0 ? special : 0xFF4C7BFE}
                );
                coverView.setBackground(coverBg);
            }
            coverView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            int coverSize = Dimens.dp(context, 50);
            LinearLayout.LayoutParams coverLp = new LinearLayout.LayoutParams(coverSize, coverSize);
            row.addView(coverView, coverLp);

            LinearLayout textCol = new LinearLayout(context);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textLp.leftMargin = Dimens.dp(context, 12);
            textLp.rightMargin = Dimens.dp(context, 8);

            titleView = new TextView(context);
            titleView.setText("LAZZY2WICE - тело из стали");
            titleView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            titleView.setTextColor(0xFFFFFFFF);
            titleView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            titleView.setSingleLine(true);
            titleView.setMaxLines(1);
            titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            textCol.addView(titleView);

            artistView = new TextView(context);
            artistView.setText("violence • 02:27");
            artistView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
            artistView.setTextColor(0xAAFFFFFF);
            artistView.setSingleLine(true);
            artistView.setMaxLines(1);
            artistView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            textCol.addView(artistView);

            row.addView(textCol, textLp);

            playIcon = new ImageView(context);
            int accent = RiSoundTheme.palette(context, "special");
            playIcon.setColorFilter(accent != 0 ? accent : 0xFF4C7BFE);
            GradientDrawable playBg = new GradientDrawable();
            playBg.setShape(GradientDrawable.OVAL);
            playBg.setColor(0x22FFFFFF);
            playIcon.setBackground(playBg);
            int btnSize = Dimens.dp(context, 34);
            int btnPad = Dimens.dp(context, 8);
            playIcon.setPadding(btnPad, btnPad, btnPad, btnPad);
            playIcon.setImageResource(android.R.drawable.ic_media_play);
            row.addView(playIcon, new LinearLayout.LayoutParams(btnSize, btnSize));

            addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        void applyLook(int radiusDp, int outlineChoice, int opacityPercent) {
            Context ctx = getContext();
            float density = ctx.getResources().getDisplayMetrics().density;
            cornerRadiusPx = radiusDp * density;

            int surface = RiSoundTheme.palette(ctx, "surface");
            if (surface == 0) surface = 0xFF18181D;
            int special = RiSoundTheme.palette(ctx, "special");
            int primary = RiSoundTheme.palette(ctx, "primary");

            int alpha = Math.max(0, Math.min(255, Math.round(255 * (opacityPercent / 100f))));
            fillPaint.setColor((surface & 0x00FFFFFF) | (alpha << 24));

            boolean cardsEnabled = BoolSettings.CARDS_ENABLED.get();
            if (cardsEnabled && outlineChoice != CardLook.OUTLINE_NONE) {
                hasStroke = true;
                int strokeColor = outlineChoice == CardLook.OUTLINE_PLAIN
                        ? Colors.withAlpha(primary, 0x44)
                        : Colors.withAlpha(special, 0x88);
                strokePaint.setColor(strokeColor);
            } else {
                hasStroke = false;
            }

            // Outline clipping for artwork
            coverView.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    float density = view.getResources().getDisplayMetrics().density;
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Math.min(cornerRadiusPx, 13f * density));
                }
            });
            coverView.setClipToOutline(true);

            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            bounds.set(0, 0, getWidth(), getHeight());
            canvas.drawRoundRect(bounds, cornerRadiusPx, cornerRadiusPx, fillPaint);
            if (hasStroke) {
                float half = strokePaint.getStrokeWidth() / 2f;
                bounds.inset(half, half);
                canvas.drawRoundRect(bounds, Math.max(0, cornerRadiusPx - half), Math.max(0, cornerRadiusPx - half), strokePaint);
            }
            super.onDraw(canvas);
        }
    }
}
