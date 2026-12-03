package com.risound.extension.ui.settings;

import static com.risound.extension.system.shared.Lang.text;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.risound.extension.ui.navbar.TabKind;
import com.risound.extension.system.shared.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * Live interactive preview card for {@link BottomBarScreen}.
 * Renders an active bottom navigation bar mockup with dynamically appearing/disappearing
 * tabs, active tab pill indicators, and theme accent highlights.
 */
public final class NavbarPreviewCard extends FrameLayout {
    private final SettingsUi ui;
    private final LinearLayout barContainer;
    private int selectedTabIndex = 0;

    private static final class NavItem {
        final String id;
        final String label;
        final String iconGlyph;
        final boolean visible;

        NavItem(String id, String label, String iconGlyph, boolean visible) {
            this.id = id;
            this.label = label;
            this.iconGlyph = iconGlyph;
            this.visible = visible;
        }
    }

    public NavbarPreviewCard(Context context, SettingsUi ui) {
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
        badge.setText(text("ПРЕДПРОСМОТР НАВБАРА", "NAVBAR LIVE PREVIEW"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        rootCol.addView(badge);

        TextView sub = new TextView(context);
        sub.setText(text("Интерактивный макет нижней панели вкладок", "Interactive bottom tab bar mockup"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(0x99FFFFFF);
        sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
        rootCol.addView(sub);

        // Frame representing phone bottom viewport
        FrameLayout viewport = new FrameLayout(context);
        GradientDrawable viewportBg = new GradientDrawable();
        viewportBg.setColor(0xFF0F1014);
        viewportBg.setCornerRadius(ui.dp(16));
        viewportBg.setStroke(ui.dp(1), 0x22FFFFFF);
        viewport.setBackground(viewportBg);
        viewport.setPadding(ui.dp(8), ui.dp(14), ui.dp(8), ui.dp(10));

        barContainer = new LinearLayout(context);
        barContainer.setOrientation(LinearLayout.HORIZONTAL);
        barContainer.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(0xFF1E2028);
        barBg.setCornerRadius(ui.dp(24));
        barBg.setStroke(ui.dp(1), 0x1AFFFFFF);
        barContainer.setBackground(barBg);
        barContainer.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6));

        viewport.addView(barContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        rootCol.addView(viewport);
        addView(rootCol);

        refresh();
    }

    public void refresh() {
        Context context = getContext();
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = 0xFF4C7BFE;

        List<NavItem> items = new ArrayList<>();
        if (!TabKind.HOME.hiddenSetting().get()) {
            items.add(new NavItem("home", text("Главная", "Home"), "", true));
        }
        if (!BoolSettings.HIDE_TAB_WAVE.get()) {
            items.add(new NavItem("wave", text("Волна", "Wave"), "", true));
        }
        if (!TabKind.FEED.hiddenSetting().get()) {
            items.add(new NavItem("feed", text("Лента", "Feed"), "", true));
        }
        if (!TabKind.SEARCH.hiddenSetting().get()) {
            items.add(new NavItem("search", text("Поиск", "Search"), "", true));
        }
        // Library is always shown
        items.add(new NavItem("library", text("Библиотека", "Library"), "", true));

        if (!BoolSettings.HIDE_UPGRADE_TAB.get()) {
            items.add(new NavItem("upgrade", text("Upgrade", "Upgrade"), "", true));
        }

        if (selectedTabIndex >= items.size()) {
            selectedTabIndex = Math.max(0, items.size() - 1);
        }

        barContainer.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            NavItem item = items.get(i);
            boolean isSelected = (i == selectedTabIndex);

            LinearLayout tabView = new LinearLayout(context);
            tabView.setOrientation(LinearLayout.VERTICAL);
            tabView.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tabView.setLayoutParams(tabLp);
            tabView.setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(4));

            FrameLayout iconContainer = new FrameLayout(context);
            LinearLayout.LayoutParams iconContainerLp = new LinearLayout.LayoutParams(
                    ui.dp(36), ui.dp(24));
            iconContainerLp.gravity = Gravity.CENTER_HORIZONTAL;
            iconContainer.setLayoutParams(iconContainerLp);

            if (isSelected) {
                GradientDrawable activePill = new GradientDrawable();
                activePill.setShape(GradientDrawable.RECTANGLE);
                activePill.setCornerRadius(ui.dp(12));
                activePill.setColor(accent != 0 ? (accent & 0x4DFFFFFF) : 0x334C7BFE);
                iconContainer.setBackground(activePill);
            }

            ImageView iconView = new ImageView(context);
            android.graphics.drawable.Drawable d = SettingsIcons.icon(context, item.id);
            if (d != null) {
                iconView.setImageDrawable(d);
            }
            int iconColor = isSelected ? (accent != 0 ? accent : 0xFFFFFFFF) : 0x88FFFFFF;
            iconView.setColorFilter(iconColor);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(ui.dp(16), ui.dp(16), Gravity.CENTER);
            iconContainer.addView(iconView, iconLp);

            tabView.addView(iconContainer);

            TextView labelView = new TextView(context);
            labelView.setText(item.label);
            labelView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
            labelView.setTextColor(isSelected ? (accent != 0 ? accent : 0xFFFFFFFF) : 0x88FFFFFF);
            if (isSelected) {
                labelView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            }
            labelView.setGravity(Gravity.CENTER);
            labelView.setSingleLine(true);
            tabView.addView(labelView);

            tabView.setOnClickListener(v -> {
                selectedTabIndex = index;
                refresh();
            });

            barContainer.addView(tabView);
        }
    }
}
