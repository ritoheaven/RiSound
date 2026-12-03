package com.risound.extension.ui.settings;

import static com.risound.extension.system.shared.Lang.text;

import android.app.Activity;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.risound.extension.system.shared.RiSoundDialog;
import com.risound.extension.ui.theme.RiSoundTheme;

/**
 * Shows a "What's New / Update History" dialog once per app version when RiSound settings are opened,
 * and can be reopened manually from the clickable version chip in the header.
 */
final class WhatsNewDialog {
    private static final String KEY_LAST_SEEN = "risound_last_seen_changelog_version";

    private WhatsNewDialog() {
    }

    private static String versionName(Activity activity) {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
            return "3.5.0";
        }
    }

    static void showIfUpdated(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        String current = versionName(activity);
        String seen = Settings.getString(KEY_LAST_SEEN, "");
        if (current != null && !current.equals(seen)) {
            Settings.putString(KEY_LAST_SEEN, current);
            activity.getWindow().getDecorView().post(() -> show(activity));
        }
    }

    static void show(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        float density = activity.getResources().getDisplayMetrics().density;
        int accent = RiSoundTheme.palette(activity, "special");
        if (accent == 0) accent = 0xFF4C7BFE;
        int primary = RiSoundTheme.palette(activity, "primary");
        if (primary == 0) primary = 0xFFFFFFFF;
        int secondary = RiSoundTheme.palette(activity, "secondary");
        if (secondary == 0) secondary = 0xFFB0B0B8;

        ScrollView scroll = new ScrollView(activity);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(20 * density);
        int padV = Math.round(8 * density);
        content.setPadding(padH, padV, padH, padV);

        addRelease(content, activity, density, accent, primary, secondary,
                "v3.5.0",
                text(
                        "• Единый стиль карточек 2×2 и нижнего списка в настройках, чистый одноцветный логотип R.\n"
                                + "• Кликабельный бейдж версии в шапке открывает историю обновлений.\n"
                                + "• Режим скорости с Pitch Lock («Сохранять тон») без искажения голоса.\n"
                                + "• Настраиваемые жесты на обложке плеера: двойной тап (лайк/текст) и долгое нажатие (версии трека).\n"
                                + "• Исправлены превью виджетов 1×2 / 1×4 и убран пустой блок в настройках обоев.",
                        "• Unified 2×2 grid and bottom list card styles in settings, clean solid R logo.\n"
                                + "• Clickable version chip in the header opens RiSound Update History.\n"
                                + "• Speed Pitch Lock toggle (keep vocal pitch while changing speed).\n"
                                + "• Configurable Now Playing cover gestures: double-tap (like/lyrics) and long-press (track versions).\n"
                                + "• Fixed 1×2 / 1×4 widget previews and removed orphaned preview box in wallpaper settings."
                ));

        addRelease(content, activity, density, accent, primary, secondary,
                "v3.4.0",
                text(
                        "• Адаптивные виджеты (1×2, 1×4, 2×2, 2×4) с рабочим лайком и компактной капсулой.\n"
                                + "• Оптимизация памяти, 120 FPS (кэш CardSurfaces, MiniPlayerRipple, CustomTheme) и фоновые логи виджетов.\n"
                                + "• Удалены устаревшие OEM-костыли и тяжёлый офлайн-ASR.",
                        "• Adaptive home screen widgets (1×2, 1×4, 2×2, 2×4) with working like button and compact capsule.\n"
                                + "• Memory, 120 FPS, and I/O optimizations (CardSurfaces, MiniPlayerRipple, CustomTheme, async WidgetLog).\n"
                                + "• Removed legacy OEM workarounds and heavy offline ASR."
                ));

        addRelease(content, activity, density, accent, primary, secondary,
                "v3.3.x",
                text(
                        "• Минималистичный двойной пульсирующий визуализатор «Моей волны».\n"
                                + "• Настраиваемая мёртвая зона по краям экрана для системного жеста «Назад».\n"
                                + "• 8 фирменных иконок приложения вместо избыточного списка.",
                        "• Minimalist dual pulsing ring visualizer in My Wave.\n"
                                + "• Configurable edge dead zone for smooth system Back gesture.\n"
                                + "• 8 curated brand app icons."
                ));

        addRelease(content, activity, density, accent, primary, secondary,
                "v3.2.x",
                text(
                        "• Масштабный редизайн настроек в стиле Material 3 Expressive.\n"
                                + "• Живые превью эффектов, кроссфейда, версий трека и виджетов.",
                        "• Material 3 Expressive settings redesign.\n"
                                + "• Live previews for effects, crossfade, track versions, and widgets."
                ));

        scroll.addView(content);
        new RiSoundDialog(activity)
                .setTitle(text("История обновлений RiSound", "RiSound Update History"))
                .setView(scroll)
                .setPositiveButton(text("Отлично", "Got it"), null)
                .show();
    }

    private static void addRelease(LinearLayout parent, Activity activity, float density,
                                   int accent, int primary, int secondary,
                                   String version, String notes) {
        TextView ver = new TextView(activity);
        ver.setText(version);
        ver.setTextColor(accent);
        ver.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        ver.setTypeface(Typeface.DEFAULT_BOLD);
        ver.setPadding(0, Math.round(8 * density), 0, Math.round(4 * density));
        parent.addView(ver);

        TextView body = new TextView(activity);
        body.setText(notes);
        body.setTextColor(primary);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        body.setLineSpacing(0f, 1.25f);
        body.setPadding(0, 0, 0, Math.round(10 * density));
        parent.addView(body);
    }
}
