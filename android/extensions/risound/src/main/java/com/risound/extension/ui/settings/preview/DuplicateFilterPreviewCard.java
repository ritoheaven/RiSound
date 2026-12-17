package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.RecommendationsScreen;

/**
 * Live interactive comparison preview card for {@link RecommendationsScreen}.
 * Renders a visual "Before vs After" diagram illustrating how track duplicates
 * with (Prod. by) / [Official] tags are unified into one clean release, and
 * disliked tracks are cleanly filtered out.
 */
public final class DuplicateFilterPreviewCard extends FrameLayout {
    private final SettingsUi ui;
    private final TextView statusBadge;
    private final LinearLayout afterSection;

    public DuplicateFilterPreviewCard(Context context, SettingsUi ui) {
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

        // Header row
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView badge = new TextView(context);
        badge.setText(text("ФИЛЬТР ДУБЛИКАТОВ И РЕКОМЕНДАЦИЙ", "DUPLICATE & RECOMMENDATIONS FILTER"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        headerRow.addView(badge, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        statusBadge = new TextView(context);
        statusBadge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        statusBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        statusBadge.setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2));
        headerRow.addView(statusBadge);

        rootCol.addView(headerRow);

        TextView sub = new TextView(context);
        sub.setText(text("Склейка одинаковых перезаливов и скрытие заблокированных треков",
                "Deduplicating re-uploads & hiding disliked tracks"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(0x99FFFFFF);
        sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
        rootCol.addView(sub);

        // Comparison Box
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(0xFF0F1014);
        boxBg.setCornerRadius(ui.dp(14));
        boxBg.setStroke(ui.dp(1), 0x22FFFFFF);
        box.setBackground(boxBg);
        box.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));

        // Before section
        TextView beforeHeader = new TextView(context);
        beforeHeader.setText(text("ОБЫЧНАЯ ЛЕНТА SOUNDCLOUD (3 трека):", "RAW SOUNDCLOUD FEED (3 tracks):"));
        beforeHeader.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        beforeHeader.setTextColor(0x88FFFFFF);
        box.addView(beforeHeader);

        box.addView(createRow("DUP", "LAZZY2WICE - тело из стали (Prod. by...)", 0xFFFFB74D, "02:27"));
        box.addView(createRow("DUP", "LAZZY2WICE - тело из стали [Official]", 0xFFFFB74D, "02:26"));
        box.addView(createRow("BLOCK", "Disliked Artist - Unwanted Song", 0xFFE57373, text("В черном списке", "Disliked")));

        // Divider arrow
        TextView arrow = new TextView(context);
        arrow.setText("↓   " + text("УМНАЯ ДЕДУПЛИКАЦИЯ RISOUND", "SMART RISOUND DEDUPLICATION") + "   ↓");
        arrow.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        arrow.setTextColor(accent);
        arrow.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        arrow.setGravity(Gravity.CENTER);
        arrow.setPadding(0, ui.dp(8), 0, ui.dp(8));
        box.addView(arrow);

        // After section
        afterSection = new LinearLayout(context);
        afterSection.setOrientation(LinearLayout.VERTICAL);

        TextView afterHeader = new TextView(context);
        afterHeader.setText(text("РЕЗУЛЬТАТ RISOUND (1 чистый трек):", "CLEAN RISOUND FEED (1 track):"));
        afterHeader.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        afterHeader.setTextColor(accent);
        afterSection.addView(afterHeader);

        afterSection.addView(createRow("HQ", "LAZZY2WICE - тело из стали", 0xFF81C784, text("1 копия • HQ", "1 copy • HQ")));

        box.addView(afterSection);
        rootCol.addView(box);
        addView(rootCol);

        refresh(BoolSettings.DUPLICATE_FILTER.get());
    }

    private View createRow(String icon, String title, int tint, String badgeText) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ui.dp(3), 0, ui.dp(3));

        TextView ic = new TextView(getContext());
        ic.setText(icon);
        ic.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
        ic.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        ic.setTextColor(tint);
        GradientDrawable icBg = new GradientDrawable();
        icBg.setColor((tint & 0x22FFFFFF));
        icBg.setCornerRadius(ui.dp(4));
        ic.setBackground(icBg);
        ic.setPadding(ui.dp(4), ui.dp(1), ui.dp(4), ui.dp(1));
        row.addView(ic);

        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTextColor(0xDDFFFFFF);
        t.setPadding(ui.dp(6), 0, 0, 0);
        t.setSingleLine(true);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView b = new TextView(getContext());
        b.setText(badgeText);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
        b.setTextColor(tint);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(tint != 0 ? (tint & 0x26FFFFFF) : 0x22FFFFFF);
        bg.setCornerRadius(ui.dp(4));
        b.setBackground(bg);
        b.setPadding(ui.dp(6), ui.dp(1), ui.dp(6), ui.dp(1));
        row.addView(b);

        return row;
    }

    public void refresh(boolean enabled) {
        int accent = RiSoundTheme.palette(getContext(), "special");
        if (accent == 0) accent = 0xFF4C7BFE;

        if (enabled) {
            statusBadge.setText(text("АКТИВЕН", "ACTIVE"));
            statusBadge.setTextColor(0xFF81C784);
            GradientDrawable tagBg = new GradientDrawable();
            tagBg.setColor(0x3381C784);
            tagBg.setCornerRadius(ui.dp(6));
            statusBadge.setBackground(tagBg);
            afterSection.setVisibility(View.VISIBLE);
        } else {
            statusBadge.setText(text("ОТКЛЮЧЕН", "DISABLED"));
            statusBadge.setTextColor(0x88FFFFFF);
            GradientDrawable tagBg = new GradientDrawable();
            tagBg.setColor(0x22FFFFFF);
            tagBg.setCornerRadius(ui.dp(6));
            statusBadge.setBackground(tagBg);
            afterSection.setVisibility(View.GONE);
        }
    }
}
