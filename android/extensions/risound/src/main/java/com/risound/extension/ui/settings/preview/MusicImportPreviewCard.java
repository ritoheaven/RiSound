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

import com.risound.extension.system.shared.ui.Colors;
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
public final class MusicImportPreviewCard extends PreviewCard {
    public MusicImportPreviewCard(Context context, SettingsUi ui) {
        super(context, ui, text("СХЕМА ИНТЕГРАЦИИ ЛОКАЛЬНОЙ МУЗЫКИ", "LOCAL MUSIC INTEGRATION"),
                text("Файлы с телефона встраиваются в библиотеку SoundCloud как родные треки",
                        "Phone audio files integrate into the SoundCloud library as native tracks"));

        // Mock Playlist Tile
        LinearLayout playlistTile = new LinearLayout(context);
        playlistTile.setOrientation(LinearLayout.HORIZONTAL);
        playlistTile.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable tileBg = new GradientDrawable();
        tileBg.setColor(tile);
        tileBg.setCornerRadius(ui.dp(14));
        tileBg.setStroke(ui.dp(1), Colors.withAlpha(primary, 0x22));
        playlistTile.setBackground(tileBg);
        playlistTile.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10));

        // Cover box
        TextView coverView = new TextView(context);
        coverView.setText("R");
        coverView.setTextColor(primary);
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
        plTitle.setTextColor(primary);
        plTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        plInfo.addView(plTitle);

        TextView plSub = new TextView(context);
        plSub.setText(text("Приватный плейлист • Только на этом телефоне", "Private playlist • On this device only"));
        plSub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        plSub.setTextColor(Colors.withAlpha(primary, 0x88));
        plInfo.addView(plSub);

        playlistTile.addView(plInfo);

        TextView syncBadge = new TextView(context);
        syncBadge.setText(text("СИНХР", "SYNC"));
        syncBadge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
        syncBadge.setTextColor(accent);
        syncBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable syncBg = new GradientDrawable();
        syncBg.setColor(Colors.withAlpha(accent, 0x33));
        syncBg.setCornerRadius(ui.dp(6));
        syncBadge.setBackground(syncBg);
        syncBadge.setPadding(ui.dp(6), ui.dp(2), ui.dp(6), ui.dp(2));
        playlistTile.addView(syncBadge);

        content.addView(playlistTile);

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
        trackTitle.setTextColor(Colors.withAlpha(primary, 0xEE));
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

        content.addView(trackRow);

        // Features footer
        TextView footer = new TextView(context);
        footer.setText(text("• Офлайн без интернета   • Поиск по всей библиотеке   • DSP и тексты песен",
                "• Offline ready   • Searchable in library   • Full DSP & lyrics"));
        footer.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        footer.setTextColor(Colors.withAlpha(primary, 0x77));
        footer.setPadding(ui.dp(8), ui.dp(10), ui.dp(8), 0);
        content.addView(footer);

    }

    private View createPill(Context context, String label, int color) {
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 8);
        tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tv.setTextColor(color);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Colors.withAlpha(color != 0 ? color : primary, 0x2A));
        bg.setCornerRadius(ui.dp(4));
        tv.setBackground(bg);
        tv.setPadding(ui.dp(4), ui.dp(1), ui.dp(4), ui.dp(1));
        return tv;
    }
}
