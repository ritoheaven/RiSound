package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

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

import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.settings.framework.SettingsIcons;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.MusicScreen;

/**
 * Live interactive preview card for {@link MusicScreen}.
 * Renders a visual architecture diagram and mockup of local imported tracks,
 * the "Imported" playlist tile, and local quality/source badges.
 */
public final class MusicImportPreviewCard extends FrameLayout {
    private final SettingsUi ui;

    public MusicImportPreviewCard(Context context, SettingsUi ui) {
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
        badge.setText(text("СХЕМА ИНТЕГРАЦИИ ЛОКАЛЬНОЙ МУЗЫКИ", "LOCAL MUSIC INTEGRATION"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        rootCol.addView(badge);

        TextView sub = new TextView(context);
        sub.setText(text("Файлы с телефона встраиваются в библиотеку SoundCloud как родные треки",
                "Phone audio files integrate into the SoundCloud library as native tracks"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(0x99FFFFFF);
        sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
        rootCol.addView(sub);

        // Mock Playlist Tile
        LinearLayout playlistTile = new LinearLayout(context);
        playlistTile.setOrientation(LinearLayout.HORIZONTAL);
        playlistTile.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable tileBg = new GradientDrawable();
        tileBg.setColor(0xFF0F1014);
        tileBg.setCornerRadius(ui.dp(14));
        tileBg.setStroke(ui.dp(1), 0x22FFFFFF);
        playlistTile.setBackground(tileBg);
        playlistTile.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10));

        // Cover box
        TextView coverView = new TextView(context);
        coverView.setText("R");
        coverView.setTextColor(0xFFFFFFFF);
        coverView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        coverView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18);
        coverView.setGravity(Gravity.CENTER);
        GradientDrawable coverBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{accent, 0xFF3F51B5});
        coverBg.setCornerRadius(ui.dp(10));
        coverView.setBackground(coverBg);
        playlistTile.addView(coverView, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));

        LinearLayout plInfo = new LinearLayout(context);
        plInfo.setOrientation(LinearLayout.VERTICAL);
        plInfo.setPadding(ui.dp(12), 0, 0, 0);
        LinearLayout.LayoutParams plInfoLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        plInfo.setLayoutParams(plInfoLp);

        TextView plTitle = new TextView(context);
        plTitle.setText(text("Импортированные", "Imported"));
        plTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        plTitle.setTextColor(0xFFFFFFFF);
        plTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        plInfo.addView(plTitle);

        TextView plSub = new TextView(context);
        plSub.setText(text("Приватный плейлист • Только на этом телефоне", "Private playlist • On this device only"));
        plSub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        plSub.setTextColor(0x88FFFFFF);
        plInfo.addView(plSub);

        playlistTile.addView(plInfo);

        TextView syncBadge = new TextView(context);
        syncBadge.setText(text("СИНХР", "SYNC"));
        syncBadge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
        syncBadge.setTextColor(accent);
        syncBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable syncBg = new GradientDrawable();
        syncBg.setColor(accent != 0 ? (accent & 0x33FFFFFF) : 0x224C7BFE);
        syncBg.setCornerRadius(ui.dp(6));
        syncBadge.setBackground(syncBg);
        syncBadge.setPadding(ui.dp(6), ui.dp(2), ui.dp(6), ui.dp(2));
        playlistTile.addView(syncBadge);

        rootCol.addView(playlistTile);

        // Sample Track Row
        LinearLayout trackRow = new LinearLayout(context);
        trackRow.setOrientation(LinearLayout.HORIZONTAL);
        trackRow.setGravity(Gravity.CENTER_VERTICAL);
        trackRow.setPadding(ui.dp(8), ui.dp(10), ui.dp(8), 0);

        ImageView noteIcon = new ImageView(context);
        noteIcon.setImageDrawable(SettingsIcons.icon(context, "music"));
        if (accent != 0) noteIcon.setColorFilter(accent);
        trackRow.addView(noteIcon, new LinearLayout.LayoutParams(ui.dp(18), ui.dp(18)));

        LinearLayout trackInfo = new LinearLayout(context);
        trackInfo.setOrientation(LinearLayout.VERTICAL);
        trackInfo.setPadding(ui.dp(8), 0, 0, 0);
        LinearLayout.LayoutParams trackInfoLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        trackInfo.setLayoutParams(trackInfoLp);

        TextView trackTitle = new TextView(context);
        trackTitle.setText("Favorite Track.flac");
        trackTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        trackTitle.setTextColor(0xEEFFFFFF);
        trackInfo.addView(trackTitle);

        LinearLayout badgesRow = new LinearLayout(context);
        badgesRow.setOrientation(LinearLayout.HORIZONTAL);
        badgesRow.setPadding(0, ui.dp(2), 0, 0);

        badgesRow.addView(createPill(context, "FLAC • 24-bit", 0xFFAB47BC));
        View space = new View(context);
        badgesRow.addView(space, new LinearLayout.LayoutParams(ui.dp(4), 1));
        badgesRow.addView(createPill(context, text("ЛОКАЛЬНЫЙ", "LOCAL"), accent));

        trackInfo.addView(badgesRow);
        trackRow.addView(trackInfo);

        ImageView heart = new ImageView(context);
        heart.setImageDrawable(SettingsIcons.icon(context, "widget"));
        if (accent != 0) heart.setColorFilter(accent);
        trackRow.addView(heart, new LinearLayout.LayoutParams(ui.dp(18), ui.dp(18)));

        rootCol.addView(trackRow);

        // Features footer
        TextView footer = new TextView(context);
        footer.setText(text("• Офлайн без интернета   • Поиск по всей библиотеке   • DSP и тексты песен",
                "• Offline ready   • Searchable in library   • Full DSP & lyrics"));
        footer.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        footer.setTextColor(0x77FFFFFF);
        footer.setPadding(ui.dp(8), ui.dp(10), ui.dp(8), 0);
        rootCol.addView(footer);

        addView(rootCol);
    }

    private View createPill(Context context, String label, int color) {
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 8);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setTextColor(color);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color != 0 ? (color & 0x2AFFFFFF) : 0x22FFFFFF);
        bg.setCornerRadius(ui.dp(4));
        tv.setBackground(bg);
        tv.setPadding(ui.dp(4), ui.dp(1), ui.dp(4), ui.dp(1));
        return tv;
    }
}
