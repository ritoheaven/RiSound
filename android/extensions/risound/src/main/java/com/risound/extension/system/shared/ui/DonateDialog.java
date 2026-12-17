package com.risound.extension.system.shared.ui;

import static com.risound.extension.system.shared.ui.Dimens.dp;
import static com.risound.extension.system.shared.text.Lang.text;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.revanced.extension.shared.Utils;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.system.update.UpdateChecker;

/**
 * "Support RiSound": information about Heaven Rito, developer & artist links,
 * and direct support via Telegram @ritoheaven.
 */
public final class DonateDialog {
    public static final String TELEGRAM_HANDLE = "ritoheaven";
    public static final String TELEGRAM_URL = "https://t.me/" + TELEGRAM_HANDLE;

    private DonateDialog() {
    }

    /** The short label of the buttons that open this dialog. */
    public static String label() {
        return text("Поддержать", "Support");
    }

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        int accent = RiSoundTheme.palette(activity, "special");
        int primary = RiSoundTheme.palette(activity, "primary");
        int secondary = RiSoundTheme.palette(activity, "secondary");

        LinearLayout content = new LinearLayout(activity);
        content.setTag(RiSoundDialog.KEEP_COLORS);
        content.setOrientation(LinearLayout.VERTICAL);
        int side = dp(activity, 24);
        content.setPadding(side, 0, side, dp(activity, 8));

        content.addView(paragraph(activity, primary, text(
                "RiSound разрабатывается Heaven Rito. Если вам нравится модификация, "
                        + "новый дизайн Material 3 Expressive, звук без рекламы и полезные QoL-функции — поддержите проект!",
                "RiSound is developed by Heaven Rito. If you enjoy the mod, "
                        + "new Material 3 Expressive UI, ad-free streaming, and useful QoL features, support the project!")));

        content.addView(paragraph(activity, secondary, text(
                "В официальном канале @ritoheaven выходят:\n"
                        + "• свежие тестовые сборки и обновления RiSound;\n"
                        + "• анонсы новых функций и голосования за идеи;\n"
                        + "• авторские музыкальные релизы Heaven Rito;\n"
                        + "• прямая связь с разработчиком и реквизиты для поддержки.\n\n"
                        + "Любая поддержка помогает развивать проект дальше. Спасибо!",
                "The official @ritoheaven channel features:\n"
                        + "• latest RiSound test builds and updates;\n"
                        + "• feature announcements and idea polls;\n"
                        + "• original music releases by Heaven Rito;\n"
                        + "• direct contact with developer and donation channels.\n\n"
                        + "Every bit of support helps keep the project going. Thank you!")));

        content.addView(caption(activity, secondary, text("Официальный Telegram:", "Official Telegram:")));
        content.addView(handleRow(activity, primary, accent));

        new RiSoundDialog(activity)
                .setTitle(text("Поддержка RiSound & Heaven Rito", "Support RiSound & Heaven Rito"))
                .setView(content)
                .setNegativeButton(text("Закрыть", "Close"), null)
                .setPositiveButton(text("Открыть Telegram", "Open Telegram"),
                        (dialog, which) -> UpdateChecker.openUrl(activity, TELEGRAM_URL))
                .show();
    }

    /** "@ritoheaven" and a button that copies it. */
    private static View handleRow(Context context, int color, int accent) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int padding = dp(context, 10);
        row.setPadding(dp(context, 12), padding / 2, padding / 2, padding / 2);
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(context, 12));
        background.setColor((accent & 0x00FFFFFF) | 0x1F000000);
        background.setStroke(Math.max(1, dp(context, 1)), (accent & 0x00FFFFFF) | 0x50000000);
        row.setBackground(background);

        TextView name = new TextView(context);
        name.setText("@" + TELEGRAM_HANDLE);
        name.setTextColor(color);
        name.setTypeface(Typeface.MONOSPACE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTextIsSelectable(true);
        row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView copy = new TextView(context);
        copy.setText(text("Копировать", "Copy"));
        copy.setTextColor(Colors.ink(accent, 0.6, 0xFF000000, 0xFFFFFFFF));
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(dp(context, 14), dp(context, 8), dp(context, 14), dp(context, 8));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(accent);
        pill.setCornerRadius(dp(context, 20));
        copy.setBackground(pill);
        copy.setOnClickListener(v -> {
            Utils.setClipboard("@" + TELEGRAM_HANDLE);
            Utils.showToastShort(text("Ссылка скопирована", "Link copied"));
        });
        row.addView(copy);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, 4);
        params.bottomMargin = dp(context, 6);
        row.setLayoutParams(params);
        return row;
    }

    private static TextView paragraph(Context context, int color, String value) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setLineSpacing(0, 1.15f);
        view.setPadding(0, dp(context, 4), 0, dp(context, 8));
        return view;
    }

    private static TextView caption(Context context, int color, String value) {
        TextView view = paragraph(context, color, value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        view.setPadding(0, dp(context, 4), 0, 0);
        return view;
    }
}
