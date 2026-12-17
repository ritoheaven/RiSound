package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.AppResources;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.PlaybackScreen;

/**
 * Live interactive preview bar for {@link PlaybackScreen}.
 * Renders the bottom secondary player controls row:
 * Dislike, Speed/DSP pill, Shuffle, and 3-mode Repeat with borderless or outlined style.
 */
public final class PlayerButtonsPreviewBar extends FrameLayout {
    private final SettingsUi ui;
    private final FrameLayout slotDislike;
    private final FrameLayout slotSpeed;
    private final FrameLayout slotShuffle;
    private final FrameLayout slotRepeat;
    private final View dislikeButtonView;
    private final View speedButtonView;
    private final View shuffleButtonView;
    private final View repeatButtonView;
    private final View[] allButtons;
    private final int accent;

    public PlayerButtonsPreviewBar(Context context, SettingsUi ui) {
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
        int acc = RiSoundTheme.palette(context, "special");
        if (acc == 0) acc = 0xFF4C7BFE;
        this.accent = acc;

        GradientDrawable containerBg = new GradientDrawable();
        containerBg.setShape(GradientDrawable.RECTANGLE);
        containerBg.setColor(surface);
        containerBg.setCornerRadius(Dimens.dp(context, 20));
        containerBg.setStroke(Dimens.dp(context, 1), accent != 0 ? (accent & 0x33FFFFFF) : 0x22FFFFFF);
        setBackground(containerBg);
        setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16));

        LinearLayout rootCol = new LinearLayout(context);
        rootCol.setOrientation(LinearLayout.VERTICAL);

        // Header badge
        TextView badge = new TextView(context);
        badge.setText(text("ПРЕДПРОСМОТР КНОПОК ПЛЕЕРА", "PLAYER CONTROLS PREVIEW"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        rootCol.addView(badge);

        TextView sub = new TextView(context);
        sub.setText(text("Нижняя строка действий: Дизлайк, Скорость/DSP, Перемешивание, Повтор",
                "Bottom action row: Dislike, Speed/DSP, Shuffle, Repeat"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(DesignTokens.inkMuted(context, 0x99FFFFFF));
        sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
        rootCol.addView(sub);

        // Controls bar preview (strictly matching Now Playing geometry)
        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(40)));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(0xFF0F1014);
        barBg.setCornerRadius(ui.dp(14));
        barBg.setStroke(ui.dp(1), 0x22FFFFFF);
        bar.setBackground(barBg);
        bar.setPadding(ui.dp(24), 0, ui.dp(24), 0);

        // 1. Dislike slot
        slotDislike = new FrameLayout(context);
        slotDislike.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));
        dislikeButtonView = createDrawableButton(context, "risound_dislike", 0x88FFFFFF);
        slotDislike.addView(dislikeButtonView);
        bar.addView(slotDislike);

        // 2. Speed button slot (1.0x pill)
        slotSpeed = new FrameLayout(context);
        slotSpeed.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));
        speedButtonView = createSpeedPill(context, accent);
        slotSpeed.addView(speedButtonView);
        bar.addView(slotSpeed);

        // 3. Shuffle slot
        slotShuffle = new FrameLayout(context);
        slotShuffle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));
        shuffleButtonView = createDrawableButton(context, "risound_play_mode_shuffle", accent);
        slotShuffle.addView(shuffleButtonView);
        bar.addView(slotShuffle);

        // 4. Repeat slot (3-state)
        slotRepeat = new FrameLayout(context);
        slotRepeat.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));
        repeatButtonView = createDrawableButton(context, "risound_play_mode_repeat_all", accent);
        slotRepeat.addView(repeatButtonView);
        bar.addView(slotRepeat);

        allButtons = new View[]{dislikeButtonView, speedButtonView, shuffleButtonView, repeatButtonView};

        rootCol.addView(bar);
        addView(rootCol);

        update(
                BoolSettings.PLAYER_SHOW_SPEED_BUTTON.get(),
                BoolSettings.PLAYER_SHOW_SHUFFLE_BUTTON.get(),
                BoolSettings.PLAYER_DISLIKE_BUTTON.get(),
                BoolSettings.PLAYER_REPEAT_BUTTON.get(),
                BoolSettings.PLAYER_BUTTON_OUTLINE.get()
        );
    }

    private View createSpeedPill(Context context, int accent) {
        TextView tv = new TextView(context);
        tv.setText("1.0×");
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setTextColor(accent != 0 ? accent : 0xFF4C7BFE);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(ui.dp(10), 0, ui.dp(10), 0);
        tv.setMinimumWidth(ui.dp(48));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ui.dp(28), Gravity.CENTER);
        tv.setLayoutParams(lp);
        return tv;
    }

    private View createDrawableButton(Context context, String resName, int tint) {
        ImageView iv = new ImageView(context);
        int resId = AppResources.identifier(context, resName, "drawable");
        if (resId != 0) {
            iv.setImageResource(resId);
        }
        if (tint != 0) {
            iv.setColorFilter(tint);
        }
        int size = ui.dp(36);
        int pad = ui.dp(7);
        iv.setPadding(pad, pad, pad, pad);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
        iv.setLayoutParams(lp);
        return iv;
    }

    public void update(boolean showSpeed, boolean showShuffle, boolean showDislike, boolean showRepeat, boolean outlined) {
        if (slotSpeed != null) slotSpeed.setVisibility(showSpeed ? View.VISIBLE : View.GONE);
        if (speedButtonView != null) speedButtonView.setVisibility(showSpeed ? View.VISIBLE : View.GONE);

        if (slotShuffle != null) slotShuffle.setVisibility(showShuffle ? View.VISIBLE : View.GONE);
        if (shuffleButtonView != null) shuffleButtonView.setVisibility(showShuffle ? View.VISIBLE : View.GONE);

        if (slotDislike != null) slotDislike.setVisibility(showDislike ? View.VISIBLE : View.GONE);
        if (dislikeButtonView != null) dislikeButtonView.setVisibility(showDislike ? View.VISIBLE : View.GONE);

        if (slotRepeat != null) slotRepeat.setVisibility(showRepeat ? View.VISIBLE : View.GONE);
        if (repeatButtonView != null) repeatButtonView.setVisibility(showRepeat ? View.VISIBLE : View.GONE);

        for (View btn : allButtons) {
            if (btn == null) continue;
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(ui.dp(18));
            if (outlined) {
                bg.setColor(0x15FFFFFF);
                bg.setStroke(ui.dp(1), (accent & 0x55FFFFFF));
            } else {
                bg.setColor(0x0CFFFFFF);
                bg.setStroke(0, 0);
            }
            btn.setBackground(bg);
        }
    }
}
