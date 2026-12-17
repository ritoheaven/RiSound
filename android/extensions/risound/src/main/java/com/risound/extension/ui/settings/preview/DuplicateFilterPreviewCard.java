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

import com.risound.extension.system.shared.ui.Colors;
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
public final class DuplicateFilterPreviewCard extends PreviewCard {
    private final TextView statusBadge;
    private final LinearLayout afterSection;

    public DuplicateFilterPreviewCard(Context context, SettingsUi ui) {
        super(context, ui, text("ФИЛЬТР ДУБЛИКАТОВ И РЕКОМЕНДАЦИЙ", "DUPLICATE & RECOMMENDATIONS FILTER"),
                text("Склейка одинаковых перезаливов и скрытие заблокированных треков",
                        "Deduplicating re-uploads & hiding disliked tracks"));

        statusBadge = label("", 10, secondary);
        statusBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        statusBadge.setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2));
        header.addView(statusBadge);

        // Comparison Box
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(tile);
        boxBg.setCornerRadius(ui.dp(14));
        boxBg.setStroke(ui.dp(1), Colors.withAlpha(primary, 0x22));
        box.setBackground(boxBg);
        box.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));

        // Before section
        TextView beforeHeader = new TextView(context);
        beforeHeader.setText(text("ОБЫЧНАЯ ЛЕНТА SOUNDCLOUD (3 трека):", "RAW SOUNDCLOUD FEED (3 tracks):"));
        beforeHeader.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        beforeHeader.setTextColor(Colors.withAlpha(primary, 0x88));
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
        content.addView(box);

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
        icBg.setColor(Colors.withAlpha(tint, 0x22));
        icBg.setCornerRadius(ui.dp(4));
        ic.setBackground(icBg);
        ic.setPadding(ui.dp(4), ui.dp(1), ui.dp(4), ui.dp(1));
        row.addView(ic);

        TextView t = new TextView(getContext());
        t.setText(title);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTextColor(Colors.withAlpha(primary, 0xDD));
        t.setPadding(ui.dp(6), 0, 0, 0);
        t.setSingleLine(true);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView b = new TextView(getContext());
        b.setText(badgeText);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
        b.setTextColor(tint);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Colors.withAlpha(tint != 0 ? tint : primary, 0x26));
        bg.setCornerRadius(ui.dp(4));
        b.setBackground(bg);
        b.setPadding(ui.dp(6), ui.dp(1), ui.dp(6), ui.dp(1));
        row.addView(b);

        return row;
    }

    public void refresh(boolean enabled) {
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
            statusBadge.setTextColor(Colors.withAlpha(primary, 0x88));
            GradientDrawable tagBg = new GradientDrawable();
            tagBg.setColor(Colors.withAlpha(primary, 0x22));
            tagBg.setCornerRadius(ui.dp(6));
            statusBadge.setBackground(tagBg);
            afterSection.setVisibility(View.GONE);
        }
    }
}
