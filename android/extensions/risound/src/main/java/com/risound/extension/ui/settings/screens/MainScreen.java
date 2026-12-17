package com.risound.extension.ui.settings.screens;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.ui.wallpaper.WallpaperStore;
import com.risound.extension.ui.settings.framework.CardSurface;
import com.risound.extension.ui.settings.framework.ScrollingScreen;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsIcons;
import com.risound.extension.ui.settings.framework.SettingsLayout;
import com.risound.extension.ui.settings.framework.SettingsScreens;
import com.risound.extension.ui.settings.framework.SettingsSearch;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.framework.WhatsNewDialog;

/** The main screen: the search and the sections in groups, each section opens as its own screen. */
public final class MainScreen extends ScrollingScreen {
    private final List<SectionScreen> sections;
    private final SettingsSearch search;

    public MainScreen(SettingsUi ui) {
        super(ui);
        sections = SettingsScreens.sections(ui);
        search = new SettingsSearch(ui, this::addSectionRows, sections);
    }

    @Override
    public View create() {
        LinearLayout[] holder = new LinearLayout[1];
        LinearLayout root = createScreen(holder);
        LinearLayout list = holder[0];
        // A theme may light the top of the main screen with its colour, fading into the background.
        int glow = ui.decor.glowColor();
        if (glow != 0) {
            GradientDrawable fade = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    // Over a wallpaper the glow fades into the picture, not into a slab of the surface colour.
                    new int[]{glow, WallpaperStore.isActive() ? ui.themeColor("themeColorSurface") & 0x00FFFFFF : ui.themeColor("themeColorSurface")});
            LayerDrawable background = new LayerDrawable(
                    new Drawable[]{ui.screenBackground(), fade});
            background.setLayerHeight(1, ui.dp(280));
            background.setLayerGravity(1, Gravity.TOP);
            root.setBackground(background);
        }
        list.addView(search.createHeader(createTitle("RiSound", true)));
        list.addView(search.sections());
        list.addView(search.results());
        addSectionRows(search.sections());
        WhatsNewDialog.showIfUpdated(activity);
        return root;
    }

    /**
     * The section rows in groups under accent headings (see {@link SettingsLayout}). A section that has a row but is
     * in no group goes into the last one.
     */
    private void addSectionRows(LinearLayout list) {
        Map<String, SectionScreen> byId = new LinkedHashMap<>();
        for (SectionScreen section : sections) if (section.description() != null) byId.put(section.id(), section);

        // Top 2x2 Bento grid with the 4 primary hubs
        list.addView(createBentoGrid(byId));

        List<SettingsLayout.Group> groups = SettingsLayout.groups();
        for (int i = 0; i < groups.size(); i++) {
            SettingsLayout.Group group = groups.get(i);
            String heading = group.heading();
            if (heading != null) list.addView(ui.createSubHeading(heading));
            else list.addView(ui.createGroupBreak());
            for (String id : group.sectionIds) {
                SectionScreen section = byId.remove(id);
                if (section != null) list.addView(ui.createSectionRow(section));
            }
            if (i == groups.size() - 1) {
                for (SectionScreen left : byId.values()) list.addView(ui.createSectionRow(left));
            }
        }
    }

    private View createBentoGrid(Map<String, SectionScreen> byId) {
        LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        int marginH = ui.dimen("spacing_m");
        grid.setPadding(marginH, ui.dp(4), marginH, ui.dp(8));

        LinearLayout row1 = new LinearLayout(activity);
        row1.setOrientation(LinearLayout.HORIZONTAL);

        SectionScreen appearance = byId.remove(AppearanceScreen.ID);
        SectionScreen playback = byId.remove(PlaybackScreen.ID);
        row1.addView(createBentoTile(AppearanceScreen.ID, appearance, com.risound.extension.system.shared.text.Lang.text("Оформление", "Appearance"),
                com.risound.extension.system.shared.text.Lang.text("Темы, акценты, стиль", "Themes, Monet, style"), "appearance"));
        View div1 = new View(activity);
        row1.addView(div1, new LinearLayout.LayoutParams(ui.dp(8), 1));
        row1.addView(createBentoTile(PlaybackScreen.ID, playback, com.risound.extension.system.shared.text.Lang.text("Плеер и звук", "Player & Sound"),
                com.risound.extension.system.shared.text.Lang.text("Эквалайзер, таймер, DSP", "Equalizer, timer, DSP"), "playback"));

        grid.addView(row1);

        View rowDiv = new View(activity);
        grid.addView(rowDiv, new LinearLayout.LayoutParams(1, ui.dp(8)));

        LinearLayout row2 = new LinearLayout(activity);
        row2.setOrientation(LinearLayout.HORIZONTAL);

        SectionScreen wave = byId.remove(WaveScreen.ID);
        SectionScreen widget = byId.remove(WidgetSettingsScreen.ID);
        row2.addView(createBentoTile(WaveScreen.ID, wave, com.risound.extension.system.shared.text.Lang.text("Моя волна", "My Wave"),
                com.risound.extension.system.shared.text.Lang.text("Поток, дедупликация", "Stream, deduplication"), "mix"));
        View div2 = new View(activity);
        row2.addView(div2, new LinearLayout.LayoutParams(ui.dp(8), 1));
        row2.addView(createBentoTile(WidgetSettingsScreen.ID, widget, com.risound.extension.system.shared.text.Lang.text("Виджеты", "Widgets"),
                com.risound.extension.system.shared.text.Lang.text("Рабочий стол 1×2..2×4", "Desktop 1×2..2×4"), "widget"));

        grid.addView(row2);
        return grid;
    }

    private View createBentoTile(String fallbackId, SectionScreen section, String title, String subtitle, String iconKey) {
        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tile.setMinimumHeight(ui.dp(96));
        tile.setPadding(ui.dp(DesignTokens.CARD_PADDING), ui.dp(DesignTokens.ROW_VERTICAL),
                ui.dp(DesignTokens.CARD_PADDING), ui.dp(DesignTokens.ROW_VERTICAL));
        tile.setClickable(true);
        tile.setFocusable(true);

        int accent = ui.accent();
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(ui.cardRadius());
        tile.setBackground(new RippleDrawable(
                android.content.res.ColorStateList.valueOf(com.risound.extension.system.shared.ui.Colors.withAlpha(accent, 0x1F)),
                new CardSurface(ui), mask));
        DesignTokens.press(tile);

        // Top icon row
        LinearLayout topRow = new LinearLayout(activity);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        android.widget.ImageView icon = new android.widget.ImageView(activity);
        Drawable d = SettingsIcons.icon(activity, iconKey);
        if (d != null) icon.setImageDrawable(d);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(ui.dp(10));
        badgeBg.setColor(com.risound.extension.system.shared.ui.Colors.withAlpha(accent, 0x2E));
        icon.setBackground(badgeBg);
        int iconPad = ui.dp(7);
        icon.setPadding(iconPad, iconPad, iconPad, iconPad);
        icon.setColorFilter(accent);
        topRow.addView(icon, new LinearLayout.LayoutParams(ui.dp(32), ui.dp(32)));

        View spacer = new View(activity);
        topRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        android.widget.TextView chevron = new android.widget.TextView(activity);
        chevron.setText("›");
        chevron.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, DesignTokens.TYPE_ROW_TITLE);
        chevron.setTextColor(ui.themeColor("themeColorSecondary"));
        topRow.addView(chevron);

        tile.addView(topRow);

        // Title
        android.widget.TextView titleView = new android.widget.TextView(activity);
        titleView.setText(section != null ? section.title() : title);
        DesignTokens.rowTitle(titleView);
        titleView.setTextColor(ui.themeColor("themeColorPrimary"));
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setPadding(0, ui.dp(6), 0, 0);
        tile.addView(titleView);

        // Subtitle
        android.widget.TextView subView = new android.widget.TextView(activity);
        subView.setText(subtitle);
        DesignTokens.caption(subView, ui.secondary());
        subView.setSingleLine(true);
        subView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tile.addView(subView);

        final String targetId = section != null ? section.id() : fallbackId;
        tile.setOnClickListener(v -> activity.startActivity(ui.screenIntent(targetId)));
        return tile;
    }

    @Override
    public boolean onBackPressed() {
        return search.closeIfOpen();
    }
}
