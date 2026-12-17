package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.ui.branding.AppIcons;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.AppIconScreen;

/**
 * Live interactive preview card for {@link AppIconScreen}.
 * Renders a realistic Samsung One UI desktop grid showing the currently active RiSound
 * app icon among standard launcher icons on a stylized wallpaper.
 */
public final class AppIconPreviewCard extends FrameLayout {
    private final SettingsUi ui;
    private final ImageView risoundIconView;
    private final TextView risoundLabel;

    public AppIconPreviewCard(Context context, SettingsUi ui, String initialIconId) {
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
        if (accent == 0) accent = 0xFF4C7BFE;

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
        badge.setText(text("ПРЕДПРОСМОТР РАБОЧЕГО СТОЛА", "HOME SCREEN LIVE PREVIEW"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        rootCol.addView(badge);

        TextView sub = new TextView(context);
        sub.setText(text("Внешний вид ярлыка на рабочем столе One UI", "Shortcut look on the One UI home screen"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(0x99FFFFFF);
        sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
        rootCol.addView(sub);

        // Mock Home Screen Desktop View
        FrameLayout desktopView = new FrameLayout(context);
        GradientDrawable desktopBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF181E2C, 0xFF0E1118});
        desktopBg.setCornerRadius(ui.dp(16));
        desktopBg.setStroke(ui.dp(1), 0x22FFFFFF);
        desktopView.setBackground(desktopBg);
        desktopView.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(14));

        LinearLayout desktopLayout = new LinearLayout(context);
        desktopLayout.setOrientation(LinearLayout.VERTICAL);

        // Mock Search Bar
        LinearLayout searchBar = new LinearLayout(context);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(0x33FFFFFF);
        searchBg.setCornerRadius(ui.dp(18));
        searchBar.setBackground(searchBg);
        searchBar.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));

        TextView searchHint = new TextView(context);
        searchHint.setText(text("Поиск приложений и виджетов…", "Search apps & widgets…"));
        searchHint.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        searchHint.setTextColor(0x77FFFFFF);
        searchBar.addView(searchHint);

        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.bottomMargin = ui.dp(16);
        desktopLayout.addView(searchBar, searchLp);

        // Mock App Icon Grid (4 columns)
        LinearLayout iconsRow = new LinearLayout(context);
        iconsRow.setOrientation(LinearLayout.HORIZONTAL);
        iconsRow.setGravity(Gravity.CENTER);

        // 1. Phone
        iconsRow.addView(createMockIcon(context, 0xFF2ECC71, "P", text("Телефон", "Phone")));
        // 2. Messages
        iconsRow.addView(createMockIcon(context, 0xFF3498DB, "M", text("Сообщения", "Messages")));

        // 3. RiSound (Target!)
        LinearLayout risoundCol = new LinearLayout(context);
        risoundCol.setOrientation(LinearLayout.VERTICAL);
        risoundCol.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams risoundLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        risoundCol.setLayoutParams(risoundLp);

        FrameLayout iconFrame = new FrameLayout(context);
        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(ui.dp(50), ui.dp(50));
        frameLp.gravity = Gravity.CENTER_HORIZONTAL;
        iconFrame.setLayoutParams(frameLp);

        // Accent glow ring behind RiSound icon
        GradientDrawable glowBg = new GradientDrawable();
        glowBg.setShape(GradientDrawable.RECTANGLE);
        glowBg.setCornerRadius(ui.dp(16));
        glowBg.setColor(0x00000000);
        glowBg.setStroke(ui.dp(2), accent);
        iconFrame.setBackground(glowBg);
        iconFrame.setPadding(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2));

        risoundIconView = new ImageView(context);
        risoundIconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iconFrame.addView(risoundIconView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        risoundCol.addView(iconFrame);

        risoundLabel = new TextView(context);
        risoundLabel.setText("RiSound");
        risoundLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        risoundLabel.setTextColor(0xFFFFFFFF);
        risoundLabel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        risoundLabel.setGravity(Gravity.CENTER);
        risoundLabel.setPadding(0, ui.dp(4), 0, 0);
        risoundCol.addView(risoundLabel);

        iconsRow.addView(risoundCol);

        // 4. Camera
        iconsRow.addView(createMockIcon(context, 0xFFE74C3C, "C", text("Камера", "Camera")));

        desktopLayout.addView(iconsRow);
        desktopView.addView(desktopLayout);
        rootCol.addView(desktopView);

        addView(rootCol);

        updateIcon(initialIconId);
    }

    private View createMockIcon(Context context, int color, String letter, String label) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        col.setLayoutParams(lp);

        TextView icon = new TextView(context);
        icon.setGravity(Gravity.CENTER);
        icon.setText(letter);
        icon.setTextColor(0xFFFFFFFF);
        icon.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        icon.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 17);

        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setShape(GradientDrawable.RECTANGLE);
        iconBg.setCornerRadius(ui.dp(14));
        iconBg.setColor(color);
        icon.setBackground(iconBg);

        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(ui.dp(46), ui.dp(46));
        iconLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(icon, iconLp);

        TextView lbl = new TextView(context);
        lbl.setText(label);
        lbl.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        lbl.setTextColor(0xCCFFFFFF);
        lbl.setGravity(Gravity.CENTER);
        lbl.setPadding(0, ui.dp(4), 0, 0);
        col.addView(lbl);

        return col;
    }

    public void updateIcon(String iconId) {
        try {
            Drawable drawable = AppIcons.drawable(getContext(), iconId);
            if (drawable != null) {
                risoundIconView.setImageDrawable(drawable);
            }
        } catch (Throwable ignored) {
        }
    }
}
